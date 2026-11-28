package com.functy.fewards.ui.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.functy.fewards.core.AppLog
import com.functy.fewards.core.bing.BingConstants
import com.functy.fewards.core.bing.BingEngine
import com.functy.fewards.core.bing.BingIdentity
import com.functy.fewards.core.bing.BingOAuth
import com.functy.fewards.core.mihoyo.MihoyoApi
import com.functy.fewards.core.mihoyo.MihoyoProfileHydrator
import com.functy.fewards.core.workbuddy.WorkBuddyAuth
import com.functy.fewards.core.workbuddy.WorkBuddyCredential
import com.functy.fewards.core.workbuddy.WorkBuddyLabel
import com.functy.fewards.core.workbuddy.WorkBuddyLogin
import com.functy.fewards.data.repository.AccountRepository
import com.functy.fewards.fewardsApp
import com.functy.fewards.ui.screen.account.AccountActions
import com.functy.fewards.ui.screen.account.AccountUiState
import com.functy.fewards.ui.screen.account.QrState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 账号页 ViewModel：米游社扫码 / Cookie 登录，WorkBuddy 扫码 / Token 登录，
 * Bing 内嵌 WebView 授权 / refresh_token 登录。
 * 三套流程状态机一致（QrState），只是协议客户端不同。
 */
class AccountViewModel : ViewModel() {

    private val accounts = AccountRepository()
    private val api = MihoyoApi(MihoyoApi.defaultClient())
    private val wbLogin = WorkBuddyLogin(fewardsApp.okhttpClient)
    private val wbAuth = WorkBuddyAuth(fewardsApp.okhttpClient)
    private val bingOAuth = BingOAuth(fewardsApp.okhttpClient)

    private val _uiState = MutableStateFlow(AccountUiState())
    val uiState: StateFlow<AccountUiState> = _uiState.asStateFlow()

    private var qrJob: Job? = null
    private var wbQrJob: Job? = null
    private var bingJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        repairBingLabels()
        publishAccounts()
        hydrateMissingProfiles()
    }

    /**
     * 修正老的 Bing 占位标签。
     * 标签在纳管时写死，改名之后已有账号不会自己更新，所以在读取侧就地改一次。
     */
    private fun repairBingLabels() {
        accounts.bingAccounts().forEach { account ->
            val fixed = BingIdentity.normalizeLabel(account.label)
            if (fixed != account.label) accounts.addBingAccount(account.copy(label = fixed))
        }
    }

    private fun publishAccounts() {
        val mhy = accounts.mihoyoAccounts()
        val wb = accounts.workBuddyAccounts()
        val bing = accounts.bingAccounts()
        _uiState.update { it.copy(mihoyoAccounts = mhy, wbAccounts = wb, bingAccounts = bing) }
    }

    private fun hydrateMissingProfiles() {
        accounts.mihoyoAccounts()
            .filter { MihoyoProfileHydrator.needsHydration(it) }
            .forEach { acc ->
                if (!MihoyoProfileHydrator.markAttempted(acc.id)) return@forEach
                _uiState.update { it.copy(mhyHydratingIds = it.mhyHydratingIds + acc.id) }
                viewModelScope.launch {
                    try {
                        val next = MihoyoProfileHydrator.hydrate(api, acc)
                        if (next != acc) accounts.addMihoyoAccount(next)
                    } finally {
                        _uiState.update { it.copy(mhyHydratingIds = it.mhyHydratingIds - acc.id) }
                        publishAccounts()
                    }
                }
            }
    }

    fun setLoginMode(mode: Int) {
        _uiState.update { it.copy(loginMode = mode) }
    }

    // ==================== 米游社扫码 ====================

    /** 生成二维码并轮询扫码状态。 */
    fun startQrLogin() {
        qrJob?.cancel()
        _uiState.update { it.copy(qrState = QrState.Loading) }
        qrJob = viewModelScope.launch {
            try {
                val session = api.createQrLogin()
                _uiState.update { it.copy(qrState = QrState.Waiting, qrContent = session.url) }
                val result = api.awaitQrLogin(session) { status ->
                    when (status) {
                        is MihoyoApi.QrStatus.Scanned ->
                            _uiState.update { s -> s.copy(qrState = QrState.Scanned) }
                        else -> {}
                    }
                }
                val account = AccountRepository.MihoyoAccount(
                    id = "mhy_${result.mid}",
                    nickname = result.nickname,
                    stoken = result.stoken,
                    stuid = result.stuid,
                    mid = result.mid,
                    cookie = result.cookie,
                    deviceId = result.deviceId,
                    deviceFp = result.deviceFp,
                )
                if (!MihoyoApi.hasLToken(account.cookie)) {
                    throw RuntimeException("扫码结果未包含 ltoken，请重试")
                }
                if (MihoyoApi.stokenOf(account).isEmpty()) {
                    AppLog.w("MHY", "网页扫码账号不含 stoken，米游币社区签到不可用；请改用 App 通道重新扫码")
                }
                // 有 stoken 的账号优先换票校验；纯网页 Cookie 账号走资料接口校验。
                val valid = api.validateSession(account)
                if (!valid) {
                    AppLog.w("MHY", "登录态验证未通过，仍已保存（可能需要稍后重试）")
                }
                accounts.addMihoyoAccount(account)
                AppLog.i("MHY", "账号 ${result.nickname} 扫码登录成功")
                _uiState.update { it.copy(qrState = QrState.Confirmed) }
                refresh()
            } catch (t: Throwable) {
                AppLog.e("MHY", "扫码登录失败: ${t.message}")
                _uiState.update {
                    it.copy(
                        qrState = if (t.message?.contains("过期") == true)
                            QrState.Expired else QrState.Error
                    )
                }
            }
        }
    }

    fun cancelQr() {
        qrJob?.cancel()
        qrJob = null
        _uiState.update { it.copy(qrState = QrState.Idle) }
    }

    /** 返回 false 表示 cookie 不可解析，弹窗保留输入让用户改。 */
    fun importCookie(cookie: String): Boolean {
        val account = MihoyoApi.parseCookie(cookie.trim())
        if (account == null) {
            AppLog.e("MHY", "Cookie 无效：缺少 stoken 或 uid")
            return false
        }
        viewModelScope.launch {
            val valid = api.validateSession(account)
            if (!valid) {
                AppLog.w("MHY", "登录态验证未通过，仍已保存")
            }
            accounts.addMihoyoAccount(account)
            AppLog.i("MHY", "账号 ${account.nickname} Cookie 导入成功")
            refresh()
        }
        return true
    }

    fun removeMihoyo(id: String) {
        accounts.removeMihoyoAccount(id)
        refresh()
    }

    // ==================== WorkBuddy ====================

    fun setWbLoginMode(mode: Int) {
        _uiState.update { it.copy(wbLoginMode = mode) }
    }

    /**
     * WorkBuddy 扫码授权：申请授权链接 -> 轮询 -> 落库（按 uid 去重）。
     * 扫码成功后只纳管，不自动签到；签到仍由首页「开始执行」统一触发。
     */
    fun startWbQrLogin() {
        wbQrJob?.cancel()
        _uiState.update { it.copy(wbQrState = QrState.Loading, wbQrContent = "") }
        wbQrJob = viewModelScope.launch {
            try {
                val session = wbLogin.startLogin()
                _uiState.update { it.copy(wbQrState = QrState.Waiting, wbQrContent = session.authUrl) }
                val result = wbLogin.awaitLogin(session)
                val existed = accounts.workBuddyAccounts().any {
                    it.uid == result.uid || (it.uid.isEmpty() && it.label == result.nickname)
                }
                val profile = WorkBuddyLabel.decodeProfile(result.accessToken)
                accounts.addWorkBuddyAccount(
                    AccountRepository.WorkBuddyAccount(
                        id = "wb_${result.uid}",
                        label = result.nickname.ifEmpty { profile.label ?: "Work Buddy 账号" },
                        token = result.accessToken,
                        avatarUrl = profile.avatarUrl.orEmpty(),
                        uid = result.uid,
                        enterpriseId = result.enterpriseId,
                        refreshToken = result.refreshToken,
                        expiresAt = result.expiresAt,
                    )
                )
                AppLog.i(
                    "WB",
                    "账号 ${result.nickname} 扫码授权成功${if (existed) "（已更新）" else ""}" +
                        if (result.refreshToken.isNotEmpty()) {
                            "，已获取 refreshToken（自动续期可用）"
                        } else {
                            "，未获取 refreshToken（到期需重新授权）"
                        }
                )
                _uiState.update { it.copy(wbQrState = QrState.Confirmed) }
                publishAccounts()
            } catch (t: Throwable) {
                AppLog.e("WB", "扫码授权失败: ${t.message}")
                _uiState.update {
                    it.copy(
                        wbQrState = if (t.message?.contains("过期") == true) QrState.Expired else QrState.Error,
                    )
                }
            }
        }
    }

    fun cancelWbQr() {
        wbQrJob?.cancel()
        wbQrJob = null
        _uiState.update { it.copy(wbQrState = QrState.Idle) }
    }

    /**
     * 粘贴凭据导入。认三种形状（见 [WorkBuddyCredential]）：
     *  - 账号页复制出来的 "AccessToken: ... / RefreshToken: ..."；
     *  - 裸 accessToken（老用法，导入后没有续期能力）；
     *  - 只有 refreshToken——先落库，再立刻用它换一对 token（换不到就只留日志）。
     * 返回 false 表示一个凭据都解析不出来，弹窗保留输入让用户改。
     */
    fun importWbToken(raw: String): Boolean {
        val credential = WorkBuddyCredential.parse(raw)
        if (credential == null || (!credential.hasRefreshToken && credential.accessToken.isEmpty())) {
            AppLog.e("WB", "凭据无效：既没有 accessToken 也没有 refreshToken")
            return false
        }
        if (credential.accessToken.isEmpty()) {
            // 只贴了 refreshToken：先纳管，再异步换号（换到 accessToken 才能签到 / 解昵称）
            val pending = AccountRepository.WorkBuddyAccount(
                id = "wb_" + System.currentTimeMillis(),
                label = "Work Buddy 账号",
                token = "",
                refreshToken = credential.refreshToken,
                expiresAt = 0L,
            )
            accounts.addWorkBuddyAccount(pending)
            AppLog.i("WB", "已纳管 refreshToken，正在换取 accessToken")
            viewModelScope.launch { renewWorkBuddy(pending) }
            refresh()
            return true
        }
        val token = credential.accessToken
        val profile = WorkBuddyLabel.decodeProfile(token)
        val uid = profile.uid
        // 老账号（扫码前导入的）没有 uid，退回按昵称判定，避免同一账号出现两条
        val existed = accounts.workBuddyAccounts().any {
            (uid.isNotEmpty() && it.uid == uid) ||
                (it.uid.isEmpty() && profile.label != null && it.label == profile.label)
        }
        accounts.addWorkBuddyAccount(
            AccountRepository.WorkBuddyAccount(
                // 同账号重复导入 = 更新，不再新增一条
                id = if (uid.isNotEmpty()) "wb_$uid" else "wb_" + System.currentTimeMillis(),
                label = profile.label ?: "Work Buddy 账号",
                token = token,
                avatarUrl = profile.avatarUrl.orEmpty(),
                uid = uid,
                refreshToken = credential.refreshToken,
                expiresAt = profile.expiresAt,
            )
        )
        AppLog.i(
            "WB",
            "WorkBuddy 凭据导入成功" + if (credential.hasRefreshToken) {
                "（含 refreshToken，已开启自动续期）"
            } else {
                "（仅 accessToken，过期后需要重新导入）"
            }
        )
        refresh()
        return true
    }

    /**
     * 用 refreshToken 换一对新 token 并更新本地账号（只贴 RT 的导入路径）。
     * 失败只记日志：账号仍在列表里，用户可删掉或重新扫码。
     */
    private suspend fun renewWorkBuddy(account: AccountRepository.WorkBuddyAccount) {
        when (val result = wbAuth.refresh(account.token, account.refreshToken, account.uid, account.id)) {
            is WorkBuddyAuth.Result.Success -> {
                val tokens = result.tokens
                val profile = WorkBuddyLabel.decodeProfile(tokens.accessToken)
                accounts.addWorkBuddyAccount(
                    account.copy(
                        label = profile.label ?: account.label,
                        token = tokens.accessToken,
                        refreshToken = tokens.refreshToken.ifEmpty { account.refreshToken },
                        uid = account.uid.ifEmpty { profile.uid },
                        avatarUrl = account.avatarUrl.ifEmpty { profile.avatarUrl.orEmpty() },
                        expiresAt = if (tokens.expiresAt > 0) tokens.expiresAt else account.expiresAt,
                    )
                )
                AppLog.i("WB", "refreshToken 换取 accessToken 成功")
                publishAccounts()
            }
            WorkBuddyAuth.Result.SessionDead -> {
                AppLog.e("WB", "refreshToken 已失效（12153），请重新扫码授权")
            }
            is WorkBuddyAuth.Result.Failed -> {
                AppLog.e(
                    "WB",
                    "refreshToken 换 token 失败：" + result.reason +
                        "（可改用扫码授权，或粘贴完整的 AccessToken / RefreshToken）"
                )
            }
        }
    }

    /**
     * 复制该账号的凭据，格式固定为两行：
     *   AccessToken: ...
     *   RefreshToken: ...
     * 返回 false 表示账号不存在 / 没有可复制的值（调用方据此提示）。
     */
    fun copyWbCredential(id: String): Boolean {
        val account = accounts.workBuddyAccounts().firstOrNull { it.id == id }
        if (account == null) {
            AppLog.w("WB", "复制失败：账号不存在")
            return false
        }
        val text = WorkBuddyCredential.format(account.token, account.refreshToken)
        if (text.isEmpty()) {
            AppLog.w("WB", "复制失败：没有可复制的凭据")
            return false
        }
        val cm = fewardsApp.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("fewards-workbuddy", text))
        AppLog.i(
            "WB",
            "已复制 " + WorkBuddyCredential.LABEL_ACCESS +
                if (account.refreshToken.isNotEmpty()) " / " + WorkBuddyCredential.LABEL_REFRESH else ""
        )
        return true
    }

    fun removeWb(id: String) {
        accounts.removeWorkBuddyAccount(id)
        refresh()
    }

    // ==================== Bing ====================

    fun setBingLoginMode(mode: Int) {
        _uiState.update { it.copy(bingLoginMode = mode) }
    }

    /**
     * 生成授权页并展示内嵌 WebView。
     * 这一步不发网络请求：URL 是纯拼接，真正的登录发生在 WebView 里。
     */
    fun startBingAuth() {
        bingJob?.cancel()
        val csrf = randomState()
        _uiState.update {
            it.copy(
                bingAuthCsrf = csrf,
                bingAuthUrl = BingOAuth.authorizeUrl(csrf),
                bingAuthPhase = QrState.Waiting,
            )
        }
    }

    fun cancelBingAuth() {
        bingJob?.cancel()
        bingJob = null
        _uiState.update {
            it.copy(bingAuthPhase = QrState.Idle, bingAuthUrl = "", bingAuthCsrf = "")
        }
    }

    /**
     * WebView 拦到授权回跳：校验 state -> 用授权码换 token -> 落库。
     * 返回 true 表示这个回跳已经被消费（WebView 不该再加载它）。
     */
    fun handleBingRedirect(url: String): Boolean {
        if (!BingOAuth.isRedirect(url)) return false

        BingOAuth.extractError(url)?.let { error ->
            AppLog.e("BING", "授权被拒绝：" + error)
            _uiState.update { it.copy(bingAuthPhase = QrState.Error) }
            return true
        }

        val code = BingOAuth.extractCode(url) ?: return false
        val expected = _uiState.value.bingAuthCsrf
        if (expected.isNotEmpty() && BingOAuth.extractState(url) != expected) {
            AppLog.e("BING", "授权回跳 state 不匹配，已忽略")
            _uiState.update { it.copy(bingAuthPhase = QrState.Error) }
            return true
        }

        bingJob?.cancel()
        bingJob = viewModelScope.launch {
            _uiState.update { it.copy(bingAuthPhase = QrState.Loading) }
            val token = bingOAuth.exchangeCode(code)
            if (token == null) {
                AppLog.e("BING", "授权码换 token 失败，请重新登录")
                _uiState.update { it.copy(bingAuthPhase = QrState.Error) }
                return@launch
            }
            if (token.refreshToken.isEmpty()) {
                // 没有 refresh_token 就撑不过一小时，宁可当场报错让用户重试
                AppLog.e("BING", "微软未返回 refresh_token，无法长期免登录")
                _uiState.update { it.copy(bingAuthPhase = QrState.Error) }
                return@launch
            }
            persistBing(
                refreshToken = token.refreshToken,
                fallbackAccessToken = token.accessToken,
                fallbackExpiresIn = token.expiresInSeconds,
            )
            _uiState.update { it.copy(bingAuthPhase = QrState.Confirmed) }
            publishAccounts()
        }
        return true
    }

    /**
     * 粘贴 refresh_token 导入。
     * 返回 false 表示格式不可接受，弹窗保留输入让用户改。
     */
    fun importBingToken(raw: String): Boolean {
        val token = raw.trim()
        if (token.length < MIN_BING_REFRESH_TOKEN_LENGTH || token.any { it.isWhitespace() }) {
            AppLog.e("BING", "refresh_token 格式不正确（长度不足或含空白字符）")
            return false
        }
        viewModelScope.launch {
            persistBing(refreshToken = token, fallbackAccessToken = "", fallbackExpiresIn = 0L)
            publishAccounts()
        }
        return true
    }

    fun removeBing(id: String) {
        accounts.removeBingAccount(id)
        refresh()
    }

    /**
     * 落库一个 Bing 账号。
     *
     * 先用 refresh_token 探一次（顺带拿到地区 / 余额 / 昵称）；探测失败也照样存下来，
     * 与米游社 cookie 导入一致：导入即纳管，可用性由下次执行时的日志给出。
     */
    private suspend fun persistBing(
        refreshToken: String,
        fallbackAccessToken: String,
        fallbackExpiresIn: Long,
    ) {
        if (refreshToken.isEmpty() && fallbackAccessToken.isEmpty()) {
            AppLog.e("BING", "没有可用的凭据，未保存")
            return
        }
        val probe = refreshToken.takeIf { it.isNotEmpty() }?.let {
            BingEngine.probe(
                client = fewardsApp.okhttpClient,
                oauth = bingOAuth,
                refreshToken = it,
                country = BingConstants.DEFAULT_COUNTRY,
            )
        }
        val finalRefresh = probe?.refreshToken?.takeIf { it.isNotEmpty() } ?: refreshToken
        val id = BingIdentity.accountId(finalRefresh)
        val existed = accounts.bingAccounts().any { it.id == id }
        accounts.addBingAccount(
            AccountRepository.BingAccount(
                id = id,
                label = probe?.displayName?.takeIf { it.isNotEmpty() }
                    ?: BingIdentity.fallbackLabel(finalRefresh),
                refreshToken = finalRefresh,
                accessToken = probe?.accessToken ?: fallbackAccessToken,
                expiresAt = probe?.expiresAt
                    ?: (System.currentTimeMillis() / 1000 + fallbackExpiresIn),
                country = probe?.country ?: BingConstants.DEFAULT_COUNTRY,
                lastBalance = probe?.balance ?: -1,
            )
        )
        AppLog.i("BING", if (existed) "Bing 账号已更新" else "Bing 账号已添加")
        if (probe == null) {
            AppLog.w("BING", "未能验证该账号（网络或授权问题），已先保存；执行时会再试一次")
        }
    }

    /** 一次性 CSRF state。 */
    private fun randomState(): String {
        val bytes = ByteArray(16)
        java.security.SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        /** refresh_token 是长串不透明凭据；明显过短 / 带空白的一律当格式错误。 */
        const val MIN_BING_REFRESH_TOKEN_LENGTH = 20
    }

    val accountActions = AccountActions(
        onSetLoginMode = ::setLoginMode,
        onStartQr = ::startQrLogin,
        onCancelQr = ::cancelQr,
        onImportCookie = ::importCookie,
        onRemoveMihoyo = ::removeMihoyo,
        onImportWbToken = ::importWbToken,
        onRemoveWb = ::removeWb,
        onCopyWb = ::copyWbCredential,
        onSetWbLoginMode = ::setWbLoginMode,
        onStartWbQr = ::startWbQrLogin,
        onCancelWbQr = ::cancelWbQr,
        onSetBingLoginMode = ::setBingLoginMode,
        onStartBingAuth = ::startBingAuth,
        onCancelBingAuth = ::cancelBingAuth,
        onBingRedirect = ::handleBingRedirect,
        onImportBingToken = ::importBingToken,
        onRemoveBing = ::removeBing,
    )
}

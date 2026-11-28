package com.functy.fewards.core.mihoyo

import com.functy.fewards.core.mihoyo.MihoyoConstants.STOKEN_COOKIE_URL
import com.functy.fewards.data.repository.AccountRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 米游社 HTTP 层：请求 / JSON / 登录态工具。逻辑移植自 MiyoQian（core/http.py、cookies.py、auth/login.py）。
 * 接口细节可根据实际抓包微调。
 */
class MihoyoApi(private val client: OkHttpClient) {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    // ==================== 基础请求 ====================

    suspend fun getJson(url: String, headers: Map<String, String>, params: Map<String, String> = emptyMap()): JSONObject =
        requestJson("GET", url, null, headers, params)

    suspend fun postJson(url: String, body: String, headers: Map<String, String>, params: Map<String, String> = emptyMap()): JSONObject =
        requestJson("POST", url, body, headers, params)

    data class JsonResponse(val body: JSONObject, val setCookies: List<String>)

    suspend fun postJsonWithCookies(
        url: String,
        body: String,
        headers: Map<String, String>,
        params: Map<String, String> = emptyMap(),
    ): JsonResponse = requestJsonResponse("POST", url, body, headers, params)

    private suspend fun requestJson(
        method: String,
        url: String,
        body: String?,
        headers: Map<String, String>,
        params: Map<String, String>,
    ): JSONObject = requestJsonResponse(method, url, body, headers, params).body

    private suspend fun requestJsonResponse(
        method: String,
        url: String,
        body: String?,
        headers: Map<String, String>,
        params: Map<String, String>,
    ): JsonResponse = withContext(Dispatchers.IO) {
        val fullUrl = if (params.isEmpty()) url else buildString {
            append(url)
            append(if (url.contains('?')) '&' else '?')
            append(params.entries.joinToString("&") { (k, v) ->
                "${java.net.URLEncoder.encode(k, "UTF-8")}=${java.net.URLEncoder.encode(v, "UTF-8")}"
            })
        }
        val builder = Request.Builder().url(fullUrl)
        headers.forEach { (k, v) -> builder.header(k, v) }
        when (method) {
            "POST" -> builder.post((body ?: "{}").toRequestBody(jsonMedia))
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string() ?: "{}"
            JsonResponse(
                body = runCatching { JSONObject(text) }.getOrElse { JSONObject() },
                setCookies = resp.headers("Set-Cookie"),
            )
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        fun cookieValue(cookie: String, name: String): String {
            val re = Regex("""(?:^|;\s*)${Regex.escape(name)}=([^;]+)""")
            val m = re.find(cookie)
            return m?.groupValues?.get(1) ?: ""
        }

        private val CREDENTIAL_COOKIE_NAMES = listOf(
            "ltoken_v2", "ltoken", "ltuid_v2", "ltuid", "ltmid_v2", "ltmid",
            "stoken_v2", "stoken", "stuid", "mid", "cookie_token_v2", "cookie_token",
            "account_id_v2", "account_mid_v2", "account_id", "login_ticket", "login_uid",
        )

        /** 解析 `name=value` 形式的 Cookie 串；值里允许出现 `=`。 */
        fun parseCookieHeader(cookie: String): Map<String, String> {
            if (cookie.isEmpty()) return emptyMap()
            val out = LinkedHashMap<String, String>()
            cookie.split(';').forEach { part ->
                val index = part.indexOf('=')
                if (index <= 0) return@forEach
                val name = part.substring(0, index).trim()
                val value = part.substring(index + 1).trim()
                if (name.isNotEmpty() && value.isNotEmpty()) out[name] = value
            }
            return out
        }

        /** 解析响应里的 Set-Cookie 行；只取第一段，丢掉 Path/Domain 等属性。 */
        fun parseSetCookie(lines: List<String>): Map<String, String> {
            val out = LinkedHashMap<String, String>()
            lines.forEach { line ->
                val head = line.substringBefore(';')
                val index = head.indexOf('=')
                if (index <= 0) return@forEach
                val name = head.substring(0, index).trim()
                val value = head.substring(index + 1).trim()
                if (name.isNotEmpty() && value.isNotEmpty()) out[name] = value
            }
            return out
        }

        fun credentialCookies(cookies: Map<String, String>): Map<String, String> =
            LinkedHashMap<String, String>().apply {
                CREDENTIAL_COOKIE_NAMES.forEach { name ->
                    cookies[name]?.takeIf { it.isNotEmpty() }?.let { put(name, it) }
                }
            }

        fun cookieHeader(cookies: Map<String, String>): String =
            cookies.entries
                .filter { it.value.isNotEmpty() }
                .joinToString("; ") { "${it.key}=${it.value}" }

        fun mergeCookieHeaders(base: String, extra: String): String {
            val merged = LinkedHashMap<String, String>()
            merged.putAll(parseCookieHeader(base))
            parseCookieHeader(extra).forEach { (name, value) ->
                if (value.isNotEmpty()) merged[name] = value
            }
            return cookieHeader(merged)
        }

        fun hasLToken(cookie: String): Boolean =
            cookieValue(cookie, "ltoken_v2").isNotEmpty() ||
                cookieValue(cookie, "ltoken").isNotEmpty()

        fun hasCookieToken(cookie: String): Boolean =
            cookieValue(cookie, "cookie_token_v2").isNotEmpty() ||
                cookieValue(cookie, "cookie_token").isNotEmpty()

        fun hasWebSession(cookie: String): Boolean = hasLToken(cookie) || hasCookieToken(cookie)

        /** 官方 App 会把 V2 token/id 同步成同值的 V1 名，新旧接口都能读。 */
        fun syncCookieAliases(cookies: MutableMap<String, String>) {
            listOf(
                "ltoken_v2" to "ltoken",
                "ltuid_v2" to "ltuid",
                "account_id_v2" to "account_id",
                "cookie_token_v2" to "cookie_token",
            ).forEach { (v2, v1) ->
                cookies[v2]?.takeIf { it.isNotEmpty() }?.let { cookies[v1] = it }
            }
        }

        /** 补齐 V1/V2 别名后再拼回 Cookie 头；不丢弃原始字段。 */
        fun normalizedCookie(cookie: String): String {
            if (cookie.isEmpty()) return cookie
            val map = LinkedHashMap<String, String>()
            map.putAll(parseCookieHeader(cookie))
            ensureIdentityCookies(map, guessUid(cookie), guessMid(cookie))
            syncCookieAliases(map)
            return cookieHeader(map)
        }

        fun guessUid(cookie: String): String = cookieValue(cookie, "account_id")
            .ifEmpty { cookieValue(cookie, "account_id_v2") }
            .ifEmpty { cookieValue(cookie, "ltuid") }
            .ifEmpty { cookieValue(cookie, "ltuid_v2") }
            .ifEmpty { cookieValue(cookie, "login_uid") }
            .ifEmpty { cookieValue(cookie, "stuid") }

        fun guessMid(cookie: String): String = cookieValue(cookie, "mid")
            .ifEmpty { cookieValue(cookie, "account_mid_v2") }
            .ifEmpty { cookieValue(cookie, "ltmid_v2") }

        /** 账号实际可用的 SToken：优先账号字段，其次从 Cookie 里找旧字段。 */
        fun stokenOf(account: AccountRepository.MihoyoAccount): String =
            account.stoken.ifEmpty { cookieValue(account.cookie, "stoken") }
                .ifEmpty { cookieValue(account.cookie, "stoken_v2") }

        /** 设备身份：扫码时保存的身份优先，老账号回落到派生值。 */
        fun deviceIdOf(account: AccountRepository.MihoyoAccount): String =
            account.deviceId.ifEmpty { DsSign.deviceId(stokenOf(account) + account.stuid) }

        fun deviceFpOf(account: AccountRepository.MihoyoAccount): String =
            account.deviceFp.ifEmpty { DsSign.deviceFp(deviceIdOf(account)) }

        /** stoken cookie：v2 必须带 mid（MiyoQian cookies.stoken_cookie）。 */
        fun stokenCookie(account: AccountRepository.MihoyoAccount): String {
            val uid = account.stuid.ifEmpty { guessUid(account.cookie) }
            val mid = account.mid.ifEmpty { guessMid(account.cookie) }
            val stoken = stokenOf(account)
            require(uid.isNotEmpty()) { "缺少 stuid，无法执行米游币社区任务" }
            require(stoken.isNotEmpty()) { "缺少 stoken，无法使用 App 端接口" }
            require(!(stoken.startsWith("v2_") && mid.isEmpty())) {
                "v2 stoken 需要 mid，请重新扫码登录"
            }
            return buildString {
                append("stuid=$uid")
                if (stoken.isNotEmpty()) append(";stoken=$stoken")
                if (mid.isNotEmpty()) append(";mid=$mid")
            }
        }

        fun webCookie(account: AccountRepository.MihoyoAccount): String = normalizedCookie(account.cookie)

        /**
         * App 端接口（尤其社区签到 signIn）必须使用 stoken 体系。
         * 只有网页扫码、没有 stoken 的账号才回落到网页 Cookie（读接口可用，签到会 -100）。
         */
        fun appCookie(account: AccountRepository.MihoyoAccount): String {
            if (stokenOf(account).isNotEmpty()) {
                return runCatching { normalizedCookie(stokenCookie(account)) }.getOrDefault("")
            }
            return normalizedCookie(account.cookie)
        }

        /**
         * 组装 V2 网页 Cookie：SToken 换出的 ltoken_v2 / cookie_token_v2。
         * ID 别名由 [normalizedCookie] / [ensureIdentityCookies] 补齐。
         */
        fun buildFetchedWebCookie(
            stuid: String,
            mid: String,
            cookieToken: String,
            ltoken: String,
        ): String = buildString {
            append("account_id_v2=$stuid; account_mid_v2=$mid; ")
            if (cookieToken.isNotEmpty()) append("cookie_token_v2=$cookieToken; ")
            if (ltoken.isNotEmpty()) append("ltoken_v2=$ltoken; ")
            append("ltmid_v2=$mid; ltuid_v2=$stuid")
        }

        /** 判断粘贴的 cookie 是否可用：至少要有 uid，以及 stoken 或 ltoken/cookie_token。 */
        fun parseCookie(cookie: String): AccountRepository.MihoyoAccount? {
            val stoken = cookieValue(cookie, "stoken").ifEmpty { cookieValue(cookie, "stoken_v2") }
            val uid = guessUid(cookie)
            val mid = guessMid(cookie)
            if (uid.isEmpty() || (stoken.isEmpty() && !hasWebSession(cookie))) return null
            return AccountRepository.MihoyoAccount(
                id = "mhy_${mid.ifEmpty { uid }}",
                nickname = "账号$uid",
                stoken = stoken,
                stuid = uid,
                mid = mid,
                cookie = normalizedCookie(cookie),
            )
        }

        /**
         * 从扫码确认响应里提取网页登录凭据。
         *
         * 网页通道把 ltoken_v2 / cookie_token_v2 放在 Set-Cookie；App 通道放在
         * `data.tokens`。两种都收，并补齐 V1/V2 的 uid / mid 别名。
         */
        fun extractQrCredentials(json: JSONObject, setCookies: List<String>): Map<String, String> {
            val cookies = LinkedHashMap<String, String>()
            cookies.putAll(parseSetCookie(setCookies))
            val data = json.optJSONObject("data") ?: JSONObject()
            data.optJSONArray("tokens")?.let { tokens ->
                for (i in 0 until tokens.length()) {
                    (tokens.opt(i) as? JSONObject)?.let { storeQrToken(cookies, it) }
                }
            }
            data.optJSONObject("token")?.let { storeQrToken(cookies, it) }
            data.optJSONArray("cookies")?.let { inline ->
                for (i in 0 until inline.length()) {
                    when (val item = inline.opt(i)) {
                        is String -> cookies.putAll(parseCookieHeader(item))
                        is JSONObject -> storeQrToken(cookies, item)
                    }
                }
            }
            data.optString("cookie").takeIf { it.isNotEmpty() }?.let {
                cookies.putAll(parseCookieHeader(it))
            }
            val userInfo = data.optJSONObject("user_info") ?: JSONObject()
            ensureIdentityCookies(cookies, userInfo.optString("aid"), userInfo.optString("mid"))
            syncCookieAliases(cookies)
            return credentialCookies(cookies)
        }

        private fun storeQrToken(cookies: MutableMap<String, String>, token: JSONObject) {
            val value = token.optString("token")
            if (value.isEmpty()) return
            val type = if (token.has("token_type")) {
                token.optInt("token_type")
            } else {
                when (token.optString("name")) {
                    "stoken" -> 1
                    "ltoken" -> 2
                    "cookie_token" -> 4
                    else -> -1
                }
            }
            val name = when (type) {
                1 -> "stoken"
                2 -> "ltoken"
                4 -> "cookie_token"
                else -> return
            }
            val key = if (value.startsWith("v2_")) "${name}_v2" else name
            cookies[key] = value
        }

        fun ensureIdentityCookies(cookies: MutableMap<String, String>, aid: String, mid: String) {
            if (aid.isNotEmpty()) {
                listOf("ltuid", "ltuid_v2", "account_id", "account_id_v2", "stuid").forEach { name ->
                    if (cookies[name].isNullOrEmpty()) cookies[name] = aid
                }
            }
            if (mid.isNotEmpty()) {
                listOf("mid", "ltmid_v2", "account_mid_v2").forEach { name ->
                    if (cookies[name].isNullOrEmpty()) cookies[name] = mid
                }
            }
        }

        /**
         * ma-cn-session/app/exchange 的请求体。
         * 签名覆盖完整 body，所以签名与发包必须共用这同一个字符串。
         * 服务端对字段顺序的历史要求不稳定，调用方会在失败时换一种顺序重试。
         */
        fun buildExchangeBody(
            stoken: String,
            mid: String,
            dstTokenType: Int,
            midFirst: Boolean = false,
        ): String = if (midFirst) {
            """{"mid":"$mid","dst_token_type":$dstTokenType,"src_token":{"token_type":1,"token":"$stoken"}}"""
        } else {
            """{"dst_token_type":$dstTokenType,"src_token":{"token":"$stoken","token_type":1},"mid":"$mid"}"""
        }
    }

    // ==================== 凭证刷新 ====================

    /** 每次进程启动生成一次，模拟官方 App 的 x-rpc-lifecycle_id。 */
    private val lifecycleId: String = java.util.UUID.randomUUID().toString()

    private fun exchangeHeaders(body: String, deviceId: String, deviceFp: String): Map<String, String> = buildMap {
        put("Content-Type", "application/json; charset=UTF-8")
        put("DS", DsSign.dsExchange(body))
        put("Accept", "application/json")
        put("User-Agent", "okhttp/4.9.3")
        put("x-rpc-app_id", DsSign.PASSPORT_APP_ID)
        put("x-rpc-client_type", "2")
        put("x-rpc-device_id", deviceId)
        if (deviceFp.isNotEmpty()) put("x-rpc-device_fp", deviceFp)
        put("x-rpc-device_name", "Xiaomi MI 6")
        put("x-rpc-device_model", "Mi 6")
        put("x-rpc-sys_version", "12")
        put("x-rpc-game_biz", "bbs_cn")
        put("x-rpc-app_version", DsSign.PASSPORT_EXCHANGE_APP_VERSION)
        put("x-rpc-sdk_version", DsSign.PASSPORT_SDK_VERSION)
        put("x-rpc-account_version", DsSign.PASSPORT_SDK_VERSION)
        put("x-rpc-lifecycle_id", lifecycleId)
    }

    /**
     * 用 SToken 换取 V2 凭据：dstTokenType=2 → ltoken_v2，=4 → cookie_token_v2。
     * 2026-11-20 起这是唯一可用通道；旧 getLTokenBySToken / getCookieAccountInfoBySToken 已停用。
     */
    suspend fun exchangeToken(
        stoken: String,
        mid: String,
        dstTokenType: Int,
        deviceId: String,
        deviceFp: String,
    ): String? = withContext(Dispatchers.IO) {
        if (stoken.isEmpty() || mid.isEmpty()) return@withContext null
        // 两种字段顺序各试一次；-100/-3260 是 SToken 本身失效，换顺序也没用。
        for (midFirst in listOf(false, true)) {
            val body = buildExchangeBody(stoken, mid, dstTokenType, midFirst)
            val data = runCatching {
                postJson(MihoyoConstants.TOKEN_EXCHANGE_URL, body, exchangeHeaders(body, deviceId, deviceFp))
            }.getOrNull() ?: continue
            val retcode = data.optInt("retcode", -1)
            if (retcode == 0) {
                val token = data.optJSONObject("data")
                    ?.optJSONObject("token")
                    ?.optString("token")
                    .orEmpty()
                if (token.isNotEmpty()) return@withContext token
            }
            if (retcode == -100 || retcode == -3260) return@withContext null
        }
        null
    }

    /**
     * 由 SToken 换出完整的 V2 网页 Cookie（ltoken_v2 + cookie_token_v2）。
     * 两个 token 任一换不到都返回 null，调用方不得用不完整 Cookie 覆盖旧登录态。
     */
    suspend fun exchangeWebCookie(
        stoken: String,
        stuid: String,
        mid: String,
        deviceId: String,
        deviceFp: String,
    ): String? = withContext(Dispatchers.IO) {
        val ltoken = exchangeToken(stoken, mid, 2, deviceId, deviceFp).orEmpty()
        val cookieToken = exchangeToken(stoken, mid, 4, deviceId, deviceFp).orEmpty()
        if (ltoken.isEmpty() || cookieToken.isEmpty()) return@withContext null
        buildFetchedWebCookie(
            stuid = stuid,
            mid = mid,
            cookieToken = cookieToken,
            ltoken = ltoken,
        )
    }

    /**
     * 刷新登录态：有 stoken 的账号优先走新的 V2 换票通道；
     * 老账号兜底走已停用的旧接口（失败返回 null，不覆盖已有 Cookie）。
     */
    suspend fun refreshCookieToken(account: AccountRepository.MihoyoAccount): String? {
        val stoken = stokenOf(account)
        if (stoken.isNotEmpty()) {
            val exchanged = exchangeWebCookie(stoken, account.stuid, account.mid, deviceIdOf(account), deviceFpOf(account))
            if (exchanged != null) return mergeCookieHeaders(account.cookie, exchanged)
        }
        return legacyRefreshCookieToken(account)
    }

    /** 旧版 getCookieAccountInfoBySToken 刷新（仅兼容保留，2026-11 后通常返回 -464）。 */
    private suspend fun legacyRefreshCookieToken(account: AccountRepository.MihoyoAccount): String? {
        val cookie = runCatching { stokenCookie(account) }.getOrNull() ?: return null
        val data = getJson(
            STOKEN_COOKIE_URL,
            mapOf(
                "cookie" to cookie,
                "user-agent" to DsSign.DEFAULT_MOBILE_UA,
            )
        )
        if (data.optInt("retcode", -1) != 0) return null
        val token = data.optJSONObject("data")?.optString("cookie_token") ?: return null
        if (token.isEmpty()) return null
        return replaceOrAppendCookieValue(account.cookie, "cookie_token", token)
    }

    fun replaceOrAppendCookieValue(cookie: String, key: String, value: String): String {
        if (cookie.isEmpty()) return "$key=$value"
        val pattern = Regex("""((?:^|;\s*)${Regex.escape(key)}=)([^;]*)""")
        val match = pattern.find(cookie) ?: return cookie.trimEnd(';', ' ') + "; $key=$value"
        return cookie.replaceRange(match.range, match.groupValues[1] + value)
    }

    // ==================== 扫码登录 ====================

    enum class QrFlow { WEB, APP }

    data class QrSession(
        val url: String,
        val ticket: String,
        val deviceId: String,
        val deviceFp: String,
        val flow: QrFlow = QrFlow.WEB,
    )

    data class QrResult(
        val stoken: String,
        val stuid: String,
        val mid: String,
        val nickname: String,
        val cookie: String,
        val deviceId: String,
        val deviceFp: String,
    )

    private fun qrHeaders(deviceId: String, deviceFp: String, body: String): Map<String, String> = mapOf(
        "User-Agent" to DsSign.PASSPORT_APP_UA,
        "Accept" to "*/*",
        "Accept-Language" to "zh-cn",
        "x-rpc-client_type" to "3",
        "x-rpc-app_version" to DsSign.PASSPORT_APP_VERSION,
        "x-rpc-device_id" to deviceId,
        "x-rpc-device_fp" to deviceFp,
        "x-rpc-game_biz" to "bbs_cn",
        "x-rpc-app_id" to DsSign.PASSPORT_APP_ID,
        "x-rpc-sdk_version" to DsSign.PASSPORT_APP_VERSION,
        "x-rpc-device_model" to "Mi 6",
        "x-rpc-device_name" to "Xiaomi MI 6",
        "x-rpc-account_version" to DsSign.PASSPORT_APP_VERSION,
        "DS" to DsSign.dsX4(body = body),
        "Content-Type" to "application/json; charset=UTF-8",
    )

    /**
     * 网页通道的 passport 头：确认时直接下发 ltoken_v2 / cookie_token_v2。
     * 仅作为 App 建码失败时的兜底；它没有 SToken，米游币社区签到不可用。
     */
    private fun webQrHeaders(deviceId: String): Map<String, String> = mapOf(
        "User-Agent" to DsSign.DEFAULT_MOBILE_UA,
        "Accept" to "application/json, text/plain, */*",
        "Accept-Language" to "zh-CN,zh;q=0.9,en;q=0.8",
        "Content-Type" to "application/json",
        "x-rpc-app_id" to DsSign.PASSPORT_APP_ID,
        "x-rpc-client_type" to "4",
        "x-rpc-device_id" to deviceId,
        "x-rpc-app_version" to DsSign.BBS_VERSION,
        "x-rpc-channel" to "miyousheluodi",
        "x-rpc-sys_version" to "12",
    )

    /**
     * 生成二维码登录会话。
     *
     * 默认走 App 通道：确认后拿到 SToken，再用 ma-cn-session/app/exchange 换出
     * ltoken_v2 / cookie_token_v2，一次扫码同时满足「社区签到要 stoken」与
     * 「游戏签到要 V2 网页 Cookie」。网页通道保留给极端兜底。
     */
    suspend fun createQrLogin(flow: QrFlow = QrFlow.APP): QrSession {
        return try {
            createQrLoginOnce(flow)
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.CancellationException) throw t
            // App 通道生成二维码失败时兜底网页通道：网页 Cookie 可完成游戏签到，
            // 但没有 stoken，米游币社区签到会明确提示需要重新用 App 通道扫码。
            if (flow == QrFlow.APP) createQrLoginOnce(QrFlow.WEB) else throw t
        }
    }

    private suspend fun createQrLoginOnce(flow: QrFlow): QrSession {
        val deviceId = DsSign.randomDeviceId()
        val deviceFp = DsSign.deviceFp(deviceId)
        val body = "{}"
        val url = if (flow == QrFlow.WEB) MihoyoConstants.WEB_QRCODE_FETCH_URL else MihoyoConstants.QRCODE_FETCH_URL
        val headers = if (flow == QrFlow.WEB) webQrHeaders(deviceId) else qrHeaders(deviceId, deviceFp, body)
        val data = postJson(url, body, headers)
        if (data.optInt("retcode", -1) != 0) {
            throw RuntimeException("生成二维码失败: retcode=${data.optInt("retcode")} ${data.optString("message")}")
        }
        val d = data.optJSONObject("data") ?: JSONObject()
        val qrUrl = d.optString("url")
        val ticket = d.optString("ticket")
        if (qrUrl.isEmpty() || ticket.isEmpty()) throw RuntimeException("二维码接口未返回 url/ticket")
        return QrSession(qrUrl, ticket, deviceId, deviceFp, flow)
    }

    sealed class QrStatus {
        data object Waiting : QrStatus()
        data object Scanned : QrStatus()
        data class Confirmed(val result: QrResult) : QrStatus()
        data object Expired : QrStatus()
    }

    /** 查询一次二维码状态。 */
    suspend fun queryQrLogin(session: QrSession): QrStatus {
        val body = JSONObject().put("ticket", session.ticket).toString()
        val url = if (session.flow == QrFlow.WEB) {
            MihoyoConstants.WEB_QRCODE_QUERY_URL
        } else {
            MihoyoConstants.QRCODE_QUERY_URL
        }
        val headers = if (session.flow == QrFlow.WEB) {
            webQrHeaders(session.deviceId)
        } else {
            qrHeaders(session.deviceId, session.deviceFp, body)
        }
        val response = postJsonWithCookies(
            url,
            body,
            headers,
            params = if (session.flow == QrFlow.WEB) mapOf("ticket" to session.ticket) else emptyMap(),
        )
        val data = response.body
        val retcode = data.optInt("retcode", -1)
        if (retcode == MihoyoConstants.RET_QR_EXPIRED || retcode == MihoyoConstants.RET_QR_CANCELLED) {
            return QrStatus.Expired
        }
        if (retcode != 0) {
            throw RuntimeException("查询二维码状态失败: retcode=$retcode ${data.optString("message")}")
        }
        val d = data.optJSONObject("data") ?: JSONObject()
        return when (d.optString("status").lowercase()) {
            "scanned", "scannedwaitingconfirmation" -> QrStatus.Scanned
            "confirmed" -> {
                val userInfo = d.optJSONObject("user_info") ?: JSONObject()
                val cookies = extractQrCredentials(data, response.setCookies)
                var cookie = cookieHeader(cookies)
                val stoken = cookies["stoken_v2"].orEmpty().ifEmpty { cookies["stoken"].orEmpty() }
                val mid = cookies["account_mid_v2"].orEmpty()
                    .ifEmpty { cookies["ltmid_v2"].orEmpty() }
                    .ifEmpty { cookies["mid"].orEmpty() }
                    .ifEmpty { userInfo.optString("mid") }
                val aid = cookies["account_id_v2"].orEmpty()
                    .ifEmpty { cookies["account_id"].orEmpty() }
                    .ifEmpty { cookies["ltuid_v2"].orEmpty() }
                    .ifEmpty { cookies["ltuid"].orEmpty() }
                    .ifEmpty { userInfo.optString("aid") }
                if (mid.isEmpty() || aid.isEmpty()) {
                    throw RuntimeException("扫码结果缺少 mid/aid，请重试")
                }
                // App 通道只下发 SToken；立刻用官方 exchange 换 V2 网页凭据。
                if (stoken.isNotEmpty() && (!hasLToken(cookie) || !hasCookieToken(cookie))) {
                    val exchanged = exchangeWebCookie(
                        stoken = stoken,
                        stuid = aid,
                        mid = mid,
                        deviceId = session.deviceId,
                        deviceFp = session.deviceFp,
                    )
                    if (exchanged != null) cookie = mergeCookieHeaders(cookie, exchanged)
                }
                if (session.flow == QrFlow.APP && stoken.isEmpty()) {
                    throw RuntimeException("App 扫码结果缺少 stoken，请重试")
                }
                if (!hasLToken(cookie)) {
                    throw RuntimeException("扫码成功，但换取网页凭据失败，请重试")
                }
                QrStatus.Confirmed(
                    QrResult(
                        stoken = stoken,
                        stuid = aid,
                        mid = mid,
                        nickname = userInfo.optString("nickname")
                            .ifEmpty { userInfo.optString("account_name") }
                            .ifEmpty { "账号$aid" },
                        cookie = cookie,
                        deviceId = session.deviceId,
                        deviceFp = session.deviceFp,
                    )
                )
            }
            "expired" -> QrStatus.Expired
            else -> QrStatus.Waiting
        }
    }

    /** 轮询二维码直到确认/过期/超时。 */
    suspend fun awaitQrLogin(
        session: QrSession,
        timeoutMs: Long = 120_000,
        onStatus: (QrStatus) -> Unit = {},
    ): QrResult {
        val start = System.currentTimeMillis()
        var last: String = ""
        while (System.currentTimeMillis() - start < timeoutMs) {
            when (val st = queryQrLogin(session)) {
                is QrStatus.Waiting -> if (last != "Init") { last = "Init"; onStatus(st) }
                is QrStatus.Scanned -> if (last != "Scanned") { last = "Scanned"; onStatus(st) }
                is QrStatus.Expired -> { onStatus(st); throw RuntimeException("二维码已过期") }
                is QrStatus.Confirmed -> { onStatus(st); return st.result }
            }
            delay(2000)
        }
        throw RuntimeException("扫码登录超时")
    }

    /**
     * 由 SToken 换取完整 web cookie。
     *
     * 2026-11-20 起官方唯一可用通道是 ma-cn-session/app/exchange：
     * dst_token_type=2 → ltoken_v2，=4 → cookie_token_v2。旧的
     * getCookieAccountInfoBySToken（-464）/ getLTokenBySToken（1002）
     * 只作为老账号兜底；换不到任何 token 时返回 null，绝不能拿空字段的
     * cookie 覆盖账号里已有的登录态。
     */
    suspend fun fetchWebCookie(
        stoken: String,
        stuid: String,
        mid: String,
        deviceId: String,
        deviceFp: String,
    ): String? = withContext(Dispatchers.IO) {
        val exchanged = exchangeWebCookie(stoken, stuid, mid, deviceId, deviceFp)
        if (exchanged != null) return@withContext exchanged

        runCatching {
            // 1) ltoken（passport 通道，X4 DS）
            val ltokenHeaders = mapOf(
                "user-agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) miHoYoBBS/" + DsSign.BBS_VERSION,
                "x-rpc-app_version" to DsSign.BBS_VERSION,
                "x-rpc-client_type" to "5",
                "x-requested-with" to "com.mihoyo.hyperion",
                "referer" to "https://webstatic.mihoyo.com",
                "x-rpc-device_id" to deviceId,
                "x-rpc-device_fp" to deviceFp,
                "cookie" to "stuid=$stuid;mid=$mid;stoken=$stoken",
                "DS" to DsSign.dsX4(query = "stoken=$stoken"),
            )
            val ltokenResp = getJson(
                MihoyoConstants.LTOKEN_BY_STOKEN_URL, ltokenHeaders,
                params = mapOf("stoken" to stoken)
            )
            val ltoken = if (ltokenResp.optInt("retcode") == 0)
                ltokenResp.optJSONObject("data")?.optString("ltoken").orEmpty() else ""

            // 2) cookie_token（passport 通道，X4 DS）
            val cookieTokenHeaders = ltokenHeaders + mapOf("x-rpc-client_type" to "2")
            val cookieTokenResp = getJson(
                MihoyoConstants.COOKIE_TOKEN_BY_STOKEN_URL, cookieTokenHeaders,
                params = mapOf("stoken" to stoken, "uid" to stuid)
            )
            val cookieToken = if (cookieTokenResp.optInt("retcode") == 0)
                cookieTokenResp.optJSONObject("data")?.optString("cookie_token").orEmpty() else ""

            if (ltoken.isEmpty() && cookieToken.isEmpty()) return@runCatching null
            buildFetchedWebCookie(
                stuid = stuid,
                mid = mid,
                cookieToken = cookieToken,
                ltoken = ltoken,
            )
        }.getOrNull()
    }

    data class UserInfo(val nickname: String, val avatarUrl: String)

    /** 获取米游社账号昵称与头像（getUserFullInfo，App 通道 stoken）。 */
    suspend fun fetchUserInfo(
        stoken: String,
        stuid: String,
        mid: String,
        deviceId: String,
        deviceFp: String,
    ): UserInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val cookie = "stuid=$stuid;stoken=$stoken;mid=$mid"
            val headers = mapOf(
                "DS" to DsSign.ds(web = false),
                "cookie" to cookie,
                "x-rpc-client_type" to "2",
                "x-rpc-app_version" to DsSign.BBS_VERSION,
                "x-rpc-sys_version" to "12",
                "x-rpc-channel" to "miyousheluodi",
                "x-rpc-device_id" to deviceId,
                "x-rpc-device_name" to "Xiaomi MI 6",
                "x-rpc-device_model" to "Mi 6",
                "x-rpc-h265_supported" to "1",
                "Referer" to "https://app.mihoyo.com",
                "x-rpc-verify_key" to DsSign.PASSPORT_APP_ID,
                "User-Agent" to "okhttp/4.9.3",
            )
            val resp = getJson(
                "https://bbs-api.miyoushe.com/user/api/getUserFullInfo", headers,
                params = mapOf("gids" to "2")
            )
            if (resp.optInt("retcode") == 0) {
                val ui = resp.optJSONObject("data")?.optJSONObject("user_info")
                UserInfo(
                    nickname = ui?.optString("nickname").orEmpty(),
                    avatarUrl = ui?.optString("avatar_url").orEmpty(),
                )
            } else null
        }.getOrNull()
    }

    /** 用网页登录 Cookie 获取昵称与头像；网页扫码账号没有 stoken。 */
    suspend fun fetchUserInfoByCookie(
        cookie: String,
        uid: String,
        deviceId: String,
        deviceFp: String,
    ): UserInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val query = if (uid.isEmpty()) "" else "uid=$uid"
            val headers = mapOf(
                "Accept" to "application/json, text/plain, */*",
                "Accept-Language" to "zh-CN,zh;q=0.9,en;q=0.8",
                "DS" to DsSign.dsX6(query = query),
                "Cookie" to normalizedCookie(cookie),
                "x-rpc-client_type" to "2",
                "x-rpc-app_version" to DsSign.BBS_VERSION,
                "x-rpc-sys_version" to "12",
                "x-rpc-channel" to "miyousheluodi",
                "x-rpc-device_id" to deviceId,
                "x-rpc-device_fp" to deviceFp,
                "Referer" to "https://app.mihoyo.com",
                "User-Agent" to "okhttp/4.9.3",
            )
            val resp = getJson(
                "https://bbs-api.miyoushe.com/user/api/getUserFullInfo",
                headers,
                params = if (uid.isEmpty()) emptyMap() else mapOf("uid" to uid),
            )
            if (resp.optInt("retcode") == 0) {
                val data = resp.optJSONObject("data")
                val ui = data?.optJSONObject("user_info")
                    ?: data?.optJSONObject("user")?.optJSONObject("user_info")
                UserInfo(
                    nickname = ui?.optString("nickname").orEmpty(),
                    avatarUrl = ui?.optString("avatar_url").orEmpty(),
                )
            } else null
        }.getOrNull()
    }

    /** stoken 验证：优先走 V2 换票（成功即说明 stoken 有效），失败再兜底老接口。 */
    suspend fun validateStoken(account: AccountRepository.MihoyoAccount): Boolean {
        val stoken = stokenOf(account)
        if (stoken.isEmpty()) return false
        if (exchangeToken(stoken, account.mid, 4, deviceIdOf(account), deviceFpOf(account)) != null) return true
        val cookie = runCatching { stokenCookie(account) }.getOrNull() ?: return false
        val data = getJson(
            STOKEN_COOKIE_URL,
            mapOf(
                "cookie" to cookie,
                "user-agent" to DsSign.DEFAULT_MOBILE_UA,
            )
        )
        return data.optInt("retcode", -1) == 0
    }

    /** 登录态校验：优先 stoken，失败或没有 stoken 时用网页 Cookie 查一次资料。 */
    suspend fun validateSession(account: AccountRepository.MihoyoAccount): Boolean {
        if (stokenOf(account).isNotEmpty() && validateStoken(account)) return true
        if (!hasWebSession(account.cookie)) return false
        return fetchUserInfoByCookie(
            cookie = account.cookie,
            uid = account.stuid,
            deviceId = deviceIdOf(account),
            deviceFp = deviceFpOf(account),
        ) != null
    }
}

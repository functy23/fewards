package com.functy.fewards.ui.screen.account

import androidx.compose.ui.draw.clip
import com.functy.fewards.ui.component.coui.CouiLoading
import com.functy.fewards.ui.component.coui.CouiAccounts
import com.functy.fewards.ui.component.coui.usesCoui
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.functy.fewards.R
import com.functy.fewards.ui.component.IconSquircleCornerFraction
import com.functy.fewards.ui.component.miuix.AddAccountDialog
import com.functy.fewards.ui.component.miuix.BingAuthWebView
import com.functy.fewards.ui.viewmodel.AccountViewModel
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowListPopup
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Delete

/**
 * 账号页（Miuix）：
 *  - 只展示已登录账号，米游社 / WorkBuddy / Bing 用灰色小标题分组；
 *  - 右上角「+」弹出列表，选择要添加哪一类账号；
 *  - 三者都打开同一个 AddAccountDialog：米游社与 WorkBuddy 是「扫码 / 凭据」，
 *    Bing 是「内嵌 WebView 授权 / refresh_token」——它没有二维码，主区换成授权页。
 */
@Composable
fun AccountPagerContent(
    accountViewModel: AccountViewModel,
    bottomInnerPadding: Dp,
) {
    val state by accountViewModel.uiState.collectAsStateWithLifecycle()
    val actions = accountViewModel.accountActions
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val context = LocalContext.current
    val dismissInput = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        view.clearFocus()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        dismissInput()
    }

    var showAddMenu by remember { mutableStateOf(false) }
    // show* 驱动 WindowDialog 的开合；mounted* 保证关闭动画播完之前不卸载弹窗
    // （切到 Cookie/Token Tab 会立刻把 qrState 归零，只靠 qrState 判断会动画演一半就消失）
    var showMhyDialog by remember { mutableStateOf(false) }
    var showWbDialog by remember { mutableStateOf(false) }
    var showBingDialog by remember { mutableStateOf(false) }
    var mhyDialogMounted by remember { mutableStateOf(false) }
    var wbDialogMounted by remember { mutableStateOf(false) }
    var bingDialogMounted by remember { mutableStateOf(false) }

    // 扫码成功才自动关弹窗；过期 / 失败保持打开以露出「重新获取」
    LaunchedEffect(state.qrState) {
        if (state.qrState == QrState.Confirmed) showMhyDialog = false
    }
    LaunchedEffect(state.wbQrState) {
        if (state.wbQrState == QrState.Confirmed) showWbDialog = false
    }
    // Bing：授权换 token 成功才自动关弹窗
    LaunchedEffect(state.bingAuthPhase) {
        if (state.bingAuthPhase == QrState.Confirmed) showBingDialog = false
    }
    // 停在扫码 Tab 且没有活着的会话时申请二维码。
    // 以「弹窗开合 + Tab」为 key：弹窗弹出动画（folme spring）结束后才申请，
    // 切走再切回扫码 Tab 也会重新申请一张新码；过期 / 失败后重开同样能自愈。
    LaunchedEffect(showMhyDialog, state.loginMode) {
        if (!showMhyDialog || state.loginMode != 0) return@LaunchedEffect
        if (state.qrState == QrState.Waiting || state.qrState == QrState.Scanned) return@LaunchedEffect
        kotlinx.coroutines.delay(450)
        if (showMhyDialog && state.loginMode == 0) actions.onStartQr()
    }
    LaunchedEffect(showWbDialog, state.wbLoginMode) {
        if (!showWbDialog || state.wbLoginMode != 0) return@LaunchedEffect
        if (state.wbQrState == QrState.Waiting || state.wbQrState == QrState.Scanned) return@LaunchedEffect
        kotlinx.coroutines.delay(450)
        if (showWbDialog && state.wbLoginMode == 0) actions.onStartWbQr()
    }
    // Bing 授权页只是本地拼 URL，同样等弹窗动画结束再生成，避免每帧换一次 state
    LaunchedEffect(showBingDialog, state.bingLoginMode) {
        if (!showBingDialog || state.bingLoginMode != 0) return@LaunchedEffect
        if (state.bingAuthPhase == QrState.Waiting) return@LaunchedEffect
        kotlinx.coroutines.delay(450)
        if (showBingDialog && state.bingLoginMode == 0) actions.onStartBingAuth()
    }

    if (usesCoui() || mhyDialogMounted) {
        AddAccountDialog(
            show = showMhyDialog,
            title = stringResource(R.string.account_add_miyoushe),
            tabs = listOf(
                stringResource(R.string.miyoushe_login_qr),
                stringResource(R.string.miyoushe_login_cookie),
            ),
            selectedTab = state.loginMode,
            onTabSelected = { tab ->
                dismissInput()
                actions.onSetLoginMode(tab)
                // 离开扫码 Tab 时停掉轮询；再切回扫码时下面那个 LaunchedEffect 会重新申请一张新二维码
                if (tab != 0) actions.onCancelQr()
            },
            // 空闲 / 加载中不显示上一轮的二维码（切走再切回时先转圈，而不是闪一张旧码）；
            // 过期 / 失败仍保留那张码，配合「已失效 + 重新获取」。
            qrContent = when (state.qrState) {
                QrState.Idle, QrState.Loading -> ""
                else -> state.qrContent
            },
            qrMessage = stringResource(
                when (state.qrState) {
                    QrState.Scanned -> R.string.miyoushe_qr_scanned
                    QrState.Expired -> R.string.qr_expired
                    QrState.Error -> R.string.qr_failed
                    else -> R.string.miyoushe_qr_wait_scan
                }
            ),
            canRetry = state.qrState == QrState.Expired || state.qrState == QrState.Error,
            credentialLabel = stringResource(R.string.miyoushe_cookie_hint),
            credentialAction = stringResource(R.string.miyoushe_cookie_import),
            onImportCredential = { raw ->
                dismissInput()
                val accepted = actions.onImportCookie(raw)
                // 接受后关弹窗（走 WindowDialog 的淡出动画）；失败则留在原地让用户改
                if (accepted) showMhyDialog = false
                accepted
            },
            onDismissRequest = { showMhyDialog = false },
            onDismissFinished = {
                mhyDialogMounted = false
                actions.onCancelQr()
            },
            onRetry = { actions.onStartQr() },
        )
    }

    if (usesCoui() || wbDialogMounted) {
        AddAccountDialog(
            show = showWbDialog,
            title = stringResource(R.string.account_add_workbuddy),
            tabs = listOf(
                stringResource(R.string.workbuddy_login_qr),
                stringResource(R.string.workbuddy_login_token),
            ),
            selectedTab = state.wbLoginMode,
            onTabSelected = { tab ->
                dismissInput()
                actions.onSetWbLoginMode(tab)
                if (tab != 0) actions.onCancelWbQr()
            },
            qrContent = when (state.wbQrState) {
                QrState.Idle, QrState.Loading -> ""
                else -> state.wbQrContent
            },
            qrMessage = stringResource(
                when (state.wbQrState) {
                    QrState.Expired -> R.string.qr_expired
                    QrState.Error -> R.string.qr_failed
                    else -> R.string.workbuddy_qr_wait_scan
                }
            ),
            canRetry = state.wbQrState == QrState.Expired || state.wbQrState == QrState.Error,
            credentialLabel = stringResource(R.string.workbuddy_token_hint),
            credentialAction = stringResource(R.string.workbuddy_token_import),
            onImportCredential = { raw ->
                dismissInput()
                val accepted = actions.onImportWbToken(raw)
                if (accepted) showWbDialog = false
                accepted
            },
            onDismissRequest = { showWbDialog = false },
            onDismissFinished = {
                wbDialogMounted = false
                actions.onCancelWbQr()
            },
            onRetry = { actions.onStartWbQr() },
        )
    }

    if (usesCoui() || bingDialogMounted) {
        AddAccountDialog(
            show = showBingDialog,
            title = stringResource(R.string.account_add_bing),
            tabs = listOf(
                stringResource(R.string.bing_login_web),
                stringResource(R.string.bing_login_token),
            ),
            selectedTab = state.bingLoginMode,
            onTabSelected = { tab ->
                dismissInput()
                actions.onSetBingLoginMode(tab)
                if (tab != 0) actions.onCancelBingAuth()
            },
            // Bing 没有二维码：主区由 primaryContent 换成授权页
            qrContent = "",
            qrMessage = stringResource(
                when (state.bingAuthPhase) {
                    QrState.Loading -> R.string.bing_web_processing
                    QrState.Expired -> R.string.qr_expired
                    QrState.Error -> R.string.qr_failed
                    else -> R.string.bing_web_hint
                }
            ),
            canRetry = state.bingAuthPhase == QrState.Expired || state.bingAuthPhase == QrState.Error,
            credentialLabel = stringResource(R.string.bing_token_hint),
            credentialAction = stringResource(R.string.bing_token_import),
            onImportCredential = { raw ->
                dismissInput()
                val accepted = actions.onImportBingToken(raw)
                if (accepted) showBingDialog = false
                accepted
            },
            onDismissRequest = { showBingDialog = false },
            onDismissFinished = {
                bingDialogMounted = false
                actions.onCancelBingAuth()
            },
            onRetry = { actions.onStartBingAuth() },
            primaryContent = {
                if (state.bingAuthUrl.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (usesCoui()) CouiLoading() else InfiniteProgressIndicator(color = colorScheme.primary)
                    }
                } else {
                    BingAuthWebView(
                        url = state.bingAuthUrl,
                        onRedirect = { url -> actions.onBingRedirect(url) },
                    )
                }
            },
        )
    }

    fun openAccount(index: Int) {
        dismissInput()
        when (index) {
            0 -> {
                actions.onSetLoginMode(0)
                mhyDialogMounted = true
                showMhyDialog = true
            }
            1 -> {
                actions.onSetWbLoginMode(0)
                wbDialogMounted = true
                showWbDialog = true
            }
            else -> {
                actions.onSetBingLoginMode(0)
                bingDialogMounted = true
                showBingDialog = true
            }
        }
    }
    if (usesCoui()) {
        CouiAccounts(state, actions, bottomInnerPadding, ::openAccount)
        return
    }
    val scrollBehavior = MiuixScrollBehavior()
    // TopAppBar 把 actions 垂直居中在「收起高度」（52dp）里，而大标题排在 52dp 之下。
    // 用与大标题同款的 title1 量一次行高，把「+」往下挪到和大标题同一条中线上；
    // 滚动收起时再按 collapsedFraction 收回，免得图标掉到收起栏下面。
    val textMeasurer = rememberTextMeasurer()
    val titleLineHeightPx = with(LocalDensity.current) {
        textMeasurer.measure(
            text = AnnotatedString(stringResource(R.string.account_title)),
            style = MiuixTheme.textStyles.title1,
        ).size.height
    }
    val plusOffsetPx = with(LocalDensity.current) {
        (TopAppBarDefaults.CollapsedHeight / 2).toPx() + titleLineHeightPx / 2f
    }

    Scaffold(
        topBar = {
            TopAppBar(
                color = colorScheme.surface,
                title = stringResource(R.string.account_title),
                scrollBehavior = scrollBehavior,
                actions = {
                    Box(
                        // 和大标题对齐：actions 默认垂直居中在「收起高度」（52dp）里，
                        // 大标题却排在 52dp 之下，所以整体下移「半个收起高度 + 半个行高」。
                        // 滚动收起时按 collapsedFraction 收回原位；offset 的 lambda 在布局阶段读，
                        // 不订阅重组。
                        modifier = Modifier.offset {
                            val collapsed = scrollBehavior.state.collapsedFraction
                            IntOffset(0, (plusOffsetPx * (1f - collapsed)).roundToInt())
                        },
                    ) {
                        IconButton(
                            onClick = {
                                dismissInput()
                                showAddMenu = true
                            },
                            // 带圈按钮：miuix IconButton 的 minWidth/minHeight 与默认
                            // cornerRadius 都是 40dp，给个底色就是正圆。
                            backgroundColor = colorScheme.surfaceContainerHigh,
                        ) {
                            Icon(
                                MiuixIcons.Add,
                                contentDescription = stringResource(R.string.account_add),
                                tint = colorScheme.onSurface,
                            )
                        }
                        WindowListPopup(
                            show = showAddMenu,
                            // 加一点水平边距，否则菜单右边缘会贴着屏幕右边
                            popupPositionProvider = ListPopupDefaults.dropdownPositionProvider(
                                horizontalMargin = 12.dp,
                            ),
                            onDismissRequest = { showAddMenu = false },
                        ) {
                            val addOptions = listOf(
                                stringResource(R.string.account_add_miyoushe),
                                stringResource(R.string.account_add_workbuddy),
                                stringResource(R.string.account_add_bing),
                            )
                            ListPopupColumn {
                                // 不用 miuix 的 DropdownImpl：它恒定给尾部的「选中勾」留
                                // CheckIconStartPadding + CheckIconSize（≈32dp），
                                // 这里没有选中态，那道槽位就成了文字后面的一段空白。
                                addOptions.forEachIndexed { index, text ->
                                    AddMenuRow(
                                        text = text,
                                        isFirst = index == 0,
                                        isLast = index == addOptions.lastIndex,
                                        onClick = {
                                            showAddMenu = false
                                            openAccount(index)
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { dismissInput() })
                }
                .padding(horizontal = 12.dp),
            contentPadding = innerPadding,
            overscrollEffect = null,
        ) {
            // ==================== 米游社 ====================
            if (state.mihoyoAccounts.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.miyoushe)) }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            state.mihoyoAccounts.forEach { account ->
                                BasicComponent(
                                    title = account.nickname,
                                    summary = "stuid=${account.stuid}",
                                    startAction = {
                                        AccountFace(
                                            url = account.avatarUrl,
                                            label = account.nickname,
                                            hydrating = account.id in state.mhyHydratingIds,
                                        )
                                    },
                                    endActions = {
                                        IconButton(
                                            onClick = {
                                                dismissInput()
                                                actions.onRemoveMihoyo(account.id)
                                            },
                                        ) {
                                            Icon(
                                                MiuixIcons.Delete,
                                                contentDescription = stringResource(R.string.miyoushe_logout),
                                                tint = colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    },
                                    onClick = { dismissInput() },
                                )
                            }
                        }
                    }
                }
            }

            // ==================== WorkBuddy ====================
            if (state.wbAccounts.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.workbuddy)) }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            state.wbAccounts.forEach { account ->
                                BasicComponent(
                                    title = account.label,
                                    summary = wbSummary(account),
                                    startAction = {
                                        AccountFace(
                                            url = account.avatarUrl,
                                            label = account.label,
                                            hydrating = false,
                                        )
                                    },
                                    endActions = {
                                        IconButton(
                                            onClick = {
                                                dismissInput()
                                                val copied = actions.onCopyWb(account.id)
                                                Toast.makeText(
                                                    context,
                                                    context.getString(
                                                        if (copied) R.string.workbuddy_copied
                                                        else R.string.workbuddy_copy_failed
                                                    ),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            },
                                        ) {
                                            Icon(
                                                MiuixIcons.Copy,
                                                contentDescription = stringResource(R.string.workbuddy_copy),
                                                tint = colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                dismissInput()
                                                actions.onRemoveWb(account.id)
                                            },
                                        ) {
                                            Icon(
                                                MiuixIcons.Delete,
                                                contentDescription = stringResource(R.string.workbuddy_logout),
                                                tint = colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    },
                                    onClick = { dismissInput() },
                                )
                            }
                        }
                    }
                }
            }

            // ==================== Bing ====================
            if (state.bingAccounts.isNotEmpty()) {
                item { SectionHeader(stringResource(R.string.bing_rewards)) }
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            state.bingAccounts.forEach { account ->
                                BasicComponent(
                                    title = account.label,
                                    summary = bingSummary(account),
                                    startAction = {
                                        AccountFace(
                                            url = "",
                                            label = account.label,
                                            hydrating = false,
                                        )
                                    },
                                    endActions = {
                                        IconButton(
                                            onClick = {
                                                dismissInput()
                                                actions.onRemoveBing(account.id)
                                            },
                                        ) {
                                            Icon(
                                                MiuixIcons.Delete,
                                                contentDescription = stringResource(R.string.bing_logout),
                                                tint = colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    },
                                    onClick = { dismissInput() },
                                )
                            }
                        }
                    }
                }
            }

            if (state.mihoyoAccounts.isEmpty() && state.wbAccounts.isEmpty() &&
                state.bingAccounts.isEmpty()
            ) {
                item { EmptyHint() }
            }

            item { Spacer(Modifier.height(bottomInnerPadding)) }
        }
    }
}

/**
 * 「添加账号」菜单的一行。样式对齐 miuix DropdownImpl 的弹出态，
 * 但不带尾部选中勾，因此文字后面不会多出一段为勾留的空白。
 */
@Composable
private fun AddMenuRow(
    text: String,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val verticalPadding = if (isFirst || isLast) {
        DropdownDefaults.FirstLastVerticalPadding
    } else {
        DropdownDefaults.MiddleVerticalPadding
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DropdownDefaults.MinHeight)
            .clickable(onClick = onClick)
            .padding(
                start = DropdownDefaults.InsideHorizontalPadding,
                end = DropdownDefaults.InsideHorizontalPadding,
                top = verticalPadding,
                bottom = verticalPadding,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            fontSize = MiuixTheme.textStyles.body1.fontSize,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurfaceContainer,
        )
    }
}

/**
 * WorkBuddy 账号的副标题：uid + 续期能力。
 * 有 refreshToken = 到期能自动换新；没有就只能等它过期后重新授权。
 */
@Composable
internal fun wbSummary(account: com.functy.fewards.data.repository.AccountRepository.WorkBuddyAccount): String {
    val identity = if (account.uid.isNotEmpty()) {
        "uid=" + account.uid
    } else {
        "token=" + account.token.take(6) + "****"
    }
    val renew = stringResource(
        if (account.refreshToken.isNotEmpty()) R.string.workbuddy_auto_renew
        else R.string.workbuddy_manual_renew
    )
    return identity + " · " + renew
}

/**
 * Bing 账号的副标题：上次同步到的积分快照 + 地区。
 * 积分是执行时顺手记下来的只读快照，不额外发请求。
 */
@Composable
internal fun bingSummary(account: com.functy.fewards.data.repository.AccountRepository.BingAccount): String {
    if (account.lastBalance < 0) return stringResource(R.string.bing_balance_unknown)
    val balance = stringResource(R.string.bing_balance, account.lastBalance)
    return if (account.country.isNotEmpty()) balance + " · " + account.country else balance
}

/** 灰色小标题：区分米游社 / WorkBuddy / Bing 账号分组。 */
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 6.dp),
    )
}

@Composable
private fun EmptyHint() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.account_empty),
            fontSize = 14.sp,
            color = colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun AccountFace(
    url: String,
    label: String,
    hydrating: Boolean,
    size: Dp = 36.dp,
) {
    val modifier = if (usesCoui()) Modifier else Modifier.padding(end = 6.dp)
    when {
        hydrating && url.isEmpty() -> AvatarLoading(size, modifier)
        url.isNotEmpty() -> UrlImage(url = url, size = size, modifier = modifier, contentDescription = label)
        else -> LetterAvatar(label = label, size = size, modifier = modifier)
    }
}

@Composable
private fun AvatarLoading(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        if (usesCoui()) CouiLoading() else InfiniteProgressIndicator(color = colorScheme.primary)
    }
}

@Composable
private fun LetterAvatar(label: String, size: Dp, modifier: Modifier = Modifier) {
    val ch = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val hue = ((label.hashCode().toLong() and 0x7fffffffL) % 360L).toFloat()
    Box(
        modifier = modifier
            .size(size)
            .avatarClip(size)
            .background(Color.hsl(hue, 0.42f, 0.46f)),
        contentAlignment = Alignment.Center,
    ) {
        if (usesCoui()) com.itos.coui.text.Text(text = ch, color = Color.White, kind = com.itos.coui.text.CouiTextKind.ItemValue)
        else Text(
            text = ch,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

/** 网络头像：OkHttp 拉取 + miuix squircleClip；拉取中显示加载占位。 */
@Composable
private fun UrlImage(
    url: String,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    var bitmap by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var loaded by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        loaded = false
        bitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                com.functy.fewards.fewardsApp.okhttpClient.newCall(
                    okhttp3.Request.Builder().url(url).build()
                ).execute().use { resp ->
                    val bytes = resp.body.bytes()
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
        }
        loaded = true
    }
    when {
        bitmap != null -> Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier.size(size).avatarClip(size),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
        !loaded -> AvatarLoading(size, modifier)
        else -> LetterAvatar(label = contentDescription.orEmpty(), size = size, modifier = modifier)
    }
}

@Composable
private fun Modifier.avatarClip(size: Dp): Modifier = if (usesCoui()) {
    clip(com.itos.coui.shape.CouiShape(size * IconSquircleCornerFraction))
} else squircleClip(cornerRadius = size * IconSquircleCornerFraction)

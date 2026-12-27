package com.functy.fewards.ui.component.miuix

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import com.itos.coui.theme.CouiTheme
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.dialog.*
import com.functy.fewards.ui.component.coui.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.functy.fewards.R
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import com.functy.fewards.ui.component.ThemeTabs
import top.yukonga.miuix.kmp.basic.Text
import com.functy.fewards.ui.component.ThemeButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 「添加账号」弹窗（米游社 / WorkBuddy 共用同一套控件）。
 *
 * 弹窗内用 ThemeTabs 切换登录方式：
 *  - 主 Tab：显示二维码（[qrContent] 为空时显示加载圈），带复制链接 / 浏览器打开 / 重新获取；
 *    传了 [primaryContent] 时改为渲染它（Bing 用内嵌 WebView 走 OAuth 授权，没有二维码）；
 *  - 凭据 Tab：一个输入框 + 导入按钮（米游社 = Cookie，WorkBuddy = Access Token，Bing = refresh_token）。
 *
 * 状态由调用方驱动；关闭走 WindowDialog 自带下滑淡出动画，
 * 动画结束后才回调 [onDismissFinished]（调用方在那里停轮询）。
 */
@Composable
fun AddAccountDialog(
    show: Boolean,
    title: String,
    tabs: List<String>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    qrContent: String,
    qrMessage: String,
    canRetry: Boolean,
    credentialLabel: String,
    credentialAction: String,
    /** 返回 true 表示凭据被接受，弹窗自动关闭；false 保留输入。 */
    onImportCredential: (String) -> Boolean,
    onDismissRequest: () -> Unit,
    onDismissFinished: () -> Unit,
    onRetry: () -> Unit,
    /**
     * 主 Tab 的自定义内容。为 null 时渲染内置二维码区；
     * 非 null 时完全由调用方决定主 Tab 长什么样（Bing 传的是授权 WebView）。
     */
    primaryContent: (@Composable () -> Unit)? = null,
) {
    var credential by rememberSaveable { mutableStateOf("") }
    // 关闭后清空输入，避免下次打开残留上一次的 Cookie / Token
    LaunchedEffect(show) {
        if (!show) credential = ""
    }

    if (usesCoui()) {
        val backdrop = rememberCouiWindowBackdrop()
        val finished by rememberUpdatedState(onDismissFinished)
        Dialog(
            visible = show,
            title = title,
            onDismissRequest = onDismissRequest,
            confirmAction = CouiDialogAction(stringResource(R.string.cancel), onDismissRequest),
            backdrop = backdrop,
            material = if (CouiDialogDefaults.isMaterialSupported() && backdrop != null) {
                CouiDialogDefaults.material(CouiTheme.isDark)
            } else null,
        ) {
            // 随实际窗口退场清理轮询，切换 Tab 时不卸载。
            DisposableEffect(Unit) { onDispose { finished() } }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ThemeTabs(tabs, selectedTab, onTabSelected)
                Spacer(Modifier.height(16.dp))
                if (selectedTab == 0) {
                    if (primaryContent != null) primaryContent()
                    else Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                        if (qrContent.isEmpty()) CouiLoading() else QrImage(qrContent)
                    }
                    Spacer(Modifier.height(10.dp))
                    Label(qrMessage, secondary = true)
                    if (canRetry) ThemeButton(stringResource(R.string.qr_retry), onRetry, Modifier.fillMaxWidth(), primary = true)
                } else {
                    com.itos.coui.textfield.TextField(Modifier.fillMaxWidth(), value = credential,
                        onValueChange = { credential = it }, placeholder = credentialLabel, maxLines = 3)
                    Spacer(Modifier.height(12.dp))
                    ThemeButton(credentialAction, {
                        if (onImportCredential(credential)) credential = ""
                    }, Modifier.fillMaxWidth(), primary = true)
                }
            }
        }
        return
    }

    WindowDialog(
        show = show,
        title = title,
        onDismissRequest = onDismissRequest,
        onDismissFinished = onDismissFinished,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ThemeTabs(
                    tabs = tabs,
                    selectedTabIndex = selectedTab,
                    onTabSelected = onTabSelected,
                )
                Spacer(Modifier.height(16.dp))

                if (selectedTab == 0) {
                    // 主区：默认是二维码；Bing 传入内嵌授权 WebView。
                    // 说明文案与「重新获取」按钮两种形态共用，所以放在主区之外。
                    if (primaryContent != null) primaryContent() else QrMedia(content = qrContent)
                    QrFooter(message = qrMessage, canRetry = canRetry, onRetry = onRetry)
                } else {
                    CredentialSection(
                        value = credential,
                        onValueChange = { credential = it },
                        label = credentialLabel,
                        action = credentialAction,
                        onImport = {
                            // 只有被接受才清空 + 交给调用方关闭；失败时保留输入让用户改
                            if (onImportCredential(credential)) credential = ""
                        },
                    )
                }

                Spacer(Modifier.height(14.dp))
                ThemeButton(
                    text = stringResource(R.string.cancel),
                    onClick = onDismissRequest,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

/** 主区（二维码形态）：固定 240dp，避免各阶段弹窗高度跳动。 */
@Composable
private fun QrMedia(content: String) {
    Box(
        modifier = Modifier.size(240.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (content.isNotEmpty()) {
            QrImage(content = content)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                InfiniteProgressIndicator(color = colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.processing),
                    fontSize = 14.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/** 主区下方的说明文案 + 可选的「重新获取」。 */
@Composable
private fun QrFooter(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            fontSize = 13.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )

        if (canRetry) {
            Spacer(Modifier.height(8.dp))
            ThemeButton(
                text = stringResource(R.string.qr_retry),
                onClick = onRetry,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CredentialSection(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    action: String,
    onImport: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            singleLine = true,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        ThemeButton(
            text = action,
            onClick = onImport,
            primary = true,
        )
    }
}

/** zxing 生成二维码位图。 */
@Composable
private fun QrImage(content: String) {
    if (content.isEmpty()) return
    val bitmap = remember(content) {
        val matrix = QRCodeWriter().encode(
            content, BarcodeFormat.QR_CODE, 512, 512,
            mapOf(EncodeHintType.MARGIN to 1)
        )
        val bmp = android.graphics.Bitmap.createBitmap(
            matrix.width, matrix.height, android.graphics.Bitmap.Config.ARGB_8888
        )
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bmp.asImageBitmap()
    }
    Image(
        bitmap = bitmap,
        contentDescription = "QR",
        modifier = Modifier
            .size(240.dp)
            .clip(if (usesCoui()) com.itos.coui.shape.CouiShape(20.dp) else RoundedCornerShape(20.dp)),
    )
}

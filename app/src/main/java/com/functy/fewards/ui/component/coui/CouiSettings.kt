package com.functy.fewards.ui.component.coui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.functy.fewards.R
import com.functy.fewards.ui.component.ThemeButton
import com.functy.fewards.ui.component.ThemeSwitchPreference
import com.functy.fewards.ui.screen.settings.*
import com.functy.fewards.ui.viewmodel.ConfigTransferViewModel
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Group
import com.itos.coui.textfield.TextField

@Composable
internal fun CouiSettings(s: SettingsUiState, a: SettingsScreenActions, bottom: Dp) {
    CouiPage(stringResource(R.string.settings), bottom) {
        Group { LinkRow(stringResource(R.string.settings_theme), s.themeEngine.label, a.onOpenTheme) }
        Group {
            Toggle(R.string.settings_mhy_master, s.mhyMasterEnabled, a.onSetMhyMaster, R.string.settings_mhy_master_summary)
            if (s.mhyMasterEnabled) {
                Divider()
                Toggle(R.string.settings_mhy_game_sign, s.mhyGameSign, a.onSetMhyGameSign, R.string.settings_mhy_game_sign_summary)
                Toggle(R.string.settings_mhy_bbs_sign, s.mhyBbsSign, a.onSetMhyBbsSign, R.string.settings_mhy_bbs_sign_summary)
                Toggle(R.string.settings_mhy_read, s.mhyRead, a.onSetMhyRead, R.string.settings_mhy_read_summary)
                Toggle(R.string.settings_mhy_like, s.mhyLike, a.onSetMhyLike, R.string.settings_mhy_like_summary)
                if (s.mhyLike) Toggle(R.string.settings_mhy_cancel_like, s.mhyCancelLike, a.onSetMhyCancelLike)
                Toggle(R.string.settings_mhy_share, s.mhyShare, a.onSetMhyShare)
                Choice(stringResource(R.string.settings_mhy_captcha), listOf(stringResource(R.string.settings_mhy_captcha_skip),
                    stringResource(R.string.settings_mhy_captcha_api)), s.mhyCaptchaPolicy.coerceIn(0, 1), select = a.onSetMhyCaptchaPolicy)
                if (s.mhyCaptchaPolicy == 1) {
                    TextField(Modifier.fillMaxWidth().padding(16.dp), value = s.mhyCaptchaApiUrl,
                        onValueChange = a.onSetMhyCaptchaApiUrl, title = stringResource(R.string.settings_mhy_captcha_api_url))
                }
            }
        }
        Group { Toggle(R.string.settings_wb_master, s.wbMasterEnabled, a.onSetWbMaster, R.string.settings_wb_master_summary) }
        Group {
            Toggle(R.string.settings_bing_master, s.bingMasterEnabled, a.onSetBingMaster, R.string.settings_bing_master_summary)
            if (s.bingMasterEnabled) {
                Divider()
                Toggle(R.string.settings_bing_app_checkin, s.bingAppCheckIn, a.onSetBingAppCheckIn, R.string.settings_bing_app_checkin_summary)
            }
        }
        Group {
            Toggle(R.string.settings_notification, s.taskNotification, a.onSetTaskNotification, R.string.settings_notification_summary)
            if (Build.VERSION.SDK_INT >= 33 && s.taskNotification) {
                val context = LocalContext.current
                var granted by remember { mutableStateOf(true) }
                LifecycleResumeEffect(context) {
                    granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    onPauseOrDispose { }
                }
                val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
                if (!granted) LinkRow(stringResource(R.string.settings_request_notification),
                    stringResource(R.string.settings_notification_denied)) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            Toggle(R.string.settings_overview_auto, s.overviewAutoDismiss, a.onSetOverviewAutoDismiss, R.string.settings_overview_auto_summary)
            val custom = OVERVIEW_HOLD_PRESETS.size
            val index = OVERVIEW_HOLD_PRESETS.indexOf(s.overviewHoldSeconds).takeIf { it >= 0 } ?: custom
            var edit by remember { mutableStateOf(false) }
            val seconds = formatHoldSeconds(s.overviewHoldSeconds)
            val labels = OVERVIEW_HOLD_PRESETS.map { stringResource(R.string.settings_overview_hold_seconds, formatHoldSeconds(it)) } +
                stringResource(R.string.settings_overview_hold_custom)
            Choice(stringResource(R.string.settings_overview_hold), labels, index,
                stringResource(R.string.settings_overview_hold_seconds, seconds)) {
                if (it == custom) edit = true else a.onSetOverviewHoldSeconds(OVERVIEW_HOLD_PRESETS[it])
            }
            NumberDialog(edit, stringResource(R.string.settings_overview_hold_custom_title), seconds,
                stringResource(R.string.settings_overview_hold_custom_hint), { edit = false }, a.onSetOverviewHoldSeconds)
        }
        TransferGroup()
        Group { LinkRow(stringResource(R.string.about), onClick = a.onOpenAbout) }
    }
}

@Composable
private fun Toggle(title: Int, checked: Boolean, change: (Boolean) -> Unit, summary: Int? = null) {
    ThemeSwitchPreference(stringResource(title), checked, change, summary?.let { stringResource(it) })
}

@Composable
private fun TransferGroup() {
    val model = viewModel<ConfigTransferViewModel>()
    val status by model.status.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    Group(title = "配置导入与导出") {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (status.isNotEmpty()) Label(status, secondary = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeButton("导出配置", { focus.clearFocus(); model.exportToClipboard() }, Modifier.weight(1f))
                ThemeButton("从剪贴板导入", { focus.clearFocus(); model.importFromClipboard() }, Modifier.weight(1f))
            }
            TextField(Modifier.fillMaxWidth(), value = input, onValueChange = { input = it }, maxLines = 5,
                placeholder = "粘贴配置 JSON / Cookie / Token 导入")
            ThemeButton("导入", {
                focus.clearFocus()
                model.importFromText(input)
                input = ""
            }, Modifier.fillMaxWidth(), primary = true)
        }
    }
}

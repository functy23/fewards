package com.functy.fewards.ui.screen.settings

import com.functy.fewards.data.repository.ThemeEngine
import androidx.compose.runtime.Immutable
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec

@Immutable
data class SettingsUiState(
    val themeEngine: ThemeEngine = ThemeEngine.MIUIX,
    val themeMode: Int = 0,
    val miuixMonet: Boolean = false,
    val keyColor: Int = 0,
    val colorStyle: String = PaletteStyle.TonalSpot.name,
    val colorSpec: String = ColorSpec.SpecVersion.SPEC_2025.name,
    val predictiveBackAnimation: Int = 2,
    val enableBlur: Boolean = true,
    val enableFloatingBottomBar: Boolean = false,
    val enableFloatingBottomBarBlur: Boolean = false,
    val pageScale: Float = 1.0f,

    // 米游社
    val mhyMasterEnabled: Boolean = true,
    val mhyGameSign: Boolean = true,
    val mhyBbsSign: Boolean = true,
    val mhyRead: Boolean = true,
    val mhyLike: Boolean = true,
    val mhyCancelLike: Boolean = true,
    val mhyShare: Boolean = true,
    val mhyCaptchaPolicy: Int = 0, // 0 跳过并记录；1 打码接口
    val mhyCaptchaApiUrl: String = "",

    // WorkBuddy
    val wbMasterEnabled: Boolean = true,

    // Bing
    val bingMasterEnabled: Boolean = true,
    val bingAppCheckIn: Boolean = true,

    // 通知与完成总览
    val taskNotification: Boolean = true,
    val overviewAutoDismiss: Boolean = true,
    val overviewHoldSeconds: Float = 0.5f,
)

@Immutable
data class SettingsScreenActions(
    val onOpenTheme: () -> Unit,
    // 米游社
    val onSetMhyMaster: (Boolean) -> Unit,
    val onSetMhyGameSign: (Boolean) -> Unit,
    val onSetMhyBbsSign: (Boolean) -> Unit,
    val onSetMhyRead: (Boolean) -> Unit,
    val onSetMhyLike: (Boolean) -> Unit,
    val onSetMhyCancelLike: (Boolean) -> Unit,
    val onSetMhyShare: (Boolean) -> Unit,
    val onSetMhyCaptchaPolicy: (Int) -> Unit,
    val onSetMhyCaptchaApiUrl: (String) -> Unit,
    // WorkBuddy
    val onSetWbMaster: (Boolean) -> Unit,
    // Bing
    val onSetBingMaster: (Boolean) -> Unit,
    val onSetBingAppCheckIn: (Boolean) -> Unit,
    // 通知与完成总览
    val onSetTaskNotification: (Boolean) -> Unit,
    val onSetOverviewAutoDismiss: (Boolean) -> Unit,
    val onSetOverviewHoldSeconds: (Float) -> Unit,
    // 其他
    val onOpenAbout: () -> Unit,
)

internal val OVERVIEW_HOLD_PRESETS = listOf(0.1f, 0.3f, 0.5f, 1.0f)

internal fun formatHoldSeconds(seconds: Float): String {
    val value = if (seconds == seconds.toLong().toFloat()) {
        seconds.toLong().toString()
    } else {
        seconds.toString().trimEnd('0').trimEnd('.')
    }
    return value
}

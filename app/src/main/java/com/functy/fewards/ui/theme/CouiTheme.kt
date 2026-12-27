package com.functy.fewards.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.itos.coui.theme.CouiColorScheme
import com.itos.coui.theme.CouiPresets
import com.itos.coui.theme.CouiTheme
import com.materialkolor.hct.Hct
import com.materialkolor.rememberDynamicColorScheme

@Composable
internal fun CouiFewardsTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val mode = settings.colorMode
    val dark = mode.isDark || (mode.isSystem && isSystemInDarkTheme())
    val colors = when {
        mode.isMonet -> monetColors(settings, dark)
        dark -> CouiPresets.Dark
        else -> CouiPresets.Light
    }
    SystemBarsAppearance(colors.background)
    CouiTheme(darkTheme = dark, colorScheme = colors, materialTint = colors.surface, content = content)
}

@Composable
private fun monetColors(settings: AppSettings, dark: Boolean): CouiColorScheme {
    val context = LocalContext.current
    val colors = when {
        settings.keyColor != 0 -> rememberDynamicColorScheme(
            seedColor = Color(settings.keyColor), isDark = dark, style = settings.paletteStyle,
            specVersion = settings.colorSpec.effectiveFor(settings.paletteStyle),
        )
        dark -> dynamicDarkColorScheme(context)
        else -> dynamicLightColorScheme(context)
    }
    // 白色勾选标记和按钮文案需要较深的填充色。
    val fill = remember(colors.primary, dark) {
        val hct = Hct.fromInt(colors.primary.toArgb())
        Color(Hct.from(hct.hue, hct.chroma, if (dark) 49.0 else 45.0).toInt())
    }
    val card = if (dark) colors.surfaceContainerHigh else colors.surfaceBright
    return CouiColorScheme(
        accent = colors.primary, onAccent = colors.onPrimary,
        surface = colors.surface, container = card, card = card,
        background = if (settings.colorMode.isAmoled) Color.Black else colors.surfaceContainerLow,
        onSurface = colors.onSurface, onSurfaceVariant = colors.onSurfaceVariant,
        outlineVariant = colors.outlineVariant, checkboxAccent = fill,
        menuCheckboxAccent = fill, controlAccentOverride = fill,
    )
}

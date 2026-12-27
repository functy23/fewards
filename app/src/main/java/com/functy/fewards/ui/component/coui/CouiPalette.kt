package com.functy.fewards.ui.component.coui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.functy.fewards.R
import com.functy.fewards.data.repository.ThemeEngine
import com.functy.fewards.ui.component.ThemeSwitchPreference
import com.functy.fewards.ui.component.ThemeTabs
import com.functy.fewards.ui.screen.colorpalette.ColorPaletteScreenActions
import com.functy.fewards.ui.screen.colorpalette.ColorPaletteUiState
import com.functy.fewards.ui.theme.keyColorOptions
import com.itos.coui.dialog.*
import com.itos.coui.icon.Icon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.*
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import com.itos.coui.menu.rememberCouiWindowBackdrop
import com.itos.coui.shape.CouiShape
import com.itos.coui.slider.Slider
import com.itos.coui.textfield.TextField
import com.itos.coui.theme.CouiTheme
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlin.math.roundToInt

@Composable
internal fun CouiPalette(state: ColorPaletteUiState, a: ColorPaletteScreenActions) {
    val s = state.uiState
    CouiPage(stringResource(R.string.settings_theme), back = a.onBack) {
        PalettePreview(s.enableFloatingBottomBar, s.enableFloatingBottomBarBlur)
        Group {
            PaletteMenu(stringResource(R.string.settings_theme_engine), ThemeEngine.entries.map { it.label },
                ThemeEngine.entries.indexOf(s.themeEngine)) { a.onSetThemeEngine(ThemeEngine.entries[it]) }
        }
        Box(Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 0.dp)) {
            ThemeTabs(listOf(R.string.settings_theme_mode_system, R.string.settings_theme_mode_light,
                R.string.settings_theme_mode_dark).map { stringResource(it) },
                state.currentColorMode.toNonMonetMode(), a.onSetThemeMode)
        }
        Group {
            ThemeSwitchPreference(stringResource(R.string.settings_monet), s.miuixMonet, a.onSetMiuixMonet)
            if (s.miuixMonet) {
                val names = listOf(R.string.settings_key_color_default, R.string.color_red, R.string.color_pink,
                    R.string.color_purple, R.string.color_deep_purple, R.string.color_indigo, R.string.color_blue,
                    R.string.color_cyan, R.string.color_teal, R.string.color_green, R.string.color_yellow,
                    R.string.color_amber, R.string.color_orange, R.string.color_brown, R.string.color_blue_grey,
                    R.string.color_sakura).map { stringResource(it) }
                val values = listOf(0) + keyColorOptions
                PaletteMenu(stringResource(R.string.settings_key_color), names, values.indexOf(s.keyColor).coerceAtLeast(0)) {
                    a.onSetKeyColor(values[it])
                }
                if (s.keyColor != 0) {
                    val styles = PaletteStyle.entries.map { it.name }
                    val specs = ColorSpec.SpecVersion.entries.map { it.name }
                    PaletteMenu(stringResource(R.string.settings_color_style), styles, styles.indexOf(state.currentPaletteStyle.name)) {
                        a.onSetColorStyle(styles[it])
                    }
                    PaletteMenu(stringResource(R.string.settings_color_spec), specs, specs.indexOf(state.currentColorSpec.name)) {
                        a.onSetColorSpec(specs[it])
                    }
                }
            }
        }
        Group {
            if (Build.VERSION.SDK_INT >= 33) {
                ThemeSwitchPreference(stringResource(R.string.settings_enable_blur), s.enableBlur, a.onSetEnableBlur)
            }
            ThemeSwitchPreference(stringResource(R.string.settings_floating_bottom_bar), s.enableFloatingBottomBar,
                a.onSetEnableFloatingBottomBar)
            if (s.enableFloatingBottomBar && Build.VERSION.SDK_INT >= 34) {
                ThemeSwitchPreference(stringResource(R.string.settings_enable_glass), s.enableFloatingBottomBarBlur,
                    a.onSetEnableFloatingBottomBarBlur)
            }
        }
        Group {
            PaletteMenu(stringResource(R.string.settings_back_animation), listOf(R.string.back_anim_none, R.string.back_anim_miux,
                R.string.back_anim_aosp, R.string.back_anim_scale, R.string.back_anim_classic).map { stringResource(it) },
                s.predictiveBackAnimation.coerceIn(0, 4), select = a.onSetPredictiveBackAnimation)
            Divider()
            var scale by remember(s.pageScale) { mutableFloatStateOf(s.pageScale.coerceIn(.8f, 1.1f)) }
            var editing by remember { mutableStateOf(false) }
            val title = stringResource(R.string.settings_page_scale)
            Item(title = { Label(title) }, summary = { Label(stringResource(R.string.settings_page_scale_summary), secondary = true) },
                trailing = { Label((scale * 100).roundToInt().toString() + "%") }, onClick = { editing = true })
            Slider(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), value = scale,
                valueRange = .8f..1.1f, onValueChange = { scale = it },
                onValueChangeFinished = { a.onSetPageScale(scale) })
            NumberDialog(editing, title, (scale * 100).roundToInt().toString(), "80–110%", { editing = false }) {
                a.onSetPageScale(it.coerceIn(80f, 110f) / 100f)
            }
        }
    }
}

@Composable
private fun PaletteMenu(title: String, options: List<String>, index: Int, select: (Int) -> Unit) {
    val anchor = rememberCouiMenuAnchor()
    var expanded by remember { mutableStateOf(false) }
    Box {
        Item(
            modifier = Modifier.couiMenuAnchor(anchor),
            title = { Label(title) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(options[index], secondary = true)
                    Icon(Modifier.size(20.dp), imageVector = CouiIcons.Outlined.Popup, contentDescription = null)
                }
            },
            onClick = { anchor.open { expanded = true } },
        )
        Menu(
            anchor = anchor,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = options.mapIndexed { i, label -> CouiMenuItem(i, label, selected = i == index) },
            showSelectionCheckmark = false,
            onItemClick = {
                expanded = false
                select(it.value)
            },
        )
    }
}

@Composable
private fun PalettePreview(floating: Boolean, glass: Boolean) {
    val colors = CouiTheme.colorScheme
    val surface = colors.surface
    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.width(168.dp).clip(CouiShape(22.dp)).background(colors.outlineVariant).padding(1.dp)
            .clip(CouiShape(21.dp)).background(colors.background).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label(stringResource(R.string.app_name))
            Box(Modifier.fillMaxWidth().height(56.dp).clip(CouiShape(12.dp)).background(colors.controlAccent),
                contentAlignment = Alignment.Center) {
                Icon(Modifier.size(30.dp), imageVector = CouiIcons.Filled.ShieldCheck,
                    contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
            }
            Column(Modifier.fillMaxWidth().clip(CouiShape(12.dp)).background(colors.card).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(64.dp).height(5.dp).background(colors.outlineVariant, CouiShape(3.dp)))
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.size(10.dp).background(colors.controlAccent, CouiShape(5.dp)))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = if (floating) 10.dp else 0.dp)
                .background(if (floating && glass) surface.copy(alpha = .65f) else surface, CouiShape(if (floating) 16.dp else 8.dp))
                .padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(CouiIcons.Filled.Grid, CouiIcons.Filled.UserCircle, CouiIcons.Filled.Setting).forEachIndexed { i, icon ->
                    Icon(Modifier.size(16.dp), imageVector = icon, contentDescription = null,
                        tint = if (i == 0) colors.accentOnSurface else colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun NumberDialog(visible: Boolean, title: String, initial: String, hint: String, close: () -> Unit, save: (Float) -> Unit) {
    var value by remember(visible) { mutableStateOf(initial) }
    val number = value.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }
    val backdrop = rememberCouiWindowBackdrop()
    Dialog(visible = visible, title = title, onDismissRequest = close, backdrop = backdrop,
        material = if (CouiDialogDefaults.isMaterialSupported() && backdrop != null) CouiDialogDefaults.material(CouiTheme.isDark) else null,
        dismissAction = CouiDialogAction(stringResource(R.string.cancel), close),
        confirmAction = CouiDialogAction(stringResource(R.string.ok), { number?.let(save); close() }, enabled = number != null)) {
        TextField(Modifier.fillMaxWidth(), value = value, onValueChange = { value = it }, title = hint,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    }
}

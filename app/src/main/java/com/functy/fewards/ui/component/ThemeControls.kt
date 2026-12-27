package com.functy.fewards.ui.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.functy.fewards.data.repository.ThemeEngine
import com.functy.fewards.ui.theme.LocalThemeEngine
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.input.CouiHapticFeedback
import com.itos.coui.input.performCouiHapticFeedback
import com.itos.coui.layout.Item
import com.itos.coui.segmentbutton.SegmentedControl
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
internal fun ThemeSwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    startAction: (@Composable () -> Unit)? = null,
) {
    if (LocalThemeEngine.current == ThemeEngine.COUI) {
        val source = remember { MutableInteractionSource() }
        val view = LocalView.current
        Item(
            modifier = Modifier
                .couiButtonFeedback(CouiTheme.isDark, source, true, list = true)
                .toggleable(checked, source, null, true, Role.Switch) { target ->
                    view.performCouiHapticFeedback(CouiHapticFeedback.Switch)
                    onCheckedChange(target)
                },
            icon = startAction,
            iconSize = 30.dp,
            title = { Text(text = title, kind = CouiTextKind.ItemTitle) },
            summary = summary?.let { label ->
                { Text(text = label, kind = CouiTextKind.ItemSummary, color = CouiTheme.colorScheme.onSurfaceVariant) }
            },
            trailing = {
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    onDragCheckedChange = onCheckedChange,
                    interactionSource = source,
                )
            },
        )
    } else {
        SwitchPreference(title = title, summary = summary, startAction = startAction,
            checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun ThemeTabs(tabs: List<String>, selectedTabIndex: Int, onTabSelected: (Int) -> Unit) {
    if (LocalThemeEngine.current == ThemeEngine.COUI) {
        SegmentedControl(modifier = Modifier.fillMaxWidth(), labels = tabs,
            selectedIndex = selectedTabIndex, onSelected = onTabSelected)
    } else {
        TabRowWithContour(tabs = tabs, selectedTabIndex = selectedTabIndex, onTabSelected = onTabSelected)
    }
}

@Composable
internal fun ThemeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    if (LocalThemeEngine.current == ThemeEngine.COUI) {
        Button(
            modifier = modifier,
            onClick = onClick,
            enabled = enabled,
            style = if (primary) CouiButtonStyle.Primary else CouiButtonStyle.Secondary,
        ) {
            Text(text = text, kind = CouiTextKind.Button)
        }
    } else {
        TextButton(modifier = modifier, text = text, onClick = onClick, enabled = enabled,
            colors = if (primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors())
    }
}

@Composable
internal fun ThemeCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    if (LocalThemeEngine.current == ThemeEngine.COUI) {
        com.itos.coui.checkbox.Checkbox(
            modifier = Modifier.toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            ),
            checked = checked,
        )
    } else {
        Checkbox(state = ToggleableState(checked), onClick = { onCheckedChange(!checked) }, modifier = Modifier.scale(0.85f))
    }
}

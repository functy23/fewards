package com.functy.fewards.ui.component.coui

import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.functy.fewards.R
import com.functy.fewards.core.AppLog
import com.functy.fewards.ui.component.ThemeButton
import com.functy.fewards.ui.screen.about.AboutScreenActions
import com.functy.fewards.ui.screen.about.AboutUiState
import com.functy.fewards.ui.screen.home.statusText
import com.functy.fewards.ui.screen.home.summary
import com.functy.fewards.ui.viewmodel.TaskRunner
import com.functy.fewards.ui.viewmodel.TaskViewModel
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.icon.Icon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.*
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme

@Composable
internal fun CouiHome(model: TaskViewModel, bottom: Dp) {
    val s by model.uiState.collectAsStateWithLifecycle()
    val logs by AppLog.logs.collectAsStateWithLifecycle()
    val a = model.homeActions
    val summary = s.summary()
    val uri = LocalUriHandler.current
    CouiPage(stringResource(R.string.app_name), bottom) {
        val done = summary.allDone && summary.hasAnyConfigured
        val title = when {
            s.running -> R.string.home_tasks_running
            done -> R.string.home_tasks_all_done
            else -> R.string.home_tasks_not_done
        }
        Group {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Modifier.weight(1f), text = stringResource(title), kind = CouiTextKind.HomeTitle)
                Icon(Modifier.size(56.dp), imageVector = when {
                    s.running -> CouiIcons.Filled.Transfer
                    done -> CouiIcons.Filled.ShieldCheck
                    else -> CouiIcons.Outlined.Info
                }, contentDescription = null, tint = CouiTheme.colorScheme.accentOnSurface)
            }
        }
        if (summary.anyVisible) {
            Group(title = stringResource(R.string.home_will_run_checked)) {
                if (summary.wbVisible) TaskRow(R.drawable.workbuddy, R.string.workbuddy, s.wbStatus, s.wbChecked, a.onToggleWb)
                if (summary.mhyVisible) TaskRow(R.drawable.miyoushe, R.string.miyoushe, s.mhyStatus, s.mhyChecked, a.onToggleMhy)
                if (summary.bingVisible) TaskRow(R.drawable.bing, R.string.bing_rewards, s.bingStatus, s.bingChecked, a.onToggleBing)
                ThemeButton(stringResource(if (s.running) R.string.home_running else R.string.home_start_execute),
                    onClick = { a.onRun(summary.runWb, summary.runMhy, summary.runBing) },
                    modifier = Modifier.fillMaxWidth().padding(16.dp), primary = true, enabled = !s.running && summary.canRun)
            }
        }
        Group(title = stringResource(R.string.home_log_title)) {
            val scroll = rememberScrollState()
            LaunchedEffect(logs.lastOrNull(), scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
            Column(Modifier.fillMaxWidth().padding(16.dp).heightIn(max = 260.dp).couiVerticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (logs.isEmpty()) Label(stringResource(R.string.home_no_logs), secondary = true)
                logs.takeLast(200).forEach { Label(it.format(), secondary = true) }
            }
        }
        Group {
            LinkRow(stringResource(R.string.home_support_title), stringResource(R.string.home_support_content)) {
                uri.openUri("https://github.com/functy23/fewards")
            }
            Divider()
            LinkRow(stringResource(R.string.home_learn_more), stringResource(R.string.home_learn_more_content)) {
                uri.openUri("https://github.com/functy23/fewards/blob/main/README.md")
            }
        }
    }
}

@Composable
private fun TaskRow(image: Int, name: Int, status: TaskRunner.TaskStatus, checked: Boolean, toggle: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    Item(Modifier.couiButtonFeedback(CouiTheme.isDark, source, true, list = true)
        .toggleable(checked, source, null, true, Role.Checkbox, toggle),
        icon = { Image(painterResource(image), null, Modifier.size(28.dp).clip(CouiShape(8.dp, 3f))) },
        iconSize = 28.dp, title = { Label(stringResource(name)) },
        summary = { Label(statusText(status), secondary = true) }, trailing = { Checkbox(checked = checked) })
}

@Composable
internal fun CouiAbout(state: AboutUiState, actions: AboutScreenActions) {
    CouiPage(state.title, back = actions.onBack) {
        Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(104.dp))
            Text(text = state.appName, kind = CouiTextKind.HomeTitle)
            Label(state.versionName, secondary = true)
        }
        Group {
            state.links.forEach { link -> LinkRow(link.fullText) { actions.onOpenLink(link.url) } }
        }
    }
}

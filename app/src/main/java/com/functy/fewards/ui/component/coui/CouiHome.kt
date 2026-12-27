package com.functy.fewards.ui.component.coui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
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
import com.functy.fewards.ui.screen.home.StatusCard
import com.functy.fewards.ui.screen.home.statusText
import com.functy.fewards.ui.screen.home.summary
import com.functy.fewards.ui.viewmodel.TaskRunner
import com.functy.fewards.ui.viewmodel.TaskViewModel
import com.itos.coui.checkbox.Checkbox
import com.itos.coui.effect.couiButtonFeedback
import com.itos.coui.layout.*
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.shape.CouiShape
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun CouiHome(model: TaskViewModel, bottom: Dp) {
    val s by model.uiState.collectAsStateWithLifecycle()
    val logs by AppLog.logs.collectAsStateWithLifecycle()
    val a = model.homeActions
    val summary = s.summary()
    val uri = LocalUriHandler.current
    CouiPage(stringResource(R.string.app_name), bottom) {
        Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 只给原版状态卡提供它依赖的局部主题。
            MiuixTheme {
                StatusCard(s.running, summary.allDone, summary.hasAnyConfigured)
            }
            if (summary.anyVisible) {
                val rows = buildList {
                    if (summary.wbVisible) add(Task(R.drawable.workbuddy, R.string.workbuddy, s.wbStatus, s.wbChecked, a.onToggleWb))
                    if (summary.mhyVisible) add(Task(R.drawable.miyoushe, R.string.miyoushe, s.mhyStatus, s.mhyChecked, a.onToggleMhy))
                    if (summary.bingVisible) add(Task(R.drawable.bing, R.string.bing_rewards, s.bingStatus, s.bingChecked, a.onToggleBing))
                }
                TaskCards(rows, s.running, summary.canRun) {
                    a.onRun(summary.runWb, summary.runMhy, summary.runBing)
                }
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

private class Task(
    val image: Int,
    val name: Int,
    val status: TaskRunner.TaskStatus,
    val checked: Boolean,
    val toggle: (Boolean) -> Unit,
)

@Composable
private fun TaskCards(tasks: List<Task>, running: Boolean, canRun: Boolean, run: () -> Unit) {
    val card = Modifier.clip(CouiPageDefaults.shape).background(CouiTheme.colorScheme.card)
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().then(card).padding(16.dp, 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tasks.forEach { task ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TaskIcon(task, 28.dp)
                Spacer(Modifier.width(12.dp))
                Label(stringResource(task.name), Modifier.weight(1f))
                Label(statusText(task.status), secondary = true)
            }
        }
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val panel = Modifier.weight(1f).fillMaxHeight().then(card).padding(12.dp, 10.dp)
        Column(panel, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            tasks.forEach { task ->
                val source = remember(task.name) { MutableInteractionSource() }
                Row(Modifier.fillMaxWidth().couiButtonFeedback(CouiTheme.isDark, source, true, list = true)
                    .toggleable(task.checked, source, null, true, Role.Checkbox, task.toggle),
                    verticalAlignment = Alignment.CenterVertically) {
                    TaskIcon(task, 24.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(Modifier.weight(1f), text = stringResource(task.name), kind = CouiTextKind.ItemValue,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Checkbox(checked = task.checked)
                }
            }
        }
        Column(panel, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Label(stringResource(R.string.home_will_run_checked), secondary = true)
            Spacer(Modifier.height(10.dp))
            ThemeButton(stringResource(if (running) R.string.home_running else R.string.home_start_execute),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    run()
                }, modifier = Modifier.fillMaxWidth(), primary = true, enabled = !running && canRun)
        }
    }
}

@Composable
private fun TaskIcon(task: Task, size: Dp) {
    Image(painterResource(task.image), null, Modifier.size(size).clip(CouiShape(size * .3f, 3f)))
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

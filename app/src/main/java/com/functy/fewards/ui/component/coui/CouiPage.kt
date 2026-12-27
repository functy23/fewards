package com.functy.fewards.ui.component.coui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.functy.fewards.R
import com.functy.fewards.data.repository.ThemeEngine
import com.functy.fewards.ui.component.bottombar.MainPagerState
import com.functy.fewards.ui.theme.*
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.dialog.*
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.icon.Icon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.*
import com.itos.coui.navigation.*
import com.itos.coui.scroll.couiVerticalScroll
import com.itos.coui.segmentbutton.SegmentedControl
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.*

@Composable
internal fun usesCoui() = LocalThemeEngine.current == ThemeEngine.COUI

@Composable
internal fun CouiMain(state: MainPagerState, rail: Boolean, content: @Composable (Dp) -> Unit) {
    val labels = listOf(R.string.home, R.string.account, R.string.settings).map { stringResource(it) }
    val icons = listOf(CouiIcons.Filled.Grid, CouiIcons.Filled.UserCircle, CouiIcons.Filled.Setting)
    if (rail) {
        Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            Column(Modifier.align(Alignment.CenterVertically).padding(12.dp).couiVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                icons.forEachIndexed { index, icon ->
                    Button(onClick = { state.animateToPage(index) },
                        style = if (index == state.selectedPage) CouiButtonStyle.Primary else CouiButtonStyle.Transparent) {
                        Icon(imageVector = icon, contentDescription = labels[index], modifier = Modifier.size(24.dp))
                    }
                }
            }
            Box(Modifier.weight(1f)) { content(0.dp) }
        }
        return
    }
    Scaffold(bottomBar = {
        val renderer = remember {
            if (Build.VERSION.SDK_INT >= 34) runCatching { CouiFloatingRenderer() }.getOrNull() else null
        }
        if (Build.VERSION.SDK_INT >= 34 && renderer != null) {
            val material = CouiNavigationBarDefaults.material()
            val floating = LocalEnableFloatingBottomBar.current
            val glass = if (floating) LocalEnableFloatingBottomBarBlur.current else LocalEnableBlur.current
            Box(Modifier.fillMaxWidth().background(if (floating) Color.Transparent else CouiTheme.colorScheme.surface),
                contentAlignment = Alignment.BottomCenter) {
                NavigationBar(
                    renderer = renderer,
                    items = labels.mapIndexed { i, label -> CouiNavigationItem(label, icons[i]) },
                    selectedIndex = state.selectedPage, pagerState = state.pagerState,
                    selectedColor = CouiTheme.colorScheme.accentOnSurface, showSelectionIndicator = true,
                    material = if (glass) material else material.copy(blurRadius = 0f, edgeAlpha = 0f,
                        innerGlowAlpha = 0f, secondColor = CouiTheme.colorScheme.surface),
                    onSelection = state::animateToPage,
                )
            }
        } else {
            SegmentedControl(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 8.dp),
                labels = labels, selectedIndex = state.selectedPage, onSelected = state::animateToPage)
        }
    }) { padding -> content(padding.calculateBottomPadding()) }
}

@Composable
internal fun BarAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    val image = @Composable { Icon(Modifier.size(24.dp), imageVector = icon, contentDescription = label) }
    val renderer = remember {
        if (Build.VERSION.SDK_INT >= 34) runCatching { CouiFloatingRenderer.standalone() }.getOrNull() else null
    }
    if (Build.VERSION.SDK_INT >= 34 && renderer != null) {
        TopAppBarButton(onClick = onClick, renderer = renderer) { image() }
    } else Button(onClick = onClick, contentPadding = PaddingValues(0.dp)) { image() }
}

@Composable
internal fun CouiPage(
    title: String,
    bottom: Dp = 0.dp,
    back: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    val behavior = CouiTopAppBarDefaults.exitUntilCollapsedScrollBehavior { scroll.maxValue > 0 }
    val density = LocalDensity.current
    Scaffold(Modifier.imePadding().nestedScroll(behavior.nestedScrollConnection), topBar = {
        LargeTopAppBar(
            scrollBehavior = behavior,
            title = { Text(text = title, kind = CouiTextKind.HomeTitle, maxLines = 1) },
            navigationIcon = { if (back != null) BarAction(CouiIcons.Outlined.Back, "返回", back) },
            actions = actions,
            useCouiBlur = LocalEnableBlur.current && Build.VERSION.SDK_INT >= 33,
            modifier = if (LocalEnableBlur.current) Modifier else Modifier.background(CouiTheme.colorScheme.background),
        )
    }) { padding ->
        val insets = remember(padding, behavior, density) { behavior.state.contentPadding(padding, density) }
        Column(Modifier.fillMaxSize().couiVerticalScroll(scroll).padding(insets).consumeWindowInsets(padding)
            .padding(bottom = (bottom - padding.calculateBottomPadding()).coerceAtLeast(0.dp) + 16.dp),
            content = content)
    }
}

@Composable
internal fun Label(value: String, modifier: Modifier = Modifier, secondary: Boolean = false) {
    Text(modifier, text = value, kind = if (secondary) CouiTextKind.ItemSummary else CouiTextKind.ItemTitle,
        color = if (secondary) CouiTheme.colorScheme.onSurfaceVariant else CouiTheme.colorScheme.onSurface)
}

@Composable
internal fun LinkRow(title: String, summary: String? = null, onClick: () -> Unit) {
    Item(title = { Label(title) }, summary = summary?.let { { Label(it, secondary = true) } },
        trailing = { Icon(Modifier.size(20.dp), imageVector = CouiIcons.Outlined.Next, contentDescription = null) },
        onClick = onClick)
}

@Composable
internal fun Choice(title: String, options: List<String>, index: Int, value: String = options[index], select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Item(title = { Label(title) }, trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, kind = CouiTextKind.ItemValue, color = CouiTheme.colorScheme.onSurfaceVariant)
            Icon(Modifier.size(20.dp), imageVector = CouiIcons.Outlined.Popup, contentDescription = null)
        }
    }, onClick = { open = true })
    SingleChoiceDialog(visible = open, title = title,
        items = options.mapIndexed { i, name -> CouiSingleChoiceItem(i, name) }, selectedValue = index,
        onItemSelected = { open = false; select(it) }, onDismissRequest = { open = false })
}

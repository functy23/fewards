package com.functy.fewards.ui.component.coui

import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.functy.fewards.R
import com.functy.fewards.ui.screen.account.*
import com.itos.coui.button.Button
import com.itos.coui.button.CouiButtonStyle
import com.itos.coui.icon.Icon
import com.itos.coui.icons.CouiIcons
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.menu.CouiMenuItem
import com.itos.coui.menu.Menu
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme

@Composable
internal fun CouiAccounts(s: AccountUiState, a: AccountActions, bottom: Dp, add: (Int) -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    CouiPage(stringResource(R.string.account_title), bottom, actions = {
        Box {
            BarAction(CouiIcons.Outlined.Add, stringResource(R.string.account_add)) { expanded = true }
            val options = listOf(R.string.account_add_miyoushe, R.string.account_add_workbuddy, R.string.account_add_bing)
            Menu(expanded = expanded, onDismissRequest = { expanded = false },
                items = options.mapIndexed { i, label -> CouiMenuItem(i, stringResource(label)) },
                showSelectionCheckmark = false, onItemClick = { expanded = false; add(it.value) })
        }
    }) {
        if (s.mihoyoAccounts.isEmpty() && s.wbAccounts.isEmpty() && s.bingAccounts.isEmpty()) {
            Group { Item(title = { Label(stringResource(R.string.account_empty), secondary = true) }) }
        }
        if (s.mihoyoAccounts.isNotEmpty()) Group(title = stringResource(R.string.miyoushe)) {
            s.mihoyoAccounts.forEach { account ->
                AccountRow(account.nickname, "stuid=" + account.stuid, account.avatarUrl, account.id in s.mhyHydratingIds,
                    R.string.miyoushe_logout, { a.onRemoveMihoyo(account.id) })
            }
        }
        if (s.wbAccounts.isNotEmpty()) Group(title = stringResource(R.string.workbuddy)) {
            s.wbAccounts.forEach { account ->
                AccountRow(account.label, wbSummary(account), account.avatarUrl, false,
                    R.string.workbuddy_logout, { a.onRemoveWb(account.id) }) {
                    val result = if (a.onCopyWb(account.id)) R.string.workbuddy_copied else R.string.workbuddy_copy_failed
                    Toast.makeText(context, result, Toast.LENGTH_SHORT).show()
                }
            }
        }
        if (s.bingAccounts.isNotEmpty()) Group(title = stringResource(R.string.bing_rewards)) {
            s.bingAccounts.forEach { account ->
                AccountRow(account.label, bingSummary(account), "", false, R.string.bing_logout, { a.onRemoveBing(account.id) })
            }
        }
    }
}

@Composable
private fun AccountRow(name: String, summary: String, avatar: String, loading: Boolean, logout: Int,
                       remove: () -> Unit, copy: (() -> Unit)? = null) {
    Item(icon = { AccountFace(avatar, name, loading) }, iconSize = 36.dp,
        title = { Label(name) }, summary = { Label(summary, secondary = true) }, trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (copy != null) Button(onClick = copy, style = CouiButtonStyle.Transparent) {
                    Text(text = stringResource(R.string.workbuddy_copy), kind = CouiTextKind.Button)
                }
                Button(onClick = remove, style = CouiButtonStyle.Transparent, contentPadding = PaddingValues(0.dp)) {
                    Icon(Modifier.size(22.dp), imageVector = CouiIcons.Outlined.Delete, contentDescription = stringResource(logout))
                }
            }
        })
}

@Composable
internal fun CouiLoading() {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "loading")
    val angle by transition.animateFloat(0f, 360f,
        infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "rotation")
    Icon(Modifier.size(24.dp).rotate(angle), imageVector = CouiIcons.Filled.Rings,
        contentDescription = stringResource(R.string.processing), tint = CouiTheme.colorScheme.accentOnSurface)
}

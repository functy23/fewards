package com.functy.fewards.ui.screen.about

import com.functy.fewards.ui.component.coui.CouiAbout
import com.functy.fewards.ui.component.coui.usesCoui
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.dropUnlessResumed
import com.functy.fewards.BuildConfig
import com.functy.fewards.R
import com.functy.fewards.ui.navigation.LocalNavigator

@Composable
fun AboutScreen() {
    val navigator = LocalNavigator.current
    val uriHandler = LocalUriHandler.current
    val htmlString = stringResource(
        id = R.string.about_source_code,
        "<b><a href=\"https://github.com/functy23/fewards\">GitHub</a></b>",
        "<b>Fewards</b>"
    )
    val state = AboutUiState(
        title = stringResource(R.string.about),
        appName = stringResource(R.string.app_name),
        versionName = BuildConfig.VERSION_NAME,
        links = extractLinks(htmlString),
    )
    val actions = AboutScreenActions(
        onBack = dropUnlessResumed { navigator.pop() },
        onOpenLink = uriHandler::openUri,
    )

    if (usesCoui()) CouiAbout(state, actions)
    else AboutScreenMiuix(state, actions)
}

package com.functy.fewards.ui.screen.home

import com.functy.fewards.ui.component.coui.CouiHome
import com.functy.fewards.ui.component.coui.usesCoui
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.functy.fewards.ui.viewmodel.TaskRunner
import com.functy.fewards.ui.viewmodel.TaskViewModel

@Composable
fun HomePager(
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val taskViewModel = viewModel<TaskViewModel>()
    LifecycleResumeEffect(Unit) {
        TaskRunner.refreshStatus()
        taskViewModel.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) {
            TaskRunner.refreshStatus()
            taskViewModel.refresh()
        }
    }
    if (usesCoui()) CouiHome(taskViewModel, bottomInnerPadding)
    else HomePagerMiuix(taskViewModel, bottomInnerPadding)
}

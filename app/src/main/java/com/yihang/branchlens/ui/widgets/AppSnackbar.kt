package com.yihang.branchlens.ui.widgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState

/**
 * 全局 Snackbar。
 *
 * 以前的 Toast 都改成走这里：任意 ViewModel / 工具类都可以直接 [show]，
 * 由根布局里的 [AppSnackbarHost] 统一渲染 MIUIX Snackbar。
 */
object AppSnackbar {

    val hostState = SnackbarHostState()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun show(
        message: String,
        actionLabel: String? = null,
        duration: SnackbarDuration = SnackbarDuration.Short,
    ) {
        scope.launch {
            // 新提示直接顶掉还在显示的旧提示，避免排队堆积
            hostState.newestSnackbarData()?.dismiss()
            hostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = duration,
            )
        }
    }
}

/** 全局 Snackbar 宿主，放在根布局的最上层。 */
@Composable
fun AppSnackbarHost(modifier: Modifier = Modifier) {
    SnackbarHost(state = AppSnackbar.hostState, modifier = modifier)
}

package com.yihang.branchlens.ui.home

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yihang.branchlens.R
import com.yihang.branchlens.ui.ProcessViewModel
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import com.yihang.branchlens.ui.widgets.AppSnackbar
import com.yihang.branchlens.ui.widgets.MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/**
 * 进程信息页。
 *
 * 顶栏与 SukiSU-Nova 的二级页一致：`BlurredBar + SmallTopAppBar`（透明底色 + 毛玻璃）；
 * 内容层挂 `layerBackdrop` 供顶栏采样；列表底部留出系统导航栏（手势小白条）的高度。
 */
@Composable
fun ProcessDetailScreen(viewModel: ProcessViewModel, onBack: () -> Unit) {
    val info = viewModel.selectedProcess
    val detail = viewModel.detail
    val context = LocalContext.current

    val blurSupported = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }
    val backdrop = rememberMiuixBlurBackdrop(blurSupported)
    // 手势条/导航栏高度：滚到底时最后一张卡片不能压在系统小白条上
    val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MiuixSmallTopAppBar(
                title = stringResource(R.string.process_detail),
                backdrop = backdrop,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            MiuixIcons.Symbol.Back.toImageVector(),
                            contentDescription = stringResource(R.string.process_back),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
        ) {
            if (info == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    Text(
                        text = stringResource(R.string.process_no_selection),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                val pkg = info.packageName
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = paddingValues.calculateTopPadding(),
                        bottom = navigationBarBottom + 12.dp,
                    ),
                ) {
                    // 第一组：基本信息（长按可复制，没有右侧箭头）
                    item { Spacer(Modifier.height(12.dp)) }
                    item { SmallTitle(stringResource(R.string.process_basic_info)) }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            val unavailable = stringResource(R.string.process_unavailable)
                            DetailRow(stringResource(R.string.process_name), info.appName ?: info.name)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_pid), info.pid.toString())
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_package), pkg ?: stringResource(R.string.process_none))
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_user), detail?.user ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_cpu_usage), info.cpuPercent?.let { formatProcessPercent(it) } ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_ram_usage), formatProcessMemory(info.memKb))
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_priority), detail?.priority?.toString() ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_state), detail?.state?.let { formatProcessState(it) } ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_threads), detail?.threads?.toString() ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_start_time), detail?.let { formatTime(it.startTimeMs) } ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_uptime), detail?.let { formatDuration(it.uptimeMs) } ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_executable), detail?.exePath ?: unavailable)
                            HorizontalDivider()
                            DetailRow(stringResource(R.string.process_ppid), detail?.ppid?.toString() ?: unavailable)
                        }
                    }

                    // 第二组：操作（终止进程 / 应用信息）
                    item { SmallTitle(stringResource(R.string.process_actions)) }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            ArrowPreference(
                                title = stringResource(R.string.process_kill),
                                summary = stringResource(R.string.process_kill_summary),
                                onClick = { viewModel.killSelected() },
                            )
                            if (pkg != null) {
                                HorizontalDivider()
                                ArrowPreference(
                                    title = stringResource(R.string.process_app_info),
                                    summary = stringResource(R.string.process_app_info_summary),
                                    onClick = { openAppInfo(context, pkg) },
                                )
                            }
                        }
                    }
                    if (viewModel.detailLoading) {
                        item {
                            Text(
                                text = stringResource(R.string.process_detail_loading),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    } else if (viewModel.detailFailed) {
                        item {
                            Text(
                                text = stringResource(R.string.process_detail_failed),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 一行键值：用 MIUIX 的 BasicComponent 呈现(右侧不带箭头,因为这里是只读信息);
 * 长按任意一行可以把该行的值复制到剪贴板。终止进程 / 应用信息是动作行,不参与复制。
 */
@Composable
private fun DetailRow(label: String, value: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val copied = stringResource(R.string.process_copied, label)
    BasicComponent(
        title = label,
        summary = value,
        // MiuixTheme 把 LocalIndication 换成了 MIUIX 的按压反馈，这里用默认值即可
        modifier = Modifier.combinedClickable(
            onClick = {},
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, value)))
                }
                AppSnackbar.show(copied)
            },
        ),
    )
}

private fun openAppInfo(context: Context, packageName: String) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", packageName, null))
        context.startActivity(intent)
    } catch (_: Throwable) {
        // 没有对应设置页时忽略
    }
}

@Composable
private fun formatProcessState(state: String): String {
    val label = when (state.substringBefore(' ')) {
        "R" -> R.string.process_state_running
        "S" -> R.string.process_state_sleeping
        "D" -> R.string.process_state_uninterruptible
        "Z" -> R.string.process_state_zombie
        "T" -> R.string.process_state_stopped
        "t" -> R.string.process_state_tracing
        "I" -> R.string.process_state_idle
        "X" -> R.string.process_state_dead
        "W" -> R.string.process_state_paging
        "P" -> R.string.process_state_parked
        else -> return state
    }
    return stringResource(label)
}

@Composable
private fun formatTime(ms: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(ms, locale) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM, locale).format(Date(ms))
    }
}

@Composable
private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return stringResource(R.string.process_duration, h, m, s)
}

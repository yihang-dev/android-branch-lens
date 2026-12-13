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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
                title = "进程信息",
                backdrop = backdrop,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            MiuixIcons.Symbol.Back.toImageVector(),
                            contentDescription = "返回",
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
                        text = "未选择进程",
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
                    item { SmallTitle("基本信息") }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            DetailRow("名称", info.appName ?: info.name)
                            HorizontalDivider()
                            DetailRow("PID", info.pid.toString())
                            HorizontalDivider()
                            DetailRow("包名", pkg ?: "无")
                            HorizontalDivider()
                            DetailRow("用户", detail?.user ?: "—")
                            HorizontalDivider()
                            DetailRow("CPU 使用率", info.cpuPercent?.let { formatPercent(it) } ?: "—")
                            HorizontalDivider()
                            DetailRow("RAM 占用率", formatMem(info.memKb))
                            HorizontalDivider()
                            DetailRow("优先级", detail?.priority?.toString() ?: "—")
                            HorizontalDivider()
                            DetailRow("状态", detail?.state ?: "—")
                            HorizontalDivider()
                            DetailRow("线程数", detail?.threads?.toString() ?: "—")
                            HorizontalDivider()
                            DetailRow("启动时间", detail?.let { formatTime(it.startTimeMs) } ?: "—")
                            HorizontalDivider()
                            DetailRow("运行时长", detail?.let { formatDuration(it.uptimeMs) } ?: "—")
                            HorizontalDivider()
                            DetailRow("可执行文件路径", detail?.exePath ?: "—")
                            HorizontalDivider()
                            DetailRow("父进程 PID", detail?.ppid?.toString() ?: "—")
                        }
                    }

                    // 第二组：操作（终止进程 / 应用信息）
                    item { SmallTitle("操作") }
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            ArrowPreference(
                                title = "终止进程",
                                summary = "终止此进程",
                                onClick = { viewModel.killSelected() },
                            )
                            if (pkg != null) {
                                HorizontalDivider()
                                ArrowPreference(
                                    title = "应用信息",
                                    summary = "转到「设置」中的「应用信息」页面",
                                    onClick = { openAppInfo(context, pkg) },
                                )
                            }
                        }
                    }
                    if (viewModel.detailLoading) {
                        item {
                            Text(
                                text = "正在读取…",
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    } else if (viewModel.detailFailed) {
                        item {
                            Text(
                                text = "当前模式无法读取其它进程的详情，请使用 Root / Shizuku 模式",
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
    BasicComponent(
        title = label,
        summary = value,
        // MiuixTheme 把 LocalIndication 换成了 MIUIX 的按压反馈，这里用默认值即可
        modifier = Modifier.combinedClickable(
            onClick = {},
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("branchlens", value)))
                }
                AppSnackbar.show("已复制「$label」")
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

private fun formatMem(kb: Long): String = when {
    kb >= 1024 * 1024 -> String.format(Locale.US, "%.1f GB", kb / 1024.0 / 1024.0)
    kb >= 1024 -> String.format(Locale.US, "%.1f MB", kb / 1024.0)
    else -> "$kb KB"
}

private fun formatPercent(v: Float): String = String.format(Locale.US, "%.1f%%", v)

private fun formatTime(ms: Long): String =
    SimpleDateFormat("yyyy年MM月dd日 HH:mm:ss", Locale.CHINA).format(Date(ms))

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

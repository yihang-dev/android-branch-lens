package com.yihang.branchlens.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yihang.branchlens.data.AppSettings
import com.yihang.branchlens.data.ProcessMode
import com.yihang.branchlens.ui.ProcessViewModel
import com.yihang.branchlens.ui.effect.MiuixBackdropSurface
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import com.yihang.branchlens.ui.widgets.MiuixSettingsTipCard
import com.yihang.branchlens.ui.widgets.MiuixSwitchWidget
import com.yihang.branchlens.ui.widgets.MiuixTopAppBar
import com.yihang.branchlens.util.GitHub
import com.yihang.branchlens.util.UpdateCenter
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 设置页。
 *
 * 与 InstallerX-Revived 的 `MiuixPreferredPage` 保持一致：
 * 大标题顶栏 + 毛玻璃、首个 12dp 占位、`SmallTitle` 分组、12dp 外边距的 `Card`、
 * 带箭头的跳转行 / 带开关的设置行 / 无箭头的信息行，以及「关于」行内展示版本或新版本提示。
 */
@Composable
fun SettingsMainScreen(
    viewModel: ProcessViewModel,
    onOpenMode: () -> Unit,
    onOpenAbout: () -> Unit,
    bottomPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()
    val blurSupported = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }
    val topBarBackdrop = rememberMiuixBlurBackdrop(blurSupported)

    LaunchedEffect(Unit) { UpdateCenter.refresh(context) }

    val aboutSummary = if (UpdateCenter.hasUpdate) {
        "发现新版本 ${UpdateCenter.remoteVersion}"
    } else {
        "${if (GitHub.isDebuggable(context)) "预览版" else "稳定版"} ${GitHub.appVersion(context)}"
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            MiuixTopAppBar(
                title = "设置",
                backdrop = topBarBackdrop,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        MiuixBackdropSurface(
            backdrop = topBarBackdrop,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    // 底栏浮在内容之上，末尾留出它的高度
                    bottom = bottomPadding,
                ),
                overscrollEffect = null,
            ) {
                item { Spacer(modifier = Modifier.height(12.dp)) }

                item { SmallTitle("通用") }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        ArrowPreference(
                            title = "授权方式",
                            summary = modeLabel(viewModel.mode),
                            onClick = onOpenMode,
                        )
                    }
                }

                // 未使用特权时提示能力受限，对应原页面「无特权」时的提示卡片
                if (viewModel.mode == ProcessMode.NORMAL) {
                    item {
                        MiuixSettingsTipCard("不使用特权时，只能看到本应用进程。")
                    }
                }

                item { SmallTitle("高级") }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        MiuixSwitchWidget(
                            title = "开发者模式",
                            description = "显示 Root 检测 / 进程获取耗时",
                            checked = viewModel.developerMode,
                            onCheckedChange = { viewModel.changeDeveloperMode(it) },
                        )
                        RefreshIntervalPreference(viewModel)
                    }
                }

                item { SmallTitle("其他") }
                item {
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        ArrowPreference(
                            title = "关于",
                            summary = aboutSummary,
                            summaryColor = BasicComponentColors(
                                color = if (UpdateCenter.hasUpdate) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                                disabledColor = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                            ),
                            onClick = onOpenAbout,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefreshIntervalPreference(viewModel: ProcessViewModel) {
    var showDialog by remember { mutableStateOf(false) }

    BasicComponent(
        title = "列表刷新速度",
        summary = "${viewModel.refreshSeconds} 秒",
        onClick = { showDialog = true },
    )

    if (showDialog) {
        RefreshIntervalDialog(
            initial = viewModel.refreshSeconds,
            onDismiss = { showDialog = false },
            onConfirm = {
                viewModel.changeRefreshSeconds(it)
                showDialog = false
            },
            onRestoreDefault = {
                viewModel.changeRefreshSeconds(AppSettings.DEFAULT_REFRESH_SECONDS)
                showDialog = false
            },
        )
    }
}

/** 参考 SukiSU-Nova 的自定义文本文案：对话框里放 TextField + 「恢复默认 / 确定」。 */
@Composable
private fun RefreshIntervalDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
    onRestoreDefault: () -> Unit,
) {
    val state = rememberTextFieldState(initialText = initial.toString())

    OverlayDialog(
        show = true,
        title = "列表刷新速度",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextField(
                state = state,
                label = "${AppSettings.DEFAULT_REFRESH_SECONDS}（默认）",
                useLabelAsPlaceholder = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "输入 ${AppSettings.MIN_REFRESH_SECONDS} - ${AppSettings.MAX_REFRESH_SECONDS} 秒，" +
                    "默认 ${AppSettings.DEFAULT_REFRESH_SECONDS} 秒",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = "恢复默认",
                    onClick = onRestoreDefault,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "确定",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        val value = state.text.toString().filter { it.isDigit() }.toIntOrNull()
                        onConfirm(value ?: AppSettings.DEFAULT_REFRESH_SECONDS)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun modeLabel(mode: ProcessMode): String = when (mode) {
    ProcessMode.AUTO -> "自动"
    ProcessMode.NORMAL -> "普通模式"
    ProcessMode.ROOT -> "Root 模式"
    ProcessMode.SHIZUKU -> "Shizuku / ADB 模式"
}

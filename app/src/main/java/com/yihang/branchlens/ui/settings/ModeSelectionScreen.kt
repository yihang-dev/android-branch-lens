package com.yihang.branchlens.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yihang.branchlens.R
import com.yihang.branchlens.data.ProcessMode
import com.yihang.branchlens.ui.ProcessViewModel
import com.yihang.branchlens.ui.effect.MiuixBackdropSurface
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import com.yihang.branchlens.ui.widgets.MiuixSettingsTipCard
import com.yihang.branchlens.ui.widgets.MiuixTopAppBar
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 授权方式页。
 *
 * 与 InstallerX-Revived 的 `MiuixPrivPage`（可用特权）保持一致：
 * 顶栏大标题 + 毛玻璃、两块提示卡片、`CheckboxPreference`（勾选框在右侧）的授权方式列表。
 */
@Composable
fun ModeSelectionScreen(viewModel: ProcessViewModel, onBack: () -> Unit) {
    val scrollBehavior = MiuixScrollBehavior()
    val blurSupported = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }
    val backdrop = rememberMiuixBlurBackdrop(blurSupported)

    val layoutDirection = LocalLayoutDirection.current
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            MiuixTopAppBar(
                title = stringResource(R.string.settings_access_method),
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            MiuixIcons.Symbol.Back.toImageVector(),
                            contentDescription = stringResource(R.string.settings_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        MiuixBackdropSurface(
            backdrop = backdrop,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = horizontalSafeInsets.calculateStartPadding(layoutDirection),
                    top = paddingValues.calculateTopPadding(),
                    end = horizontalSafeInsets.calculateEndPadding(layoutDirection),
                ),
                overscrollEffect = null,
            ) {
                item {
                    MiuixSettingsTipCard(
                        stringResource(R.string.settings_access_explanation),
                    )
                }

                item {
                    MiuixSettingsTipCard(
                        stringResource(R.string.settings_access_comparison),
                    )
                }

                item {
                    SmallTitle(text = stringResource(R.string.settings_access_method))
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        CheckboxPreference(
                            checkboxLocation = CheckboxLocation.End,
                            title = stringResource(R.string.settings_mode_auto),
                            summary = stringResource(R.string.settings_mode_auto_summary),
                            checked = viewModel.mode == ProcessMode.AUTO,
                            onCheckedChange = { viewModel.changeMode(ProcessMode.AUTO) },
                        )

                        CheckboxPreference(
                            checkboxLocation = CheckboxLocation.End,
                            title = stringResource(R.string.settings_mode_normal),
                            summary = stringResource(R.string.settings_mode_normal_summary),
                            checked = viewModel.mode == ProcessMode.NORMAL,
                            onCheckedChange = { viewModel.changeMode(ProcessMode.NORMAL) },
                        )

                        CheckboxPreference(
                            checkboxLocation = CheckboxLocation.End,
                            title = stringResource(R.string.settings_mode_root),
                            summary = stringResource(R.string.settings_mode_root_summary),
                            checked = viewModel.mode == ProcessMode.ROOT,
                            onCheckedChange = { viewModel.changeMode(ProcessMode.ROOT) },
                        )

                        CheckboxPreference(
                            checkboxLocation = CheckboxLocation.End,
                            title = stringResource(R.string.settings_mode_shizuku),
                            summary = stringResource(when {
                                viewModel.shizukuPermissionGranted -> R.string.settings_shizuku_running
                                viewModel.shizukuServiceRunning -> R.string.settings_shizuku_grant
                                else -> R.string.settings_shizuku_activate
                            }),
                            checked = viewModel.mode == ProcessMode.SHIZUKU,
                            onCheckedChange = { viewModel.changeMode(ProcessMode.SHIZUKU) },
                        )
                    }
                }

                item {
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

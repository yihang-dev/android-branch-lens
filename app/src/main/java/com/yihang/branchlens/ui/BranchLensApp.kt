package com.yihang.branchlens.ui

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yihang.branchlens.R
import com.yihang.branchlens.data.ProcessInfo
import com.yihang.branchlens.ui.effect.miuixBlurEffect
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import com.yihang.branchlens.ui.home.HomeScreen
import com.yihang.branchlens.ui.home.ProcessDetailScreen
import com.yihang.branchlens.ui.settings.AboutScreen
import com.yihang.branchlens.ui.settings.ModeSelectionScreen
import com.yihang.branchlens.ui.settings.SettingsMainScreen
import com.yihang.branchlens.ui.widgets.AppSnackbarHost
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/** 底栏毛玻璃上叠加的 surface 透明度，与 SukiSU-Nova 的 OpaqueBarTintAlpha 一致。 */
private const val BarTintAlpha = 0.87f

/**
 * 路由。
 * [Main] 是根：底部选项卡 + 两个一级页面（首页 / 设置），一级页之间用 HorizontalPager 横滑。
 * 其余都是压在 Main 之上的二级页面。
 */
@Serializable
sealed interface Route : NavKey {
    @Serializable data object Main : Route
    @Serializable data object Process : Route
    @Serializable data object SettingsMode : Route
    @Serializable data object SettingsAbout : Route
}

@Composable
fun BranchLensApp(
    viewModel: ProcessViewModel,
    languageTag: String,
    onLanguageChange: (String) -> Unit,
) {
    val controller = remember { ThemeController(ColorSchemeMode.System) }
    MiuixTheme(controller = controller) {
        // 显式指定超类型 Route，保证整个密封层级都能序列化（保存/恢复返回栈）
        val backStack = rememberNavBackStack<Route>(Route.Main)
        Box(modifier = Modifier.fillMaxSize()) {
            if (!viewModel.modeChosen) {
                ModeSetupScreen(viewModel, languageTag, onLanguageChange)
            } else {
                // NavDisplay 要求 contentKey 全局唯一，先把历史残留的重复项清掉
                if (backStack.size != backStack.distinct().size) {
                    val repaired = backStack.distinct()
                    backStack.clear()
                    backStack.addAll(repaired)
                }

                val navContent: NavEntryBuilder.() -> Unit = remember(backStack, languageTag, onLanguageChange) {
                    {
                        entry<Route.Main> {
                            MainScreen(
                                viewModel = viewModel,
                                languageTag = languageTag,
                                onLanguageChange = onLanguageChange,
                                onOpenProcess = { info ->
                                    viewModel.openDetail(info)
                                    backStack.add(Route.Process)
                                },
                                onOpenMode = { backStack.add(Route.SettingsMode) },
                                onOpenAbout = { backStack.add(Route.SettingsAbout) },
                            )
                        }
                        entry<Route.Process> {
                            ProcessDetailScreen(
                                viewModel = viewModel,
                                onBack = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<Route.SettingsMode> {
                            ModeSelectionScreen(
                                viewModel = viewModel,
                                onBack = { backStack.removeLastOrNull() },
                            )
                        }
                        entry<Route.SettingsAbout> {
                            AboutScreen(
                                developerMode = viewModel.developerMode,
                                onBack = { backStack.removeLastOrNull() },
                            )
                        }
                    }
                }

                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier.fillMaxSize(),
                    onBack = { backStack.removeLastOrNull() },
                    transition = NavTransitions.MiuixDefault,
                    // 圆角裁剪 + 遮罩是 MiuixDefault 观感的一部分，不传就完全没有
                    effects = NavDisplayEffects(
                        cornerClipRadius = rememberNavSystemCornerRadius(),
                        dimAmount = 0.5f,
                    ),
                    content = navContent,
                )
            }

            // 全局 Snackbar：主界面要避开底部导航栏，二级页贴近底部即可
            val onMainTab = viewModel.modeChosen && backStack.lastOrNull() == Route.Main
            AppSnackbarHost(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (onMainTab) 72.dp else 12.dp),
            )
        }
    }
}

/**
 * 根页面：底部选项卡 + 两个一级页面。
 *
 * 与 SukiSU-Nova 的 MainScreen 对齐：
 * - Pager 铺满整屏（包括底栏下方），内容可滚到毛玻璃底栏下面；
 * - 底栏 = `NavigationBar` + `textureBlur`（25dp、0.87 底色），Pager 整层挂 `layerBackdrop` 供其采样；
 * - 页面自己处理内边距，底栏高度通过 `bottomPadding` 传给页面列表。
 */
@Composable
private fun MainScreen(
    viewModel: ProcessViewModel,
    languageTag: String,
    onLanguageChange: (String) -> Unit,
    onOpenProcess: (ProcessInfo) -> Unit,
    onOpenMode: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState { 2 }
    // 内容就绪前不组合页面内容，先把 pager 骨架/测量跑完；就绪后一次性放开并预组合相邻页
    var contentReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentReady = true }

    val blurSupported = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }
    val bottomBarBackdrop = rememberMiuixBlurBackdrop(blurSupported)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Box(modifier = Modifier.fillMaxWidth()) {
                NavigationBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .miuixBlurEffect(
                            backdrop = bottomBarBackdrop,
                            tintAlpha = BarTintAlpha,
                        ),
                    color = if (bottomBarBackdrop != null) {
                        Color.Transparent
                    } else {
                        MiuixTheme.colorScheme.surface
                    },
                ) {
                    NavigationBarItem(
                        modifier = Modifier.weight(1f),
                        selected = pagerState.currentPage == 0,
                        onClick = { scope.launch { pagerState.springAnimateToPage(0) } },
                        icon = MiuixIcons.Symbol.HomeScreen.toImageVector(),
                        label = stringResource(R.string.nav_home),
                    )
                    NavigationBarItem(
                        modifier = Modifier.weight(1f),
                        selected = pagerState.currentPage == 1,
                        onClick = { scope.launch { pagerState.springAnimateToPage(1) } },
                        icon = MiuixIcons.Symbol.AppSettings.toImageVector(),
                        label = stringResource(R.string.nav_settings),
                    )
                }
            }
        },
    ) { paddingValues ->
        val bottomInset = paddingValues.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(bottomBarBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                // 与 SukiSU-Nova 一致：就绪后预组合到 3 页，滑动时只平移已量好的图层
                beyondViewportPageCount = if (contentReady) 3 else 0,
                overscrollEffect = null,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    // Miuix 自带的吸附曲线，与 SukiSU-Nova 完全一致
                    snapAnimationSpec = PagerNavigationSpringSpec,
                ),
            ) { page ->
                // 内容门控：当前页始终组合，其余页等 contentReady 后再组合
                if (contentReady || page == pagerState.currentPage) {
                    when (page) {
                        0 -> HomeScreen(
                            viewModel = viewModel,
                            onOpenProcess = onOpenProcess,
                            bottomPadding = bottomInset,
                        )
                        1 -> SettingsMainScreen(
                            viewModel = viewModel,
                            languageTag = languageTag,
                            onLanguageChange = onLanguageChange,
                            onOpenMode = onOpenMode,
                            onOpenAbout = onOpenAbout,
                            bottomPadding = bottomInset,
                        )
                    }
                }
            }
        }
    }
}

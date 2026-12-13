@file:OptIn(ExperimentalScrollBarApi::class)

package com.yihang.branchlens.ui.settings

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yihang.branchlens.R
import com.yihang.branchlens.ui.effect.BiuBackground
import com.yihang.branchlens.ui.effect.miuixBlurEffect
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import com.yihang.branchlens.ui.widgets.MiuixHeroHeader
import com.yihang.branchlens.util.GitHub
import com.yihang.branchlens.util.QqGroup
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownDefaults
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog
import top.yukonga.miuix.kmp.window.WindowListPopup

/**
 * 关于页（MIUIX 主题样式）。
 *
 * 结构与 InstallerX-Revived `MiuixAboutPage` 一一对应：
 * 顶部渐变玻璃栏 → 大图标 + 名称 + 版本（随滚动逐层淡出、缩放）
 * → 「关于」卡片（源代码 / 开源许可 / 获取更新 / 直接更新）
 * → 「调试」卡片（保存日志 / 导出日志）
 * → 开发者模式下长按图标可打开 Texture Set 调试面板。
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    developerMode: Boolean = false,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val controller = remember(context, configuration) { AboutController(context) }
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    val blurSupported = remember { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported() }
    val topBarBackdrop = rememberMiuixBlurBackdrop(blurSupported)

    val lazyListState = rememberLazyListState()
    val topAppBarScrollBehavior = MiuixScrollBehavior()
    var logoHeightPx by remember { mutableIntStateOf(0) }

    val scrollProgress by remember {
        derivedStateOf {
            if (logoHeightPx <= 0) {
                0f
            } else {
                val index = lazyListState.firstVisibleItemIndex
                val offset = lazyListState.firstVisibleItemScrollOffset
                if (index > 0) 1f else (offset.toFloat() / logoHeightPx).coerceIn(0f, 1f)
            }
        }
    }

    val versionInfoText = GitHub.versionInfo(context)

    Scaffold(
        topBar = {
            SmallTopAppBar(
                modifier = Modifier.miuixBlurEffect(
                    backdrop = topBarBackdrop,
                    enabled = scrollProgress == 1f,
                ),
                title = stringResource(R.string.about_title),
                scrollBehavior = topAppBarScrollBehavior,
                color = if (topBarBackdrop != null && scrollProgress == 1f) {
                    Color.Transparent
                } else {
                    MiuixTheme.colorScheme.surface.copy(alpha = if (scrollProgress == 1f) 1f else 0f)
                },
                titleColor = MiuixTheme.colorScheme.onSurface.copy(alpha = scrollProgress),
                defaultWindowInsetsPadding = false,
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
    ) { innerPadding ->
        Box(
            modifier = topBarBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier,
        ) {
            AboutContentBody(
                padding = innerPadding,
                controller = controller,
                versionInfoText = versionInfoText,
                developerMode = developerMode,
                lazyListState = lazyListState,
                scrollProgressProvider = { scrollProgress },
                useBlur = blurSupported,
                topAppBarScrollBehavior = topAppBarScrollBehavior,
                onLogoHeightChanged = { logoHeightPx = it },
            )
        }
    }
}

@Composable
private fun AboutContentBody(
    padding: PaddingValues,
    controller: AboutController,
    versionInfoText: String,
    developerMode: Boolean,
    lazyListState: LazyListState,
    scrollProgressProvider: () -> Float,
    useBlur: Boolean,
    topAppBarScrollBehavior: ScrollBehavior,
    onLogoHeightChanged: (Int) -> Unit,
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f

    var showLicenseDialog by remember { mutableStateOf(false) }

    // Texture Set 面板状态（对应原实现的同名状态）
    var showTextureSet by remember { mutableStateOf(false) }
    var blurEnable by remember(useBlur) { mutableStateOf(useBlur) }
    val dynamicBackground = remember { mutableStateOf(isRuntimeShaderSupported()) }
    val effectBackground = remember { mutableStateOf(isRuntimeShaderSupported()) }
    var isOs3Effect by remember { mutableStateOf(true) }

    var blurRadius by remember { mutableFloatStateOf(60f) }
    var noiseCoefficient by remember { mutableFloatStateOf(BlurDefaults.NoiseCoefficient) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }

    val backdrop = rememberMiuixBlurBackdrop(useBlur)
    val surface = MiuixTheme.colorScheme.surface.copy(alpha = 0.6f)

    val blendConfigs = remember(isDark) {
        mapOf(
            R.string.about_blend_default to if (isDark) Overlay_Extra_Thin_Dark else Pured_Regular_Light,
            R.string.about_blend_none to emptyList(),
            R.string.about_blend_source_over to listOf(BlendColorEntry(surface, BlurBlendMode.SrcOver)),
            R.string.about_blend_screen to listOf(BlendColorEntry(surface, BlurBlendMode.Screen)),
            R.string.about_blend_multiply to listOf(BlendColorEntry(surface, BlurBlendMode.Multiply)),
            R.string.about_blend_overlay to listOf(BlendColorEntry(surface, BlurBlendMode.Overlay)),
            R.string.about_blend_soft_light to listOf(BlendColorEntry(surface, BlurBlendMode.SoftLight)),
            R.string.about_blend_linear_light to listOf(BlendColorEntry(surface, BlurBlendMode.LinearLight)),
            R.string.about_blend_linear_grey to listOf(BlendColorEntry(surface, BlurBlendMode.LinearLightWithGreyscale)),
            R.string.about_blend_linear_lab to listOf(BlendColorEntry(surface, BlurBlendMode.LinearLightLab)),
            R.string.about_blend_lab_lighten to listOf(BlendColorEntry(surface, BlurBlendMode.LabLightenWithGreyscale)),
            R.string.about_blend_lab_darken to listOf(BlendColorEntry(surface, BlurBlendMode.LabDarkenWithGreyscale)),
            R.string.about_blend_mi_difference to listOf(BlendColorEntry(surface, BlurBlendMode.MiDifference)),
            R.string.about_blend_mi_dodge to listOf(BlendColorEntry(surface, BlurBlendMode.MiColorDodge)),
            R.string.about_blend_mi_burn to listOf(BlendColorEntry(surface, BlurBlendMode.MiColorBurn)),
            R.string.about_blend_plus_lighter to listOf(BlendColorEntry(surface, BlurBlendMode.PlusLighter)),
            R.string.about_blend_plus_darker to listOf(BlendColorEntry(surface, BlurBlendMode.PlusDarker)),
        )
    }

    val configEntries = blendConfigs.entries.toList()
    var blendModeIndex by remember { mutableIntStateOf(0) }
    val currentConfigValue = configEntries.getOrNull(blendModeIndex)?.value ?: emptyList()


    // 布局尺寸与安全区（刘海 / 挖孔 / 侧边）
    val density = LocalDensity.current
    var logoHeightDp by remember { mutableStateOf(300.dp) }
    val displayCutoutInsets = WindowInsets.displayCutout.asPaddingValues()
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()

    val listContentPadding = PaddingValues(
        start = horizontalSafeInsets.calculateStartPadding(layoutDirection) +
            displayCutoutInsets.calculateLeftPadding(layoutDirection),
        top = padding.calculateTopPadding(),
        end = horizontalSafeInsets.calculateEndPadding(layoutDirection) +
            displayCutoutInsets.calculateRightPadding(layoutDirection),
        bottom = padding.calculateBottomPadding(),
    )

    val logoPadding = PaddingValues(
        top = padding.calculateTopPadding() + 40.dp,
        start = horizontalSafeInsets.calculateStartPadding(layoutDirection) +
            displayCutoutInsets.calculateLeftPadding(layoutDirection),
        end = horizontalSafeInsets.calculateEndPadding(layoutDirection) +
            displayCutoutInsets.calculateRightPadding(layoutDirection),
    )

    BiuBackground(
        modifier = Modifier.fillMaxSize(),
        bgModifier = backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier,
        dynamicBackground = dynamicBackground.value,
        effectBackground = effectBackground.value,
        isOs3Effect = isOs3Effect,
        alpha = { 1f - scrollProgressProvider() },
    ) {
        // 固定在顶部、不随列表滚动的「大图标 + 名称 + 版本」
        MiuixHeroHeader(
            title = stringResource(id = R.string.app_name),
            versionText = versionInfoText,
            scrollProgressProvider = scrollProgressProvider,
            backdrop = backdrop,
            appIcon = controller.appIcon,
            blurEnabled = blurEnable,
            noiseCoefficient = noiseCoefficient,
            updateText = if (controller.hasUpdate) {
                stringResource(R.string.settings_new_version, controller.remoteVersion)
            } else null,
            modifier = Modifier.padding(
                top = logoPadding.calculateTopPadding() + 52.dp,
                start = logoPadding.calculateStartPadding(layoutDirection),
                end = logoPadding.calculateEndPadding(layoutDirection),
            ),
            onHeightChanged = { px -> with(density) { logoHeightDp = px.toDp() } },
        )

        // 可滚动内容区
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(topAppBarScrollBehavior.nestedScrollConnection),
            contentPadding = listContentPadding,
        ) {
            // 与头部等高的透明占位：撑出滚动距离，同时提供长按打开 Texture Set 的入口
            item(key = "logoSpacer") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(
                            logoHeightDp + 52.dp + logoPadding.calculateTopPadding() -
                                listContentPadding.calculateTopPadding() + 126.dp,
                        )
                        .onSizeChanged { size ->
                            onLogoHeightChanged(size.height)
                        }
                        .pointerInput(developerMode) {
                            detectTapGestures {
                                if (developerMode) {
                                    showTextureSet = true
                                }
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                    content = { },
                )
            }

            item(key = "about_content") {
                Column(
                    modifier = Modifier
                        .fillParentMaxHeight()
                        .padding(bottom = listContentPadding.calculateBottomPadding()),
                ) {
                    SmallTitle(stringResource(R.string.about_title))

                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp)
                            .then(
                                if (backdrop != null) {
                                    Modifier.textureBlur(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(16.dp),
                                        blurRadius = blurRadius,
                                        noiseCoefficient = noiseCoefficient,
                                        colors = BlurColors(
                                            blendColors = currentConfigValue,
                                            brightness = brightness,
                                            contrast = contrast,
                                            saturation = saturation,
                                        ),
                                        enabled = blurEnable,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        colors = CardDefaults.defaultColors(
                            if (backdrop != null && blurEnable) {
                                Color.Transparent
                            } else {
                                MiuixTheme.colorScheme.surfaceContainer
                            },
                            Color.Transparent,
                        ),
                    ) {
                        ArrowPreference(
                            title = stringResource(R.string.about_source),
                            summary = stringResource(R.string.about_source_summary),
                            onClick = { GitHub.openSource(context) },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.about_licenses),
                            summary = stringResource(R.string.about_licenses_summary),
                            onClick = { showLicenseDialog = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.about_get_updates),
                            summary = stringResource(R.string.about_get_updates_summary),
                            onClick = { controller.showUpdateDialog = true },
                        )
                        if (controller.hasUpdate) {
                            ArrowPreference(
                                title = stringResource(R.string.about_direct_update),
                                summary = stringResource(R.string.about_direct_update_summary),
                                onClick = { controller.startDirectUpdate() },
                            )
                        }
                    }

                    if (developerMode) {
                        SmallTitle(stringResource(R.string.about_debug))
                        Card(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 12.dp)
                                .then(
                                    if (backdrop != null) {
                                        Modifier.textureBlur(
                                            backdrop = backdrop,
                                            shape = RoundedCornerShape(16.dp),
                                            blurRadius = blurRadius,
                                            noiseCoefficient = noiseCoefficient,
                                            colors = BlurColors(
                                                blendColors = currentConfigValue,
                                                brightness = brightness,
                                                contrast = contrast,
                                                saturation = saturation,
                                            ),
                                            enabled = blurEnable,
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                            colors = CardDefaults.defaultColors(
                                if (backdrop != null && blurEnable) {
                                    Color.Transparent
                                } else {
                                    MiuixTheme.colorScheme.surfaceContainer
                                },
                                Color.Transparent,
                            ),
                        ) {
                            BasicComponent(
                                title = stringResource(R.string.about_save_log),
                                summary = stringResource(R.string.about_save_log_summary),
                                onClick = { controller.changeLogEnabled(!controller.logEnabled) },
                                endActions = {
                                    Switch(
                                        checked = controller.logEnabled,
                                        onCheckedChange = { controller.changeLogEnabled(it) },
                                    )
                                },
                            )
                            AnimatedVisibility(
                                visible = controller.logEnabled,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically(),
                            ) {
                                BasicComponent(
                                    title = stringResource(R.string.about_export_log),
                                    summary = stringResource(R.string.about_export_log_summary),
                                    onClick = { controller.shareLog() },
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        VerticalScrollBar(
            adapter = rememberScrollBarAdapter(lazyListState),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(),
            trackPadding = listContentPadding,
        )
    }

    // 开发者模式下的 Texture Set 调试面板
    if (developerMode) {
        WindowBottomSheet(
            show = showTextureSet,
            title = stringResource(R.string.about_texture_settings),
            onDismissRequest = { showTextureSet = false },
            insideMargin = DpSize(0.dp, 0.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
            ) {
                LazyColumn {
                    item {
                        EffectVariantPreference(
                            isOs3Effect = isOs3Effect,
                            onIsOs3EffectChange = { isOs3Effect = it },
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_effect_background),
                            endActions = {
                                Switch(
                                    checked = effectBackground.value,
                                    onCheckedChange = { effectBackground.value = it },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_dynamic_background),
                            endActions = {
                                Switch(
                                    checked = dynamicBackground.value,
                                    onCheckedChange = { dynamicBackground.value = it },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_blur_enabled),
                            endActions = {
                                Switch(
                                    checked = blurEnable,
                                    onCheckedChange = { blurEnable = it },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_blur_radius),
                            endActions = { ValueText("${blurRadius.toInt()}") },
                            bottomAction = {
                                Slider(
                                    value = blurRadius / 200f,
                                    onValueChange = { blurRadius = it * 200f },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_noise),
                            endActions = { ValueText("${(noiseCoefficient * 10000).toInt() / 10000f}") },
                            bottomAction = {
                                Slider(
                                    value = noiseCoefficient / 0.1f,
                                    onValueChange = { noiseCoefficient = it * 0.1f },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_brightness),
                            endActions = { ValueText("${(brightness * 100).toInt() / 100f}") },
                            bottomAction = {
                                Slider(
                                    value = (brightness + 1f) / 2f,
                                    onValueChange = { brightness = it * 2f - 1f },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_contrast),
                            endActions = { ValueText("${(contrast * 100).toInt() / 100f}") },
                            bottomAction = {
                                Slider(
                                    value = contrast / 3f,
                                    onValueChange = { contrast = it * 3f },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        BasicComponent(
                            title = stringResource(R.string.about_saturation),
                            endActions = { ValueText("${(saturation * 100).toInt() / 100f}") },
                            bottomAction = {
                                Slider(
                                    value = saturation / 3f,
                                    onValueChange = { saturation = it * 3f },
                                )
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        val currentConfig = configEntries.getOrElse(blendModeIndex) { configEntries.first() }
                        BasicComponent(
                            title = stringResource(R.string.about_blend_mode),
                            endActions = {
                                ValueText(stringResource(
                                    R.string.about_blend_value,
                                    stringResource(currentConfig.key),
                                    currentConfig.value.toString(),
                                ))
                            },
                            bottomAction = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    TextButton(
                                        text = stringResource(R.string.about_previous),
                                        onClick = {
                                            blendModeIndex =
                                                (blendModeIndex - 1 + blendConfigs.size) % blendConfigs.size
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = stringResource(R.string.about_next),
                                        onClick = {
                                            blendModeIndex = (blendModeIndex + 1) % blendConfigs.size
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            },
                            insideMargin = PaddingValues(16.dp, 16.dp, 16.dp, 0.dp),
                        )
                    }
                    item {
                        Spacer(
                            modifier = Modifier.height(
                                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                            ),
                        )
                    }
                }
            }
        }
    }

    // 弹窗：更新入口、下载/安装进度、失败提示、开源许可
    UpdateDialog(controller = controller)
    LoadingDialog(controller = controller)
    ErrorDialog(controller = controller)
    if (showLicenseDialog) {
        LicenseDialog(onDismiss = { showLicenseDialog = false })
    }
}

/** 下载/安装进度弹窗：期间屏蔽返回键。 */
@Composable
private fun LoadingDialog(controller: AboutController) {
    WindowDialog(
        show = controller.showLoadingDialog,
        onDismissRequest = { },
    ) {
        BackHandler { /* 阻断输入 */ }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InfiniteProgressIndicator()
            Spacer(modifier = Modifier.width(16.dp))
            Text(text = controller.loadingText)
        }
    }
}

/** 更新入口弹窗：对应原实现的 MiuixUpdateDialog。 */
@Composable
private fun UpdateDialog(controller: AboutController) {
    val context = LocalContext.current
    WindowDialog(
        show = controller.showUpdateDialog,
        onDismissRequest = { controller.showUpdateDialog = false },
        title = stringResource(R.string.about_get_updates),
    ) {
        Column {
            if (controller.hasUpdate) {
                Text(
                    modifier = Modifier.padding(bottom = 12.dp),
                    text = stringResource(R.string.settings_new_version, controller.remoteVersion),
                    color = MiuixTheme.colorScheme.primary,
                )
            }
            Card(
                modifier = Modifier.padding(bottom = 8.dp),
                colors = CardColors(
                    color = MiuixTheme.colorScheme.secondaryVariant,
                    contentColor = MiuixTheme.colorScheme.onSurface,
                ),
            ) {
                BasicComponent(
                    title = "GitHub",
                    onClick = {
                        GitHub.openReleases(context)
                        controller.showUpdateDialog = false
                    },
                    endActions = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                            contentDescription = null,
                        )
                    },
                )
                HorizontalDivider()
                BasicComponent(
                    title = stringResource(R.string.about_qq_group),
                    onClick = {
                        QqGroup.open(context)
                        controller.showUpdateDialog = false
                    },
                    endActions = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                            contentDescription = null,
                        )
                    },
                )
            }
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { controller.showUpdateDialog = false },
                text = stringResource(R.string.settings_cancel),
            )
        }
    }
}

@Composable
private fun ErrorDialog(controller: AboutController) {
    val message = controller.errorMessage ?: return
    WindowDialog(
        show = true,
        onDismissRequest = { controller.dismissError() },
        title = stringResource(R.string.about_update_failed),
    ) {
        Column {
            Text(text = message, color = MiuixTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.height(24.dp))
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { controller.dismissError() },
                text = stringResource(R.string.about_close),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

/** 开源许可：与项目实际依赖保持一致。 */
@Composable
private fun LicenseDialog(onDismiss: () -> Unit) {
    WindowDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.about_licenses),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LicenseItem("Miuix", "Apache-2.0")
            LicenseItem("AndroidX / Jetpack Compose", "Apache-2.0")
            LicenseItem("Shizuku API", "Apache-2.0")
            LicenseItem("kotlinx.serialization", "Apache-2.0")
            Spacer(Modifier.height(12.dp))
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onDismiss,
                text = stringResource(R.string.about_close),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

/** 许可证清单里的一行：库名靠左、许可证靠右，保证所有行的名称严格对齐。 */
@Composable
private fun LicenseItem(name: String, license: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = name, style = MiuixTheme.textStyles.body1)
        Text(
            text = license,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/** Texture Set 面板里的数值展示。 */
@Composable
private fun ValueText(text: String) {
    Text(
        text = text,
        fontSize = MiuixTheme.textStyles.body2.fontSize,
        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
    )
}

/** 背景效果变体（OS2 / OS3）选择行。 */
@Composable
private fun EffectVariantPreference(
    isOs3Effect: Boolean,
    onIsOs3EffectChange: (Boolean) -> Unit,
) {
    val effectVariantOptions = listOf("OS2", "OS3")
    val selectedIndex = if (isOs3Effect) 1 else 0
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var isHoldDown by remember { mutableStateOf(false) }
    val hapticFeedback = LocalHapticFeedback.current

    BasicComponent(
        title = stringResource(R.string.about_effect_variant),
        insideMargin = PaddingValues(16.dp, 0.dp, 16.dp, 0.dp),
        onClick = {
            isDropdownExpanded = !isDropdownExpanded
            if (isDropdownExpanded) {
                isHoldDown = true
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
        },
        holdDownState = isHoldDown,
        endActions = {
            Text(
                text = effectVariantOptions[selectedIndex],
                modifier = Modifier
                    .padding(end = 8.dp)
                    .align(Alignment.CenterVertically),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                textAlign = TextAlign.End,
            )

            DropdownArrowEndAction(
                actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )

            WindowListPopup(
                show = isDropdownExpanded,
                alignment = PopupPositionProvider.Align.End,
                onDismissRequest = { isDropdownExpanded = false },
                onDismissFinished = { isHoldDown = false },
            ) {
                val dismiss = LocalDismissState.current
                ListPopupColumn {
                    effectVariantOptions.forEachIndexed { index, text ->
                        key(index) {
                            DropdownImpl(
                                text = text,
                                optionSize = effectVariantOptions.size,
                                isSelected = selectedIndex == index,
                                dropdownColors = DropdownDefaults.dropdownColors(),
                                index = index,
                                onSelectedIndexChange = { selectedIdx ->
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onIsOs3EffectChange(selectedIdx == 1)
                                    dismiss?.invoke()
                                },
                            )
                        }
                    }
                }
            }
        },
    )
}

// 与 ColorBlendToken 对应：Default 预设取「Overlay 极薄（深色）/ Pured 常规（浅色）」。
private val Overlay_Extra_Thin_Dark = listOf(
    BlendColorEntry(Color(0x757A7A7A), BlurBlendMode.Luminosity),
)

private val Pured_Regular_Light = listOf(
    BlendColorEntry(Color(0x340034F9), BlurBlendMode.Overlay),
    BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
)

// endregion

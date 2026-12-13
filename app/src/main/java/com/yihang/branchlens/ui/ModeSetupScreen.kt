package com.yihang.branchlens.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.yihang.branchlens.R
import com.yihang.branchlens.data.DataSource
import com.yihang.branchlens.data.ProcessMode
import com.yihang.branchlens.ui.effect.BiuBackground
import com.yihang.branchlens.ui.effect.miuixBlurEffect
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import com.yihang.branchlens.ui.settings.LanguagePreference
import com.yihang.branchlens.ui.widgets.AppSnackbar
import com.yihang.branchlens.ui.widgets.MiuixHeroHeader
import com.yihang.branchlens.util.GitHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowDialog

/**
 * 首次启动时选择数据模式的引导页。
 *
 * 视觉与「关于」页一致：动态渐变背景、毛玻璃大图标 + 渐变应用名 + 版本信息、
 * 滚动淡出的固定头部、`SmallTitle + 毛玻璃 Card`。
 *
 * 交互：先在本页选中模式（默认「自动」），点「继续」时才真正探测并应用；
 * 选自动但没检测到 Root / Shizuku 时弹窗确认是否以普通模式继续。
 */
@Composable
fun ModeSetupScreen(
    viewModel: ProcessViewModel,
    languageTag: String,
    onLanguageChange: (String) -> Unit,
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val blurSupported = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }
    val backdrop = rememberMiuixBlurBackdrop(blurSupported)
    val topBarBackdrop = rememberMiuixBlurBackdrop(blurSupported)
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f

    val listState = rememberLazyListState()
    var logoHeightDp by remember { mutableStateOf(300.dp) }
    var appIcon by remember { mutableStateOf<ImageBitmap?>(null) }

    // 默认选中「自动」，只有点「继续」才真正应用
    var selectedMode by remember { mutableStateOf(ProcessMode.AUTO) }
    var checking by remember { mutableStateOf(false) }
    var showNormalFallbackDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appIcon = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager.getApplicationIcon(context.packageName)
                    .toBitmap(width = 192, height = 192)
                    .asImageBitmap()
            }.getOrNull()
        }
    }

    val versionInfoText = GitHub.versionInfo(context)


    // 与关于页同款：进度随滚动连续变化，背景/头部/顶栏一起平滑过渡
    val fadeDistancePx = with(density) { 110.dp.toPx() }
    val scrollProgress by remember {
        derivedStateOf {
            val index = listState.firstVisibleItemIndex
            val offset = listState.firstVisibleItemScrollOffset
            if (index > 0) 1f else (offset.toFloat() / fadeDistancePx).coerceIn(0f, 1f)
        }
    }

    val displayCutoutInsets = WindowInsets.displayCutout.asPaddingValues()
    val horizontalSafeInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val horizontalStart = horizontalSafeInsets.calculateStartPadding(layoutDirection) +
        displayCutoutInsets.calculateLeftPadding(layoutDirection)
    val horizontalEnd = horizontalSafeInsets.calculateEndPadding(layoutDirection) +
        displayCutoutInsets.calculateRightPadding(layoutDirection)

    // 关于页卡片同款毛玻璃混色（Default：深色 Overlay 极薄 / 浅色 Pured 常规）
    val cardBlend = remember(isDark) {
        if (isDark) {
            listOf(BlendColorEntry(Color(0x757A7A7A), BlurBlendMode.Luminosity))
        } else {
            listOf(
                BlendColorEntry(Color(0x340034F9), BlurBlendMode.Overlay),
                BlendColorEntry(Color(0xB3FFFFFF), BlurBlendMode.HardLight),
            )
        }
    }

    val rootMissing = stringResource(R.string.settings_setup_root_missing)
    val shizukuGrant = stringResource(R.string.settings_setup_shizuku_grant)
    val shizukuMissing = stringResource(R.string.settings_setup_shizuku_missing)

    // 「继续」：先探测所选模式的真实数据源，再决定直接进入还是先确认
    fun onContinue() {
        if (checking) return
        val target = selectedMode
        scope.launch {
            checking = true
            val source = viewModel.probeMode(target)
            checking = false
            when (target) {
                ProcessMode.AUTO -> {
                    if (source == DataSource.NORMAL) {
                        showNormalFallbackDialog = true
                    } else {
                        viewModel.commitMode(ProcessMode.AUTO)
                    }
                }

                ProcessMode.NORMAL -> viewModel.commitMode(ProcessMode.NORMAL)

                ProcessMode.ROOT -> {
                    if (source == DataSource.ROOT) {
                        viewModel.commitMode(ProcessMode.ROOT)
                    } else {
                        AppSnackbar.show(rootMissing)
                    }
                }

                ProcessMode.SHIZUKU -> {
                    if (source == DataSource.SHIZUKU) {
                        viewModel.commitMode(ProcessMode.SHIZUKU)
                    } else if (viewModel.shizukuServiceRunning) {
                        viewModel.requestShizukuPermission()
                        AppSnackbar.show(shizukuGrant)
                    } else {
                        AppSnackbar.show(shizukuMissing)
                    }
                }
            }
        }
    }

    // 头部紧贴状态栏，尽量把空间留给选项
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(topBarBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
    ) {
        // 补一段尾部空白：即使内容一屏放得下，也保证可以下划触发渐变淡出
        val tailSpacer = (maxHeight * 0.45f).coerceAtLeast(220.dp)

        BiuBackground(
            modifier = Modifier.fillMaxSize(),
            bgModifier = backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier,
            // 与关于页一致：随滚动进度平滑淡出为纯色背景
            alpha = { 1f - scrollProgress },
        ) {
            MiuixHeroHeader(
                title = stringResource(id = R.string.app_name),
                versionText = versionInfoText,
                scrollProgressProvider = { scrollProgress },
                backdrop = backdrop,
                appIcon = appIcon,
                titleTopPadding = 6.dp,
                titleBottomPadding = 2.dp,
                modifier = Modifier.padding(
                    top = statusBarTop + 32.dp,
                    start = horizontalStart,
                    end = horizontalEnd,
                ),
                onHeightChanged = { px ->
                    with(density) { logoHeightDp = px.toDp() }
                },
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .scrollEndHaptic()
                    .overScrollVertical(),
                contentPadding = PaddingValues(
                    start = horizontalStart,
                    top = statusBarTop + 52.dp,
                    end = horizontalEnd,
                    bottom = 0.dp,
                ),
            ) {
                // 头部高度 + 28dp 间距：滚动时头部先淡出、卡片再从下方经过
                item(key = "heroSpacer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(logoHeightDp + 6.dp),
                    )
                }

                item(key = "mode_card") {
                    SmallTitle(text = stringResource(R.string.settings_setup_mode))
                    Card(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .then(
                                if (backdrop != null) {
                                    Modifier.textureBlur(
                                        backdrop = backdrop,
                                        shape = RoundedCornerShape(16.dp),
                                        blurRadius = 60f,
                                        colors = BlurColors(blendColors = cardBlend),
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                        colors = CardDefaults.defaultColors(
                            if (backdrop != null) {
                                Color.Transparent
                            } else {
                                MiuixTheme.colorScheme.surfaceContainer
                            },
                            Color.Transparent,
                        ),
                    ) {
                        ModeRow(
                            title = stringResource(R.string.settings_mode_auto),
                            summary = stringResource(R.string.settings_mode_auto_summary),
                            selected = selectedMode == ProcessMode.AUTO,
                            onClick = { selectedMode = ProcessMode.AUTO },
                        )
                        ModeRow(
                            title = stringResource(R.string.settings_mode_normal),
                            summary = stringResource(R.string.settings_setup_normal_summary),
                            selected = selectedMode == ProcessMode.NORMAL,
                            onClick = { selectedMode = ProcessMode.NORMAL },
                        )
                        ModeRow(
                            title = stringResource(R.string.settings_mode_root),
                            summary = stringResource(R.string.settings_setup_root_summary),
                            selected = selectedMode == ProcessMode.ROOT,
                            onClick = { selectedMode = ProcessMode.ROOT },
                        )
                        ModeRow(
                            title = stringResource(R.string.settings_mode_shizuku),
                            summary = stringResource(R.string.settings_setup_shizuku_summary),
                            selected = selectedMode == ProcessMode.SHIZUKU,
                            onClick = { selectedMode = ProcessMode.SHIZUKU },
                        )
                        LanguagePreference(languageTag, onLanguageChange)
                    }
                }

                item(key = "continue_button") {
                    Button(
                        onClick = { onContinue() },
                        enabled = !checking,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(top = 12.dp),
                    ) {
                        Text(
                            text = stringResource(if (checking) R.string.settings_setup_checking else R.string.settings_continue),
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }

                // 保证列表始终有可滚动余量（参考关于页的头部占位）
                item(key = "tail_spacer") {
                    Spacer(modifier = Modifier.height(tailSpacer))
                }
            }
        }

        // 覆盖式顶栏：不占布局高度，滚动后出现毛玻璃 + 标题（与关于页同款）
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarTop + 52.dp)
                .then(
                    if (topBarBackdrop != null) {
                        Modifier.miuixBlurEffect(
                            backdrop = topBarBackdrop,
                            enabled = scrollProgress == 1f,
                        )
                    } else {
                        Modifier
                    },
                )
                .background(
                    when {
                        scrollProgress < 1f -> Color.Transparent
                        else -> MiuixTheme.colorScheme.surface
                    },
                ),
        ) {
            Text(
                text = stringResource(R.string.settings_setup_title),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = scrollProgress),
            )
        }
    }

    // 自动模式没检测到 Root / Shizuku：确认是否以普通模式继续
    WindowDialog(
        show = showNormalFallbackDialog,
        onDismissRequest = { showNormalFallbackDialog = false },
        title = stringResource(R.string.settings_setup_privileges_missing),
    ) {
        Column {
            Text(
                text = stringResource(R.string.settings_setup_fallback),
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.settings_cancel),
                    modifier = Modifier.weight(1f),
                    onClick = { showNormalFallbackDialog = false },
                )
                TextButton(
                    text = stringResource(R.string.settings_continue),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        showNormalFallbackDialog = false
                        viewModel.commitMode(ProcessMode.AUTO)
                    },
                )
            }
        }
    }
}

@Composable
private fun ModeRow(
    title: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    CheckboxPreference(
        checkboxLocation = CheckboxLocation.End,
        title = title,
        summary = summary,
        checked = selected,
        onCheckedChange = { onClick() },
    )
}

package com.yihang.branchlens.ui.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yihang.branchlens.R
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「关于」页同款的渐变头部：毛玻璃大图标 + 渐变应用名 + 版本信息。
 *
 * 关于页和首次启动页共用，保证两处观感完全一致：
 * 图标和标题都通过 `textureBlur(..., contentBlendMode = DstIn)` 从背景渐变中取色，
 * 并随滚动进度分三段淡出/缩小。
 *
 * @param scrollProgressProvider 0f..1f 的滚动进度（列表首个可见项偏移 / 头部高度）
 * @param backdrop 用于采样背景的 LayerBackdrop；为空时退化为普通图标 + 单色文字
 * @param appIcon 非模糊模式下的应用图标
 * @param updateText 可选的更新提示（关于页用）
 * @param onHeightChanged 头部内容高度（px）变化回调，调用方用它计算列表占位高度
 */
@Composable
fun MiuixHeroHeader(
    title: String,
    versionText: String,
    scrollProgressProvider: () -> Float,
    backdrop: LayerBackdrop?,
    appIcon: ImageBitmap?,
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = true,
    noiseCoefficient: Float = BlurDefaults.NoiseCoefficient,
    titleTopPadding: Dp = 12.dp,
    titleBottomPadding: Dp = 5.dp,
    updateText: String? = null,
    onHeightChanged: (Int) -> Unit = {},
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val logoBlend = remember(isDark) {
        if (isDark) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightChanged(it.height) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(88.dp)
                .graphicsLayer {
                    val iconProgress = ((scrollProgressProvider() - 0.35f) / 0.15f).coerceIn(0f, 1f)
                    alpha = 1 - iconProgress
                    scaleX = 1 - (iconProgress * 0.05f)
                    scaleY = 1 - (iconProgress * 0.05f)
                },
        ) {
            if (backdrop != null) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                    modifier = Modifier
                        .requiredSize(160.dp)
                        .textureBlur(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(16.dp),
                            blurRadius = 200f,
                            noiseCoefficient = BlurDefaults.NoiseCoefficient,
                            colors = BlurColors(blendColors = logoBlend),
                            contentBlendMode = BlendMode.DstIn,
                            enabled = blurEnabled,
                        ),
                    contentDescription = null,
                )
            } else if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    modifier = Modifier.size(80.dp),
                    contentDescription = stringResource(id = R.string.app_name),
                )
            }
        }

        Text(
            modifier = Modifier
                .padding(top = titleTopPadding, bottom = titleBottomPadding)
                .graphicsLayer {
                    val projectNameProgress = ((scrollProgressProvider() - 0.20f) / 0.15f).coerceIn(0f, 1f)
                    alpha = 1 - projectNameProgress
                    scaleX = 1 - (projectNameProgress * 0.05f)
                    scaleY = 1 - (projectNameProgress * 0.05f)
                }
                .then(
                    if (backdrop != null) {
                        Modifier.textureBlur(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(16.dp),
                            blurRadius = 150f,
                            noiseCoefficient = noiseCoefficient,
                            colors = BlurColors(blendColors = logoBlend),
                            contentBlendMode = BlendMode.DstIn,
                            enabled = blurEnabled,
                        )
                    } else {
                        Modifier
                    },
                ),
            text = title,
            fontWeight = FontWeight.Bold,
            fontSize = 35.sp,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val versionCodeProgress = ((scrollProgressProvider() - 0.05f) / 0.15f).coerceIn(0f, 1f)
                    alpha = 1 - versionCodeProgress
                    scaleX = 1 - (versionCodeProgress * 0.05f)
                    scaleY = 1 - (versionCodeProgress * 0.05f)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                text = versionText,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            if (updateText != null) {
                Text(
                    modifier = Modifier.padding(top = 4.dp),
                    text = updateText,
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

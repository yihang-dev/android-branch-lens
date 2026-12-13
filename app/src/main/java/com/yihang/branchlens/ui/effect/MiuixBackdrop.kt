package com.yihang.branchlens.ui.effect

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 对应 InstallerX-Revived ui/theme/Backdrop.kt 的三个辅助：
// rememberMiuixBlurBackdrop / getMiuixAppBarColor / installerMiuixBlurEffect，
// 以及 InstallerMiuixBackdropSurface。

/** 记住一个带底色 underlay 的 LayerBackdrop，避免 alpha 混合出现脏边。 */
@Composable
fun rememberMiuixBlurBackdrop(enableBlur: Boolean): LayerBackdrop? {
    if (!enableBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop(
        onDrawUnderlay = { drawRect(surfaceColor) },
    )
}

/** 有 Backdrop 时顶栏透明（靠模糊呈现），否则用 surface 底色。 */
@Composable
fun LayerBackdrop?.miuixAppBarColor(): Color =
    this?.let { Color.Transparent } ?: MiuixTheme.colorScheme.surface

/** 顶栏玻璃效果：25dp 模糊 + 指定透明度的 surface 混色。 */
@Composable
fun Modifier.miuixBlurEffect(
    backdrop: LayerBackdrop?,
    enabled: Boolean = true,
    blurRadius: Float = 25f,
    tintAlpha: Float = 0.8f,
    shape: Shape = RectangleShape,
): Modifier {
    if (!enabled || backdrop == null) return this
    val blendColor = MiuixTheme.colorScheme.surface.copy(alpha = tintAlpha)
    return this.then(
        Modifier.textureBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            colors = BlurColors(
                blendColors = listOf(BlendColorEntry(color = blendColor)),
            ),
        ),
    )
}

/** 把内容放进 Backdrop 采样层，让顶栏能模糊到页面内容。 */
@Composable
fun MiuixBackdropSurface(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.then(backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier)) {
        content()
    }
}

package com.yihang.branchlens.ui.widgets

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yihang.branchlens.ui.effect.miuixAppBarColor
import com.yihang.branchlens.ui.effect.miuixBlurEffect
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 对应 InstallerX-Revived ui/page/miuix/widgets 下的同名组件：
// MiuixSettingsTipCard / MiuixSwitchWidget / InstallerMiuixTopAppBar / SmallTopAppBar。

/** 提示卡片：淡主色底 + 主色半粗文字。 */
@Composable
fun MiuixSettingsTipCard(text: String) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            contentColor = MiuixTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** 右侧带开关的设置行。 */
@Composable
fun MiuixSwitchWidget(
    title: String,
    description: String? = null,
    enabled: Boolean = true,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val toggleAction = {
        if (enabled) {
            onCheckedChange(!checked)
        }
    }

    BasicComponent(
        title = title,
        summary = description,
        enabled = enabled,
        onClick = toggleAction,
        endActions = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
    )
}

/**
 * 顶栏：大标题 + 滚动折叠 + 毛玻璃。
 * 对应 InstallerMiuixTopAppBar 的非 OS4 分支。
 */
@Composable
fun MiuixTopAppBar(
    title: String,
    backdrop: LayerBackdrop?,
    scrollBehavior: ScrollBehavior? = null,
    navigationIcon: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = title,
        modifier = Modifier.miuixBlurEffect(backdrop),
        color = backdrop.miuixAppBarColor(),
        scrollBehavior = scrollBehavior,
        navigationIcon = navigationIcon,
    )
}

/**
 * 二级页顶栏：小标题 + 毛玻璃，对应 SukiSU-Nova 的
 * `BlurredBar(backdrop) { SmallTopAppBar(color = barColor, …) }`。
 */
@Composable
fun MiuixSmallTopAppBar(
    title: String,
    backdrop: LayerBackdrop?,
    navigationIcon: @Composable () -> Unit = {},
) {
    SmallTopAppBar(
        title = title,
        modifier = Modifier.miuixBlurEffect(backdrop, tintAlpha = 0.87f),
        color = backdrop.miuixAppBarColor(),
        navigationIcon = navigationIcon,
    )
}

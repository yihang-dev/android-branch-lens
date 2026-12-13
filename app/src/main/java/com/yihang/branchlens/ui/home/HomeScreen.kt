package com.yihang.branchlens.ui.home

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yihang.branchlens.R
import com.yihang.branchlens.data.DataSource
import com.yihang.branchlens.data.ProcessCategory
import com.yihang.branchlens.data.ProcessInfo
import com.yihang.branchlens.data.ProcessMode
import com.yihang.branchlens.data.SortOrder
import com.yihang.branchlens.ui.ProcessViewModel
import com.yihang.branchlens.ui.effect.miuixBlurEffect
import com.yihang.branchlens.ui.effect.rememberMiuixBlurBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.SmallTitle

private data class ProcessGroup(
    val key: String,
    val packageName: String?,
    val displayName: String,
    val isSystem: Boolean,
    val processes: List<ProcessInfo>,
    val totalMem: Long,
    val totalCpu: Float,
)

/** 排序项：顺序与 [SortOrder] 一致。 */
private val SORT_ORDERS = listOf(SortOrder.RAM, SortOrder.CPU, SortOrder.NAME)
private val SORT_LABELS = listOf(R.string.process_sort_ram, R.string.process_sort_cpu, R.string.process_sort_name)

@Composable
fun HomeScreen(
    viewModel: ProcessViewModel,
    onOpenProcess: (ProcessInfo) -> Unit,
    bottomPadding: Dp = 0.dp,
) {
    val snapshot = viewModel.snapshot
    var query by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val scrollBehavior = MiuixScrollBehavior()

    val blurSupported = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && isRuntimeShaderSupported()
    }
    val topBarBackdrop = rememberMiuixBlurBackdrop(blurSupported)
    // 与 SukiSU-Nova 的 BlurredBar 一致：只有折叠之后才叠毛玻璃
    val barBlurActive by remember {
        derivedStateOf { scrollBehavior.state.collapsedFraction > 0.01f }
    }
    // 搜索框上边距随折叠进度收缩（12dp → 0dp）
    val searchBarTopPadding by remember {
        derivedStateOf { 12.dp * (1f - scrollBehavior.state.collapsedFraction) }
    }

    val filtered = remember(snapshot, query) {
        val q = query.trim()
        snapshot.processes.filter { p ->
            q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.packageName?.contains(q, ignoreCase = true) == true ||
                p.appName?.contains(q, ignoreCase = true) == true ||
                p.pid.toString().contains(q)
        }
    }
    val groups = remember(filtered, viewModel.sortOrder) {
        buildTree(filtered, viewModel.sortOrder)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                color = Color.Transparent,
                modifier = Modifier.miuixBlurEffect(
                    backdrop = topBarBackdrop,
                    enabled = barBlurActive,
                    tintAlpha = 0.87f,
                ),
                scrollBehavior = scrollBehavior,
                actions = {
                    // 排序方式：单选列表
                    val sortSelectedIndex = SORT_ORDERS.indexOf(viewModel.sortOrder).coerceAtLeast(0)
                    IconButton(onClick = { sortMenuOpen = true }) {
                        Icon(MiuixIcons.Symbol.Sort1.toImageVector(), contentDescription = stringResource(R.string.process_sort))
                    }
                    OverlayListPopup(
                        show = sortMenuOpen,
                        alignment = PopupPositionProvider.Align.Start,
                        onDismissRequest = { sortMenuOpen = false },
                    ) {
                        ListPopupColumn {
                            SORT_LABELS.forEachIndexed { index, label ->
                                DropdownImpl(
                                    text = stringResource(label),
                                    optionSize = SORT_LABELS.size,
                                    isSelected = sortSelectedIndex == index,
                                    index = index,
                                    onSelectedIndexChange = {
                                        viewModel.changeSortOrder(SORT_ORDERS[index])
                                        sortMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    // 筛选器：三个分类开关
                    IconButton(onClick = { filterMenuOpen = true }) {
                        Icon(MiuixIcons.Symbol.More.toImageVector(), contentDescription = stringResource(R.string.process_more))
                    }
                    OverlayListPopup(
                        show = filterMenuOpen,
                        alignment = PopupPositionProvider.Align.Start,
                        onDismissRequest = { filterMenuOpen = false },
                    ) {
                        ListPopupColumn {
                            SwitchPreference(
                                title = stringResource(R.string.process_show_user),
                                checked = ProcessCategory.USER in viewModel.categories,
                                onCheckedChange = { viewModel.toggleCategory(ProcessCategory.USER) },
                            )
                            HorizontalDivider()
                            SwitchPreference(
                                title = stringResource(R.string.process_show_system),
                                checked = ProcessCategory.SYSTEM in viewModel.categories,
                                onCheckedChange = { viewModel.toggleCategory(ProcessCategory.SYSTEM) },
                            )
                            HorizontalDivider()
                            SwitchPreference(
                                title = stringResource(R.string.process_show_linux),
                                checked = ProcessCategory.LINUX in viewModel.categories,
                                onCheckedChange = { viewModel.toggleCategory(ProcessCategory.LINUX) },
                            )
                        }
                    }
                },
                // 搜索栏作为顶栏的 bottomContent，随大标题一起折叠
                bottomContent = {
                    InputField(
                        query = query,
                        onQueryChange = { query = it },
                        onSearch = { query = it },
                        expanded = searchExpanded,
                        onExpandedChange = { searchExpanded = it },
                        label = stringResource(R.string.process_search),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(top = searchBarTopPadding, bottom = 6.dp),
                    )
                },
            )
        },
    ) { paddingValues ->
        val statusText = if (!viewModel.hasSnapshot) {
            stringResource(R.string.process_detecting)
        } else {
            val sourceLabel = stringResource(when (snapshot.source) {
                DataSource.NORMAL -> R.string.process_source_normal
                DataSource.ROOT -> R.string.process_source_root
                DataSource.SHIZUKU -> R.string.process_source_shizuku
            })
            val degraded = when {
                viewModel.mode == ProcessMode.ROOT && snapshot.source != DataSource.ROOT ->
                    stringResource(R.string.process_fallback_root)
                viewModel.mode == ProcessMode.SHIZUKU && snapshot.source != DataSource.SHIZUKU ->
                    stringResource(R.string.process_fallback_shizuku)
                else -> null
            }
            listOfNotNull(
                pluralStringResource(R.plurals.process_group_count, groups.size, groups.size),
                sourceLabel,
                degraded,
                if (viewModel.developerMode) {
                    stringResource(R.string.process_fetch_time, snapshot.fetchMs / 1000.0)
                } else null,
                if (viewModel.developerMode && snapshot.rootMs > 0) {
                    stringResource(R.string.process_script_time, snapshot.rootMs / 1000.0)
                } else null,
            ).joinToString(" · ")
        }

        val listTopPadding = paddingValues.calculateTopPadding() + 6.dp
        // 与 SukiSU-Nova 一致：PullToRefresh 铺满整屏，contentPadding.top 把刷新指示器
        // 放到顶栏下方；列表再用同样的 top padding，卡片就能从顶栏底下滚过并被虚化
        PullToRefresh(
            isRefreshing = viewModel.isRefreshing,
            pullToRefreshState = rememberPullToRefreshState(),
            onRefresh = { viewModel.refresh() },
            refreshTexts = listOf(
                stringResource(R.string.process_pull_refresh),
                stringResource(R.string.process_release_refresh),
                stringResource(R.string.process_refreshing),
                stringResource(R.string.process_refreshed),
            ),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = listTopPadding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(topBarBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        top = listTopPadding,
                        bottom = bottomPadding,
                    ),
                ) {
                    // 状态文本作为列表第一项，跟列表一起滚动，不固定在顶栏下
                    item(key = "status") {
                        SmallTitle(text = statusText)
                    }
                    if (groups.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                Modifier.fillParentMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(R.string.process_empty), color = MiuixTheme.colorScheme.onSurfaceSecondary)
                            }
                        }
                    } else {
                        items(groups, key = { "g:${it.key}" }) { group ->
                            ProcessGroupCard(
                                group = group,
                                isExpanded = group.key in expanded,
                                onToggle = {
                                    expanded = if (group.key in expanded) {
                                        expanded - group.key
                                    } else {
                                        expanded + group.key
                                    }
                                },
                                onOpenProcess = onOpenProcess,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessGroupCard(
    group: ProcessGroup,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onOpenProcess: (ProcessInfo) -> Unit,
) {
    val context = LocalContext.current
    // 不要 remember：图标是异步加载的，直接读缓存才能订阅到加载完成后的更新
    val iconBitmap = AppIconCache.get(context, group.packageName)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        // 分组标题：MIUIX 的 ArrowPreference（图标 + 应用名 + 进程数/内存/CPU + 箭头）
        val hasCpu = group.processes.any { it.cpuPercent != null }
        ArrowPreference(
            title = group.displayName,
            summary = listOfNotNull(
                pluralStringResource(R.plurals.process_count, group.processes.size, group.processes.size),
                formatProcessMemory(group.totalMem),
                if (hasCpu) formatProcessPercent(group.totalCpu) else null,
            ).joinToString(" · "),
            startAction = if (iconBitmap != null) {
                {
                    // 44dp = 36dp 图标 + 8dp 补白：左侧 16dp 边距与图标→文字 16dp 间距对称
                    Row(
                        modifier = Modifier.width(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            bitmap = iconBitmap,
                            contentDescription = null,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(9.dp)),
                        )
                    }
                }
            } else {
                null
            },
            onClick = onToggle,
        )
        if (isExpanded) {
            group.processes.forEach { info ->
                HorizontalDivider()
                // 子进程行：同应用的小图标（28dp），在父图标的 36dp 区域内居中
                ArrowPreference(
                    title = info.name,
                    summary = "${formatProcessMemory(info.memKb)} · " +
                        (info.cpuPercent?.let { formatProcessPercent(it) }
                            ?: stringResource(R.string.process_cpu_unavailable)),
                    startAction = if (iconBitmap != null) {
                        {
                            Row(
                                modifier = Modifier.width(44.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.width(36.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        bitmap = iconBitmap,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(7.dp)),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                    insideMargin = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
                    onClick = { onOpenProcess(info) },
                )
            }
        }
    }
}

private fun buildTree(processes: List<ProcessInfo>, sortOrder: SortOrder): List<ProcessGroup> {
    val map = LinkedHashMap<String, MutableList<ProcessInfo>>()
    for (p in processes) {
        val key = p.packageName ?: "@pid:${p.pid}"
        map.getOrPut(key) { mutableListOf() }.add(p)
    }
    return map.map { (key, list) ->
        val first = list.first()
        ProcessGroup(
            key = key,
            packageName = first.packageName,
            displayName = first.appName ?: first.packageName ?: first.name,
            isSystem = first.isSystem,
            processes = sortProcesses(list, sortOrder),
            totalMem = list.sumOf { it.memKb },
            totalCpu = list.sumOf { (it.cpuPercent ?: 0f).toDouble() }.toFloat(),
        )
    }.sortedWith(groupComparator(sortOrder))
}

private fun sortProcesses(list: List<ProcessInfo>, sortOrder: SortOrder): List<ProcessInfo> =
    when (sortOrder) {
        SortOrder.RAM -> list.sortedByDescending { it.memKb }
        SortOrder.CPU -> list.sortedByDescending { it.cpuPercent ?: 0f }
        SortOrder.NAME -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

/** 名称排序按「应用名称」（displayName）排，不是按进程名。 */
private fun groupComparator(sortOrder: SortOrder): Comparator<ProcessGroup> = when (sortOrder) {
    SortOrder.RAM -> compareByDescending { it.totalMem }
    SortOrder.CPU -> compareByDescending { it.totalCpu }
    SortOrder.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
}

@Composable
internal fun formatProcessMemory(kb: Long): String = when {
    kb >= 1024 * 1024 -> stringResource(R.string.process_memory_gb, kb / 1024.0 / 1024.0)
    kb >= 1024 -> stringResource(R.string.process_memory_mb, kb / 1024.0)
    else -> stringResource(R.string.process_memory_kb, kb)
}

@Composable
internal fun formatProcessPercent(value: Float): String = stringResource(R.string.process_percent, value)

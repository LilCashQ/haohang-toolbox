package com.liyue.mctoolbox.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun ids(raw: String?): List<String> =
    raw?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

/**
 * 工具页：吸顶的搜索与分类 → 置顶区 → 按分类分组的双列工具格。
 * 长按任意工具格切换置顶，置顶项同时出现在启动页的常用工具里。
 */
@Composable
fun HomeScreen(
    onOpenTool: (ToolEntry) -> Unit,
    modifier: Modifier = Modifier,
    recentToolIds: String? = null,
    frequentToolIds: String? = null,
    pinnedIds: String? = null,
    onTogglePin: (String) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<ToolCategory?>(null) }

    val pinned = remember(pinnedIds) { ToolCatalog.byIds(ids(pinnedIds)) }
    val filtering = query.isNotBlank() || category != null
    val visible = remember(query, category) {
        val q = query.trim()
        ToolCatalog.all.filter { tool ->
            (category == null || tool.category == category) &&
                (q.isEmpty() ||
                    tool.title.contains(q, true) ||
                    tool.subtitle.contains(q, true))
        }
    }
    val sections = remember(visible, filtering, pinned) {
        if (filtering) {
            listOf("搜索结果" to visible)
        } else {
            // 置顶项只在「置顶」区出现一次，分类里不再重复
            val pinnedSet = pinned.map { it.id }.toSet()
            ToolCatalog.grouped
                .map { (cat, items) -> cat.label to items.filter { it.id !in pinnedSet } }
                .filter { it.second.isNotEmpty() }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .fillMaxSize()
            .hxPage(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "工具箱",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Hx.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    HxTag("${ToolCatalog.all.count { it.available }} 个可用", color = Hx.Accent)
                }
                Spacer(Modifier.height(10.dp))
                HxSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索工具：种子、ID、命令…",
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HxChip(
                        label = "全部",
                        selected = category == null,
                        onClick = { category = null },
                    )
                    ToolCategory.entries.forEach { cat ->
                        HxChip(
                            label = cat.label,
                            selected = category == cat,
                            onClick = { category = if (category == cat) null else cat },
                        )
                    }
                }
            }
        }

        if (!filtering && pinned.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                HxSectionHeader(title = "置顶", trailing = "长按取消")
            }
            items(pinned, key = { "pin-${it.id}" }) { tool ->
                HxToolTile(
                    title = tool.title,
                    subtitle = tool.subtitle,
                    iconRes = PixelIcons.tool(tool.id),
                    pinned = true,
                    onClick = { onOpenTool(tool) },
                    onLongClick = { onTogglePin(tool.id) },
                )
            }
        }

        sections.forEach { (label, tools) ->
            if (tools.isEmpty()) return@forEach
            item(span = { GridItemSpan(2) }, key = "head-$label") {
                HxSectionHeader(
                    title = label,
                    trailing = if (filtering) "${tools.size} 项" else null,
                )
            }
            items(tools, key = { "$label-${it.id}" }) { tool ->
                HxToolTile(
                    title = tool.title,
                    subtitle = tool.subtitle,
                    iconRes = PixelIcons.tool(tool.id),
                    available = tool.available,
                    pinned = pinned.any { it.id == tool.id },
                    onClick = { onOpenTool(tool) },
                    onLongClick = { onTogglePin(tool.id) },
                )
            }
        }

        if (visible.isEmpty()) {
            item(span = { GridItemSpan(2) }) {
                HxPanel(contentPadding = PaddingValues(18.dp)) {
                    Text(
                        text = "没有匹配「$query」的工具",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Hx.Ink2,
                    )
                    Spacer(Modifier.height(12.dp))
                    HxButton(
                        text = "清空搜索",
                        onClick = {
                            query = ""
                            category = null
                        },
                        tone = HxTone.Stone,
                        height = 42.dp,
                    )
                }
            }
        }

        item(span = { GridItemSpan(2) }) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "长按工具格可以置顶 · 置顶项会出现在启动页",
                    style = MaterialTheme.typography.labelSmall,
                    color = Hx.Ink3,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

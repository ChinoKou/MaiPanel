package io.github.chinokou.maipanel.feature.apps.memory.ui.explore

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.list.MaiPaginationBar
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.data.MemoryConstants
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryImageAsset
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryNavigationTarget
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryTimelineEvent
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryExploreUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryChatStreamExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatByteSize
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTimelineCategoryLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timelineClockFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
private val timelineDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("M月d日")

/**
 * 二级专页：记忆动态（连续时间流）。
 * 顶部采用与推理记录一致的可折叠聊天流选择器；时间范围、事件分类与条数收进右上角筛选浮层；
 * 主体按自然日分段，以贯通的竖向时间轴轨道、彩色节点圆点与结构化变更行呈现记忆演化过程。
 */
@Composable
internal fun MemoryTimelineScreen(
    state: MemoryExploreUiState,
    onSelectChat: (String) -> Unit,
    onOpenEvent: (MemoryTimelineEvent?) -> Unit,
    onNavigate: (MemoryNavigationTarget) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRefreshing = state.timelineContent is ContentState.Loading
    val rangeLabel =
        when (state.timelineQuickRange) {
            "24h" -> "近 24 小时"
            "7d" -> "近 7 天"
            "30d" -> "近 30 天"
            else -> "全部时间"
        }
    val categorySummary =
        if (state.timelineCategoryFilter == "all") {
            "全部分类"
        } else {
            formatTimelineCategoryLabel(state.timelineCategoryFilter)
        }

    MaiPullToRefresh(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item(key = "tl_chat_selector") {
                MemoryChatStreamExpandableSelector(
                    chatTargets = state.chatTargets,
                    selectedChatId = state.selectedTimelineChatId,
                    onSelectChat = onSelectChat,
                    stateKey = "mem_timeline_chat_selector",
                    emptyOptionLabel = "自动选择活跃聊天",
                    emptyOptionDescription = "由后端自动定位最近活跃的群聊或私聊",
                    subtitleSuffix = "$rangeLabel · $categorySummary",
                    allowManualInput = false,
                    modifier = Modifier.padding(bottom = 14.dp),
                )
            }

            when (val content = state.timelineContent) {
                is ContentState.Loading -> {
                    item(key = "tl_loading") { MaiLoadingState(description = "正在加载记忆动态时间流…") }
                }

                is ContentState.Failed -> {
                    item(key = "tl_failed") { MemoryErrorState(error = content.error, onRetry = onRefresh) }
                }

                is ContentState.Empty -> {
                    item(key = "tl_empty") {
                        MaiEmptyState(title = "暂无时间流动态", description = "当前聊天与时间范围内没有记忆变更记录。")
                    }
                }

                is ContentState.Content -> {
                    val items = content.value.items
                    if (items.isEmpty()) {
                        item(key = "tl_no_items") {
                            MaiEmptyState(title = "暂无记忆动态", description = "可点击右上角筛选扩大时间范围或切换事件分类。")
                        }
                    } else {
                        val groupedDays = groupTimelineByDay(items)
                        groupedDays.forEach { dayGroup ->
                            item(key = "day_header_${dayGroup.dayKey}") {
                                TimelineDayHeader(
                                    label = dayGroup.dayLabel,
                                    count = dayGroup.events.size,
                                )
                            }
                            dayGroup.events.forEachIndexed { index, event ->
                                val key =
                                    event.eventId.ifBlank {
                                        "${dayGroup.dayKey}_${index}_${event.eventType}_${event.occurredAtMillis}_${event.keyId}"
                                    }
                                item(key = key) {
                                    TimelineStreamNodeRow(
                                        event = event,
                                        isFirstInDay = index == 0,
                                        isLastInDay = index == dayGroup.events.lastIndex,
                                        onClick = { onOpenEvent(event) },
                                    )
                                }
                            }
                            item(key = "day_spacer_${dayGroup.dayKey}") {
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = state.selectedTimelineEvent
    if (selected != null) {
        val diffLines = remember(selected.summary) { parseTimelineDiffLines(selected.summary) }
        MaiEditorSheet(
            visible = true,
            title = selected.title.ifBlank { formatTimelineCategoryLabel(selected.eventType) },
            onDismiss = { onOpenEvent(null) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiTag(
                        text = formatTimelineCategoryLabel(selected.category.ifBlank { selected.eventType }),
                        tone = timelineCategoryTagTone(selected.category),
                    )
                    MaiText(
                        text = formatMemoryTime(selected.occurredAtMillis),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
                if (diffLines.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        diffLines.forEach { line ->
                            TimelineChangeLine(line = line, maxLines = 4)
                        }
                    }
                } else if (selected.summary.isNotBlank()) {
                    MaiText(text = selected.summary, role = MaiTextRole.Body)
                }
                val readableSource = formatTimelineSourceLabel(selected.source)
                if (readableSource.isNotBlank()) {
                    MaiText(text = "触发来源：$readableSource", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                if (selected.attribution.isNotBlank()) {
                    MaiText(text = "归属：${selected.attribution}", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                }
                selected.jumpTarget?.let { target ->
                    MaiButton(
                        text = "前往对应对象",
                        onClick = {
                            onOpenEvent(null)
                            onNavigate(target)
                        },
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                MaiJsonView(document = selected.metadataDocument, title = "事件元数据")
            }
        }
    }
}

private data class TimelineDayGroup(
    val dayKey: String,
    val dayLabel: String,
    val events: List<MemoryTimelineEvent>,
)

private fun groupTimelineByDay(events: List<MemoryTimelineEvent>): List<TimelineDayGroup> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val yesterday = today.minusDays(1)
    val buckets = LinkedHashMap<String, Pair<String, MutableList<MemoryTimelineEvent>>>()

    events.forEach { ev ->
        val millis = ev.occurredAtMillis
        val (key, label) =
            if (millis == null || millis <= 0L) {
                "unknown" to "较早记录"
            } else {
                val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
                val text =
                    when (date) {
                        today -> {
                            "今天 · ${timelineDateFormatter.format(date)}"
                        }

                        yesterday -> {
                            "昨天 · ${timelineDateFormatter.format(date)}"
                        }

                        else -> {
                            if (date.year ==
                                today.year
                            ) {
                                timelineDateFormatter.format(date)
                            } else {
                                "${date.year}年${timelineDateFormatter.format(date)}"
                            }
                        }
                    }
                date.toString() to text
            }
        val bucket = buckets.getOrPut(key) { label to mutableListOf() }
        bucket.second.add(ev)
    }

    return buckets.entries.map { (k, pair) ->
        TimelineDayGroup(dayKey = k, dayLabel = pair.first, events = pair.second)
    }
}

@Composable
private fun TimelineDayHeader(
    label: String,
    count: Int,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken)
                    .border(1.dp, MaiColor.border, MaiShape.field)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            MaiText(
                text = label,
                role = MaiTextRole.Label,
                tone = MaiTextTone.Content,
            )
        }
        MaiDivider(modifier = Modifier.weight(1f))
        MaiText(
            text = "$count 条动态",
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun TimelineStreamNodeRow(
    event: MemoryTimelineEvent,
    isFirstInDay: Boolean,
    isLastInDay: Boolean,
    onClick: () -> Unit,
) {
    val nodeColor = timelineRailColor(event.category)
    val trackColor = MaiColor.border
    val clockText =
        remember(event.occurredAtMillis) {
            val ms = event.occurredAtMillis
            if (ms == null || ms <= 0L) "—" else timelineClockFormatter.format(Instant.ofEpochMilli(ms))
        }
    val diffLines = remember(event.summary) { parseTimelineDiffLines(event.summary) }
    val readableSource = remember(event.source) { formatTimelineSourceLabel(event.source) }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
    ) {
        // 左侧连续竖向时间轴轨道 + 彩色时间点
        Canvas(
            modifier =
                Modifier
                    .width(24.dp)
                    .fillMaxHeight(),
        ) {
            val centerX = size.width / 2f
            val dotY = 14.dp.toPx()
            val strokePx = 2.dp.toPx()
            if (!isFirstInDay) {
                drawLine(
                    color = trackColor,
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, dotY - 6.dp.toPx()),
                    strokeWidth = strokePx,
                )
            }
            if (!isLastInDay) {
                drawLine(
                    color = trackColor,
                    start = Offset(centerX, dotY + 6.dp.toPx()),
                    end = Offset(centerX, size.height),
                    strokeWidth = strokePx,
                )
            }
            drawCircle(
                color = nodeColor.copy(alpha = 0.22f),
                radius = 7.dp.toPx(),
                center = Offset(centerX, dotY),
            )
            drawCircle(
                color = nodeColor,
                radius = 3.8.dp.toPx(),
                center = Offset(centerX, dotY),
            )
        }

        // 右侧时间流节点内容：时间刻 + 轻量卡片
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(bottom = if (isLastInDay) 2.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiText(
                    text = clockText,
                    role = MaiTextRole.Number,
                    tone = MaiTextTone.Secondary,
                )
                MaiTag(
                    text = formatTimelineCategoryLabel(event.category.ifBlank { event.eventType }),
                    tone = timelineCategoryTagTone(event.category),
                )
                if (event.objectCount > 1) {
                    MaiTag(text = "${event.objectCount} 项", tone = MaiTagTone.Muted)
                }
                Spacer(modifier = Modifier.weight(1f))
                if (readableSource.isNotBlank()) {
                    MaiText(
                        text = readableSource,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            MaiCard(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                contentSpacing = 5.dp,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
            ) {
                MaiText(
                    text = event.title.ifBlank { formatTimelineCategoryLabel(event.eventType) },
                    role = MaiTextRole.Subtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (diffLines.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        diffLines.take(3).forEach { line ->
                            TimelineChangeLine(line = line, maxLines = 2)
                        }
                        if (diffLines.size > 3) {
                            MaiText(
                                text = "还有 ${diffLines.size - 3} 项变更，轻触查看全部",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }
                    }
                } else if (event.summary.isNotBlank()) {
                    MaiText(
                        text = event.summary,
                        role = MaiTextRole.Body,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private enum class TimelineDiffKind { Add, Remove, Neutral }

private data class TimelineDiffLine(
    val kind: TimelineDiffKind,
    val content: String,
)

private fun parseTimelineDiffLines(summary: String): List<TimelineDiffLine> {
    if (summary.isBlank()) return emptyList()
    val parts =
        summary
            .split(';', '；', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()
    return parts.map { raw ->
        when {
            raw.startsWith("新增:") || raw.startsWith("新增：") -> {
                TimelineDiffLine(TimelineDiffKind.Add, raw.drop(3).trim())
            }

            raw.startsWith("移除:") || raw.startsWith("移除：") || raw.startsWith("删除:") || raw.startsWith("删除：") -> {
                TimelineDiffLine(TimelineDiffKind.Remove, raw.drop(3).trim())
            }

            else -> {
                TimelineDiffLine(TimelineDiffKind.Neutral, raw)
            }
        }
    }
}

@Composable
private fun TimelineChangeLine(
    line: TimelineDiffLine,
    maxLines: Int,
) {
    val (prefix, prefixTone) =
        when (line.kind) {
            TimelineDiffKind.Add -> "+" to MaiTextTone.SuccessText
            TimelineDiffKind.Remove -> "−" to MaiTextTone.DangerText
            TimelineDiffKind.Neutral -> "•" to MaiTextTone.Secondary
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        MaiText(text = prefix, role = MaiTextRole.Label, tone = prefixTone)
        MaiText(
            text = line.content,
            role = MaiTextRole.Body,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 记忆动态筛选浮层（参照麦麦日志筛选弹窗）：
 * 聊天流已前置到列表顶部可折叠选择器，此浮层聚焦时间范围、事件分类与加载条数，并提供一键重置。
 */
@Composable
internal fun MemoryTimelineFilterSheet(
    visible: Boolean,
    state: MemoryExploreUiState,
    onDismiss: () -> Unit,
    onSelectRange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPageSize: (Int) -> Unit,
) {
    val hasActiveFilters =
        state.timelineQuickRange != "7d" ||
            state.timelineCategoryFilter != "all" ||
            state.timelinePageSize != 30
    val rangeOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "24h", label = "最近 24 小时"),
                MaiChoiceOption(id = "7d", label = "最近 7 天"),
                MaiChoiceOption(id = "30d", label = "最近 30 天"),
                MaiChoiceOption(id = "all", label = "全部时间"),
            )
        }
    val categoryOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "all", label = "全部分类"),
                MaiChoiceOption(id = "paragraph", label = "文本段"),
                MaiChoiceOption(id = "episode", label = "情景记忆"),
                MaiChoiceOption(id = "profile", label = "人物画像"),
                MaiChoiceOption(id = "feedback", label = "反馈纠错"),
                MaiChoiceOption(id = "delete", label = "删除与恢复"),
                MaiChoiceOption(id = "maintenance", label = "状态维护"),
            )
        }
    val pageSizeOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "30", label = "30 条 / 次"),
                MaiChoiceOption(id = "100", label = "100 条 / 次"),
            )
        }

    MaiEditorSheet(
        visible = visible,
        title = "时间流筛选",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MaiCard(
                title = "时间与事件分类",
                accentColor = MaiColor.accent,
                headerTrailing = {
                    if (hasActiveFilters) {
                        MaiButton(
                            text = "重置",
                            onClick = {
                                onSelectRange("7d")
                                onSelectCategory("all")
                                onSelectPageSize(30)
                            },
                            style = MaiButtonStyle.Text,
                            size = MaiButtonSize.Small,
                        )
                    }
                },
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 10.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MemoryCollapsibleChoiceSelector(
                    title = "时间范围",
                    options = rangeOptions,
                    selectedId = state.timelineQuickRange,
                    onSelect = onSelectRange,
                    stateKey = "mem_tl_range",
                    modified = state.timelineQuickRange != "7d",
                )
                MemoryCollapsibleChoiceSelector(
                    title = "事件分类",
                    options = categoryOptions,
                    selectedId = state.timelineCategoryFilter,
                    onSelect = onSelectCategory,
                    stateKey = "mem_tl_cat",
                    modified = state.timelineCategoryFilter != "all",
                )
                MemoryCollapsibleChoiceSelector(
                    title = "单次加载条数",
                    options = pageSizeOptions,
                    selectedId = state.timelinePageSize.toString(),
                    onSelect = { id -> id.toIntOrNull()?.let(onSelectPageSize) },
                    stateKey = "mem_tl_size",
                    modified = state.timelinePageSize != 30,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun timelineRailColor(category: String): Color =
    when (category.lowercase()) {
        "delete" -> MaiColor.danger
        "feedback" -> MaiColor.warning
        "profile" -> MaiColor.accent
        "episode" -> MaiColor.info
        else -> MaiColor.contentSecondary
    }

private fun timelineCategoryTagTone(category: String): MaiTagTone =
    when (category.lowercase()) {
        "delete" -> MaiTagTone.Status(MaiStatus.Danger)
        "feedback" -> MaiTagTone.Status(MaiStatus.Warning)
        "profile" -> MaiTagTone.Accent
        "episode" -> MaiTagTone.Status(MaiStatus.Info)
        else -> MaiTagTone.Neutral
    }

/**
 * 二级专页：图片记忆画廊。
 * 聊天筛选收进筛选浮层、维护入口放至顶栏，底部接入标准 `MaiPaginationBar`。
 */
@Composable
internal fun MemoryImagesScreen(
    state: MemoryExploreUiState,
    onOpenDetail: (String) -> Unit,
    onLoadOffset: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRefreshing = state.imagesContent is ContentState.Loading
    val pageSize = MemoryConstants.DEFAULT_IMAGE_PAGE_SIZE
    val currentPage = (state.imageOffset / pageSize) + 1
    val totalCount =
        (state.imagesContent as? ContentState.Content)?.value?.statusSummary?.assetCount
            ?: state.imageStatus?.assetCount
            ?: 0
    val totalPages = ((totalCount + pageSize - 1) / pageSize).coerceAtLeast(1)

    Column(modifier = modifier.fillMaxSize()) {
        MaiPullToRefresh(
            isRefreshing = isRefreshing,
            onRefresh = { onLoadOffset(state.imageOffset) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.imageStatus?.let { st ->
                    item(key = "img_status_metrics") {
                        MaiScreenMetricRow(
                            metrics =
                                listOf(
                                    MaiScreenMetric(label = "图片资产", value = st.assetCount.toString()),
                                    MaiScreenMetric(label = "已索引", value = st.readyVectorCount.toString()),
                                    MaiScreenMetric(label = "认知说明", value = st.observationCount.toString()),
                                    MaiScreenMetric(label = "存储占用", value = formatByteSize(st.storageBytes)),
                                ),
                        )
                    }
                }

                when (val content = state.imagesContent) {
                    is ContentState.Loading -> {
                        item(key = "img_loading") { MaiLoadingState(description = "正在加载图片记忆…") }
                    }

                    is ContentState.Failed -> {
                        item(key = "img_failed") { MemoryErrorState(error = content.error, onRetry = { onLoadOffset(state.imageOffset) }) }
                    }

                    is ContentState.Empty -> {
                        item(key = "img_empty") {
                            MaiEmptyState(title = "暂无图片记忆", description = "尚未记录可见图片资产。")
                        }
                    }

                    is ContentState.Content -> {
                        val assets = content.value.items
                        if (assets.isEmpty()) {
                            item(key = "img_no_match") {
                                MaiEmptyState(title = "当前筛选无图片", description = "尝试切换聊天筛选或执行历史消息图片回填。")
                            }
                        } else {
                            val rows = assets.chunked(2)
                            items(rows.size, key = { idx -> rows[idx].joinToString("_") { it.assetId } }) { idx ->
                                val rowAssets = rows[idx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowAssets.forEach { asset ->
                                        ImageAssetGridCard(
                                            asset = asset,
                                            onClick = { onOpenDetail(asset.assetId) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (rowAssets.size == 1) {
                                        Box(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (totalCount > 0) {
            MaiPaginationBar(
                page = currentPage,
                totalPages = totalPages,
                onGoToPage = { targetPage ->
                    onLoadOffset(((targetPage - 1).coerceAtLeast(0)) * pageSize)
                },
                totalItems = totalCount,
            )
        }
    }
}

/** 图片记忆聊天筛选浮层（完整展示所有聊天流）。 */
@Composable
internal fun MemoryImagesFilterSheet(
    visible: Boolean,
    state: MemoryExploreUiState,
    onDismiss: () -> Unit,
    onSelectChat: (String) -> Unit,
) {
    val chatOptions =
        remember(state.imageChats) {
            buildList {
                add(MaiChoiceOption(id = "", label = "全部聊天"))
                state.imageChats.forEach { chat ->
                    add(
                        MaiChoiceOption(
                            id = chat.chatId,
                            label = chat.chatName.ifBlank { chat.chatId },
                            badge = chat.assetCount.toString(),
                        ),
                    )
                }
            }
        }
    MaiEditorSheet(
        visible = visible,
        title = "图片记忆筛选",
        onDismiss = onDismiss,
    ) {
        MaiCard(
            title = "按聊天筛选",
            accentColor = MaiColor.accent,
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            MemoryCollapsibleChoiceSelector(
                title = "聊天范围",
                options = chatOptions,
                selectedId = state.selectedImageChatId,
                onSelect = onSelectChat,
                stateKey = "mem_img_chat",
                modified = state.selectedImageChatId.isNotBlank(),
            )
        }
    }
}

@Composable
private fun ImageAssetGridCard(
    asset: MemoryImageAsset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCard(
        contentPadding = PaddingValues(6.dp),
        contentSpacing = 6.dp,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken),
        ) {
            MaiMediaThumbnail(
                source = MediaSource.SessionPath(path = asset.contentPath),
                contentDescription = "图片记忆",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val sizeText =
                if (asset.width > 0 && asset.height > 0) "${asset.width}×${asset.height}" else "未知尺寸"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MaiText(
                    text = sizeText,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
                MaiText(
                    text = "×${asset.occurrenceCount}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                )
            }
            MaiText(
                text = formatMemoryTime(asset.latestOccurrenceAtMillis ?: asset.createdAtMillis),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatTimelineSourceLabel(raw: String): String {
    val clean = raw.trim()
    if (clean.isBlank()) return ""
    return when {
        clean.contains("refresh_person_profile", ignoreCase = true) -> "自动刷新人物画像"
        clean.contains("chat_summary", ignoreCase = true) -> "群聊摘要归纳"
        clean.contains("person_fact", ignoreCase = true) -> "人物事实写入"
        clean.contains("episode", ignoreCase = true) -> "情景故事归纳"
        clean.contains("correction", ignoreCase = true) -> "纠错计划执行"
        clean.contains("import", ignoreCase = true) -> "外部记忆导入"
        clean.contains("delete", ignoreCase = true) -> "删除与恢复"
        else -> ""
    }
}

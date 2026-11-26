package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 紧凑状态矩阵中的单个开关或能力单元格条目。
 *
 * @property label 能力名称。
 * @property statusText 当前状态短语，作为颜色之外的文字表达。
 * @property status 语义状态。
 * @property onClick 单格点击回调；为空时可由外层容器统一响应点击。
 */
public data class MaiStatusCellItem(
    public val label: String,
    public val statusText: String,
    public val status: MaiStatus,
    public val onClick: (() -> Unit)? = null,
)

/**
 * 紧凑横向指标条中的单个分栏指标条目。
 *
 * @property label 指标名称。
 * @property value 指标数值或状态短语。
 * @property caption 辅助说明，可为空。
 * @property accentColor 数值覆写颜色，为空时使用默认前景色。
 * @property onClick 单栏点击回调，可为空。
 */
public data class MaiCompactMetricItem(
    public val label: String,
    public val value: String,
    public val caption: String? = null,
    public val accentColor: Color? = null,
    public val onClick: (() -> Unit)? = null,
)

/** 按指定列数把列表切分为矩阵行；列数至少为 1。 */
public fun <T> chunkSummaryGridRows(
    items: List<T>,
    columns: Int,
): List<List<T>> {
    require(columns > 0) { "网格列数必须大于 0" }
    return items.chunked(columns)
}

/**
 * 卡片内部的紧凑摘要导航行，用于概览与分区模块内展示关键设定并直达目标区块。
 *
 * 可点击时保证 48dp 最小触摸高度与合并无障碍语义；多条相邻行之间可用 [MaiDivider] 分隔。
 *
 * @param label 左侧主名称。
 * @param value 右侧状态或摘要读数。
 * @param modifier 修饰符。
 * @param subtitle 主名称下方的补充说明，可为空。
 * @param leadingStatus 左侧前置状态圆点，为空时不绘制。
 * @param valueTone 右侧文字色调覆写，为空时随 [leadingStatus] 或次要色调显示。
 * @param monospacedValue 为 true 时以等宽正文字号展示数字读数，便于列间对齐。
 * @param onClick 点击回调；为空时不显示指向箭头与点击态。
 */
@Composable
public fun MaiSummaryRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingStatus: MaiStatus? = null,
    valueTone: MaiTextTone? = null,
    monospacedValue: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val interactive: Boolean = onClick != null
    val rowModifier: Modifier =
        if (onClick == null) {
            modifier.fillMaxWidth()
        } else {
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .clickable(role = Role.Button, onClick = onClick)
        }
    val resolvedTone: MaiTextTone =
        valueTone
            ?: leadingStatus?.summaryValueTone()
            ?: MaiTextTone.Secondary

    Row(
        modifier =
            rowModifier
                .semantics(mergeDescendants = interactive) {}
                .padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.inline),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (leadingStatus != null) {
            MaiStatusDot(status = leadingStatus)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
        ) {
            MaiText(
                text = label,
                role = MaiTextRole.Body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                MaiText(
                    text = subtitle,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiText(
                text = value,
                role = if (monospacedValue) MaiTextRole.Number else MaiTextRole.Caption,
                tone = resolvedTone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (interactive) {
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(MaiComponentMetrics.summaryChevronSize),
                )
            }
        }
    }
}

/**
 * 概览与分区仪表盘用的模块卡片：可点击领域标题栏、内置分割线与内容槽。
 *
 * 将领域图标徽章、无障碍标题语义、可点击头部以及尾随状态/计数槽集中封装，避免页面层重复实现触摸目标与分隔线。
 */
@Composable
public fun MaiModuleCard(
    title: String,
    icon: MaiIconRef,
    domain: MaiDomain,
    modifier: Modifier = Modifier,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    onHeaderClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactive: Boolean = onHeaderClick != null
    val headerModifier: Modifier =
        if (onHeaderClick == null) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .clickable(role = Role.Button, onClick = onHeaderClick)
        }
    MaiCard(modifier = modifier) {
        Row(
            modifier =
                headerModifier
                    .padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.inline / 2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiIconBadge(
                icon = icon,
                size = MaiIconBadgeSize.Small,
                tone = MaiIconBadgeTone.Domain(domain),
            )
            MaiText(
                text = title,
                role = MaiTextRole.Subtitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (headerTrailing != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    content = headerTrailing,
                )
            }
            if (interactive) {
                MaiIcon(
                    ref = MaiIcons.Navigation.forward,
                    contentDescription = null,
                    tint = MaiColor.contentSecondary,
                    modifier = Modifier.size(MaiComponentMetrics.summaryChevronSize),
                )
            }
        }
        Spacer(modifier = Modifier.height(MaiSpacing.inline / 2))
        MaiDivider(engraved = true)
        Spacer(modifier = Modifier.height(MaiSpacing.inline / 2))
        content()
    }
}

/**
 * 下沉式紧凑多列状态矩阵，用于在单张模块卡片内同时呈现多个开关状态而不堆砌外框。
 *
 * 相邻格之间以主题分割线分隔，整体使用低对比度下沉底色与线宽边框；支持可选小标题行，以及整块点击或单格点击。
 *
 * @param items 单元格列表。
 * @param modifier 修饰符。
 * @param title 矩阵上方的小节标题，可为空。
 * @param columns 每行列数，默认为 2。
 * @param onClick 整块（含标题行）点击回调；当单元格自身未提供点击回调时生效。
 */
@Composable
public fun MaiCompactStatusGrid(
    items: List<MaiStatusCellItem>,
    modifier: Modifier = Modifier,
    title: String? = null,
    columns: Int = DEFAULT_STATUS_GRID_COLUMNS,
    onClick: (() -> Unit)? = null,
) {
    if (items.isEmpty()) {
        return
    }
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val dividerColor = MaiColor.divider
    val rows: List<List<MaiStatusCellItem>> = chunkSummaryGridRows(items = items, columns = columns)
    val blockClickable: Boolean = onClick != null && items.none { item -> item.onClick != null }
    val outerModifier: Modifier =
        if (!blockClickable) {
            modifier.fillMaxWidth()
        } else {
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .clickable(role = Role.Button, onClick = requireNotNull(onClick))
                .semantics(mergeDescendants = true) {}
        }

    Column(
        modifier = outerModifier,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        if (!title.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MaiText(
                    text = title,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                if (blockClickable) {
                    MaiIcon(
                        ref = MaiIcons.Navigation.forward,
                        contentDescription = null,
                        tint = MaiColor.contentSecondary,
                        modifier = Modifier.size(MaiComponentMetrics.summaryChevronSize),
                    )
                }
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .background(MaiColor.surfaceSunken)
                    .border(width = lineWidth, color = dividerColor, shape = MaiShape.field),
        ) {
            rows.forEachIndexed { rowIndex, rowItems ->
                if (rowIndex > 0) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(lineWidth)
                                .background(dividerColor),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    rowItems.forEachIndexed { colIndex, item ->
                        if (colIndex > 0) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(lineWidth)
                                        .fillMaxHeight()
                                        .background(dividerColor),
                            )
                        }
                        CompactStatusCell(
                            item = item,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Box(
                            modifier =
                                Modifier
                                    .width(lineWidth)
                                    .fillMaxHeight()
                                    .background(dividerColor),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactStatusCell(
    item: MaiStatusCellItem,
    modifier: Modifier = Modifier,
) {
    val itemClick = item.onClick
    val cellModifier: Modifier =
        if (itemClick == null) {
            modifier
        } else {
            modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .clickable(role = Role.Button, onClick = itemClick)
                .semantics(mergeDescendants = true) {}
        }
    Column(
        modifier = cellModifier.padding(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 3),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiStatusDot(status = item.status)
            MaiText(
                text = item.label,
                role = MaiTextRole.Body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MaiText(
            text = item.statusText,
            role = MaiTextRole.Caption,
            tone = item.status.summaryValueTone(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 下沉式等宽分栏指标条，适合把 2 至 4 个关联数字或快捷入口并排收纳在同一表面内。
 *
 * 每个栏位等分宽度并由垂直分割线隔开，行高随内容紧凑自适应，避免不等高网格留出空白。
 *
 * @param items 分栏条目列表。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiCompactMetricStrip(
    items: List<MaiCompactMetricItem>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        return
    }
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val dividerColor = MaiColor.divider

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(width = lineWidth, color = dividerColor, shape = MaiShape.field),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) {
                Box(
                    modifier =
                        Modifier
                            .width(lineWidth)
                            .fillMaxHeight()
                            .background(dividerColor),
                )
            }
            val itemClick = item.onClick
            val cellModifier: Modifier =
                if (itemClick == null) {
                    Modifier.weight(1f).fillMaxHeight()
                } else {
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
                        .heightIn(min = MaiSize.touchTarget)
                        .clickable(role = Role.Button, onClick = itemClick)
                        .semantics(mergeDescendants = true) {}
                }
            Column(
                modifier = cellModifier.padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.inline),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
            ) {
                MaiText(
                    text = item.label,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MaiColoredText(
                    text = item.value,
                    role = MaiTextRole.Number,
                    color = item.accentColor ?: MaiColor.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.caption.isNullOrBlank()) {
                    MaiText(
                        text = item.caption,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun MaiStatus.summaryValueTone(): MaiTextTone =
    when (this) {
        MaiStatus.Success -> MaiTextTone.SuccessText
        MaiStatus.Warning -> MaiTextTone.WarningText
        MaiStatus.Danger -> MaiTextTone.DangerText
        MaiStatus.Info -> MaiTextTone.InfoText
        MaiStatus.Neutral -> MaiTextTone.Secondary
    }

private const val DEFAULT_STATUS_GRID_COLUMNS: Int = 2

@MaiPreviews
@Composable
private fun MaiSummaryPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiModuleCard(
                title = "记忆与学习",
                icon = MaiIcons.BotSettings.memory,
                domain = MaiDomain.Memory,
                headerTrailing = { MaiTag(text = "3 / 4", tone = MaiTagTone.Domain(MaiDomain.Memory)) },
                onHeaderClick = {},
            ) {
                MaiCompactStatusGrid(
                    title = "记忆开关",
                    items =
                        listOf(
                            MaiStatusCellItem(label = "记忆系统", statusText = "已开启", status = MaiStatus.Success),
                            MaiStatusCellItem(label = "人物画像", statusText = "已关闭", status = MaiStatus.Neutral),
                            MaiStatusCellItem(label = "启发召回", statusText = "已开启", status = MaiStatus.Success),
                            MaiStatusCellItem(label = "图片记忆", statusText = "已开启", status = MaiStatus.Success),
                        ),
                    onClick = {},
                )
                Spacer(modifier = Modifier.height(MaiSpacing.inline))
                MaiSummaryRow(
                    label = "表达学习",
                    subtitle = "全局：使用开 · 学习开",
                    value = "+2 条",
                    monospacedValue = true,
                    onClick = {},
                )
                MaiDivider()
                MaiSummaryRow(
                    label = "表情包",
                    subtitle = "过滤开 · 新发送开 · 上限 200 · 清理开",
                    value = "收集 已开启",
                    leadingStatus = MaiStatus.Success,
                    onClick = {},
                )
            }
            MaiCompactMetricStrip(
                items =
                    listOf(
                        MaiCompactMetricItem(label = "表达共享", value = "2", onClick = {}),
                        MaiCompactMetricItem(label = "黑话共享", value = "1", onClick = {}),
                        MaiCompactMetricItem(label = "记忆共享", value = "0", onClick = {}),
                    ),
            )
        }
    }
}

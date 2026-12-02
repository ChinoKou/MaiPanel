package io.github.chinokou.maipanel.core.ui.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 左侧竖轨内容块：用于聊天思考回合嵌套轮次、推理上下文时间线与子步骤层次缩进。
 *
 * @param railColor 左侧竖轨颜色。
 * @param modifier 修饰符。
 * @param railWidth 竖轨宽度，默认 2dp。
 * @param contentGap 竖轨与右侧内容间距。
 * @param contentSpacing 内部纵向元素间距。
 * @param content 右侧嵌套内容。
 */
@Composable
public fun MaiTimelineRailBlock(
    railColor: Color,
    modifier: Modifier = Modifier,
    railWidth: Dp = 2.dp,
    contentGap: Dp = MaiSpacing.inline,
    contentSpacing: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(contentGap),
    ) {
        Box(
            modifier =
                Modifier
                    .width(railWidth)
                    .fillMaxHeight()
                    .clip(MaiShape.pill)
                    .background(railColor),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(contentSpacing),
            content = content,
        )
    }
}

/**
 * 紧凑折叠展开指示芯片：适用于工具入参、JSON 返回体、推理子块等可按需展开的紧凑触发器。
 *
 * 展开态以强调边框与 [MaiTextTone.AccentText] 标示，收起态为低对比中性边。
 */
@Composable
public fun MaiDisclosureChip(
    label: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String = "",
) {
    Row(
        modifier =
            modifier
                .clip(MaiShape.field)
                .background(if (expanded) MaiColor.accent.copy(alpha = 0.14f) else MaiColor.surfaceSunken)
                .border(
                    width = 1.dp,
                    color = if (expanded) MaiColor.accent else MaiColor.border.copy(alpha = 0.55f),
                    shape = MaiShape.field,
                ).clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (expanded) MaiTextTone.AccentText else MaiTextTone.Secondary,
            maxLines = 1,
        )
        if (badge.isNotBlank()) {
            MaiText(
                text = badge,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
            )
        }
        MaiIcon(
            ref = if (expanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
            contentDescription = null,
            tint = if (expanded) MaiColor.accentText else MaiColor.contentSecondary,
            modifier = Modifier.size(12.dp),
        )
    }
}

/**
 * 列表内「一键全部展开 / 全部折叠」与单项手动切换共存的状态协调器。
 *
 * 每次调用 [expandAll] 或 [collapseAll] 会递增 [epoch] 并写入目标态 [targetExpanded]，
 * 各子项监听 [epoch] 即可同步批量指令而不妨碍之后单独切换某一项。
 */
@Stable
public class MaiBulkExpandState internal constructor(
    initialEpoch: Int = 0,
    initialTargetExpanded: Boolean? = null,
) {
    /** 批量操作递增序号；变化时表示有新的全局展开或折叠指令。 */
    public var epoch: Int by mutableIntStateOf(initialEpoch)
        private set

    /** 最近一次批量指令目标态；尚未发出批量指令时为 `null`。 */
    public var targetExpanded: Boolean? by mutableStateOf(initialTargetExpanded)
        private set

    /** 触发全部展开。 */
    public fun expandAll() {
        targetExpanded = true
        epoch += 1
    }

    /** 触发全部折叠。 */
    public fun collapseAll() {
        targetExpanded = false
        epoch += 1
    }

    /** 在全部展开与全部折叠之间切换。 */
    public fun toggle(currentlyAllExpanded: Boolean) {
        if (currentlyAllExpanded) collapseAll() else expandAll()
    }
}

/** 创建并记住一组绑定 [scopeKey] 的批量展开状态控制器。 */
@Composable
public fun rememberBulkExpandState(scopeKey: String = ""): MaiBulkExpandState = remember(scopeKey) { MaiBulkExpandState() }

/**
 * 可展开长文本块：未超过行数或字符阈值时直接完整渲染；超长时默认截断并在下方显示切换文字链接。
 */
@Composable
public fun MaiExpandableText(
    text: String,
    collapsedMaxLines: Int,
    expandLabel: String,
    collapseLabel: String,
    modifier: Modifier = Modifier,
    collapseCharThreshold: Int = 180,
    role: MaiTextRole = MaiTextRole.Caption,
    tone: MaiTextTone = MaiTextTone.Content,
    stateKey: String = "",
) {
    val needsCollapse: Boolean =
        remember(text, collapsedMaxLines, collapseCharThreshold) {
            isTextExceedingCollapseLimit(
                text = text,
                maxLines = collapsedMaxLines,
                charThreshold = collapseCharThreshold,
            )
        }
    var expanded by rememberSaveable(stateKey, text.hashCode()) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        MaiText(
            text = text,
            role = role,
            tone = tone,
            maxLines = if (!needsCollapse || expanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
        )
        if (needsCollapse) {
            MaiText(
                text = if (expanded) collapseLabel else expandLabel,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.AccentText,
                modifier =
                    Modifier
                        .clip(MaiShape.field)
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .padding(vertical = 2.dp),
            )
        }
    }
}

/**
 * 限流流式标签容器：超过 [collapsedLimit] 项时先展示前若干项，并提供「展开剩余 N 项 / 收起」切换入口。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
public fun <T> MaiOverflowFlowRow(
    items: List<T>,
    collapsedLimit: Int,
    expandLabel: (hiddenCount: Int) -> String,
    collapseLabel: String,
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 4.dp,
    verticalSpacing: Dp = 4.dp,
    stateKey: String = "",
    itemContent: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    val safeLimit: Int = collapsedLimit.coerceAtLeast(1)
    val hiddenCount: Int = (items.size - safeLimit).coerceAtLeast(0)
    val visibleItems: List<T> = if (expanded || hiddenCount == 0) items else items.take(safeLimit)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        ) {
            visibleItems.forEach { item ->
                itemContent(item)
            }
        }
        if (hiddenCount > 0) {
            MaiText(
                text = if (expanded) collapseLabel else expandLabel(hiddenCount),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.AccentText,
                modifier =
                    Modifier
                        .clip(MaiShape.field)
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .padding(vertical = 2.dp),
            )
        }
    }
}

internal fun isTextExceedingCollapseLimit(
    text: String,
    maxLines: Int,
    charThreshold: Int,
): Boolean = text.length > charThreshold || text.count { it == '\n' } >= maxLines

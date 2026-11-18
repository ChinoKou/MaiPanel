package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 列表行：主文字、副文字、前导与尾随槽。
 *
 * 整行可点击时合并语义，读屏软件把一行当作一个节点播报。
 *
 * @param title 主文字。
 * @param modifier 修饰符。
 * @param subtitle 副文字，可为空。
 * @param leading 前导槽。
 * @param trailing 尾随槽。
 * @param onClick 点击回调；为空表示静态行。
 */
@Composable
public fun MaiListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val clickable: Boolean = onClick != null
    // 可点击行把 48dp 触摸目标放在自己的可点击节点上，调用方的标记与尺寸修饰符排在其后；
    // 整行是一次操作，角色按按钮给出（docs/ARCHITECTURE.md §11.4 第 3 条）。
    val rowModifier: Modifier =
        if (onClick == null) {
            modifier
        } else {
            Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .then(modifier)
                .clickable(onClick = onClick, role = Role.Button)
        }
    val tokens = LocalMaiThemeTokens.current
    val dashedDivider: Boolean = tokens.texture != null
    Row(
        modifier =
            rowModifier
                .semantics(mergeDescendants = clickable) {}
                .drawBehind {
                    if (!dashedDivider) {
                        return@drawBehind
                    }
                    val lineWidth: Float = tokens.depth.lineWidth.toPx()
                    val dash: Float = tokens.spacing.inline.toPx()
                    drawLine(
                        color = tokens.color.divider,
                        start = Offset(0f, size.height - lineWidth / 2f),
                        end = Offset(size.width, size.height - lineWidth / 2f),
                        strokeWidth = lineWidth,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2f)),
                    )
                }.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
        }
        Column(modifier = Modifier.weight(1f)) {
            MaiText(text = title, role = MaiTextRole.Body)
            if (subtitle != null) {
                MaiText(text = subtitle, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            trailing()
        }
    }
}

/**
 * 筛选条件。
 *
 * @param id 条件标识。
 * @param label 显示文字。
 */
public data class MaiFilterOption(
    public val id: String,
    public val label: String,
)

/**
 * 筛选栏：筛选条件以可选择键帽芯片表达，当前条件始终可见。
 *
 * 选中项变化时把选中芯片滚动到可见位置。
 *
 * @param options 可选项。
 * @param selectedId 当前条件标识。
 * @param onSelect 选择回调。
 * @param modifier 修饰符。
 * @param contentPadding 列表外边距。
 * @param compact 为 true 时使用紧凑间距与较窄的键帽宽度，适合同栏配合操作按钮展示。
 */
@Composable
public fun MaiFilterBar(
    options: List<MaiFilterOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
    compact: Boolean = false,
) {
    val listState = rememberLazyListState()
    val selectedIndex: Int = options.indexOfFirst { it.id == selectedId }
    LaunchedEffect(selectedId, options) {
        if (selectedIndex >= 0) {
            listState.scrollToItem(selectedIndex)
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(if (compact) MaiSpacing.inline / 2 else MaiSpacing.inline),
    ) {
        items(options.size) { index ->
            val option: MaiFilterOption = options[index]
            MaiFilterKeycap(
                label = option.label,
                selected = option.id == selectedId,
                onSelect = { onSelect(option.id) },
                compact = compact,
            )
        }
    }
}

/**
 * 筛选芯片：方角键帽，选中时顶面为强调色。
 *
 * @param label 显示文字。
 * @param selected 是否选中。
 * @param onSelect 点击回调。
 * @param modifier 修饰符。
 * @param compact 为 true 时收窄水平内边距并去掉强行撑宽到 48dp 的最小尺寸限制。
 */
@Composable
public fun MaiFilterKeycap(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val sizeModifier: Modifier =
        if (compact) {
            modifier.heightIn(min = 32.dp)
        } else {
            modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 32.dp)
        }
    MaiSurfaceStyled(
        kind = MaiSurfaceKind.Keycap,
        modifier =
            sizeModifier.selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Tab,
                onClick = onSelect,
            ),
        interactionSource = interactionSource,
        interactive = true,
        fillColor = if (selected) MaiColor.accent else null,
        sideColor = if (selected) MaiColor.accentSide else null,
        contentPadding =
            if (compact) {
                PaddingValues(horizontal = MaiSpacing.inline, vertical = 4.dp)
            } else {
                PaddingValues(horizontal = MaiSpacing.card, vertical = 4.dp)
            },
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Label,
            tone = if (selected) MaiTextTone.OnAccent else MaiTextTone.Content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@MaiPreviews
@Composable
private fun MaiListRowPreview() {
    MaiPreviewSurface {
        Column {
            MaiListRow(
                title = "实例地址",
                subtitle = "http://192.168.1.2:8000",
                trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
                onClick = {},
            )
            MaiListRow(
                title = "只读行",
                subtitle = "不可点击",
                leading = { MaiIcon(ref = MaiIcons.Status.info, contentDescription = null) },
            )
        }
    }
}

@MaiPreviews
@Composable
private fun MaiFilterBarPreview() {
    val options: List<MaiFilterOption> =
        listOf(
            MaiFilterOption(id = "all", label = "全部"),
            MaiFilterOption(id = "person", label = "人物"),
            MaiFilterOption(id = "jargon", label = "黑话"),
            MaiFilterOption(id = "expression", label = "表达方式"),
            MaiFilterOption(id = "emoji", label = "表情包"),
        )
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiFilterBar(options = options, selectedId = "all", onSelect = {})
            MaiFilterBar(options = options, selectedId = "emoji", onSelect = {})
            MaiFilterBar(options = options, selectedId = null, onSelect = {})
        }
    }
}

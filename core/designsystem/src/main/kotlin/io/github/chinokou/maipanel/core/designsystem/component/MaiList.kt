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
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.material.resolveKeycapFaceTopInset
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * [MaiListRow] 的默认内边距环境值。
 *
 * 为空时自动取当前主题的 `PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem)`；
 * 进入自带水平内边距的 [MaiCard] 时由卡片自动提供水平 `0dp`，使卡片内列表行与卡片标题、分隔线和键值对行保持同一左右边缘。
 */
public val LocalMaiListRowContentPadding: ProvidableCompositionLocal<PaddingValues?> =
    compositionLocalOf { null }

/**
 * 列表行：主文字、副文字、前导与尾随槽。
 *
 * 整行可点击时合并语义，读屏软件把一行当作一个节点播报。行本身不绘制底部分隔线，行间分隔统一由外层列表
 * 或容器通过 [MaiDivider] 控制。
 *
 * @param title 主文字。
 * @param modifier 修饰符。
 * @param subtitle 副文字，可为空。
 * @param leading 前导槽。
 * @param trailing 尾随槽。
 * @param onClick 点击回调；为空表示静态行。
 * @param contentPadding 行内部边距；默认读取 [LocalMaiListRowContentPadding]，为空时取页面与列表项默认间距。
 */
@Composable
public fun MaiListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues =
        LocalMaiListRowContentPadding.current
            ?: PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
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
    Row(
        modifier =
            rowModifier
                .semantics(mergeDescendants = clickable) {}
                .padding(contentPadding),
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
    val tokens = LocalMaiThemeTokens.current
    val topInset: Dp = resolveKeycapFaceTopInset(hasTexture = tokens.texture != null, lineWidth = tokens.depth.lineWidth)
    val horizontalPadding: Dp = if (compact) MaiSpacing.inline else MaiSpacing.card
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
            PaddingValues(
                start = horizontalPadding,
                top = 4.dp + topInset,
                end = horizontalPadding,
                bottom = 4.dp,
            ),
        contentAlignment = Alignment.Center,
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

package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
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
    Row(
        modifier =
            rowModifier
                .semantics(mergeDescendants = clickable) {}
                .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.listItem),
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
 * 筛选栏：筛选条件以可选择芯片表达，当前条件始终可见。
 *
 * 选中项变化时把选中芯片滚动到可见位置。
 *
 * @param options 可选项。
 * @param selectedId 当前条件标识。
 * @param onSelect 选择回调。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiFilterBar(
    options: List<MaiFilterOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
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
        contentPadding = PaddingValues(horizontal = MaiSpacing.page),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        items(options.size) { index ->
            val option: MaiFilterOption = options[index]
            FilterChip(
                selected = option.id == selectedId,
                onClick = { onSelect(option.id) },
                label = { Text(text = option.label) },
            )
        }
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
                trailing = { MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null) },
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

package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 溢出动作菜单：用于顶栏或卡片右上角“更多”动作列表，面板材质、圆角边框与点击外部自动收起。
 *
 * 表单或设置项的枚举选择使用 [MaiInlineSelect]、[MaiChoiceGroup] 或 [MaiSegmentedBar]。
 *
 * @param expanded 是否处于展开状态。
 * @param onDismissRequest 请求关闭菜单的回调。
 * @param modifier 修饰符。
 * @param offset 相对定位锚点的间距位移。
 * @param content 菜单内的子项目列表。
 */
@Composable
public fun MaiDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    if (expanded) {
        val density = LocalDensity.current
        val offsetPx: IntOffset =
            with(density) {
                IntOffset(offset.x.roundToPx(), offset.y.roundToPx())
            }
        Popup(
            alignment = Alignment.TopEnd,
            offset = offsetPx,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
        ) {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                shape = MaiShape.card,
                modifier =
                    modifier
                        .widthIn(min = 220.dp, max = 300.dp)
                        .padding(MaiSpacing.inline),
                contentPadding = PaddingValues(vertical = MaiSpacing.inline / 2),
            ) {
                Column(
                    modifier = Modifier.width(IntrinsicSize.Max),
                    content = content,
                )
            }
        }
    }
}

/**
 * 下拉菜单项：提供图标、标题文本、说明文本与尾部控件插槽。
 *
 * @param text 菜单项主标题。
 * @param onClick 点击事件回调。
 * @param modifier 修饰符。
 * @param icon 左侧展示的图标。
 * @param secondaryText 辅助说明文本。
 * @param trailing 尾部组件。
 * @param enabled 是否允许交互。
 */
@Composable
public fun MaiDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: MaiIconRef? = null,
    secondaryText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (enabled) MaiColor.content else MaiColor.contentDisabled,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MaiText(
                text = text,
                role = MaiTextRole.Body,
                tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
            )
            if (!secondaryText.isNullOrBlank()) {
                MaiText(
                    text = secondaryText,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            trailing()
        }
    }
}

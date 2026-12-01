package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/** 分段切换条选项。 */
public data class MaiSegmentItem(
    public val id: String,
    public val label: String,
    public val testTag: String? = null,
)

/**
 * 分段切换条：凹槽轨道承载等宽标签页，选中项以高亮面板突出显示。
 */
@Composable
public fun MaiSegmentedBar(
    items: List<MaiSegmentItem>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(MaiColor.surfaceSunken)
                .border(width = lineWidth, color = MaiColor.border.copy(alpha = 0.5f), shape = MaiShape.field)
                .padding(3.dp)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val selected: Boolean = item.id == selectedId
            val bgColor: Color by animateColorAsState(
                targetValue = if (selected) MaiColor.surface else Color.Transparent,
                animationSpec = tween(durationMillis = MaiMotion.short),
                label = "maiSegmentBg",
            )
            val borderColor: Color by animateColorAsState(
                targetValue = if (selected) MaiColor.accent.copy(alpha = 0.55f) else Color.Transparent,
                animationSpec = tween(durationMillis = MaiMotion.short),
                label = "maiSegmentBorder",
            )
            val tagModifier: Modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier
            Box(
                modifier =
                    tagModifier
                        .weight(1f)
                        .clip(MaiShape.field)
                        .background(bgColor)
                        .border(width = lineWidth, color = borderColor, shape = MaiShape.field)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelect(item.id) },
                        ).padding(horizontal = MaiSpacing.inline, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(
                    text = item.label,
                    role = MaiTextRole.Label,
                    tone = if (selected) MaiTextTone.AccentText else MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

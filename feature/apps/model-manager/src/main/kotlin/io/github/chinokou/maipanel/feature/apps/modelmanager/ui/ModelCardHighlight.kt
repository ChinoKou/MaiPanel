package io.github.chinokou.maipanel.feature.apps.modelmanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusLed
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.modelmanager.R

/** 卡片或内嵌子卡片的边缘高亮状态，按测试进行、未保存改动与最近测试结果优先级展示。 */
internal enum class ModelCardHighlight {
    None,
    Testing,
    Modified,
    TestPassed,
    TestFailed,
}

private fun ModelCardHighlight.toDesignHighlight(): MaiHighlightState =
    when (this) {
        ModelCardHighlight.None -> MaiHighlightState.None
        ModelCardHighlight.Testing -> MaiHighlightState.Running
        ModelCardHighlight.Modified -> MaiHighlightState.Modified
        ModelCardHighlight.TestPassed -> MaiHighlightState.Success
        ModelCardHighlight.TestFailed -> MaiHighlightState.Error
    }

/** 为外层面板卡片应用边缘高亮描边；无高亮时不附加边框。 */
@Composable
internal fun Modifier.panelHighlightBorder(highlight: ModelCardHighlight): Modifier = this.maiHighlightBorder(highlight.toDesignHighlight())

/** 厂商卡片与联网服务卡片内部使用的子卡片容器，支持草稿修改与测试状态边缘反馈。 */
@Composable
internal fun RecessedSubCard(
    highlight: ModelCardHighlight,
    modifier: Modifier = Modifier,
    surfaceColor: Color = MaiColor.surfaceSunken,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaiSpacing.listItem, vertical = MaiSpacing.inline),
    content: @Composable ColumnScope.() -> Unit,
) {
    MaiRecessedCard(
        highlight = highlight.toDesignHighlight(),
        modifier = modifier,
        surfaceColor = surfaceColor,
        contentPadding = contentPadding,
        content = content,
    )
}

/** 列表折叠区内部顶部的等宽矮新增按钮，用于模型列表、联网服务与价格时段等内嵌新增入口。 */
@Composable
internal fun LibraryListAddButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val alphaFactor: Float = if (enabled) 1f else COMPACT_ACTION_DISABLED_FACTOR
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(LIST_ADD_BUTTON_HEIGHT)
                .clip(MaiShape.field)
                .background(MaiColor.surface.copy(alpha = COMPACT_ACTION_FILL_ALPHA * alphaFactor))
                .border(
                    width = COMPACT_ACTION_BORDER_WIDTH,
                    color = MaiColor.border.copy(alpha = COMPACT_ACTION_BORDER_ALPHA * alphaFactor),
                    shape = MaiShape.field,
                ).clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = MaiSpacing.field),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2, Alignment.CenterHorizontally),
    ) {
        MaiIcon(
            ref = MaiIcons.Action.add,
            contentDescription = null,
            tint = if (enabled) MaiColor.accentText else MaiColor.contentDisabled,
            modifier = Modifier.size(COMPACT_ICON_SIZE),
        )
        MaiText(
            text = text,
            role = MaiTextRole.Label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 紧贴条目右侧的方圆角快捷图标操作按钮，委托至设计系统 [MaiCompactActionButton]。 */
@Composable
internal fun CompactActionIconButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    tint: Color = MaiColor.contentSecondary,
) {
    MaiCompactActionButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        tint = tint,
    )
}

/** 卡片下方展示的分配状态胶囊：前缀状态动画配自定义或默认“已分配 / 未分配”短文案。 */
@Composable
internal fun ModelAllocationTag(
    assigned: Boolean,
    modifier: Modifier = Modifier,
    assignedText: String = stringResource(R.string.config_model_model_assigned),
    unassignedText: String = stringResource(R.string.config_model_model_unassigned),
    assignedAccessibilityText: String = stringResource(R.string.config_model_used_badge),
    unassignedAccessibilityText: String = stringResource(R.string.config_model_unused_badge),
) {
    val label: String = if (assigned) assignedText else unassignedText
    val accessibilityText: String = if (assigned) assignedAccessibilityText else unassignedAccessibilityText
    MaiTag(
        text = label,
        tone = MaiTagTone.Status(if (assigned) MaiStatus.Success else MaiStatus.Neutral),
        modifier = modifier.semantics { contentDescription = accessibilityText },
        leading = {
            MaiStatusLed(
                active = assigned,
                activeColor = MaiColor.success,
            )
        },
    )
}

/** 模型卡片下方展示的视觉能力胶囊：启用时显示绿色呼吸圆点，未启用时使用灰底灰字配斜杠闭眼图标。 */
@Composable
internal fun ModelVisionTag(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val label: String = stringResource(R.string.config_model_vision_tag)
    val accessibilityText: String =
        stringResource(
            if (enabled) R.string.config_model_visual_enabled else R.string.config_model_visual_disabled,
        )
    if (enabled) {
        MaiTag(
            text = label,
            tone = MaiTagTone.Status(MaiStatus.Success),
            modifier = modifier.semantics { contentDescription = accessibilityText },
            leading = {
                MaiStatusLed(
                    active = true,
                    activeColor = MaiColor.success,
                )
            },
        )
    } else {
        MaiTag(
            text = label,
            tone = MaiTagTone.Muted,
            icon = MaiIcons.Action.hide,
            modifier = modifier.semantics { contentDescription = accessibilityText },
        )
    }
}

/** 模型卡片下方展示的价格胶囊：有效单价按左输入右输出紧凑显示，未配置时显示灰色占位胶囊。 */
@Composable
internal fun ModelPriceTag(
    priceIn: Double?,
    priceOut: Double?,
    modifier: Modifier = Modifier,
) {
    val hasConfiguredPrice: Boolean =
        priceIn != null && priceOut != null && (priceIn > 0.0 || priceOut > 0.0)
    if (hasConfiguredPrice) {
        MaiTag(
            text =
                stringResource(
                    R.string.config_model_price_tag,
                    formatCompactPriceValue(checkNotNull(priceIn)),
                    formatCompactPriceValue(checkNotNull(priceOut)),
                ),
            tone = MaiTagTone.Neutral,
            modifier = modifier,
        )
    } else {
        MaiTag(
            text = stringResource(R.string.config_model_price_unconfigured),
            tone = MaiTagTone.Muted,
            modifier = modifier,
        )
    }
}

internal fun formatCompactPriceValue(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        value.toString()
    }

private const val COMPACT_ACTION_FILL_ALPHA: Float = 0.78f
private const val COMPACT_ACTION_BORDER_ALPHA: Float = 0.45f
private const val COMPACT_ACTION_DISABLED_FACTOR: Float = 0.45f

private val COMPACT_ACTION_BORDER_WIDTH: Dp = 0.75.dp
private val LIST_ADD_BUTTON_HEIGHT: Dp = 34.dp
private val COMPACT_ICON_SIZE: Dp = 15.dp

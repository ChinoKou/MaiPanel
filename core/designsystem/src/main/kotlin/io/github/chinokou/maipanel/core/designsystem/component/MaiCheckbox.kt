package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 复选框（纯方框形态）：用于列表卡片批量多选、分组全选与模块筛选，支持选中、未选中与半选三态。
 *
 * @param checked 是否选中。
 * @param onCheckedChange 状态变化回调。
 * @param contentDescription 无障碍内容描述。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param compactSize 为 true 时视觉与布局维持 24dp 紧凑尺寸（适用于整张卡片已承接点击的多选行）；
 *   为 false 时外框保证 48dp 最小触摸目标。
 * @param indeterminate 是否处于半选态（例如分组部分选中），半选时显示居中横杠。
 */
@Composable
public fun MaiCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compactSize: Boolean = false,
    indeterminate: Boolean = false,
) {
    val toggleState: ToggleableState = resolveCheckboxToggleState(checked = checked, indeterminate = indeterminate)
    val stateText: String =
        stringResource(
            when (toggleState) {
                ToggleableState.On -> R.string.mai_checkbox_checked
                ToggleableState.Indeterminate -> R.string.mai_checkbox_indeterminate
                ToggleableState.Off -> R.string.mai_checkbox_unchecked
            },
        )
    val sizeModifier: Modifier =
        if (compactSize) {
            modifier.size(MaiComponentMetrics.checkboxBoxSize)
        } else {
            modifier
                .minimumInteractiveComponentSize()
                .size(MaiSize.touchTarget)
        }
    Box(
        modifier =
            sizeModifier
                .clip(MaiShape.field)
                .triStateToggleable(
                    state = toggleState,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onClick = { onCheckedChange(!checked) },
                ).semantics {
                    this.contentDescription = contentDescription
                    this.stateDescription = stateText
                },
        contentAlignment = Alignment.Center,
    ) {
        CheckboxBox(toggleState = toggleState, enabled = enabled)
    }
}

/**
 * 复选框（带文字整行形态）：方框在文字左侧，整行可点击并满足 48dp 最小触摸目标。
 *
 * @param checked 是否选中。
 * @param onCheckedChange 状态变化回调。
 * @param label 复选框文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param stateDescription 状态描述；为空时使用已选中或未选中。
 * @param alignEnd 方框与文字这一组是否贴整行右侧；关闭时从整行左侧开始。
 * @param indeterminate 是否处于半选态。
 */
@Composable
public fun MaiCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
    alignEnd: Boolean = false,
    indeterminate: Boolean = false,
) {
    val toggleState: ToggleableState = resolveCheckboxToggleState(checked = checked, indeterminate = indeterminate)
    val stateText: String =
        stateDescription
            ?: stringResource(
                when (toggleState) {
                    ToggleableState.On -> R.string.mai_checkbox_checked
                    ToggleableState.Indeterminate -> R.string.mai_checkbox_indeterminate
                    ToggleableState.Off -> R.string.mai_checkbox_unchecked
                },
            )
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .triStateToggleable(
                    state = toggleState,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onClick = { onCheckedChange(!checked) },
                ).semantics {
                    this.stateDescription = stateText
                },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start,
    ) {
        CheckboxBox(toggleState = toggleState, enabled = enabled)
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        MaiText(
            text = label,
            role = MaiTextRole.Body,
            tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
            modifier = if (alignEnd) Modifier else Modifier.weight(1f),
        )
    }
}

internal fun resolveCheckboxToggleState(
    checked: Boolean,
    indeterminate: Boolean,
): ToggleableState =
    when {
        indeterminate -> ToggleableState.Indeterminate
        checked -> ToggleableState.On
        else -> ToggleableState.Off
    }

/** 自绘的方形复选框：24dp 方框，选中时显示对勾，半选时显示横杠。 */
@Composable
private fun CheckboxBox(
    toggleState: ToggleableState,
    enabled: Boolean,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = tokens.depth.lineWidth
    val filled: Boolean = toggleState != ToggleableState.Off
    val fill =
        when {
            !enabled -> MaiColor.contentDisabled.copy(alpha = DISABLED_ALPHA)
            filled -> MaiColor.accent
            else -> MaiColor.screen
        }
    Box(
        modifier =
            Modifier
                .size(MaiComponentMetrics.checkboxBoxSize)
                .background(color = fill, shape = MaiShape.field)
                .border(width = borderWidth, color = MaiColor.border, shape = MaiShape.field)
                .testTag(MaiTestTags.CHECKBOX_BOX),
        contentAlignment = Alignment.Center,
    ) {
        when (toggleState) {
            ToggleableState.On -> {
                MaiIcon(
                    ref = MaiIcons.Status.success,
                    contentDescription = null,
                    tint = if (enabled) MaiColor.onAccent else MaiColor.contentDisabled,
                    modifier = Modifier.size(MaiComponentMetrics.checkboxIconSize),
                )
            }

            ToggleableState.Indeterminate -> {
                Box(
                    modifier =
                        Modifier
                            .width(INDETERMINATE_BAR_WIDTH)
                            .height(INDETERMINATE_BAR_HEIGHT)
                            .background(
                                color = if (enabled) MaiColor.onAccent else MaiColor.contentDisabled,
                                shape = MaiShape.pill,
                            ),
                )
            }

            ToggleableState.Off -> {
                Unit
            }
        }
    }
}

/** 不可用方框的不透明度。 */
private const val DISABLED_ALPHA: Float = 0.24f

private val INDETERMINATE_BAR_WIDTH: Dp = 10.dp
private val INDETERMINATE_BAR_HEIGHT: Dp = 2.dp

@MaiPreviews
@Composable
private fun MaiCheckboxPreview() {
    MaiPreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiCheckbox(checked = false, onCheckedChange = {}, contentDescription = "未选")
            MaiCheckbox(checked = true, onCheckedChange = {}, contentDescription = "已选")
            MaiCheckbox(checked = false, onCheckedChange = {}, contentDescription = "半选", indeterminate = true)
            MaiCheckbox(checked = true, onCheckedChange = {}, contentDescription = "不可用", enabled = false)
        }
        MaiCheckbox(checked = true, onCheckedChange = {}, label = "全选当前分类")
        MaiCheckbox(checked = false, onCheckedChange = {}, label = "部分选中", indeterminate = true)
    }
}

package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 开关：整行可点击，状态描述为开或关（docs/ARCHITECTURE.md §11.9 第 3 条）。
 *
 * 可点击节点带 `Role.Switch` 语义，读屏软件按开关播报并由 [stateDescription] 读出当前状态；开关本体
 * 自绘：方形轨道、方形滑块与线框，选中时轨道取强调色，滑块按短时长令牌移动。
 *
 * @param checked 是否打开。
 * @param onCheckedChange 状态变化回调。
 * @param label 开关文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param stateDescription 状态描述；为空时使用开或关，传入的文字带原因时由它一并播报（如不可用原因）。
 */
@Composable
public fun MaiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateDescription: String? = null,
) {
    val stateText: String =
        stateDescription
            ?: stringResource(if (checked) R.string.mai_switch_on else R.string.mai_switch_off)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(MaiShape.field)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).semantics { this.stateDescription = stateText }
                .padding(horizontal = MaiSpacing.field, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Body,
            tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        MaiSwitchControl(checked = checked, enabled = enabled)
    }
}

/**
 * 行内开关：文字与开关紧邻，整个控件按内容宽度排布。
 *
 * 单独用于工具栏等不能撑满整行的设置项；[MaiSwitch] 仍用于表单里占满一行的开关。
 *
 * @param checked 是否打开。
 * @param onCheckedChange 状态变化回调。
 * @param label 开关文字。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param compact 是否使用紧凑尺寸；默认 false 还原为标准默认高度。
 */
@Composable
public fun MaiInlineSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    enforceTouchMinHeight: Boolean = true,
) {
    val stateText: String = stringResource(if (checked) R.string.mai_switch_on else R.string.mai_switch_off)
    val baseModifier: Modifier =
        if (enforceTouchMinHeight) {
            modifier.minimumInteractiveComponentSize()
        } else {
            modifier.heightIn(min = 34.dp)
        }
    Row(
        modifier =
            baseModifier
                .clip(MaiShape.field)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).semantics { this.stateDescription = stateText }
                .padding(horizontal = MaiSpacing.inline, vertical = if (enforceTouchMinHeight) 4.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiSwitchControl(checked = checked, enabled = enabled, compact = compact)
        Spacer(modifier = Modifier.width(MaiSpacing.inline / 2))
        MaiText(
            text = label,
            role = MaiTextRole.Body,
            tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
        )
    }
}

/**
 * 方形开关滑块控件：不包含外层行与标签文本。
 *
 * @param checked 是否打开。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param compact 是否使用紧凑尺寸（用于行内开关）。
 */
@Composable
public fun MaiSwitchControl(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = tokens.depth.lineWidth
    val trackFill =
        when {
            !enabled -> MaiColor.contentDisabled.copy(alpha = DISABLED_TRACK_ALPHA)
            checked -> MaiColor.accent
            else -> MaiColor.screen
        }
    val thumbFill =
        when {
            !enabled -> MaiColor.contentDisabled
            checked -> MaiColor.onAccent
            else -> MaiColor.keycap
        }
    val trackWidth =
        if (compact) MaiComponentMetrics.compactSwitchTrackWidth else MaiComponentMetrics.switchTrackWidth
    val trackHeight =
        if (compact) MaiComponentMetrics.compactSwitchTrackHeight else MaiComponentMetrics.switchTrackHeight
    val thumbSize =
        if (compact) MaiComponentMetrics.compactSwitchThumbSize else MaiComponentMetrics.switchThumbSize
    val thumbInset =
        if (compact) MaiComponentMetrics.compactSwitchThumbInset else MaiComponentMetrics.switchThumbInset

    val thumbOffset: Dp by
        animateDpAsState(
            targetValue =
                if (checked) {
                    trackWidth - thumbInset - thumbSize
                } else {
                    thumbInset
                },
            animationSpec = tween(durationMillis = MaiMotion.short, easing = MaiMotion.shortEasing),
            label = "switchThumb",
        )
    Box(
        modifier =
            modifier
                .size(width = trackWidth, height = trackHeight)
                .background(color = trackFill, shape = MaiShape.field)
                .border(width = borderWidth, color = MaiColor.border, shape = MaiShape.field)
                .testTag(MaiTestTags.SWITCH_TRACK),
    ) {
        Box(
            modifier =
                Modifier
                    .offset {
                        IntOffset(
                            x = thumbOffset.roundToPx(),
                            y = ((trackHeight - thumbSize) / 2).roundToPx(),
                        )
                    }.size(thumbSize)
                    .background(color = thumbFill, shape = MaiShape.field)
                    .border(width = borderWidth, color = MaiColor.border, shape = MaiShape.field),
        )
    }
}

/** 不可用轨道的不透明度。 */
private const val DISABLED_TRACK_ALPHA: Float = 0.24f

@MaiPreviews
@Composable
private fun MaiSwitchPreview() {
    MaiPreviewSurface {
        MaiSwitch(checked = true, onCheckedChange = {}, label = "启用自动保存")
        MaiSwitch(checked = false, onCheckedChange = {}, label = "启用通知")
        MaiSwitch(checked = true, onCheckedChange = {}, label = "不可用开关", enabled = false)
    }
}

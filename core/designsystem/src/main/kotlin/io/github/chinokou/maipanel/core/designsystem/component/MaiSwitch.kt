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
                .heightIn(min = MaiSize.touchTarget)
                .clip(MaiShape.field)
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                ).semantics { this.stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Body,
            tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        SwitchControl(checked = checked, enabled = enabled)
    }
}

/** 自绘的方形开关：52dp 轨道、16dp 滑块，选中时轨道为强调色。 */
@Composable
private fun SwitchControl(
    checked: Boolean,
    enabled: Boolean,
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
    val thumbOffset: Dp by
        animateDpAsState(
            targetValue =
                if (checked) {
                    MaiComponentMetrics.switchTrackWidth -
                        MaiComponentMetrics.switchThumbInset -
                        MaiComponentMetrics.switchThumbSize
                } else {
                    MaiComponentMetrics.switchThumbInset
                },
            animationSpec = tween(durationMillis = MaiMotion.short, easing = MaiMotion.shortEasing),
            label = "switchThumb",
        )
    Box(
        modifier =
            Modifier
                .size(
                    width = MaiComponentMetrics.switchTrackWidth,
                    height = MaiComponentMetrics.switchTrackHeight,
                ).background(color = trackFill, shape = MaiShape.field)
                .border(width = borderWidth, color = MaiColor.border, shape = MaiShape.field)
                .testTag(MaiTestTags.SWITCH_TRACK),
    ) {
        Box(
            modifier =
                Modifier
                    .offset(
                        x = thumbOffset,
                        y = (MaiComponentMetrics.switchTrackHeight - MaiComponentMetrics.switchThumbSize) / 2,
                    ).size(MaiComponentMetrics.switchThumbSize)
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

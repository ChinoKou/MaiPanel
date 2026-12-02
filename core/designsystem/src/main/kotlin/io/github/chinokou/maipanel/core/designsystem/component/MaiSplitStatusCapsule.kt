package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 双段顶栏状态与动作胶囊：左侧展示状态文字（可选前置呼吸指示灯），中间以 `1dp x 14dp` 竖线分隔，
 * 右侧展示运行状态或刷新动作图标。
 *
 * 支持两种交互模式：传入 [onClick] 时整颗胶囊作为一个点击目标；未传 [onClick] 时可分别传入
 * [onLeadingClick] 与 [onActionClick] 独立响应左右两段点击。
 *
 * @param label 左侧状态或计数文字。
 * @param actionIcon 右侧图标。
 * @param actionContentDescription 右侧图标的无障碍描述。
 * @param modifier 修饰符。
 * @param status 胶囊语义状态，决定边框与浅底着色。
 * @param showLeadingLed 是否在左侧文字前绘制 [MaiStatusLed]。
 * @param leadingLedActive 指示灯是否启用脉冲呼吸。
 * @param leadingLedColor 可选指示灯颜色；为空时按 [status] 自动取对应强调色。
 * @param actionSpinning 为 true 时右侧图标持续匀速旋转（遵循系统减少动画设置）。
 * @param actionTint 右侧图标颜色；为空时按 [status] 或旋转状态自动取前景色。
 * @param labelTone 左侧文字颜色取向。
 * @param onClick 整颗胶囊点击回调；非空时优先覆盖左右分段点击。
 * @param onLeadingClick 左侧段独立点击回调（仅 [onClick] 为空时生效）。
 * @param onActionClick 右侧段独立点击回调（仅 [onClick] 为空时生效）。
 * @param labelModifier 左侧文字修饰符（如挂接测试标记）。
 * @param actionModifier 右侧图标修饰符（如挂接测试标记）。
 */
@Composable
public fun MaiSplitStatusCapsule(
    label: String,
    actionIcon: MaiIconRef,
    actionContentDescription: String,
    modifier: Modifier = Modifier,
    status: MaiStatus = MaiStatus.Neutral,
    showLeadingLed: Boolean = false,
    leadingLedActive: Boolean = true,
    leadingLedColor: Color? = null,
    actionSpinning: Boolean = false,
    actionTint: Color? = null,
    labelTone: MaiTextTone = MaiTextTone.Content,
    onClick: (() -> Unit)? = null,
    onLeadingClick: (() -> Unit)? = null,
    onActionClick: (() -> Unit)? = null,
    labelModifier: Modifier = Modifier,
    actionModifier: Modifier = Modifier,
) {
    val tokens = LocalMaiThemeTokens.current
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    val rotation: Float =
        if (actionSpinning && !reduceMotion) {
            val transition = rememberInfiniteTransition(label = "maiSplitCapsuleSpin")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(durationMillis = CAPSULE_SPIN_DURATION_MS, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                label = "maiSplitCapsuleAngle",
            )
            angle
        } else {
            0f
        }

    val borderWidth: Dp = if (tokens.texture == null) 1.dp else tokens.depth.lineWidth
    val borderColor: Color =
        when (status) {
            MaiStatus.Danger -> {
                MaiColor.danger.copy(alpha = 0.85f)
            }

            MaiStatus.Warning -> {
                MaiColor.warning.copy(alpha = 0.85f)
            }

            MaiStatus.Info -> {
                MaiColor.info.copy(alpha = 0.65f)
            }

            MaiStatus.Success -> {
                MaiColor.success.copy(alpha = 0.65f)
            }

            MaiStatus.Neutral -> {
                if (actionSpinning) {
                    MaiColor.accent.copy(alpha = 0.6f)
                } else {
                    MaiColor.border.copy(alpha = 0.4f)
                }
            }
        }
    val containerColor: Color =
        when (status) {
            MaiStatus.Danger -> MaiColor.danger.copy(alpha = 0.10f)
            MaiStatus.Warning -> MaiColor.warning.copy(alpha = 0.10f)
            MaiStatus.Info -> MaiColor.info.copy(alpha = 0.08f)
            MaiStatus.Success, MaiStatus.Neutral -> MaiColor.surfaceSunken.copy(alpha = 0.45f)
        }
    val dividerColor: Color = borderColor.copy(alpha = borderColor.alpha * 0.8f)
    val resolvedIconTint: Color =
        actionTint
            ?: if (actionSpinning) {
                MaiColor.accentText
            } else {
                status.statusForegroundTextColor()
            }

    Row(
        modifier =
            modifier
                .height(CAPSULE_HEIGHT)
                .clip(MaiShape.pill)
                .background(containerColor, MaiShape.pill)
                .border(width = borderWidth, color = borderColor, shape = MaiShape.pill)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxHeight()
                    .then(
                        if (onClick == null && onLeadingClick != null) {
                            Modifier.clickable(role = Role.Button, onClick = onLeadingClick)
                        } else {
                            Modifier
                        },
                    ).padding(
                        start = CAPSULE_HORIZONTAL_PADDING,
                        end = CAPSULE_SEGMENT_INNER_PADDING,
                    ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CAPSULE_LED_GAP),
        ) {
            if (showLeadingLed) {
                MaiStatusLed(
                    active = leadingLedActive,
                    activeColor = leadingLedColor ?: status.statusAccentColor(),
                )
            }
            MaiText(
                text = label,
                role = MaiTextRole.Caption,
                tone = labelTone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = labelModifier,
            )
        }
        Box(
            modifier =
                Modifier
                    .width(CAPSULE_DIVIDER_WIDTH)
                    .height(CAPSULE_DIVIDER_HEIGHT)
                    .background(dividerColor),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .then(
                        if (onClick == null && onActionClick != null) {
                            Modifier.clickable(role = Role.Button, onClick = onActionClick)
                        } else {
                            Modifier
                        },
                    ).padding(
                        start = CAPSULE_SEGMENT_INNER_PADDING,
                        end = CAPSULE_HORIZONTAL_PADDING,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = actionIcon,
                contentDescription = actionContentDescription,
                tint = resolvedIconTint,
                modifier =
                    actionModifier
                        .size(CAPSULE_ICON_SIZE)
                        .graphicsLayer { rotationZ = rotation },
            )
        }
    }
}

private const val CAPSULE_SPIN_DURATION_MS: Int = 900
private val CAPSULE_HEIGHT: Dp = 34.dp
private val CAPSULE_HORIZONTAL_PADDING: Dp = 10.dp
private val CAPSULE_SEGMENT_INNER_PADDING: Dp = 8.dp
private val CAPSULE_LED_GAP: Dp = 6.dp
private val CAPSULE_DIVIDER_WIDTH: Dp = 1.dp
private val CAPSULE_DIVIDER_HEIGHT: Dp = 14.dp
private val CAPSULE_ICON_SIZE: Dp = 16.dp

@MaiPreviews
@Composable
private fun MaiSplitStatusCapsulePreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiSplitStatusCapsule(
                label = "248 条",
                actionIcon = MaiIcons.Status.success,
                actionContentDescription = "实时同步中",
                status = MaiStatus.Success,
            )
            MaiSplitStatusCapsule(
                label = "思考中 3s",
                actionIcon = MaiIcons.Action.refresh,
                actionContentDescription = "刷新",
                status = MaiStatus.Info,
                showLeadingLed = true,
                actionSpinning = true,
                onLeadingClick = {},
                onActionClick = {},
            )
            MaiSplitStatusCapsule(
                label = "鉴权失效",
                actionIcon = MaiIcons.Status.error,
                actionContentDescription = "重新连接",
                status = MaiStatus.Danger,
                onClick = {},
            )
        }
    }
}

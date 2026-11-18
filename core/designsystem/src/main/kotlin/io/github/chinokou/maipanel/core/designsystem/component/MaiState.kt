package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlin.math.roundToInt

/**
 * 空状态：说明文字与一个主操作。
 *
 * @param title 标题。
 * @param description 说明。
 * @param actionLabel 主操作文字。
 * @param onAction 主操作回调。
 * @param modifier 修饰符。
 * @param icon 状态图标。
 */
@Composable
public fun MaiEmptyState(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    icon: MaiIconRef = MaiIcons.Domain.statistics,
) {
    EmptyStateColumn(modifier = modifier) {
        MaiIcon(ref = icon, contentDescription = null, tint = MaiColor.contentSecondary)
        MaiText(text = title, role = MaiTextRole.Subtitle)
        MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        MaiButton(text = actionLabel, onClick = onAction)
    }
}

/**
 * 空状态：只有说明文字，没有主操作。
 *
 * 用于骨架页面与不能从本页开始下一件事的页面；页面有自己的主要操作时用带操作的重载。
 *
 * @param title 标题。
 * @param description 说明。
 * @param modifier 修饰符。
 * @param icon 状态图标。
 */
@Composable
public fun MaiEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: MaiIconRef = MaiIcons.Domain.statistics,
) {
    EmptyStateColumn(modifier = modifier) {
        MaiIcon(ref = icon, contentDescription = null, tint = MaiColor.contentSecondary)
        MaiText(text = title, role = MaiTextRole.Subtitle)
        MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
    }
}

/** 空状态的列布局；两种重载只有内容不同。 */
@Composable
private fun EmptyStateColumn(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(MaiSpacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        content = content,
    )
}

/**
 * 错误状态：说明文字与重试操作。
 *
 * `ApiError` 到文案的映射由上层状态容器负责，这里只接收文字。
 *
 * @param title 标题。
 * @param description 说明。
 * @param onRetry 重试回调。
 * @param modifier 修饰符。
 * @param retryLabel 重试操作文字。
 * @param retryEnabled 重试操作是否可用；限流倒计时期间关闭。
 */
@Composable
public fun MaiErrorState(
    title: String,
    description: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.mai_action_retry),
    retryEnabled: Boolean = true,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(MaiSpacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiIcon(ref = MaiIcons.Status.error, contentDescription = null, tint = MaiColor.danger)
        MaiText(text = title, role = MaiTextRole.Subtitle)
        MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        Spacer(modifier = Modifier.height(MaiSpacing.field))
        MaiButton(
            text = retryLabel,
            onClick = onRetry,
            modifier = Modifier.testTag(MaiTestTags.ERROR_RETRY),
            enabled = retryEnabled,
        )
    }
}

/**
 * 加载状态：进度指示与可选说明，向读屏发布 live region。
 *
 * @param modifier 修饰符。
 * @param description 可选说明。
 */
@Composable
public fun MaiLoadingState(
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(MaiSpacing.page)
                .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(MaiComponentMetrics.stateProgressSize),
            color = MaiColor.info,
        )
        if (description != null) {
            MaiText(text = description, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        }
    }
}

/**
 * 进度条：确定与不确定两种形态，百分比文字可以关闭。
 *
 * 使用连续轨道与光滑滑行条：确定形态插值过渡到目标进度，不确定形态以双段平滑缓动滑行循环；
 * 平面主题两端取圆角胶囊形，像素纹理主题保持直角。
 *
 * @param progress 进度，取值 0 到 1；为 null 表示不确定形态。
 * @param modifier 修饰符。
 * @param showLabel 是否显示百分比文字。
 */
@Composable
public fun MaiProgress(
    progress: Float?,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        val clamped: Float? = progress?.coerceIn(0f, 1f)
        val rounded: Boolean = LocalMaiThemeTokens.current.texture == null
        val trackColor: Color = MaiColor.accent.copy(alpha = PROGRESS_TRACK_ALPHA)
        val activeColor: Color = MaiColor.accent
        val animatedProgress: Float by
            animateFloatAsState(
                targetValue = clamped ?: 0f,
                animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
                label = "maiProgressValue",
            )
        val (firstTail: Float, firstHead: Float, secondTail: Float, secondHead: Float) =
            if (clamped == null) {
                rememberSmoothIndeterminateSpans()
            } else {
                IndeterminateSpans.Empty
            }

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(MaiComponentMetrics.progressHeight)
                    .clipToBounds()
                    .testTag(MaiTestTags.SIMPLE_PROGRESS)
                    .semantics {
                        progressBarRangeInfo =
                            if (clamped == null) {
                                ProgressBarRangeInfo.Indeterminate
                            } else {
                                ProgressBarRangeInfo(current = clamped, range = 0f..1f, steps = 0)
                            }
                    }.drawBehind {
                        drawSmoothProgress(
                            clamped = clamped,
                            animatedProgress = animatedProgress,
                            spans =
                                IndeterminateSpans(
                                    firstTail = firstTail,
                                    firstHead = firstHead,
                                    secondTail = secondTail,
                                    secondHead = secondHead,
                                ),
                            rounded = rounded,
                            trackColor = trackColor,
                            activeColor = activeColor,
                        )
                    },
        )
        if (clamped != null && showLabel) {
            MaiText(
                text = "${(clamped * 100).roundToInt()} %",
                role = MaiTextRole.Number,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

private data class IndeterminateSpans(
    val firstTail: Float,
    val firstHead: Float,
    val secondTail: Float,
    val secondHead: Float,
) {
    companion object {
        val Empty: IndeterminateSpans = IndeterminateSpans(0f, 0f, 0f, 0f)
    }
}

@Composable
private fun rememberSmoothIndeterminateSpans(): IndeterminateSpans {
    val transition = rememberInfiniteTransition(label = "maiProgress")
    val firstHead by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation =
                        keyframes {
                            durationMillis = PROGRESS_CYCLE_MILLIS
                            0f at 0 using PROGRESS_FIRST_HEAD_EASING
                            1f at PROGRESS_FIRST_HEAD_END_MS
                            1f at PROGRESS_CYCLE_MILLIS
                        },
                    repeatMode = RepeatMode.Restart,
                ),
            label = "maiProgressFirstHead",
        )
    val firstTail by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation =
                        keyframes {
                            durationMillis = PROGRESS_CYCLE_MILLIS
                            0f at 0
                            0f at PROGRESS_FIRST_TAIL_START_MS using PROGRESS_FIRST_TAIL_EASING
                            1f at PROGRESS_FIRST_TAIL_END_MS
                            1f at PROGRESS_CYCLE_MILLIS
                        },
                    repeatMode = RepeatMode.Restart,
                ),
            label = "maiProgressFirstTail",
        )
    val secondHead by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation =
                        keyframes {
                            durationMillis = PROGRESS_CYCLE_MILLIS
                            0f at 0
                            0f at PROGRESS_SECOND_HEAD_START_MS using PROGRESS_SECOND_HEAD_EASING
                            1f at PROGRESS_SECOND_HEAD_END_MS
                            1f at PROGRESS_CYCLE_MILLIS
                        },
                    repeatMode = RepeatMode.Restart,
                ),
            label = "maiProgressSecondHead",
        )
    val secondTail by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation =
                        keyframes {
                            durationMillis = PROGRESS_CYCLE_MILLIS
                            0f at 0
                            0f at PROGRESS_SECOND_TAIL_START_MS using PROGRESS_SECOND_TAIL_EASING
                            1f at PROGRESS_CYCLE_MILLIS
                        },
                    repeatMode = RepeatMode.Restart,
                ),
            label = "maiProgressSecondTail",
        )
    return IndeterminateSpans(
        firstTail = firstTail,
        firstHead = firstHead,
        secondTail = secondTail,
        secondHead = secondHead,
    )
}

/** 绘制连续轨道与进度滑行段。 */
private fun DrawScope.drawSmoothProgress(
    clamped: Float?,
    animatedProgress: Float,
    spans: IndeterminateSpans,
    rounded: Boolean,
    trackColor: Color,
    activeColor: Color,
) {
    val radius: CornerRadius =
        if (rounded) {
            CornerRadius(size.height / 2f, size.height / 2f)
        } else {
            CornerRadius.Zero
        }
    drawRoundRect(
        color = trackColor,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = radius,
    )
    if (clamped != null) {
        val fillWidth: Float = (size.width * animatedProgress).coerceIn(0f, size.width)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = activeColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth, size.height),
                cornerRadius = radius,
            )
        }
        return
    }
    drawSpan(start = spans.firstTail, end = spans.firstHead, color = activeColor, radius = radius)
    drawSpan(start = spans.secondTail, end = spans.secondHead, color = activeColor, radius = radius)
}

private fun DrawScope.drawSpan(
    start: Float,
    end: Float,
    color: Color,
    radius: CornerRadius,
) {
    val clampedStart: Float = start.coerceIn(0f, 1f)
    val clampedEnd: Float = end.coerceIn(clampedStart, 1f)
    val left: Float = size.width * clampedStart
    val width: Float = size.width * (clampedEnd - clampedStart)
    if (width <= 0.5f) {
        return
    }
    drawRoundRect(
        color = color,
        topLeft = Offset(left, 0f),
        size = Size(width, size.height),
        cornerRadius = radius,
    )
}

private const val PROGRESS_TRACK_ALPHA: Float = 0.16f

/** 不确定形态一轮双段滑行动画的时长。 */
private const val PROGRESS_CYCLE_MILLIS: Int = 1600
private const val PROGRESS_FIRST_HEAD_END_MS: Int = 750
private const val PROGRESS_FIRST_TAIL_START_MS: Int = 330
private const val PROGRESS_FIRST_TAIL_END_MS: Int = 1180
private const val PROGRESS_SECOND_HEAD_START_MS: Int = 900
private const val PROGRESS_SECOND_HEAD_END_MS: Int = 1460
private const val PROGRESS_SECOND_TAIL_START_MS: Int = 1140

private val PROGRESS_FIRST_HEAD_EASING = CubicBezierEasing(0.2f, 0f, 0.8f, 1f)
private val PROGRESS_FIRST_TAIL_EASING = CubicBezierEasing(0.4f, 0f, 1f, 1f)
private val PROGRESS_SECOND_HEAD_EASING = CubicBezierEasing(0f, 0f, 0.65f, 1f)
private val PROGRESS_SECOND_TAIL_EASING = CubicBezierEasing(0.1f, 0f, 0.45f, 1f)

@MaiPreviews
@Composable
private fun MaiStatePreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.section)) {
            MaiEmptyState(
                title = "还没有记录",
                description = "创建第一条记录后会显示在这里。",
                actionLabel = "新建",
                onAction = {},
            )
            MaiErrorState(
                title = "无法连接实例",
                description = "检查网络与实例地址后重试。",
                onRetry = {},
            )
            MaiLoadingState(description = "正在加载实例列表")
            MaiProgress(progress = 0.42f)
            MaiProgress(progress = null)
        }
    }
}

@MaiPreviews
@Composable
private fun MaiProgressLabelHiddenPreview() {
    MaiPreviewSurface {
        MaiProgress(progress = 0.8f, showLabel = false)
    }
}

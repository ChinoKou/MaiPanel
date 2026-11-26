package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.contract.config.FeatureSwitchState
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.panel.home.ui.home.UptimeSegment
import io.github.chinokou.maipanel.feature.panel.home.ui.home.serverDateTimeText
import io.github.chinokou.maipanel.feature.panel.home.ui.home.uptimeSegments
import io.github.chinokou.maipanel.feature.panel.home.ui.home.uptimeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

/**
 * 运行卡的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.6 第 1 条）。
 */
@HiltViewModel
internal class InstanceStatusCardViewModel
    @Inject
    constructor(
        private val repository: HomeRuntimeRepository,
    ) : ViewModel() {
        val state: StateFlow<ContentState<HomeRuntime>> = repository.runtime

        fun refresh() {
            viewModelScope.launch { repository.refresh(force = true) }
        }
    }

/**
 * 运行卡的一次准备（docs/ARCHITECTURE.md §11.2）。
 *
 * 运行状态呼吸徽标置于标题行右侧，正文聚焦运行时长仪表块与子系统开关状态。
 */
@Composable
internal fun instanceStatusPresentation(
    scope: HomeCardScope,
    viewModel: InstanceStatusCardViewModel = hiltViewModel(key = "instance-status"),
): HomeCardPresentation {
    val state: ContentState<HomeRuntime> by viewModel.state.collectAsStateWithLifecycle()
    val running: Boolean? = (state as? ContentState.Content)?.value?.status?.running
    return HomeCardPresentation(
        visible = true,
        actions =
            running?.let { active ->
                {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LiveIndicator(running = active)
                        MaiTag(
                            text = stringResource(if (active) R.string.home_status_running else R.string.home_status_stopped),
                            tone = MaiTagTone.Status(if (active) MaiStatus.Success else MaiStatus.Danger),
                        )
                    }
                }
            },
        content = {
            InstanceStatusBody(
                state = state,
                onRetry = viewModel::refresh,
            )
        },
    )
}

/**
 * 运行卡的正文：凹槽运行时长仪表块、启动时间与记忆/视觉模块状态条。
 */
@Composable
internal fun InstanceStatusBody(
    state: ContentState<HomeRuntime>,
    onRetry: () -> Unit,
) {
    MaiStateContainer(
        state = state,
        onRetry = onRetry,
        empty = {},
    ) { runtime: HomeRuntime ->
        RunStatusSection(runtime = runtime)
    }
}

@Composable
private fun RunStatusSection(runtime: HomeRuntime) {
    val status: InstanceStatus = runtime.status
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        MaiSurface(
            kind = MaiSurfaceKind.Screen,
            shape = MaiShape.field,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                UptimeBlock(uptime = status.uptime, running = status.running)
                status.startedAt?.let { startedAt ->
                    MaiText(
                        text = stringResource(R.string.home_status_started_at, serverDateTimeText(startedAt)),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.ScreenSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            FeatureStatusCell(
                label = stringResource(R.string.home_status_memory_short),
                state = runtime.memoryEnabled,
                modifier = Modifier.weight(1f),
            )
            FeatureStatusCell(
                label = stringResource(R.string.home_status_vlm_short),
                state = runtime.vlmEnabled,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FeatureStatusCell(
    label: String,
    state: FeatureSwitchState,
    modifier: Modifier = Modifier,
) {
    val dotColor: Color =
        when (state) {
            FeatureSwitchState.Enabled -> MaiColor.success
            FeatureSwitchState.Disabled -> MaiColor.contentDisabled
            FeatureSwitchState.Unknown -> MaiColor.warning
        }
    val tagTone: MaiTagTone =
        when (state) {
            FeatureSwitchState.Enabled -> MaiTagTone.Status(MaiStatus.Success)
            FeatureSwitchState.Disabled -> MaiTagTone.Neutral
            FeatureSwitchState.Unknown -> MaiTagTone.Status(MaiStatus.Warning)
        }
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = MaiSpacing.inline, vertical = MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            MaiText(
                text = label,
                role = MaiTextRole.Label,
                tone = MaiTextTone.ScreenSecondary,
            )
            MaiTag(
                text = switchStateText(state),
                tone = tagTone,
                leadingDotColor = dotColor,
            )
        }
    }
}

/** 状态灯：运行时外圈呼吸，未运行时静止圆点。 */
@Composable
private fun LiveIndicator(running: Boolean) {
    val shortMillis: Int = MaiMotion.short
    val mediumMillis: Int = MaiMotion.medium
    val dotColor: Color = if (running) MaiColor.success else MaiColor.danger
    Box(
        modifier = Modifier.size(IndicatorSize),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = running,
            enter = fadeIn(tween(durationMillis = mediumMillis)),
            exit = fadeOut(tween(durationMillis = shortMillis)),
        ) {
            PulsingGlow(color = dotColor)
        }
        Box(
            modifier =
                Modifier
                    .size(IndicatorCoreSize)
                    .clip(MaiShape.pill)
                    .background(color = dotColor),
        )
    }
}

@Composable
private fun PulsingGlow(color: Color) {
    val pulseMillis: Int = MaiMotion.long * PULSE_CYCLE_FACTOR
    val transition = rememberInfiniteTransition(label = "运行状态呼吸")
    val breath: Float by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = pulseMillis, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "运行状态呼吸进度",
        )
    Box(
        modifier =
            Modifier.fillMaxSize().drawBehind {
                val radius: Float = size.minDimension / 2f * (GLOW_MIN_SCALE + GLOW_SCALE_RANGE * breath)
                drawCircle(
                    color = color.copy(alpha = GLOW_ALPHA * (1f - breath)),
                    radius = radius,
                )
            },
    )
}

/** 运行时长：数据到达后按秒推进，数值与单位沿基线分层排布并在变化时平滑切换。 */
@Composable
private fun UptimeBlock(
    uptime: Duration,
    running: Boolean,
) {
    val live: Duration = rememberLiveUptime(uptime = uptime, running = running)
    val segments: List<UptimeSegment> = uptimeSegments(live)
    val accessibleText: String = uptimeText(live)
    val mediumMillis: Int = MaiMotion.medium
    val mediumEasing: Easing = MaiMotion.mediumEasing
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MaiText(
            text = stringResource(R.string.home_status_uptime_label),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.ScreenSecondary,
        )
        AnimatedContent(
            targetState = segments,
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = mediumMillis)) +
                        slideInVertically(tween(durationMillis = mediumMillis, easing = mediumEasing)) { height -> height / 2 }
                ).togetherWith(
                    fadeOut(tween(durationMillis = mediumMillis)) +
                        slideOutVertically(tween(durationMillis = mediumMillis, easing = mediumEasing)) { height -> -height / 2 },
                )
            },
            label = "运行时长",
        ) { shownSegments: List<UptimeSegment> ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = accessibleText
                        },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shownSegments.forEach { segment ->
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        MaiText(
                            text = segment.value.toString(),
                            role = MaiTextRole.Numeric,
                            tone = MaiTextTone.ScreenContent,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        MaiText(
                            text = stringResource(segment.unitRes),
                            role = MaiTextRole.Label,
                            tone = MaiTextTone.ScreenSecondary,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberLiveUptime(
    uptime: Duration,
    running: Boolean,
): Duration {
    var elapsedSeconds: Long by remember(uptime) { mutableLongStateOf(0L) }
    LaunchedEffect(uptime, running) {
        elapsedSeconds = 0L
        if (!running) {
            return@LaunchedEffect
        }
        while (isActive) {
            delay(SECONDS_PER_TICK_MILLIS)
            elapsedSeconds += 1
        }
    }
    return if (running) uptime.plusSeconds(elapsedSeconds) else uptime
}

/** 功能状态的显示文字：未知与关闭分开表达。 */
@Composable
internal fun switchStateText(state: FeatureSwitchState): String =
    when (state) {
        FeatureSwitchState.Enabled -> stringResource(R.string.home_feature_enabled)
        FeatureSwitchState.Disabled -> stringResource(R.string.home_feature_disabled)
        FeatureSwitchState.Unknown -> stringResource(R.string.home_feature_unknown)
    }

private val IndicatorSize: Dp = 16.dp
private val IndicatorCoreSize: Dp = 7.dp
private const val GLOW_MIN_SCALE: Float = 0.5f
private const val GLOW_SCALE_RANGE: Float = 0.5f
private const val PULSE_CYCLE_FACTOR: Int = 3
private const val GLOW_ALPHA: Float = 0.4f
private const val SECONDS_PER_TICK_MILLIS: Long = 1_000L

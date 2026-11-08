package io.github.chinokou.maipanel.feature.home.ui.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.contract.config.FeatureSwitchState
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.expert.rawDataPrefill
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.home.domain.InstanceStatus
import io.github.chinokou.maipanel.feature.home.ui.home.serverDateTimeText
import io.github.chinokou.maipanel.feature.home.ui.home.uptimeText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

/**
 * 运行卡的 ViewModel（docs/ARCHITECTURE.md §11.1、§11.6 第 1 条）。
 *
 * 不自己轮询：运行信息由首页的运行来源共享读取，卡片只观察并转发手动重试。
 */
@HiltViewModel
internal class InstanceStatusCardViewModel
    @Inject
    constructor(
        private val repository: HomeRuntimeRepository,
    ) : ViewModel() {
        /** 共享的运行信息状态。 */
        val state: StateFlow<ContentState<HomeRuntime>> = repository.runtime

        /** 手动重试；跳过读取间隔，读取节奏与首页共用同一次请求。 */
        fun refresh() {
            viewModelScope.launch { repository.refresh(force = true) }
        }
    }

/**
 * 运行卡的一次准备（docs/ARCHITECTURE.md §11.2）。
 *
 * @param scope 卡片可用的条件。
 * @param viewModel 卡片自己的 ViewModel。
 */
@Composable
internal fun instanceStatusPresentation(
    scope: HomeCardScope,
    viewModel: InstanceStatusCardViewModel = hiltViewModel(key = "instance-status"),
): HomeCardPresentation {
    val state: ContentState<HomeRuntime> by viewModel.state.collectAsStateWithLifecycle()
    HomeBenchmarkData("instance-status", state, if (state is ContentState.Content) 1 else 0)
    return HomeCardPresentation(
        visible = true,
        content = {
            InstanceStatusBody(
                state = state,
                onRetry = viewModel::refresh,
                onViewRawData = state.viewRawData(LocalMaiNavigator.current),
            )
        },
    )
}

/**
 * 运行卡的正文：运行状态、时长、启动时间与记忆/视觉状态。
 *
 * @param state 共享运行信息。
 * @param onRetry 重试回调。
 * @param onViewRawData 打开原始数据的入口；为空时不显示。
 */
@Composable
internal fun InstanceStatusBody(
    state: ContentState<HomeRuntime>,
    onRetry: () -> Unit,
    onViewRawData: (() -> Unit)?,
) {
    MaiStateContainer(
        state = state,
        onRetry = onRetry,
        onViewRawData = onViewRawData,
        empty = {},
    ) { runtime: HomeRuntime ->
        RunStatusSection(runtime = runtime)
    }
}

/**
 * 运行状态区：呼吸状态灯与状态标签、扫描线、按秒推进的运行时长、启动时间与功能状态。
 *
 * 各分区按下标依次淡入上移；状态灯与扫描线只在运行时运动。
 */
@Composable
private fun RunStatusSection(runtime: HomeRuntime) {
    val status: InstanceStatus = runtime.status
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        StaggeredReveal(index = 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                LiveIndicator(running = status.running)
                AnimatedStatusPill(running = status.running)
            }
        }
        StaggeredReveal(index = 1) { SweepLine(running = status.running) }
        StaggeredReveal(index = 2) { UptimeBlock(uptime = status.uptime, running = status.running) }
        status.startedAt?.let { startedAt ->
            StaggeredReveal(index = 3) {
                MaiText(
                    text = stringResource(R.string.home_status_started_at, serverDateTimeText(startedAt)),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
        StaggeredReveal(index = 4) {
            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                FeaturePill(label = stringResource(R.string.home_status_memory_short), state = runtime.memoryEnabled)
                FeaturePill(label = stringResource(R.string.home_status_vlm_short), state = runtime.vlmEnabled)
            }
        }
    }
}

/** 状态灯：运行时外圈呼吸，未运行时只有色点。 */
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

/** 呼吸外圈：半径扩大时透明度下降，形成一圈缓慢的呼吸。 */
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

/** 状态标签：运行与停止切换时上滑淡入。 */
@Composable
private fun AnimatedStatusPill(running: Boolean) {
    val shortMillis: Int = MaiMotion.short
    val mediumMillis: Int = MaiMotion.medium
    val mediumEasing: Easing = MaiMotion.mediumEasing
    AnimatedContent(
        targetState = running,
        transitionSpec = {
            (
                fadeIn(tween(durationMillis = mediumMillis)) +
                    slideInVertically(tween(durationMillis = mediumMillis, easing = mediumEasing)) { height -> height / 2 }
            ).togetherWith(
                fadeOut(tween(durationMillis = shortMillis)) +
                    slideOutVertically(tween(durationMillis = shortMillis)) { height -> -height / 2 },
            )
        },
        label = "运行状态标签",
    ) { active: Boolean ->
        MaiStatusPill(
            text = stringResource(if (active) R.string.home_status_running else R.string.home_status_stopped),
            status = if (active) MaiStatus.Success else MaiStatus.Danger,
        )
    }
}

/** 扫描线：运行时一道光带在轨道上循环，停止时淡出。 */
@Composable
private fun SweepLine(running: Boolean) {
    val shortMillis: Int = MaiMotion.short
    val mediumMillis: Int = MaiMotion.medium
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(SweepHeight)
                .clip(MaiShape.pill)
                .background(MaiColor.divider),
    ) {
        AnimatedVisibility(
            visible = running,
            enter = fadeIn(tween(durationMillis = mediumMillis)),
            exit = fadeOut(tween(durationMillis = shortMillis)),
        ) {
            SweepBand()
        }
    }
}

/** 扫描光带：从左到右匀速通过，越出轨道后从左侧重新进入。 */
@Composable
private fun SweepBand() {
    val bandColor: Color = MaiColor.accent
    val transition = rememberInfiniteTransition(label = "扫描线")
    val progress: Float by
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = SWEEP_CYCLE_MILLIS, easing = LinearEasing),
                ),
            label = "扫描线进度",
        )
    Box(
        modifier =
            Modifier.fillMaxSize().drawBehind {
                val bandWidth: Float = size.width * SWEEP_BAND_FRACTION
                val left: Float = -bandWidth + (size.width + bandWidth) * progress
                drawRect(
                    color = bandColor,
                    topLeft = Offset(left, 0f),
                    size = Size(bandWidth, size.height),
                )
            },
    )
}

/** 运行时长：数据到达后按秒推进，文本变化时整体上滑切换。 */
@Composable
private fun UptimeBlock(
    uptime: Duration,
    running: Boolean,
) {
    val live: Duration = rememberLiveUptime(uptime = uptime, running = running)
    val value: String = uptimeText(live)
    val mediumMillis: Int = MaiMotion.medium
    val mediumEasing: Easing = MaiMotion.mediumEasing
    Column {
        MaiText(
            text = stringResource(R.string.home_status_uptime_label),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = mediumMillis)) +
                        slideInVertically(tween(durationMillis = mediumMillis, easing = mediumEasing)) { height -> height }
                ).togetherWith(
                    fadeOut(tween(durationMillis = mediumMillis)) +
                        slideOutVertically(tween(durationMillis = mediumMillis, easing = mediumEasing)) { height -> -height },
                )
            },
            label = "运行时长",
        ) { textValue: String ->
            MaiText(text = textValue, role = MaiTextRole.Title)
        }
    }
}

/**
 * 本地推进运行时长：服务器值到达后按秒累加，下一次刷新重新对齐。
 *
 * 服务端给出的运行时长只在刷新时刻有效；运行中用经过的秒数补齐，停走后停在服务器值。
 */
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

/** 一项功能状态：状态切换时淡入并轻微放大，颜色与图标由状态标签给出。 */
@Composable
private fun FeaturePill(
    label: String,
    state: FeatureSwitchState,
) {
    val shortMillis: Int = MaiMotion.short
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (
                fadeIn(tween(durationMillis = shortMillis)) +
                    scaleIn(tween(durationMillis = shortMillis), initialScale = PILL_SCALE_FROM)
            ).togetherWith(
                fadeOut(tween(durationMillis = shortMillis)) +
                    scaleOut(tween(durationMillis = shortMillis), targetScale = PILL_SCALE_FROM),
            )
        },
        label = "功能状态",
    ) { current: FeatureSwitchState ->
        MaiStatusPill(
            text = stringResource(R.string.home_feature_pill, label, switchStateText(current)),
            status = current.pillStatus(),
        )
    }
}

/** 功能状态对应的标签样式。 */
private fun FeatureSwitchState.pillStatus(): MaiStatus =
    when (this) {
        FeatureSwitchState.Enabled -> MaiStatus.Success
        FeatureSwitchState.Disabled -> MaiStatus.Neutral
        FeatureSwitchState.Unknown -> MaiStatus.Info
    }

/** 分区入场：按下标依次淡入并上移，内容始终占据布局，入场不改变卡片高度。 */
@Composable
private fun StaggeredReveal(
    index: Int,
    content: @Composable () -> Unit,
) {
    var visible: Boolean by remember { mutableStateOf(false) }
    val mediumMillis: Int = MaiMotion.medium
    val mediumEasing: Easing = MaiMotion.mediumEasing
    val progress: Float by
        animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec =
                tween(
                    durationMillis = mediumMillis,
                    delayMillis = index * REVEAL_STAGGER_MILLIS,
                    easing = mediumEasing,
                ),
            label = "分区入场",
        )
    LaunchedEffect(Unit) { visible = true }
    Box(
        modifier =
            Modifier.graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * RevealOffset.toPx()
            },
    ) { content() }
}

/** 功能状态的显示文字：未知与关闭分开表达。 */
@Composable
internal fun switchStateText(state: FeatureSwitchState): String =
    when (state) {
        FeatureSwitchState.Enabled -> stringResource(R.string.home_feature_enabled)
        FeatureSwitchState.Disabled -> stringResource(R.string.home_feature_disabled)
        FeatureSwitchState.Unknown -> stringResource(R.string.home_feature_unknown)
    }

/** 失败状态的原始数据入口；其他状态返回 null。 */
@Composable
internal fun ContentState<*>.viewRawData(navigator: MaiNavigator): (() -> Unit)? {
    val request: RequestSummary = (this as? ContentState.Failed)?.error?.request ?: return null
    return {
        navigator.navigate(rawDataPrefill(method = request.method, pathTemplate = request.pathTemplate))
    }
}

/** 状态灯的外框边长。 */
private val IndicatorSize: Dp = 18.dp

/** 状态灯色点的边长。 */
private val IndicatorCoreSize: Dp = 8.dp

/** 呼吸外圈的最小缩放。 */
private const val GLOW_MIN_SCALE: Float = 0.5f

/** 呼吸外圈的缩放范围。 */
private const val GLOW_SCALE_RANGE: Float = 0.5f

/** 呼吸一轮相对长时长的倍数。 */
private const val PULSE_CYCLE_FACTOR: Int = 3

/** 呼吸外圈最亮时的透明度。 */
private const val GLOW_ALPHA: Float = 0.4f

/** 扫描线的高度。 */
private val SweepHeight: Dp = 3.dp

/** 扫描光带占轨道宽度的比例。 */
private const val SWEEP_BAND_FRACTION: Float = 0.28f

/** 扫描一轮的时长。 */
private const val SWEEP_CYCLE_MILLIS: Int = 2_000

/** 功能胶囊切换时的起始缩放。 */
private const val PILL_SCALE_FROM: Float = 0.92f

/** 分区入场之间的间隔。 */
private const val REVEAL_STAGGER_MILLIS: Int = 60

/** 分区入场时从下方向上移动的距离。 */
private val RevealOffset: Dp = 8.dp

/** 运行时长推进的间隔。 */
private const val SECONDS_PER_TICK_MILLIS: Long = 1_000L

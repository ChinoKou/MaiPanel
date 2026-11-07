package io.github.chinokou.maipanel.core.ui.diagnostics

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 没有安装诊断宿主的预览与测试不登记动作。 */
public val LocalBenchmarkActions: ProvidableCompositionLocal<BenchmarkActionRegistry?> = staticCompositionLocalOf { null }

private class BenchmarkScrollCheckpoint {
    var index: Int? = null
    var offset: Int? = null
}

/** 同一回调同时供手动操作和自动执行使用，离开组合时撤销登记。 */
@Composable
public fun BenchmarkAction(
    actionId: String,
    handler: suspend (BenchmarkActionParameter, BenchmarkInvocation) -> Unit,
) {
    val registry: BenchmarkActionRegistry = LocalBenchmarkActions.current ?: return
    val latestHandler by rememberUpdatedState(handler)
    val frameClock: MonotonicFrameClock =
        checkNotNull(rememberCoroutineScope().coroutineContext[MonotonicFrameClock]) {
            "生产动作宿主必须提供 Compose 帧时钟"
        }
    DisposableEffect(registry, actionId, frameClock) {
        val registration: BenchmarkRegistration =
            registry.register(actionId) { parameter, invocation ->
                withContext(frameClock) { latestHandler(parameter, invocation) }
            }
        onDispose { registration.close() }
    }
}

/** 使用生产 LazyListState，动画请求返回并确认静止后由滚动所有者发出 SceneSettled。 */
@Composable
public fun BenchmarkLazyListAction(
    actionId: String,
    targetId: String,
    state: LazyListState,
) {
    val registry: BenchmarkActionRegistry = LocalBenchmarkActions.current ?: return
    val checkpoint = remember(state) { BenchmarkScrollCheckpoint() }
    BenchmarkAction(actionId) { parameter, invocation ->
        require(parameter.targetId == targetId)
        val startIndex: Int = state.firstVisibleItemIndex
        val startOffset: Int = state.firstVisibleItemScrollOffset
        val firstRunChange: Boolean = registry.rememberRestoration(actionId) { state.scrollToItem(startIndex, startOffset) }
        if (firstRunChange || checkpoint.index == null) {
            checkpoint.index = startIndex
            checkpoint.offset = startOffset
        }
        invocation.accept()
        var consumed: Float? = null
        try {
            when (parameter) {
                is BenchmarkActionParameter.Scroll -> {
                    consumed = state.animateScrollBy(parameter.distancePx, tween(durationMillis = parameter.durationMillis))
                }

                is BenchmarkActionParameter.RestoreScroll -> {
                    state.animateScrollToItem(checkNotNull(checkpoint.index), checkNotNull(checkpoint.offset))
                    check(state.firstVisibleItemIndex == checkpoint.index && state.firstVisibleItemScrollOffset == checkpoint.offset)
                }

                else -> {
                    error("滚动动作只接受 Scroll 或 RestoreScroll 参数")
                }
            }
        } finally {
            invocation.metadata(
                mapOf(
                    "startIndex" to startIndex.toString(),
                    "startOffsetPx" to startOffset.toString(),
                    "endIndex" to state.firstVisibleItemIndex.toString(),
                    "endOffsetPx" to state.firstVisibleItemScrollOffset.toString(),
                    "consumedDistancePx" to (consumed?.toString() ?: "unavailable-position-operation"),
                ),
            )
        }
        snapshotFlow { state.isScrollInProgress }.first { scrolling -> !scrolling }
        invocation.signal(BenchmarkSignalKind.SceneSettled)
    }
}

/** 页面数据所有者为当前实际显示的数据提供完成条件与负载信息。 */
@Composable
public fun BenchmarkData(
    targetId: String,
    producerId: String,
    ready: Boolean,
    metadata: Map<String, String> = emptyMap(),
    failureReason: String? = null,
) {
    val registry: BenchmarkActionRegistry = LocalBenchmarkActions.current ?: return
    val registration: BenchmarkDataRegistration =
        remember(registry, targetId, producerId) {
            registry.dataRegistration(targetId, producerId)
        }
    SideEffect { registration.update(BenchmarkDataSnapshot(ready, metadata, failureReason)) }
    DisposableEffect(registration) {
        onDispose { registration.close() }
    }
}

/**
 * 每个实际 Navigation 3 条目内的确认器。generation 改变会使本次布局重新执行，
 * 等待该布局及本场景 RESUMED 后发出确认；浮层由自己的运动所有者提供 settled。
 */
@Composable
public fun BenchmarkScene(
    targetId: String,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    dataReady: Boolean = true,
    motionSettled: Boolean? = null,
    registeredDataRequired: Boolean = false,
    content: @Composable () -> Unit,
) {
    val registry: BenchmarkActionRegistry? = LocalBenchmarkActions.current
    if (registry == null) {
        Box(modifier = modifier) { content() }
        return
    }
    val request by registry.invocation.collectAsState()
    val data by registry.data.collectAsState()
    val producers = data[targetId].orEmpty()
    val actualDataReady: Boolean =
        dataReady &&
            (!registeredDataRequired || producers.isNotEmpty()) && producers.values.all { snapshot -> snapshot.ready }
    val invocation: BenchmarkInvocationState? = request?.takeIf { current -> current.targetId == targetId && active }
    var layoutGeneration: Long by remember { mutableLongStateOf(0L) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val generation: Long = invocation?.generation ?: 0L
    Box(
        modifier =
            modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place(0, 0)
                    if (generation != 0L) {
                        layoutGeneration = generation
                        registry.signal(generation, BenchmarkSignalKind.TargetLaidOut)
                    }
                }
            },
    ) { content() }
    LaunchedEffect(invocation, actualDataReady, motionSettled, layoutGeneration, active) {
        val current: BenchmarkInvocationState = invocation ?: return@LaunchedEffect
        if (layoutGeneration != current.generation) return@LaunchedEffect
        if (actualDataReady) registry.signal(current.generation, BenchmarkSignalKind.DataReady)
        if (!current.actionFinished || !actualDataReady) return@LaunchedEffect
        // 下一次实际帧调度之后读取目标生命周期，确保 Navigation 3 已处理本次场景请求。
        withFrameNanos { }
        if (motionSettled == false) return@LaunchedEffect
        if (motionSettled == null) {
            lifecycle.currentStateFlow.first { state -> state == Lifecycle.State.RESUMED }
        }
        registry.signal(current.generation, BenchmarkSignalKind.SceneSettled)
    }
}

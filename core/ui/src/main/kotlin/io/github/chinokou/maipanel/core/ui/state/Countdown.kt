package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import java.time.Duration

/**
 * 限流等待的倒计时（docs/ARCHITECTURE.md §11.6 第 1 条）。
 *
 * [duration] 为 null 时值恒为 null。计时使用组合的帧时钟，按整秒递减，归零后为 null；
 * 只有 [duration] 或 [restartKey] 变化才重新开始，重组本身不重置。
 *
 * 测试在 `setContent` 之前关闭 `mainClock.autoAdvance`，再用 `advanceTimeBy` 推进，
 * 否则空闲等待会把倒计时一次走完。
 */
@Composable
public fun rememberCountdown(
    duration: Duration?,
    restartKey: Long,
): State<Duration?> {
    val remaining: MutableState<Duration?> = remember(duration, restartKey) { mutableStateOf(duration) }
    LaunchedEffect(duration, restartKey) {
        if (duration == null) {
            remaining.value = null
            return@LaunchedEffect
        }
        val totalNanos: Long = duration.toNanos()
        var elapsedNanos: Long = 0L
        // 先写回起点值，重新计时在下一帧到来前就生效。
        remaining.value = duration
        var lastFrameNanos: Long = withFrameNanos { frameTimeNanos -> frameTimeNanos }
        while (elapsedNanos < totalNanos) {
            val frameTimeNanos: Long = withFrameNanos { value -> value }
            elapsedNanos += (frameTimeNanos - lastFrameNanos).coerceAtLeast(0L)
            lastFrameNanos = frameTimeNanos
            val restNanos: Long = totalNanos - elapsedNanos
            remaining.value =
                if (restNanos <= 0L) {
                    null
                } else {
                    Duration.ofSeconds((restNanos + 999_999_999L) / 1_000_000_000L)
                }
        }
        remaining.value = null
    }
    return remaining
}

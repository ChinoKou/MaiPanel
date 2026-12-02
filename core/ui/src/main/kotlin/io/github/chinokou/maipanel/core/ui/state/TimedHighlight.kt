package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * 记住一个定时自动清除的目标定位高亮键：当 [triggerToken] 大于 0 且 [targetKey] 非空时，
 * 返回该目标键，可选先执行 [onHighlightStart]（例如滚动到可见区域），并在 [durationMillis] 毫秒后自动清除为 `null`。
 *
 * 适用于跨页跳转定位任务卡片、模型条目或错误字段后的短促视觉提示。
 */
@Composable
public fun <T> rememberTimedHighlight(
    triggerToken: Long,
    targetKey: T?,
    durationMillis: Long = DEFAULT_TIMED_HIGHLIGHT_MS,
    onHighlightStart: (suspend (T) -> Unit)? = null,
): T? {
    var highlighted: T? by remember { mutableStateOf(null) }
    val latestOnStart by rememberUpdatedState(onHighlightStart)
    LaunchedEffect(triggerToken, targetKey) {
        if (triggerToken > 0L && targetKey != null) {
            highlighted = targetKey
            try {
                latestOnStart?.invoke(targetKey)
                delay(durationMillis)
            } finally {
                if (highlighted == targetKey) {
                    highlighted = null
                }
            }
        } else {
            highlighted = null
        }
    }
    return highlighted
}

private const val DEFAULT_TIMED_HIGHLIGHT_MS: Long = 2_000L

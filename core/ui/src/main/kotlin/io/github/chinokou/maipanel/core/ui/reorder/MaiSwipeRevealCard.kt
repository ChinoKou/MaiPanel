package io.github.chinokou.maipanel.core.ui.reorder

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 左滑露出背景操作槽的卡片容器：配合外部单开状态（[revealed] 与 [onRevealChange]），确保同一列表内
 * 最多只有一张卡片处于展开态。
 *
 * @param revealed 当前条目是否处于左滑展开态。
 * @param onRevealChange 展开态变化回调（开始拖拽或吸附到展开时传 `true`，收起时传 `false`）。
 * @param actionWidth 右侧操作区总宽度。
 * @param modifier 修饰符。
 * @param enabled 是否允许左滑手势（例如批量多选或排序拖动时设为 false）。
 * @param shape 裁剪形状，默认 [MaiShape.field]。
 * @param actions 背景右侧露出的操作按钮区，参数 `canTriggerAction` 在露出比例达到防误触阈值后为 `true`。
 * @param content 前景内容槽，参数为当前的点击关闭辅助回调与水平拖拽修饰符。
 */
@Composable
public fun MaiSwipeRevealCard(
    revealed: Boolean,
    onRevealChange: (Boolean) -> Unit,
    actionWidth: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaiShape.field,
    actions: @Composable RowScope.(canTriggerAction: Boolean) -> Unit,
    content: @Composable (isSwipeOpen: Boolean, closeSwipe: () -> Unit, swipeModifier: Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val actionWidthPx: Float = with(density) { actionWidth.toPx().coerceAtLeast(1f) }
    val offsetX = remember { Animatable(0f) }
    var isDragging: Boolean by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val latestOnRevealChange by rememberUpdatedState(onRevealChange)

    LaunchedEffect(revealed, enabled, actionWidthPx, isDragging) {
        if (!enabled || (!isDragging && !revealed)) {
            if (offsetX.value != 0f) {
                offsetX.animateTo(0f)
            }
        }
    }

    val closeSwipe: () -> Unit = {
        coroutineScope.launch { offsetX.animateTo(0f) }
        latestOnRevealChange(false)
    }

    val swipeModifier: Modifier =
        Modifier
            .offset { IntOffset(x = offsetX.value.roundToInt(), y = 0) }
            .pointerInput(enabled, actionWidthPx) {
                if (!enabled) {
                    return@pointerInput
                }
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        latestOnRevealChange(true)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val next: Float = (offsetX.value + dragAmount).coerceIn(-actionWidthPx, 0f)
                        coroutineScope.launch { offsetX.snapTo(next) }
                    },
                    onDragEnd = {
                        val open: Boolean = offsetX.value <= -actionWidthPx * SWIPE_SNAP_THRESHOLD
                        latestOnRevealChange(open)
                        coroutineScope.launch {
                            try {
                                offsetX.animateTo(if (open) -actionWidthPx else 0f)
                            } finally {
                                isDragging = false
                            }
                        }
                    },
                    onDragCancel = {
                        latestOnRevealChange(false)
                        coroutineScope.launch {
                            try {
                                offsetX.animateTo(0f)
                            } finally {
                                isDragging = false
                            }
                        }
                    },
                )
            }

    val isSwipeOpen: Boolean = offsetX.value < -SWIPE_OPEN_EPSILON_PX
    val canTriggerAction: Boolean = offsetX.value <= -actionWidthPx * SWIPE_ACTION_CLICK_THRESHOLD

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(shape),
    ) {
        if (offsetX.value < -SWIPE_BACKGROUND_VISIBLE_EPSILON_PX) {
            Row(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions(canTriggerAction)
            }
        }
        content(isSwipeOpen, closeSwipe, swipeModifier)
    }
}

private const val SWIPE_SNAP_THRESHOLD: Float = 0.45f
private const val SWIPE_ACTION_CLICK_THRESHOLD: Float = 0.5f
private const val SWIPE_OPEN_EPSILON_PX: Float = 4f
private const val SWIPE_BACKGROUND_VISIBLE_EPSILON_PX: Float = 0.5f

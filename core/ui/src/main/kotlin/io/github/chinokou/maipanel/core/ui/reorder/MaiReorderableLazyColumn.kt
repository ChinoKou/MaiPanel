package io.github.chinokou.maipanel.core.ui.reorder

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.delay

/**
 * 面向长列表的懒加载垂直拖拽排序容器。
 *
 * 沿用 [MaiReorderableColumn] 的抬升缩放、兄弟条目淡化、触觉反馈与无障碍上/下移动作；
 * 长按绑定了 [MaiReorderableItemState.dragHandleModifier] 的拖拽手柄后即可上下自由挪动，
 * 拖近视口上下边缘时自动平滑滚动列表，跨越中线即时换位并以弹簧动画让位。
 */
@Composable
public fun <T> MaiReorderableLazyColumn(
    scopeKey: String,
    items: List<T>,
    keyOf: (T) -> String,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    dragEnabled: Boolean = true,
    onMoveUp: ((String) -> Unit)? = null,
    onMoveDown: ((String) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    itemSpacing: Dp = MaiSpacing.inline,
    itemContent: @Composable LazyItemScope.(index: Int, item: T, state: MaiReorderableItemState) -> Unit,
) {
    var localItems: List<T> by remember(scopeKey) { mutableStateOf(items) }
    var draggingId: String? by remember(scopeKey) { mutableStateOf(null) }
    var dragDeltaY: Float by remember(scopeKey) { mutableFloatStateOf(0f) }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val edgeThresholdPx: Float = with(density) { AUTO_SCROLL_EDGE_DP.dp.toPx() }
    val maxAutoScrollStepPx: Float = with(density) { AUTO_SCROLL_MAX_STEP_DP.dp.toPx() }
    val upLabel: String = stringResource(R.string.mai_reorder_move_up)
    val downLabel: String = stringResource(R.string.mai_reorder_move_down)

    val latestItems by rememberUpdatedState(localItems)
    val latestExternalItems by rememberUpdatedState(items)
    val latestOnReorder by rememberUpdatedState(onReorder)
    val latestDragEnabled by rememberUpdatedState(dragEnabled)

    LaunchedEffect(scopeKey, items) {
        if (draggingId == null) {
            localItems = items
        }
    }

    fun trySwapDraggedItem(activeKey: String) {
        val currentList: List<T> = latestItems
        val currentIndex: Int = currentList.indexOfFirst { keyOf(it) == activeKey }
        if (currentIndex < 0) return
        val visibleItems: List<LazyListItemInfo> = listState.layoutInfo.visibleItemsInfo
        val draggedInfo: LazyListItemInfo = visibleItems.firstOrNull { it.key == activeKey } ?: return
        val draggedCenterY: Float = draggedInfo.offset + dragDeltaY + draggedInfo.size * HALF_FACTOR

        if (currentIndex < currentList.lastIndex) {
            val belowKey: String = keyOf(currentList[currentIndex + 1])
            val belowInfo: LazyListItemInfo? = visibleItems.firstOrNull { it.key == belowKey }
            if (belowInfo != null && draggedCenterY > belowInfo.offset + belowInfo.size * HALF_FACTOR) {
                localItems =
                    currentList.toMutableList().apply {
                        add(currentIndex + 1, removeAt(currentIndex))
                    }
                dragDeltaY -= (belowInfo.offset - draggedInfo.offset).toFloat()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return
            }
        }

        if (currentIndex > 0) {
            val aboveKey: String = keyOf(currentList[currentIndex - 1])
            val aboveInfo: LazyListItemInfo? = visibleItems.firstOrNull { it.key == aboveKey }
            if (aboveInfo != null && draggedCenterY < aboveInfo.offset + aboveInfo.size * HALF_FACTOR) {
                localItems =
                    currentList.toMutableList().apply {
                        add(currentIndex - 1, removeAt(currentIndex))
                    }
                dragDeltaY += (draggedInfo.offset - aboveInfo.offset).toFloat()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    LaunchedEffect(draggingId) {
        val activeKey: String = draggingId ?: return@LaunchedEffect
        while (draggingId == activeKey) {
            val layout = listState.layoutInfo
            val draggedInfo: LazyListItemInfo? = layout.visibleItemsInfo.firstOrNull { it.key == activeKey }
            if (draggedInfo != null) {
                val viewportStart: Float = layout.viewportStartOffset.toFloat()
                val viewportEnd: Float = layout.viewportEndOffset.toFloat()
                val itemTop: Float = draggedInfo.offset + dragDeltaY
                val itemBottom: Float = itemTop + draggedInfo.size
                val scrollAmount: Float =
                    when {
                        itemBottom > viewportEnd - edgeThresholdPx && listState.canScrollForward -> {
                            val ratio: Float =
                                ((itemBottom - (viewportEnd - edgeThresholdPx)) / edgeThresholdPx).coerceIn(0.15f, 1f)
                            maxAutoScrollStepPx * ratio
                        }

                        itemTop < viewportStart + edgeThresholdPx && listState.canScrollBackward -> {
                            val ratio: Float =
                                (((viewportStart + edgeThresholdPx) - itemTop) / edgeThresholdPx).coerceIn(0.15f, 1f)
                            -maxAutoScrollStepPx * ratio
                        }

                        else -> {
                            0f
                        }
                    }
                if (scrollAmount != 0f) {
                    val consumed: Float = listState.scrollBy(scrollAmount)
                    if (consumed != 0f) {
                        dragDeltaY += consumed
                        trySwapDraggedItem(activeKey)
                    }
                }
            }
            delay(AUTO_SCROLL_TICK_MS)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        itemsIndexed(localItems, key = { _, item -> keyOf(item) }) { index, item ->
            val itemKey: String = keyOf(item)
            val isDragging: Boolean = draggingId == itemKey
            val anyDragging: Boolean = draggingId != null
            val canDrag: Boolean = dragEnabled && localItems.size > 1

            val liftProgress: Float by animateFloatAsState(
                targetValue = if (isDragging) 1f else 0f,
                animationSpec = spring(dampingRatio = LAZY_LIFT_DAMPING, stiffness = LAZY_DRAG_STIFFNESS),
                label = "maiLazyReorderLift",
            )
            val siblingDimProgress: Float by animateFloatAsState(
                targetValue = if (anyDragging && !isDragging) 1f else 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = LAZY_DRAG_STIFFNESS),
                label = "maiLazyReorderSiblingDim",
            )
            val scale: Float =
                if (liftProgress > 0f) {
                    1f + LAZY_LIFT_SCALE_DELTA * liftProgress
                } else {
                    1f - LAZY_SIBLING_SCALE_DELTA * siblingDimProgress
                }
            val rowAlpha: Float = 1f - LAZY_SIBLING_ALPHA_DELTA * siblingDimProgress
            val elevationPx: Float = with(density) { (LAZY_LIFT_ELEVATION_DP * liftProgress).dp.toPx() }
            val blurRadius: Dp = (LAZY_SIBLING_BLUR_DP * siblingDimProgress).dp
            val blurModifier: Modifier =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > MIN_LAZY_BLUR_DP.dp) {
                    Modifier.blur(blurRadius)
                } else {
                    Modifier
                }

            val dragHandleModifier: Modifier =
                Modifier.pointerInput(itemKey, canDrag) {
                    if (!canDrag) return@pointerInput
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            if (!latestDragEnabled) return@detectDragGesturesAfterLongPress
                            draggingId = itemKey
                            dragDeltaY = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, dragAmount ->
                            if (draggingId != itemKey) return@detectDragGesturesAfterLongPress
                            change.consume()
                            dragDeltaY += dragAmount.y
                            trySwapDraggedItem(itemKey)
                        },
                        onDragEnd = {
                            if (draggingId == itemKey) {
                                val finalIds: List<String> = latestItems.map(keyOf)
                                draggingId = null
                                dragDeltaY = 0f
                                latestOnReorder(finalIds)
                            }
                        },
                        onDragCancel = {
                            if (draggingId == itemKey) {
                                draggingId = null
                                dragDeltaY = 0f
                                localItems = latestExternalItems
                            }
                        },
                    )
                }

            val accessibilityActions: List<CustomAccessibilityAction> =
                buildList {
                    if (canDrag && onMoveUp != null && index > 0) {
                        add(
                            CustomAccessibilityAction(upLabel) {
                                onMoveUp(itemKey)
                                true
                            },
                        )
                    }
                    if (canDrag && onMoveDown != null && index < localItems.lastIndex) {
                        add(
                            CustomAccessibilityAction(downLabel) {
                                onMoveDown(itemKey)
                                true
                            },
                        )
                    }
                }

            val rowShape = MaiShape.card
            val placementModifier: Modifier =
                if (isDragging) {
                    Modifier
                } else {
                    Modifier.animateItem(
                        placementSpec =
                            spring(
                                dampingRatio = LAZY_PLACEMENT_DAMPING,
                                stiffness = LAZY_DRAG_STIFFNESS,
                            ),
                    )
                }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(placementModifier)
                        .zIndex(if (isDragging) Z_INDEX_LAZY_DRAGGING else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragDeltaY else 0f
                            scaleX = scale
                            scaleY = scale
                            alpha = rowAlpha
                            shadowElevation = elevationPx
                            shape = rowShape
                            clip = false
                        }.then(blurModifier)
                        .semantics {
                            if (accessibilityActions.isNotEmpty()) {
                                customActions = accessibilityActions
                            }
                        },
            ) {
                itemContent(
                    index,
                    item,
                    MaiReorderableItemState(
                        isDragging = isDragging,
                        anyDragging = anyDragging,
                        dragEnabled = canDrag,
                        dragHandleModifier = dragHandleModifier,
                    ),
                )
            }
        }
    }
}

private const val HALF_FACTOR: Float = 0.5f
private const val AUTO_SCROLL_EDGE_DP: Int = 72
private const val AUTO_SCROLL_MAX_STEP_DP: Int = 18
private const val AUTO_SCROLL_TICK_MS: Long = 16L
private const val LAZY_LIFT_DAMPING: Float = 0.78f
private const val LAZY_PLACEMENT_DAMPING: Float = 0.82f
private const val LAZY_DRAG_STIFFNESS: Float = 480f
private const val LAZY_LIFT_SCALE_DELTA: Float = 0.032f
private const val LAZY_SIBLING_SCALE_DELTA: Float = 0.015f
private const val LAZY_SIBLING_ALPHA_DELTA: Float = 0.28f
private const val LAZY_LIFT_ELEVATION_DP: Float = 10f
private const val LAZY_SIBLING_BLUR_DP: Float = 1.2f
private const val MIN_LAZY_BLUR_DP: Float = 0.05f
private const val Z_INDEX_LAZY_DRAGGING: Float = 2f

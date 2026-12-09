package io.github.chinokou.maipanel.core.ui.reorder

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.launch

/** 单个可拖拽排序条目的交互状态。 */
public class MaiReorderableItemState(
    /** 当前条目是否正被拖动。 */
    public val isDragging: Boolean,
    /** 列表内是否存在任意被拖动条目。 */
    public val anyDragging: Boolean,
    /** 当前列表是否满足可排序条件（条目数大于 1）。 */
    public val dragEnabled: Boolean,
    /** 绑定至拖拽手柄的垂直手势修饰符。 */
    public val dragHandleModifier: Modifier,
)

/**
 * 通用垂直拖拽排序列表容器（docs/ARCHITECTURE.md §11.2、§11.4）。
 *
 * 按住条目内绑定了 [MaiReorderableItemState.dragHandleModifier] 的手柄即可上下拖拽调序：
 * 被拖动项抬升缩放，其余项轻微淡化并在跨越中线时以弹簧动画让位；同时为无障碍服务注册上移与下移动作。
 */
@Composable
public fun <T> MaiReorderableColumn(
    scopeKey: String,
    items: List<T>,
    keyOf: (T) -> String,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    onMoveUp: ((String) -> Unit)? = null,
    onMoveDown: ((String) -> Unit)? = null,
    itemSpacing: Dp = MaiSpacing.inline,
    itemContent: @Composable (index: Int, item: T, state: MaiReorderableItemState) -> Unit,
) {
    var localItems: List<T> by remember(scopeKey) { mutableStateOf(items) }
    var draggingId: String? by remember(scopeKey) { mutableStateOf(null) }
    var dragDeltaY: Float by remember(scopeKey) { mutableFloatStateOf(0f) }
    val siblingAnimOffsets = remember(scopeKey) { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val itemHeightsPx = remember(scopeKey) { mutableStateMapOf<String, Int>() }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val spacingPx: Float = with(density) { itemSpacing.toPx() }
    val defaultRowHeightPx: Int = with(density) { DEFAULT_ROW_HEIGHT_DP.dp.roundToPx() }
    val upLabel: String = stringResource(R.string.mai_reorder_move_up)
    val downLabel: String = stringResource(R.string.mai_reorder_move_down)
    val latestItems by rememberUpdatedState(localItems)
    val latestExternalItems by rememberUpdatedState(items)
    val latestOnReorder by rememberUpdatedState(onReorder)

    LaunchedEffect(scopeKey, items) {
        if (draggingId == null && localItems != items) {
            val orderChanged: Boolean = localItems.map(keyOf) != items.map(keyOf)
            localItems = items
            if (orderChanged) {
                siblingAnimOffsets.clear()
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        localItems.forEachIndexed { index, item ->
            val itemKey: String = keyOf(item)
            key(itemKey) {
                val isDragging: Boolean = draggingId == itemKey
                val anyDragging: Boolean = draggingId != null
                val animOffset: Animatable<Float, AnimationVector1D>? = siblingAnimOffsets[itemKey]
                val siblingY: Float = animOffset?.value ?: 0f
                val translationY: Float = if (isDragging) dragDeltaY else siblingY
                val hasActiveMotion: Boolean = siblingY > MOTION_EPSILON_PX || siblingY < -MOTION_EPSILON_PX
                val dragEnabled: Boolean = localItems.size > 1

                val liftProgress: Float by animateFloatAsState(
                    targetValue = if (isDragging) 1f else 0f,
                    animationSpec = spring(dampingRatio = LIFT_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS),
                    label = "maiReorderLiftProgress",
                )
                val siblingDimProgress: Float by animateFloatAsState(
                    targetValue = if (anyDragging && !isDragging) 1f else 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = DRAG_SPRING_STIFFNESS),
                    label = "maiReorderSiblingDim",
                )
                val scale: Float =
                    if (liftProgress > 0f) {
                        1f + DRAG_LIFT_SCALE_DELTA * liftProgress
                    } else {
                        1f - SIBLING_DIM_SCALE_DELTA * siblingDimProgress
                    }
                val rowAlpha: Float = 1f - SIBLING_DIM_ALPHA_DELTA * siblingDimProgress
                val elevationPx: Float = with(density) { (DRAG_LIFT_ELEVATION_DP * liftProgress).dp.toPx() }
                val blurRadius: Dp = (SIBLING_BLUR_MAX_DP * siblingDimProgress).dp
                val blurModifier: Modifier =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > MIN_BLUR_DP.dp) {
                        Modifier.blur(blurRadius)
                    } else {
                        Modifier
                    }

                val dragHandleModifier: Modifier =
                    Modifier.pointerInput(itemKey, localItems.size) {
                        if (localItems.size <= 1) {
                            return@pointerInput
                        }
                        detectVerticalDragGestures(
                            onDragStart = {
                                draggingId = itemKey
                                dragDeltaY = 0f
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onVerticalDrag = { change, dragAmount ->
                                if (draggingId != itemKey) {
                                    return@detectVerticalDragGestures
                                }
                                change.consume()
                                dragDeltaY += dragAmount
                                val currentList = latestItems
                                val currentIndex = currentList.indexOfFirst { keyOf(it) == itemKey }
                                if (currentIndex < 0) {
                                    return@detectVerticalDragGestures
                                }
                                val draggedHeight = (itemHeightsPx[itemKey] ?: defaultRowHeightPx).toFloat()

                                if (currentIndex < currentList.lastIndex) {
                                    val below = currentList[currentIndex + 1]
                                    val belowKey = keyOf(below)
                                    val belowHeight = (itemHeightsPx[belowKey] ?: defaultRowHeightPx).toFloat()
                                    val swapThreshold = belowHeight * DRAG_SWAP_FRACTION + spacingPx * HALF_FACTOR
                                    if (dragDeltaY > swapThreshold) {
                                        val shift = draggedHeight + spacingPx
                                        localItems =
                                            currentList.toMutableList().apply {
                                                add(currentIndex + 1, removeAt(currentIndex))
                                            }
                                        dragDeltaY -= (belowHeight + spacingPx)
                                        val siblingAnim = siblingAnimOffsets.getOrPut(belowKey) { Animatable(0f) }
                                        coroutineScope.launch {
                                            siblingAnim.snapTo(siblingAnim.value + shift)
                                            siblingAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec =
                                                    spring(
                                                        dampingRatio = DRAG_SPRING_DAMPING,
                                                        stiffness = DRAG_SPRING_STIFFNESS,
                                                    ),
                                            )
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }

                                if (currentIndex > 0 && draggingId == itemKey) {
                                    val listAfterDown = latestItems
                                    val idx = listAfterDown.indexOfFirst { keyOf(it) == itemKey }
                                    if (idx > 0) {
                                        val above = listAfterDown[idx - 1]
                                        val aboveKey = keyOf(above)
                                        val aboveHeight = (itemHeightsPx[aboveKey] ?: defaultRowHeightPx).toFloat()
                                        val swapThreshold = aboveHeight * DRAG_SWAP_FRACTION + spacingPx * HALF_FACTOR
                                        if (dragDeltaY < -swapThreshold) {
                                            val shift = draggedHeight + spacingPx
                                            localItems =
                                                listAfterDown.toMutableList().apply {
                                                    add(idx - 1, removeAt(idx))
                                                }
                                            dragDeltaY += (aboveHeight + spacingPx)
                                            val siblingAnim = siblingAnimOffsets.getOrPut(aboveKey) { Animatable(0f) }
                                            coroutineScope.launch {
                                                siblingAnim.snapTo(siblingAnim.value - shift)
                                                siblingAnim.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec =
                                                        spring(
                                                            dampingRatio = DRAG_SPRING_DAMPING,
                                                            stiffness = DRAG_SPRING_STIFFNESS,
                                                        ),
                                                )
                                            }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                if (draggingId == itemKey) {
                                    val finalIds = latestItems.map(keyOf)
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
                        if (onMoveUp != null && index > 0) {
                            add(
                                CustomAccessibilityAction(upLabel) {
                                    onMoveUp(itemKey)
                                    true
                                },
                            )
                        }
                        if (onMoveDown != null && index < localItems.lastIndex) {
                            add(
                                CustomAccessibilityAction(downLabel) {
                                    onMoveDown(itemKey)
                                    true
                                },
                            )
                        }
                    }

                val rowShape = MaiShape.card
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .zIndex(
                                when {
                                    isDragging -> Z_INDEX_DRAGGING
                                    hasActiveMotion -> Z_INDEX_SETTLING
                                    else -> 0f
                                },
                            ).graphicsLayer {
                                this.translationY = translationY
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
                            }.onSizeChanged { size -> itemHeightsPx[itemKey] = size.height },
                ) {
                    itemContent(
                        index,
                        item,
                        MaiReorderableItemState(
                            isDragging = isDragging,
                            anyDragging = anyDragging,
                            dragEnabled = dragEnabled,
                            dragHandleModifier = dragHandleModifier,
                        ),
                    )
                }
            }
        }
    }
}

/** 统一六点拖拽排序手柄，附带无障碍描述。 */
@Composable
public fun MaiDragHandleGrip(
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.mai_reorder_drag_desc),
) {
    val dotColor: Color = MaiColor.contentSecondary
    Box(
        modifier =
            modifier
                .size(width = DRAG_HANDLE_WIDTH_DP.dp, height = DRAG_HANDLE_HEIGHT_DP.dp)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = 10.dp, height = 14.dp)) {
            val dotRadius: Float = 1.4.dp.toPx()
            val leftX: Float = size.width * 0.28f
            val rightX: Float = size.width * 0.72f
            val ys: List<Float> = listOf(size.height * 0.18f, size.height * 0.5f, size.height * 0.82f)
            ys.forEach { y ->
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(leftX, y))
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(rightX, y))
            }
        }
    }
}

private const val DEFAULT_ROW_HEIGHT_DP: Int = 64
private const val DRAG_SWAP_FRACTION: Float = 0.5f
private const val HALF_FACTOR: Float = 0.5f
private const val DRAG_SPRING_DAMPING: Float = 0.82f
private const val DRAG_SPRING_STIFFNESS: Float = 480f
private const val LIFT_SPRING_DAMPING: Float = 0.78f
private const val DRAG_LIFT_SCALE_DELTA: Float = 0.032f
private const val SIBLING_DIM_SCALE_DELTA: Float = 0.015f
private const val SIBLING_DIM_ALPHA_DELTA: Float = 0.28f
private const val DRAG_LIFT_ELEVATION_DP: Float = 10f
private const val SIBLING_BLUR_MAX_DP: Float = 1.2f
private const val MIN_BLUR_DP: Float = 0.05f
private const val MOTION_EPSILON_PX: Float = 0.5f
private const val Z_INDEX_DRAGGING: Float = 2f
private const val Z_INDEX_SETTLING: Float = 1f
private const val DRAG_HANDLE_WIDTH_DP: Int = 28
private const val DRAG_HANDLE_HEIGHT_DP: Int = 34

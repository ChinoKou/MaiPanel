package io.github.chinokou.maipanel.feature.panel.connection.ui.login

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 登录一级页整卡长按拖拽控制器：同时承担「实例列表内上下排序」与「跨区拖入/拖出自动登录槽位」。
 *
 * 复用 `MaiReorderableColumn` 的中线越界换位与邻居弹簧让位手感，同时支持长按整卡触发、
 * 抬升缩放 `1.032f`、投影 `10.dp`、其余卡片淡化与微模糊，以及统一的左滑删除展开互斥协调。
 */
@Stable
internal class InstanceDragController(
    private val scope: CoroutineScope,
    private val spacingPx: Float,
    private val defaultRowHeightPx: Int,
) {
    /** 下方实例列表的本地展示顺序（拖拽期间即时交换，松手后持久化）。 */
    var localOtherItems: List<SavedInstanceUi> by mutableStateOf(emptyList())
        private set

    /** 当前正在被长按拖动的实例 id。 */
    var draggingId: String? by mutableStateOf(null)
        private set

    /** 被拖动卡片起拖前是否位于自动登录槽位中。 */
    var draggingFromAutoSlot: Boolean by mutableStateOf(false)
        private set

    /** 当前拖动卡片相对其当前槽位的垂直偏移像素。 */
    var dragDeltaY: Float by mutableFloatStateOf(0f)
        private set

    /** 拖动卡片是否正悬停在自动登录接纳区上方（来自下方列表）。 */
    var hoveringAutoSlot: Boolean by mutableStateOf(false)
        private set

    /** 来自自动登录槽位的卡片是否已向下拖出槽位进入下方列表区。 */
    var hoveringRemoveFromAutoSlot: Boolean by mutableStateOf(false)
        private set

    /** 当前已左滑露出删除按钮的卡片 id；至多仅有一张卡片处于展开态。 */
    var swipedOpenId: String? by mutableStateOf(null)

    /** 列表内发生交换后各相邻卡片的弹簧补偿位移。 */
    val siblingAnimOffsets = mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>()

    /** 松手复位动画偏移。 */
    val settleOffsetY = Animatable(0f)

    /** 刚松手正在弹簧归位的实例 id。 */
    var settlingId: String? by mutableStateOf(null)
        private set

    private var externalOtherItems: List<SavedInstanceUi> = emptyList()
    private var initialOtherIds: List<String> = emptyList()
    private var autoSlotBounds: Rect? = null
    private var listZoneTopY: Float? = null
    private val itemBoundsById = mutableStateMapOf<String, Rect>()
    private val itemHeightsPx = mutableStateMapOf<String, Int>()
    private var dragOriginCenterY: Float = 0f
    private var totalRawDeltaY: Float = 0f

    fun syncExternalOtherItems(items: List<SavedInstanceUi>) {
        externalOtherItems = items
        if (draggingId == null) {
            if (localOtherItems.map(SavedInstanceUi::id) != items.map(SavedInstanceUi::id)) {
                siblingAnimOffsets.clear()
            }
            localOtherItems = items
        } else {
            val byId: Map<String, SavedInstanceUi> = items.associateBy(SavedInstanceUi::id)
            localOtherItems = localOtherItems.mapNotNull { existing -> byId[existing.id] }
        }
    }

    fun reportAutoSlotBounds(bounds: Rect) {
        autoSlotBounds = bounds
    }

    fun reportListZoneTop(topY: Float) {
        listZoneTopY = topY
    }

    fun reportItemBounds(
        id: String,
        bounds: Rect,
    ) {
        itemBoundsById[id] = bounds
    }

    fun reportItemHeight(
        id: String,
        heightPx: Int,
    ) {
        if (heightPx > 0) {
            itemHeightsPx[id] = heightPx
        }
    }

    fun closeSwipe() {
        swipedOpenId = null
    }

    fun startDrag(
        id: String,
        fromAutoSlot: Boolean,
    ) {
        swipedOpenId = null
        draggingId = id
        draggingFromAutoSlot = fromAutoSlot
        dragDeltaY = 0f
        totalRawDeltaY = 0f
        dragOriginCenterY = itemBoundsById[id]?.center?.y ?: 0f
        initialOtherIds = localOtherItems.map(SavedInstanceUi::id)
        hoveringAutoSlot = false
        hoveringRemoveFromAutoSlot = false
        settlingId = null
        scope.launch { settleOffsetY.snapTo(0f) }
    }

    /**
     * 更新拖拽偏移：判定跨区自动登录边界并在列表内执行实时邻居换位；返回值指示是否触发一次触觉反馈。
     */
    fun updateDrag(deltaY: Float): Boolean {
        val currentId: String = draggingId ?: return false
        dragDeltaY += deltaY
        totalRawDeltaY += deltaY
        var triggerHaptic = false

        val draggedCenterY: Float = dragOriginCenterY + totalRawDeltaY
        val slotBounds: Rect? = autoSlotBounds
        val listTop: Float? = listZoneTopY

        val previousHover: Boolean = hoveringAutoSlot || hoveringRemoveFromAutoSlot
        if (draggingFromAutoSlot) {
            val thresholdY: Float =
                when {
                    slotBounds != null && listTop != null -> (slotBounds.bottom + listTop) * HALF_FACTOR
                    slotBounds != null -> slotBounds.bottom + AUTO_EXIT_MARGIN_PX
                    else -> dragOriginCenterY + AUTO_EXIT_MARGIN_PX
                }
            hoveringAutoSlot = false
            hoveringRemoveFromAutoSlot = draggedCenterY > thresholdY
        } else {
            val thresholdY: Float =
                when {
                    slotBounds != null -> slotBounds.bottom + AUTO_ENTER_MARGIN_PX
                    listTop != null -> listTop
                    else -> dragOriginCenterY - AUTO_ENTER_MARGIN_PX
                }
            hoveringRemoveFromAutoSlot = false
            hoveringAutoSlot = draggedCenterY < thresholdY
        }
        val currentHover: Boolean = hoveringAutoSlot || hoveringRemoveFromAutoSlot
        if (currentHover != previousHover) {
            triggerHaptic = true
        }

        // 下方列表内实时中线越界换位排序（进入顶部自动登录槽位悬停时暂停列表交换）
        if (!draggingFromAutoSlot && !hoveringAutoSlot && localOtherItems.size > 1) {
            if (tryReorderWithinList(currentId)) {
                triggerHaptic = true
            }
        }
        return triggerHaptic
    }

    private fun tryReorderWithinList(itemId: String): Boolean {
        var swapped = false
        val currentList: List<SavedInstanceUi> = localOtherItems
        val currentIndex: Int = currentList.indexOfFirst { it.id == itemId }
        if (currentIndex < 0) {
            return false
        }
        val draggedHeight: Float = (itemHeightsPx[itemId] ?: defaultRowHeightPx).toFloat()

        if (currentIndex < currentList.lastIndex) {
            val below: SavedInstanceUi = currentList[currentIndex + 1]
            val belowHeight: Float = (itemHeightsPx[below.id] ?: defaultRowHeightPx).toFloat()
            val swapThreshold: Float = belowHeight * DRAG_SWAP_FRACTION + spacingPx * HALF_FACTOR
            if (dragDeltaY > swapThreshold) {
                val shift: Float = draggedHeight + spacingPx
                localOtherItems =
                    currentList.toMutableList().apply {
                        add(currentIndex + 1, removeAt(currentIndex))
                    }
                dragDeltaY -= (belowHeight + spacingPx)
                animateSiblingShift(below.id, shift)
                swapped = true
            }
        }

        val afterDownList: List<SavedInstanceUi> = localOtherItems
        val idx: Int = afterDownList.indexOfFirst { it.id == itemId }
        if (idx > 0) {
            val above: SavedInstanceUi = afterDownList[idx - 1]
            val aboveHeight: Float = (itemHeightsPx[above.id] ?: defaultRowHeightPx).toFloat()
            val swapThreshold: Float = aboveHeight * DRAG_SWAP_FRACTION + spacingPx * HALF_FACTOR
            if (dragDeltaY < -swapThreshold) {
                val shift: Float = draggedHeight + spacingPx
                localOtherItems =
                    afterDownList.toMutableList().apply {
                        add(idx - 1, removeAt(idx))
                    }
                dragDeltaY += (aboveHeight + spacingPx)
                animateSiblingShift(above.id, -shift)
                swapped = true
            }
        }
        return swapped
    }

    private fun animateSiblingShift(
        siblingId: String,
        initialOffset: Float,
    ) {
        val anim: Animatable<Float, AnimationVector1D> = siblingAnimOffsets.getOrPut(siblingId) { Animatable(0f) }
        scope.launch {
            anim.snapTo(anim.value + initialOffset)
            anim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = DRAG_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS),
            )
        }
    }

    /**
     * 结束拖拽：按起拖来源与落点分别执行「设为自动登录」「移出自动登录并插入列表」「列表顺序持久化」或回弹复位。
     */
    fun endDrag(
        onSetAutoLogin: (String?) -> Unit,
        onReorderOther: (List<String>) -> Unit,
        onMoveOutOfAutoLogin: (profileId: String, orderedOtherIds: List<String>) -> Unit,
    ) {
        val finishedId: String = draggingId ?: return
        val fromAuto: Boolean = draggingFromAutoSlot
        val shouldPin: Boolean = !fromAuto && hoveringAutoSlot
        val shouldUnpin: Boolean = fromAuto && hoveringRemoveFromAutoSlot
        val releaseDelta: Float = dragDeltaY
        val releaseCenterY: Float = dragOriginCenterY + totalRawDeltaY
        val finalOrderIds: List<String> = localOtherItems.map(SavedInstanceUi::id)
        val orderChanged: Boolean = !fromAuto && finalOrderIds != initialOtherIds

        draggingId = null
        draggingFromAutoSlot = false
        dragDeltaY = 0f
        totalRawDeltaY = 0f
        hoveringAutoSlot = false
        hoveringRemoveFromAutoSlot = false

        when {
            shouldPin -> {
                onSetAutoLogin(finishedId)
            }

            shouldUnpin -> {
                val insertionOrder: List<String> = buildInsertionOrder(finishedId, releaseCenterY, finalOrderIds)
                onMoveOutOfAutoLogin(finishedId, insertionOrder)
            }

            orderChanged -> {
                onReorderOther(finalOrderIds)
                animateSettle(finishedId, releaseDelta)
            }

            else -> {
                animateSettle(finishedId, releaseDelta)
            }
        }
    }

    fun cancelDrag() {
        val finishedId: String? = draggingId
        val releaseDelta: Float = dragDeltaY
        draggingId = null
        draggingFromAutoSlot = false
        dragDeltaY = 0f
        totalRawDeltaY = 0f
        hoveringAutoSlot = false
        hoveringRemoveFromAutoSlot = false
        localOtherItems = externalOtherItems
        if (finishedId != null) {
            animateSettle(finishedId, releaseDelta)
        }
    }

    private fun buildInsertionOrder(
        profileId: String,
        releaseCenterY: Float,
        currentOtherIds: List<String>,
    ): List<String> {
        val cleaned: MutableList<String> = currentOtherIds.filterNot { it == profileId }.toMutableList()
        var insertIndex: Int = cleaned.size
        for (index in cleaned.indices) {
            val bounds: Rect = itemBoundsById[cleaned[index]] ?: continue
            if (releaseCenterY < bounds.center.y) {
                insertIndex = index
                break
            }
        }
        cleaned.add(insertIndex, profileId)
        return cleaned
    }

    private fun animateSettle(
        finishedId: String,
        releaseDelta: Float,
    ) {
        if (releaseDelta > -MOTION_EPSILON_PX && releaseDelta < MOTION_EPSILON_PX) {
            settlingId = null
            return
        }
        settlingId = finishedId
        scope.launch {
            settleOffsetY.snapTo(releaseDelta)
            settleOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = DRAG_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS),
            )
            if (settlingId == finishedId) {
                settlingId = null
            }
        }
    }
}

@Composable
internal fun rememberInstanceDragController(
    otherInstances: List<SavedInstanceUi>,
    itemSpacing: Dp = MaiSpacing.inline,
): InstanceDragController {
    val scope: CoroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val spacingPx: Float = with(density) { itemSpacing.toPx() }
    val defaultRowHeightPx: Int = with(density) { DEFAULT_ROW_HEIGHT_DP.dp.roundToPx() }
    val controller: InstanceDragController =
        remember(scope, spacingPx, defaultRowHeightPx) {
            InstanceDragController(
                scope = scope,
                spacingPx = spacingPx,
                defaultRowHeightPx = defaultRowHeightPx,
            )
        }
    LaunchedEffect(otherInstances) {
        controller.syncExternalOtherItems(otherInstances)
    }
    return controller
}

/**
 * 整卡统一手势宿主：点击、左滑删除、长按整卡拖拽与页面上下滚动在单一手势状态机中互斥分发。
 *
 * - 短按卡片主体触发 [onCardClick]（展开/收起编辑或多选勾选，若左滑已展开则优先收起）；
 * - 水平左滑卡片露出右侧红色删除按钮；
 * - 长按整张折叠卡片任意主体位置立即起拖，支持列表内实时换位排序与跨区拖入/拖出自动登录槽位；
 * - 垂直快速滑动自动交还外层滚动容器。
 */
@Composable
internal fun InteractiveInstanceCardHost(
    profileId: String,
    inAutoLoginSlot: Boolean,
    cardClickEnabled: Boolean,
    dragEnabled: Boolean,
    swipeDeleteEnabled: Boolean,
    controller: InstanceDragController,
    onCardClick: () -> Unit,
    onSetAutoLogin: (String?) -> Unit,
    onReorderOther: (List<String>) -> Unit,
    onMoveOutOfAutoLogin: (profileId: String, orderedOtherIds: List<String>) -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (isDragging: Boolean, swipeOpen: Boolean, onCloseSwipe: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestCardClick by rememberUpdatedState(onCardClick)
    val latestSetAuto by rememberUpdatedState(onSetAutoLogin)
    val latestReorder by rememberUpdatedState(onReorderOther)
    val latestMoveOut by rememberUpdatedState(onMoveOutOfAutoLogin)
    val latestDelete by rememberUpdatedState(onRequestDelete)
    val latestCardClickEnabled by rememberUpdatedState(cardClickEnabled)
    val latestDragEnabled by rememberUpdatedState(dragEnabled)
    val latestSwipeEnabled by rememberUpdatedState(swipeDeleteEnabled)

    val isDragging: Boolean = controller.draggingId == profileId
    val isSettling: Boolean = controller.settlingId == profileId
    val anyDragging: Boolean = controller.draggingId != null
    val siblingAnim: Animatable<Float, AnimationVector1D>? = controller.siblingAnimOffsets[profileId]
    val siblingY: Float = siblingAnim?.value ?: 0f
    val hasActiveMotion: Boolean = siblingY > MOTION_EPSILON_PX || siblingY < -MOTION_EPSILON_PX

    val actionWidthPx: Float = with(density) { SWIPE_DELETE_WIDTH_DP.dp.toPx() }
    val swipeOffsetX = remember(profileId) { Animatable(0f) }
    val isSwipeOpen: Boolean = controller.swipedOpenId == profileId

    val closeSwipe: () -> Unit = {
        controller.swipedOpenId = null
        scope.launch {
            swipeOffsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = SWIPE_SPRING_DAMPING, stiffness = SWIPE_SPRING_STIFFNESS),
            )
        }
    }

    LaunchedEffect(isSwipeOpen, swipeDeleteEnabled, anyDragging) {
        if (!swipeDeleteEnabled || anyDragging) {
            if (controller.swipedOpenId == profileId) {
                controller.swipedOpenId = null
            }
            if (swipeOffsetX.value != 0f) {
                swipeOffsetX.animateTo(0f, spring(dampingRatio = SWIPE_SPRING_DAMPING, stiffness = SWIPE_SPRING_STIFFNESS))
            }
        } else if (!isSwipeOpen && swipeOffsetX.value != 0f) {
            swipeOffsetX.animateTo(0f, spring(dampingRatio = SWIPE_SPRING_DAMPING, stiffness = SWIPE_SPRING_STIFFNESS))
        }
    }

    val liftProgress: Float by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = LIFT_SPRING_DAMPING, stiffness = DRAG_SPRING_STIFFNESS),
        label = "loginDragLift",
    )
    val siblingDimProgress: Float by animateFloatAsState(
        targetValue = if (anyDragging && !isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = DRAG_SPRING_STIFFNESS),
        label = "loginDragSiblingDim",
    )

    val scale: Float =
        if (liftProgress > 0f) {
            1f + DRAG_LIFT_SCALE_DELTA * liftProgress
        } else {
            1f - SIBLING_DIM_SCALE_DELTA * siblingDimProgress
        }
    val alpha: Float = 1f - SIBLING_DIM_ALPHA_DELTA * siblingDimProgress
    val elevationPx: Float = with(density) { (DRAG_LIFT_ELEVATION_DP * liftProgress).dp.toPx() }
    val blurRadius: Dp = (SIBLING_BLUR_MAX_DP * siblingDimProgress).dp
    val blurModifier: Modifier =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > MIN_BLUR_DP.dp) {
            Modifier.blur(blurRadius)
        } else {
            Modifier
        }

    val translationY: Float =
        when {
            isDragging -> controller.dragDeltaY
            isSettling -> controller.settleOffsetY.value
            else -> siblingY
        }

    val unifiedGestureModifier: Modifier =
        if (cardClickEnabled || dragEnabled || swipeDeleteEnabled) {
            Modifier.pointerInput(profileId, inAutoLoginSlot, actionWidthPx) {
                awaitEachGesture {
                    val down: PointerInputChange = awaitFirstDown(requireUnconsumed = true)
                    val startPos: Offset = down.position
                    val touchSlop: Float = viewConfiguration.touchSlop
                    val longPressTimeoutMs: Long = viewConfiguration.longPressTimeoutMillis
                    val swipeOpenAtDown: Boolean = controller.swipedOpenId == profileId

                    val decision: CardGestureDecision =
                        withTimeoutOrNull(longPressTimeoutMs) {
                            var resolved: CardGestureDecision? = null
                            while (resolved == null) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change: PointerInputChange? = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    resolved = CardGestureDecision.Cancelled
                                } else if (change.changedToUpIgnoreConsumed()) {
                                    resolved =
                                        if (change.isConsumed) {
                                            CardGestureDecision.Cancelled
                                        } else {
                                            CardGestureDecision.Tap
                                        }
                                } else if (change.isConsumed) {
                                    resolved = CardGestureDecision.Cancelled
                                } else {
                                    val dx: Float = change.position.x - startPos.x
                                    val dy: Float = change.position.y - startPos.y
                                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                                        resolved =
                                            if (abs(dx) > abs(dy) && latestSwipeEnabled) {
                                                CardGestureDecision.HorizontalSwipe(dx)
                                            } else {
                                                CardGestureDecision.VerticalScroll
                                            }
                                    }
                                }
                            }
                            resolved
                        } ?: CardGestureDecision.LongPress

                    when (decision) {
                        CardGestureDecision.Tap -> {
                            if (swipeOpenAtDown) {
                                closeSwipe()
                            } else if (latestCardClickEnabled) {
                                latestCardClick()
                            }
                        }

                        CardGestureDecision.LongPress -> {
                            if (latestDragEnabled && !swipeOpenAtDown) {
                                controller.startDrag(id = profileId, fromAutoSlot = inAutoLoginSlot)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val completed: Boolean =
                                    drag(down.id) { change ->
                                        val deltaY: Float = change.positionChange().y
                                        change.consume()
                                        if (controller.draggingId == profileId && controller.updateDrag(deltaY)) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                if (completed) {
                                    controller.endDrag(
                                        onSetAutoLogin = latestSetAuto,
                                        onReorderOther = latestReorder,
                                        onMoveOutOfAutoLogin = latestMoveOut,
                                    )
                                } else {
                                    controller.cancelDrag()
                                }
                            }
                        }

                        is CardGestureDecision.HorizontalSwipe -> {
                            if (controller.swipedOpenId != null && controller.swipedOpenId != profileId) {
                                controller.swipedOpenId = null
                            }
                            val firstNext: Float = (swipeOffsetX.value + decision.initialDx).coerceIn(-actionWidthPx, 0f)
                            scope.launch { swipeOffsetX.snapTo(firstNext) }
                            val completed: Boolean =
                                horizontalDrag(down.id) { change ->
                                    val deltaX: Float = change.positionChange().x
                                    val next: Float = (swipeOffsetX.value + deltaX).coerceIn(-actionWidthPx, 0f)
                                    if (next != swipeOffsetX.value) {
                                        change.consume()
                                        scope.launch { swipeOffsetX.snapTo(next) }
                                    }
                                }
                            if (completed) {
                                val openThreshold: Float = -actionWidthPx * SWIPE_OPEN_THRESHOLD
                                val shouldOpen: Boolean = swipeOffsetX.value < openThreshold
                                controller.swipedOpenId = if (shouldOpen) profileId else null
                                scope.launch {
                                    swipeOffsetX.animateTo(
                                        targetValue = if (shouldOpen) -actionWidthPx else 0f,
                                        animationSpec =
                                            spring(dampingRatio = SWIPE_SPRING_DAMPING, stiffness = SWIPE_SPRING_STIFFNESS),
                                    )
                                }
                            } else {
                                closeSwipe()
                            }
                        }

                        CardGestureDecision.VerticalScroll,
                        CardGestureDecision.Cancelled,
                        -> {}
                    }
                }
            }
        } else {
            Modifier
        }

    val cardShape = MaiShape.card
    val revealFraction: Float = (-swipeOffsetX.value / actionWidthPx).coerceIn(0f, 1f)
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    if (!isDragging && !isSettling) {
                        controller.reportItemBounds(profileId, coordinates.boundsInRoot())
                    }
                }.onSizeChanged { size ->
                    controller.reportItemHeight(profileId, size.height)
                }.zIndex(
                    when {
                        isDragging -> Z_INDEX_DRAGGING
                        isSettling || hasActiveMotion -> Z_INDEX_SETTLING
                        else -> 0f
                    },
                ).graphicsLayer {
                    this.translationY = translationY
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    shadowElevation = elevationPx
                    shape = cardShape
                    clip = false
                }.then(blurModifier),
    ) {
        // 底层右侧露出的红色删除按钮（左滑展开时显现）
        if (swipeDeleteEnabled && revealFraction > 0.02f) {
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .clip(cardShape),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier =
                        Modifier
                            .width((SWIPE_DELETE_WIDTH_DP - 6).dp)
                            .fillMaxHeight()
                            .clip(cardShape)
                            .background(MaiColor.danger)
                            .clickable(
                                role = Role.Button,
                                onClick = {
                                    controller.swipedOpenId = null
                                    scope.launch { swipeOffsetX.snapTo(0f) }
                                    latestDelete()
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Action.delete,
                            contentDescription = null,
                            tint = MaiColor.onDanger,
                            modifier = Modifier.size(16.dp),
                        )
                        MaiText(
                            text = stringResource(R.string.connection_action_delete),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.OnDanger,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // 前景实例卡片本体（承载统一手势状态机）
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(x = swipeOffsetX.value.roundToInt(), y = 0) }
                    .then(unifiedGestureModifier),
        ) {
            content(isDragging, isSwipeOpen, closeSwipe)
        }
    }
}

private sealed interface CardGestureDecision {
    data object Tap : CardGestureDecision

    data object LongPress : CardGestureDecision

    data class HorizontalSwipe(
        val initialDx: Float,
    ) : CardGestureDecision

    data object VerticalScroll : CardGestureDecision

    data object Cancelled : CardGestureDecision
}

private const val DEFAULT_ROW_HEIGHT_DP: Int = 68
private const val DRAG_SWAP_FRACTION: Float = 0.5f
private const val HALF_FACTOR: Float = 0.5f
private const val AUTO_ENTER_MARGIN_PX: Float = 36f
private const val AUTO_EXIT_MARGIN_PX: Float = 16f
private const val DRAG_SPRING_DAMPING: Float = 0.82f
private const val DRAG_SPRING_STIFFNESS: Float = 480f
private const val LIFT_SPRING_DAMPING: Float = 0.78f
private const val SWIPE_SPRING_DAMPING: Float = 0.86f
private const val SWIPE_SPRING_STIFFNESS: Float = 520f
private const val SWIPE_DELETE_WIDTH_DP: Int = 78
private const val SWIPE_OPEN_THRESHOLD: Float = 0.42f
private const val DRAG_LIFT_SCALE_DELTA: Float = 0.032f
private const val SIBLING_DIM_SCALE_DELTA: Float = 0.015f
private const val SIBLING_DIM_ALPHA_DELTA: Float = 0.28f
private const val DRAG_LIFT_ELEVATION_DP: Float = 10f
private const val SIBLING_BLUR_MAX_DP: Float = 1.2f
private const val MIN_BLUR_DP: Float = 0.05f
private const val MOTION_EPSILON_PX: Float = 0.5f
private const val Z_INDEX_DRAGGING: Float = 10f
private const val Z_INDEX_SETTLING: Float = 4f

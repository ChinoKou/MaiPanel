package io.github.chinokou.maipanel.core.ui.log

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chinokou.maipanel.core.designsystem.component.MaiScrollToBottomButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.ui.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 面向移动端的日志示波屏容器（docs/ARCHITECTURE.md §11.5）。
 *
 * 支持三种排版模式：
 * - [LogTextWrapMode.Wrap]：按屏幕宽度自动折行显示全文；
 * - [LogTextWrapMode.CompactPreview]：每条正文最多折行 3 行，点按查看全文；
 * - [LogTextWrapMode.SingleLineScroll]：禁用按屏幕宽度的自动折行并保留日志原始换行，接入原生物理衰减曲线与四边弹性回弹的自由拖动与惯性滑行。
 */
@Composable
public fun MaiLogViewer(
    items: List<LogRenderItem>,
    listState: LazyListState,
    typographyConfig: LogViewerTypographyConfig,
    searchQuery: String,
    jumpToBottomProgress: Float,
    pendingNewCount: Int,
    emptyText: String,
    onSelectItem: (LogRenderItem) -> Unit,
    onJumpToBottom: () -> Unit,
    modifier: Modifier = Modifier,
    fullBleed: Boolean = true,
    onUserScrollActiveChanged: (Boolean) -> Unit = {},
    jumpButtonTag: String = "",
    rowTagPrefix: String = "",
) {
    val scopeColor: Color = MaiColor.scope
    val defaultScopeText: Color = MaiColor.scopeText
    val accentHighlightColor: Color = MaiColor.accent
    val accentTextHighlight: Color = MaiColor.accentText
    val baseCodeStyle: TextStyle = MaiTypography.code
    val coroutineScope: CoroutineScope = rememberCoroutineScope()
    val splineDecay: DecayAnimationSpec<Float> = rememberSplineBasedDecay()
    val horizontalOverscroll: OverscrollEffect? = rememberOverscrollEffect()
    val verticalOverscroll: OverscrollEffect? = rememberOverscrollEffect()

    val isSingleLine2D: Boolean = typographyConfig.wrapMode == LogTextWrapMode.SingleLineScroll
    val horizontalScrollPx: MutableFloatState = remember { mutableFloatStateOf(0f) }
    val contentWidthByKey: MutableMap<String, Int> = remember { HashMap() }
    val maxContentWidthRef: IntArray = remember { IntArray(1) }
    val lastViewportWidthRef: IntArray = remember { IntArray(1) }
    val maxOverflowPxRef: FloatArray = remember { FloatArray(1) }

    LaunchedEffect(isSingleLine2D, typographyConfig.fontSizeSp) {
        contentWidthByKey.clear()
        maxContentWidthRef[0] = 0
        maxOverflowPxRef[0] = 0f
        if (!isSingleLine2D) {
            horizontalScrollPx.floatValue = 0f
            onUserScrollActiveChanged(false)
        }
    }

    LaunchedEffect(items, isSingleLine2D) {
        if (!isSingleLine2D) {
            return@LaunchedEffect
        }
        val activeKeys: HashSet<String> = HashSet(items.size)
        items.forEach { entry -> activeKeys.add(entry.key) }
        contentWidthByKey.keys.retainAll(activeKeys)
        val retainedMaxWidth: Int = contentWidthByKey.values.maxOrNull() ?: 0
        maxContentWidthRef[0] = retainedMaxWidth
        val updatedOverflow: Float = (retainedMaxWidth - lastViewportWidthRef[0]).coerceAtLeast(0).toFloat()
        maxOverflowPxRef[0] = updatedOverflow
        if (horizontalScrollPx.floatValue > updatedOverflow) {
            horizontalScrollPx.floatValue = updatedOverflow
        }
    }

    val reportRowDimensions: (String, Int, Int) -> Unit =
        remember {
            { key, contentWidth, viewportWidth ->
                val viewportChanged: Boolean = lastViewportWidthRef[0] != viewportWidth
                if (viewportChanged) {
                    lastViewportWidthRef[0] = viewportWidth
                }
                val previousContentWidth: Int? = contentWidthByKey[key]
                if (previousContentWidth != contentWidth || viewportChanged) {
                    contentWidthByKey[key] = contentWidth
                    val maxWidth: Int =
                        if (previousContentWidth == null || contentWidth >= maxContentWidthRef[0]) {
                            max(maxContentWidthRef[0], contentWidth)
                        } else if (previousContentWidth == maxContentWidthRef[0]) {
                            contentWidthByKey.values.maxOrNull() ?: 0
                        } else {
                            maxContentWidthRef[0]
                        }
                    maxContentWidthRef[0] = maxWidth
                    maxOverflowPxRef[0] = (maxWidth - viewportWidth).coerceAtLeast(0).toFloat()
                }
            }
        }

    val effectiveHorizontalOffsetProvider: () -> Float =
        remember {
            { horizontalScrollPx.floatValue.coerceIn(0f, maxOverflowPxRef[0]) }
        }

    val twoDimensionalScrollModifier: Modifier =
        if (isSingleLine2D) {
            Modifier.twoDimensionalScroll(
                listState = listState,
                coroutineScope = coroutineScope,
                splineDecay = splineDecay,
                horizontalOverscroll = horizontalOverscroll,
                verticalOverscroll = verticalOverscroll,
                horizontalScrollPx = horizontalScrollPx,
                maxOverflowPxRef = maxOverflowPxRef,
                onUserScrollActiveChanged = onUserScrollActiveChanged,
            )
        } else {
            Modifier
        }

    val viewerContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(MaiSpacing.page),
                    contentAlignment = Alignment.Center,
                ) {
                    MaiText(
                        text = emptyText,
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.ScopeContent,
                    )
                }
            } else {
                val listModifier: Modifier =
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (isSingleLine2D) {
                                Modifier
                                    .overscroll(verticalOverscroll)
                                    .overscroll(horizontalOverscroll)
                            } else {
                                Modifier
                            },
                        ).then(twoDimensionalScrollModifier)
                LazyColumn(
                    state = listState,
                    userScrollEnabled = !isSingleLine2D,
                    modifier = listModifier,
                    contentPadding = PaddingValues(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(typographyConfig.lineSpacingDp.dp),
                ) {
                    items(
                        items = items,
                        key = { entry -> entry.key },
                    ) { entry ->
                        LogEntryRow(
                            item = entry,
                            typographyConfig = typographyConfig,
                            searchQuery = searchQuery,
                            scopeBackground = scopeColor,
                            defaultTextColor = defaultScopeText,
                            highlightBackground = accentHighlightColor.copy(alpha = 0.24f),
                            highlightTextColor = accentTextHighlight,
                            baseCodeStyle = baseCodeStyle,
                            horizontalOffsetPxProvider = effectiveHorizontalOffsetProvider,
                            onReportRowDimensions = reportRowDimensions,
                            onClick = { onSelectItem(entry) },
                            modifier =
                                if (rowTagPrefix.isNotEmpty()) {
                                    Modifier.testTag("$rowTagPrefix${entry.key}")
                                } else {
                                    Modifier
                                },
                        )
                    }
                }
            }

            val jumpContentDescription: String =
                if (pendingNewCount > 0) {
                    stringResource(R.string.mai_log_jump_to_bottom_count, pendingNewCount)
                } else {
                    stringResource(R.string.mai_log_jump_to_bottom)
                }
            MaiScrollToBottomButton(
                progress = jumpToBottomProgress,
                onClick = onJumpToBottom,
                contentDescription = jumpContentDescription,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = JUMP_BUTTON_INSET_DP.dp, bottom = JUMP_BUTTON_INSET_DP.dp)
                        .let { base -> if (jumpButtonTag.isNotEmpty()) base.testTag(jumpButtonTag) else base },
            )
        }
    }

    if (fullBleed) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(scopeColor),
        ) {
            viewerContent()
        }
    } else {
        MaiSurface(
            kind = MaiSurfaceKind.Scope,
            modifier = modifier.fillMaxSize(),
        ) {
            viewerContent()
        }
    }
}

/**
 * 构造单行全向滑动的二维自由拖动手势与双轴物理衰减控制器：
 * - 跨越 `touchSlop` 后立即扣减阈值并顺滑起步；
 * - 松手后 X/Y 双轴分别按系统 [splineDecay] 并行惯性滑行，单轴撞边时各自转入对应方向的弹性回弹，另一轴继续滑行。
 */
@Composable
private fun Modifier.twoDimensionalScroll(
    listState: LazyListState,
    coroutineScope: CoroutineScope,
    splineDecay: DecayAnimationSpec<Float>,
    horizontalOverscroll: OverscrollEffect?,
    verticalOverscroll: OverscrollEffect?,
    horizontalScrollPx: MutableFloatState,
    maxOverflowPxRef: FloatArray,
    onUserScrollActiveChanged: (Boolean) -> Unit,
): Modifier =
    this.then(
        remember(listState, splineDecay, horizontalOverscroll, verticalOverscroll) {
            Modifier.pointerInput(listState, splineDecay, horizontalOverscroll, verticalOverscroll) {
                var activeFlingJob: Job? = null
                var gestureGeneration: Long = 0L

                fun consumeHorizontalStep(
                    dx: Float,
                    source: NestedScrollSource,
                    allowEdgeOverscroll: Boolean,
                ): Float {
                    if (dx == 0f) {
                        return 0f
                    }
                    val maxOffset: Float = maxOverflowPxRef[0]
                    if (maxOffset <= 0f) {
                        return 0f
                    }
                    val selfScroll: (Offset) -> Offset = { available ->
                        val prevX: Float = horizontalScrollPx.floatValue.coerceIn(0f, maxOffset)
                        val nextX: Float = (prevX - available.x).coerceIn(0f, maxOffset)
                        horizontalScrollPx.floatValue = nextX
                        Offset(x = -(nextX - prevX), y = 0f)
                    }
                    val effect: OverscrollEffect? = horizontalOverscroll
                    if (effect == null) {
                        return selfScroll(Offset(dx, 0f)).x
                    }
                    val prevX: Float = horizontalScrollPx.floatValue.coerceIn(0f, maxOffset)
                    val hitsEdge: Boolean = (prevX <= EDGE_TOLERANCE_PX && dx > 0f) || (prevX >= maxOffset - EDGE_TOLERANCE_PX && dx < 0f)
                    return if (!hitsEdge || allowEdgeOverscroll || effect.isInProgress) {
                        effect.applyToScroll(Offset(dx, 0f), source, selfScroll).x
                    } else {
                        selfScroll(Offset(dx, 0f)).x
                    }
                }

                fun consumeVerticalStep(
                    dy: Float,
                    source: NestedScrollSource,
                ): Float {
                    if (dy == 0f) {
                        return 0f
                    }
                    val selfScroll: (Offset) -> Offset = { available ->
                        val consumedListDelta: Float = listState.dispatchRawDelta(-available.y)
                        Offset(x = 0f, y = -consumedListDelta)
                    }
                    val effect: OverscrollEffect? = verticalOverscroll
                    return if (effect != null) {
                        effect.applyToScroll(Offset(0f, dy), source, selfScroll).y
                    } else {
                        selfScroll(Offset(0f, dy)).y
                    }
                }

                fun applyDragDelta(delta: Offset) {
                    val horizontalIntent: Boolean = abs(delta.x) >= abs(delta.y) * HORIZONTAL_OVERSCROLL_RATIO
                    consumeHorizontalStep(
                        dx = delta.x,
                        source = NestedScrollSource.UserInput,
                        allowEdgeOverscroll = horizontalIntent,
                    )
                    consumeVerticalStep(dy = delta.y, source = NestedScrollSource.UserInput)
                }

                awaitEachGesture {
                    val down: PointerInputChange = awaitFirstDown(requireUnconsumed = false)
                    gestureGeneration += 1L
                    val currentGeneration: Long = gestureGeneration
                    activeFlingJob?.cancel()
                    activeFlingJob = null

                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPointerInputChange(down)

                    var activePointerId: PointerId = down.id
                    var dragOrigin: Offset = down.position
                    var dragging = false
                    val touchSlop: Float = viewConfiguration.touchSlop

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedChanges = event.changes.filter { candidate -> candidate.pressed }
                        if (pressedChanges.isEmpty()) {
                            break
                        }
                        val current: PointerInputChange? =
                            pressedChanges.firstOrNull { candidate -> candidate.id == activePointerId }
                        val change: PointerInputChange =
                            if (current != null) {
                                current
                            } else {
                                val nextPointer = pressedChanges.first()
                                activePointerId = nextPointer.id
                                dragOrigin = nextPointer.position
                                velocityTracker.resetTracking()
                                velocityTracker.addPointerInputChange(nextPointer)
                                nextPointer
                            }

                        velocityTracker.addPointerInputChange(change)

                        if (!dragging) {
                            val sinceOrigin: Offset = change.position - dragOrigin
                            val distance: Float = sinceOrigin.getDistance()
                            if (distance > touchSlop) {
                                dragging = true
                                onUserScrollActiveChanged(true)
                                change.consume()
                                val slopVector: Offset = sinceOrigin * (touchSlop / distance)
                                applyDragDelta(sinceOrigin - slopVector)
                            }
                        } else {
                            val delta: Offset = change.positionChange()
                            if (delta != Offset.Zero) {
                                change.consume()
                                applyDragDelta(delta)
                            }
                        }
                    }

                    if (dragging) {
                        val maxVel: Float = viewConfiguration.maximumFlingVelocity
                        val minVel: Float = max(viewConfiguration.minimumFlingVelocity, MIN_AXIS_FLING_VELOCITY_PX)
                        val velocity: Velocity = velocityTracker.calculateVelocity(Velocity(maxVel, maxVel))
                        val rawVx: Float = if (abs(velocity.x) > minVel && maxOverflowPxRef[0] > 0f) velocity.x else 0f
                        val horizontalIntent: Boolean = abs(rawVx) >= abs(velocity.y) * HORIZONTAL_FLING_RATIO
                        val vx: Float = if (horizontalIntent || horizontalOverscroll?.isInProgress == true) rawVx else 0f
                        val vy: Float = if (abs(velocity.y) > minVel) velocity.y else 0f

                        activeFlingJob =
                            coroutineScope.launch {
                                try {
                                    coroutineScope {
                                        if (vx != 0f || horizontalOverscroll?.isInProgress == true) {
                                            launch {
                                                runAxisFlingWithOverscroll(
                                                    initialVelocity = vx,
                                                    overscroll = horizontalOverscroll,
                                                    splineDecay = splineDecay,
                                                    toVelocity = { speed -> Velocity(x = speed, y = 0f) },
                                                    fromVelocity = { vel -> vel.x },
                                                    toOffset = { dist -> Offset(x = dist, y = 0f) },
                                                    fromOffset = { off -> off.x },
                                                    consumeSelf = { step, source ->
                                                        consumeHorizontalStep(
                                                            dx = step,
                                                            source = source,
                                                            allowEdgeOverscroll = true,
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                        if (vy != 0f || verticalOverscroll?.isInProgress == true) {
                                            launch {
                                                runAxisFlingWithOverscroll(
                                                    initialVelocity = vy,
                                                    overscroll = verticalOverscroll,
                                                    splineDecay = splineDecay,
                                                    toVelocity = { speed -> Velocity(x = 0f, y = speed) },
                                                    fromVelocity = { vel -> vel.y },
                                                    toOffset = { dist -> Offset(x = 0f, y = dist) },
                                                    fromOffset = { off -> off.y },
                                                    consumeSelf = { step, source ->
                                                        consumeVerticalStep(dy = step, source = source)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                } finally {
                                    if (gestureGeneration == currentGeneration) {
                                        onUserScrollActiveChanged(false)
                                    }
                                }
                            }
                    }
                }
            }
        },
    )

private suspend fun runAxisFlingWithOverscroll(
    initialVelocity: Float,
    overscroll: OverscrollEffect?,
    splineDecay: DecayAnimationSpec<Float>,
    toVelocity: (Float) -> Velocity,
    fromVelocity: (Velocity) -> Float,
    toOffset: (Float) -> Offset,
    fromOffset: (Offset) -> Float,
    consumeSelf: (Float, NestedScrollSource) -> Float,
) {
    if (overscroll == null) {
        performSingleAxisSplineDecay(
            initialVelocity = initialVelocity,
            splineDecay = splineDecay,
            consumeStep = { step -> consumeSelf(step, NestedScrollSource.SideEffect) },
        )
        return
    }
    overscroll.applyToFling(toVelocity(initialVelocity)) { available ->
        val startSpeed: Float = fromVelocity(available)
        val leftover: Float =
            performSingleAxisSplineDecay(
                initialVelocity = startSpeed,
                splineDecay = splineDecay,
                consumeStep = { step ->
                    val consumedOffset: Offset =
                        overscroll.applyToScroll(
                            delta = toOffset(step),
                            source = NestedScrollSource.SideEffect,
                        ) { remaining ->
                            toOffset(consumeSelf(fromOffset(remaining), NestedScrollSource.SideEffect))
                        }
                    fromOffset(consumedOffset)
                },
            )
        toVelocity(startSpeed - leftover)
    }
}

private suspend fun performSingleAxisSplineDecay(
    initialVelocity: Float,
    splineDecay: DecayAnimationSpec<Float>,
    consumeStep: (Float) -> Float,
): Float {
    if (abs(initialVelocity) <= 1f) {
        return initialVelocity
    }
    var lastValue = 0f
    var velocityLeft: Float = initialVelocity
    val animationState = AnimationState(initialValue = 0f, initialVelocity = initialVelocity)
    try {
        animationState.animateDecay(splineDecay) {
            val step: Float = value - lastValue
            val consumed: Float = consumeStep(step)
            lastValue = value
            velocityLeft = velocity
            if (abs(step - consumed) > BOUNDARY_STOP_TOLERANCE_PX) {
                cancelAnimation()
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    }
    return velocityLeft
}

@Composable
private fun LogEntryRow(
    item: LogRenderItem,
    typographyConfig: LogViewerTypographyConfig,
    searchQuery: String,
    scopeBackground: Color,
    defaultTextColor: Color,
    highlightBackground: Color,
    highlightTextColor: Color,
    baseCodeStyle: TextStyle,
    horizontalOffsetPxProvider: () -> Float,
    onReportRowDimensions: (key: String, contentWidth: Int, viewportWidth: Int) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val levelAccent: Color = levelColor(level = item.level, defaultColor = defaultTextColor)
    val isErrorRow: Boolean = item.level == LogLevelDisplay.Error || item.level == LogLevelDisplay.Critical
    val rowBackground: Color =
        if (isErrorRow) {
            MaiColor.danger.copy(alpha = 0.10f)
        } else {
            Color.Transparent
        }
    val moduleColor: Color =
        remember(item.moduleHexColor, scopeBackground, defaultTextColor) {
            val rawColor: Color? = parseHexColorOrNull(item.moduleHexColor)
            if (rawColor != null) {
                ensureContrastOnSurface(foreground = rawColor, background = scopeBackground)
            } else {
                defaultTextColor
            }
        }
    val messageColor: Color =
        when (item.level) {
            LogLevelDisplay.Critical -> ensureContrastOnSurface(MaiColor.danger, scopeBackground)
            LogLevelDisplay.Error -> ensureContrastOnSurface(MaiColor.dangerText, scopeBackground)
            LogLevelDisplay.Debug -> defaultTextColor.copy(alpha = 0.78f)
            LogLevelDisplay.Info, LogLevelDisplay.Warning -> defaultTextColor
        }
    val bodyFontSizeSp: Float = typographyConfig.fontSizeSp.toFloat()
    val metaFontSizeSp: Float = (typographyConfig.fontSizeSp - 1).coerceAtLeast(10).toFloat()
    val messageTextStyle: TextStyle =
        baseCodeStyle.copy(
            fontSize = bodyFontSizeSp.sp,
            lineHeight = (bodyFontSizeSp * 1.45f).sp,
            color = messageColor,
        )
    val isSingleLineMode: Boolean = typographyConfig.wrapMode == LogTextWrapMode.SingleLineScroll
    val normalizedMessage: String =
        remember(item.message) {
            normalizeLogMessageLineEndings(item.message)
        }
    val highlightedMessage: AnnotatedString =
        remember(normalizedMessage, searchQuery, highlightBackground, highlightTextColor) {
            buildHighlightedText(
                text = normalizedMessage,
                query = searchQuery,
                highlightBackground = highlightBackground,
                highlightTextColor = highlightTextColor,
            )
        }
    val highlightedModule: AnnotatedString =
        remember(item.moduleLabel, searchQuery, highlightBackground, highlightTextColor) {
            buildHighlightedText(
                text = item.moduleLabel,
                query = searchQuery,
                highlightBackground = highlightBackground,
                highlightTextColor = highlightTextColor,
            )
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(rowBackground)
                .drawBehind {
                    if (isErrorRow) {
                        val barWidth: Float = ERROR_BAR_WIDTH_DP.dp.toPx()
                        val insetY: Float = ERROR_BAR_INSET_DP.dp.toPx()
                        drawRect(
                            color = levelAccent,
                            topLeft = Offset(0f, insetY),
                            size = Size(width = barWidth, height = (size.height - insetY * 2f).coerceAtLeast(0f)),
                        )
                    }
                }.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(
                    start = if (isErrorRow) 12.dp else 10.dp,
                    end = 10.dp,
                    top = 3.dp,
                    bottom = 3.dp,
                ),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        if (isSingleLineMode) {
            // 关闭自动换行模式：禁用按屏幕宽度折行并保留日志原文换行，前缀信息与正文首行平齐且同步横向移动。
            val singleLineMetaStyle: TextStyle =
                baseCodeStyle.copy(
                    fontSize = bodyFontSizeSp.sp,
                    lineHeight = (bodyFontSizeSp * 1.45f).sp,
                )
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clipToBounds()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
                            val viewportWidth: Int =
                                if (constraints.hasBoundedWidth) {
                                    constraints.maxWidth
                                } else {
                                    placeable.width
                                }
                            onReportRowDimensions(item.key, placeable.width, viewportWidth)
                            layout(viewportWidth, placeable.height) {
                                val scrollOffset: Int = horizontalOffsetPxProvider().roundToInt()
                                placeable.placeRelative(x = -scrollOffset, y = 0)
                            }
                        },
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    BasicText(
                        text = item.timeText,
                        style = singleLineMetaStyle.copy(color = defaultTextColor.copy(alpha = 0.68f)),
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    BasicText(
                        text = "[${item.level.compactBadge}]",
                        style =
                            singleLineMetaStyle.copy(
                                fontWeight = FontWeight.Bold,
                                color = levelAccent,
                            ),
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    BasicText(
                        text = highlightedModule,
                        style =
                            singleLineMetaStyle.copy(
                                fontWeight = if (item.moduleBold) FontWeight.Bold else FontWeight.Medium,
                                color = moduleColor,
                            ),
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    BasicText(
                        text = highlightedMessage,
                        style = messageTextStyle,
                        softWrap = false,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    BasicText(
                        text = item.timeText,
                        style =
                            baseCodeStyle.copy(
                                fontSize = metaFontSizeSp.sp,
                                color = defaultTextColor.copy(alpha = 0.68f),
                            ),
                        maxLines = 1,
                    )
                    BasicText(
                        text = "[${item.level.compactBadge}]",
                        style =
                            baseCodeStyle.copy(
                                fontSize = metaFontSizeSp.sp,
                                fontWeight = FontWeight.Bold,
                                color = levelAccent,
                            ),
                        maxLines = 1,
                    )
                    BasicText(
                        text = highlightedModule,
                        style =
                            baseCodeStyle.copy(
                                fontSize = metaFontSizeSp.sp,
                                fontWeight = if (item.moduleBold) FontWeight.Bold else FontWeight.Medium,
                                color = moduleColor,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }

                when (typographyConfig.wrapMode) {
                    LogTextWrapMode.Wrap -> {
                        BasicText(
                            text = highlightedMessage,
                            style = messageTextStyle,
                            softWrap = true,
                            maxLines = Int.MAX_VALUE,
                            overflow = TextOverflow.Clip,
                        )
                    }

                    LogTextWrapMode.CompactPreview, LogTextWrapMode.SingleLineScroll -> {
                        BasicText(
                            text = highlightedMessage,
                            style = messageTextStyle,
                            softWrap = true,
                            maxLines = COMPACT_PREVIEW_MAX_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun levelColor(
    level: LogLevelDisplay,
    defaultColor: Color,
): Color =
    when (level) {
        LogLevelDisplay.Debug -> defaultColor.copy(alpha = 0.65f)
        LogLevelDisplay.Info -> MaiColor.info
        LogLevelDisplay.Warning -> MaiColor.warning
        LogLevelDisplay.Error -> MaiColor.danger
        LogLevelDisplay.Critical -> MaiColor.danger
    }

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightBackground: Color,
    highlightTextColor: Color,
): AnnotatedString {
    val trimmedQuery: String = query.trim()
    if (trimmedQuery.isEmpty()) {
        return AnnotatedString(text)
    }
    return buildAnnotatedString {
        append(text)
        var searchStart: Int = 0
        while (searchStart < text.length) {
            val matchIndex: Int = text.indexOf(trimmedQuery, startIndex = searchStart, ignoreCase = true)
            if (matchIndex < 0) {
                break
            }
            addStyle(
                style =
                    SpanStyle(
                        background = highlightBackground,
                        color = highlightTextColor,
                        fontWeight = FontWeight.Bold,
                    ),
                start = matchIndex,
                end = matchIndex + trimmedQuery.length,
            )
            searchStart = matchIndex + trimmedQuery.length
        }
    }
}

/** 统一日志正文中的行尾符为 `\n`，同时完整保留原有显式换行结构。 */
internal fun normalizeLogMessageLineEndings(message: String): String = message.replace("\r\n", "\n").replace('\r', '\n')

private const val COMPACT_PREVIEW_MAX_LINES: Int = 3
private const val JUMP_BUTTON_INSET_DP: Int = 20
private const val MIN_AXIS_FLING_VELOCITY_PX: Float = 45f
private const val BOUNDARY_STOP_TOLERANCE_PX: Float = 0.5f
private const val EDGE_TOLERANCE_PX: Float = 0.5f
private const val HORIZONTAL_OVERSCROLL_RATIO: Float = 0.45f
private const val HORIZONTAL_FLING_RATIO: Float = 0.35f
private const val ERROR_BAR_WIDTH_DP: Float = 3f
private const val ERROR_BAR_INSET_DP: Float = 2f

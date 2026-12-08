package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiErrorState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRefreshIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionQuickReviewMode
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionQuickReviewUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.formatShortEpochMillis
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

private enum class DragAxisLock {
    None,
    Horizontal,
    Vertical,
}

/**
 * 表达卡片快速审核页：三层物理牌堆 + 单层整体变换与方向印章 + 纵向手势上下切卡 + 紧贴卡片的专属控制区。
 */
@Composable
internal fun ExpressionQuickReviewScreen(
    state: ExpressionQuickReviewUiState,
    onBack: () -> Unit,
    onSwitchMode: (ExpressionQuickReviewMode) -> Unit,
    onRefresh: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onEditCurrent: (ExpressionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val horizontalThresholdPx = with(density) { 104.dp.toPx() }
    val verticalThresholdPx = with(density) { 68.dp.toPx() }
    val dragSlopPx = with(density) { 8.dp.toPx() }
    val deckStepYPx = with(density) { 12.dp.toPx() }

    val currentItem = state.currentItem
    val allowApprove = state.mode == ExpressionQuickReviewMode.UncheckedRandom

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(1f) }
    var animatingOut by remember { mutableStateOf(false) }

    // 切换当前卡片或模式时复位变换状态，保证新顶卡干净呈现
    LaunchedEffect(currentItem?.id, state.mode) {
        offsetX.snapTo(0f)
        offsetY.snapTo(0f)
        cardAlpha.snapTo(1f)
        animatingOut = false
    }

    fun triggerHorizontalDecision(
        approved: Boolean,
        flyDistancePx: Float,
    ) {
        if (animatingOut || state.submitting || currentItem == null) return
        if (approved && !allowApprove) return
        animatingOut = true
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            val targetX = if (approved) flyDistancePx else -flyDistancePx
            val fadeJob = launch { cardAlpha.animateTo(0f, tween(durationMillis = 190)) }
            offsetX.animateTo(targetX, tween(durationMillis = 210))
            fadeJob.join()
            if (approved) onApprove() else onReject()
        }
    }

    fun triggerVerticalStep(
        goNext: Boolean,
        flyDistanceY: Float,
    ) {
        if (animatingOut || state.submitting || currentItem == null) return
        if (goNext && !state.canGoNext) return
        if (!goNext && !state.canGoPrevious) return
        animatingOut = true
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            val targetY = if (goNext) -flyDistanceY else flyDistanceY
            val fadeJob = launch { cardAlpha.animateTo(0f, tween(durationMillis = 150)) }
            offsetY.animateTo(targetY, tween(durationMillis = 165))
            fadeJob.join()
            if (goNext) onNext() else onPrevious()
        }
    }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.learning_exp_quick_review),
                onBack = onBack,
                actions = {
                    MaiRefreshIconButton(
                        refreshing = state.loading,
                        onClick = onRefresh,
                        contentDescription = stringResource(R.string.learning_action_refresh),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MaiSegmentedBar(
                options =
                    listOf(
                        MaiSegmentedOption(
                            id = ExpressionQuickReviewMode.UncheckedRandom.name,
                            label = stringResource(R.string.learning_exp_review_mode_unchecked),
                        ),
                        MaiSegmentedOption(
                            id = ExpressionQuickReviewMode.PassedLatest.name,
                            label = stringResource(R.string.learning_exp_review_mode_passed),
                        ),
                    ),
                selectedId = state.mode.name,
                onSelect = { selected ->
                    onSwitchMode(ExpressionQuickReviewMode.valueOf(selected))
                },
                compact = true,
            )

            // 单行轻量状态条：位置计数 + 池子余量 + 本次会话处理数
            QuickReviewStatusRow(state = state)

            // 中央卡片舞台 + 紧贴其下的卡片专属控制区
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val flyOutX = with(density) { (maxWidth + 80.dp).toPx() }
                val flyOutY = with(density) { 180.dp.toPx() }
                val cardHeight: Dp = (maxHeight - 136.dp).coerceIn(240.dp, 390.dp)

                when {
                    state.loading && currentItem == null -> {
                        MaiLoadingState(description = "正在抽取待审核表达卡片…")
                    }

                    state.errorMessage != null && currentItem == null -> {
                        MaiErrorState(
                            title = "审核队列加载失败",
                            description = state.errorMessage,
                            onRetry = onRefresh,
                        )
                    }

                    currentItem == null -> {
                        MaiEmptyState(
                            title = stringResource(R.string.learning_exp_review_empty),
                            description = "当前队列已处理完毕，可切换模式或点右上角刷新。",
                        )
                    }

                    else -> {
                        val approveProgress =
                            if (allowApprove) {
                                (offsetX.value / horizontalThresholdPx).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        val rejectProgress = (-offsetX.value / horizontalThresholdPx).coerceIn(0f, 1f)
                        val verticalNextProgress =
                            if (state.canGoNext) {
                                (-offsetY.value / verticalThresholdPx).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        val verticalPrevProgress =
                            if (state.canGoPrevious) {
                                (offsetY.value / verticalThresholdPx).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        val deckLiftProgress =
                            max(
                                max(approveProgress, rejectProgress),
                                max(verticalNextProgress, verticalPrevProgress),
                            )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            // 牌堆舞台：后方 2 张卡随前景滑动实时放大上浮，前景卡所有视觉与印章在同一层 graphicsLayer 内整体运动
                            Box(
                                modifier = Modifier.fillMaxWidth().height(cardHeight + 24.dp),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                val upcoming = state.upcomingItems
                                for (backIndex in upcoming.lastIndex downTo 0) {
                                    val depth = backIndex + 1 // 1 = 紧随其后, 2 = 第二层
                                    val baseScale = 1f - depth * 0.045f
                                    val targetScale = 1f - (depth - 1) * 0.045f
                                    val currentScale = baseScale + (targetScale - baseScale) * deckLiftProgress

                                    val baseY = depth * deckStepYPx
                                    val targetY = (depth - 1) * deckStepYPx
                                    val currentY = baseY + (targetY - baseY) * deckLiftProgress

                                    val baseAlpha = (1f - depth * 0.22f).coerceAtLeast(0.42f)
                                    val targetAlpha = (1f - (depth - 1) * 0.22f).coerceAtMost(1f)
                                    val currentAlpha = baseAlpha + (targetAlpha - baseAlpha) * deckLiftProgress

                                    QuickReviewDeckCard(
                                        item = upcoming[backIndex],
                                        cardHeight = cardHeight,
                                        approveProgress = 0f,
                                        rejectProgress = 0f,
                                        verticalHint = null,
                                        onEdit = null,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    scaleX = currentScale
                                                    scaleY = currentScale
                                                    translationY = currentY
                                                    alpha = currentAlpha
                                                },
                                    )
                                }

                                val rotationDeg = (offsetX.value / 24f).coerceIn(-14f, 14f)
                                val verticalHint =
                                    when {
                                        verticalNextProgress > 0.25f -> "松手看下一条"
                                        verticalPrevProgress > 0.25f -> "松手看上一条"
                                        else -> null
                                    }

                                QuickReviewDeckCard(
                                    item = currentItem,
                                    cardHeight = cardHeight,
                                    approveProgress = approveProgress,
                                    rejectProgress = rejectProgress,
                                    verticalHint = verticalHint,
                                    onEdit = { onEditCurrent(currentItem) },
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                translationX = offsetX.value
                                                translationY = offsetY.value
                                                rotationZ = rotationDeg
                                                alpha = cardAlpha.value
                                            }.pointerInput(
                                                currentItem.id,
                                                allowApprove,
                                                state.canGoPrevious,
                                                state.canGoNext,
                                                state.submitting,
                                            ) {
                                                var axisLock = DragAxisLock.None
                                                var accumX = 0f
                                                var accumY = 0f

                                                detectDragGestures(
                                                    onDragStart = {
                                                        axisLock = DragAxisLock.None
                                                        accumX = 0f
                                                        accumY = 0f
                                                    },
                                                    onDragCancel = {
                                                        axisLock = DragAxisLock.None
                                                        if (!animatingOut) {
                                                            scope.launch {
                                                                launch {
                                                                    offsetX.animateTo(
                                                                        0f,
                                                                        spring(
                                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                            stiffness = Spring.StiffnessMedium,
                                                                        ),
                                                                    )
                                                                }
                                                                launch {
                                                                    offsetY.animateTo(
                                                                        0f,
                                                                        spring(
                                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                            stiffness = Spring.StiffnessMedium,
                                                                        ),
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val locked = axisLock
                                                        axisLock = DragAxisLock.None
                                                        if (animatingOut || state.submitting) return@detectDragGestures
                                                        when (locked) {
                                                            DragAxisLock.Horizontal -> {
                                                                when {
                                                                    offsetX.value >= horizontalThresholdPx && allowApprove -> {
                                                                        triggerHorizontalDecision(
                                                                            approved = true,
                                                                            flyDistancePx = flyOutX,
                                                                        )
                                                                    }

                                                                    offsetX.value <= -horizontalThresholdPx -> {
                                                                        triggerHorizontalDecision(
                                                                            approved = false,
                                                                            flyDistancePx = flyOutX,
                                                                        )
                                                                    }

                                                                    else -> {
                                                                        scope.launch {
                                                                            offsetX.animateTo(
                                                                                0f,
                                                                                spring(
                                                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                                    stiffness = Spring.StiffnessMedium,
                                                                                ),
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            DragAxisLock.Vertical -> {
                                                                when {
                                                                    offsetY.value <= -verticalThresholdPx && state.canGoNext -> {
                                                                        triggerVerticalStep(
                                                                            goNext = true,
                                                                            flyDistanceY = flyOutY,
                                                                        )
                                                                    }

                                                                    offsetY.value >= verticalThresholdPx && state.canGoPrevious -> {
                                                                        triggerVerticalStep(
                                                                            goNext = false,
                                                                            flyDistanceY = flyOutY,
                                                                        )
                                                                    }

                                                                    else -> {
                                                                        scope.launch {
                                                                            offsetY.animateTo(
                                                                                0f,
                                                                                spring(
                                                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                                    stiffness = Spring.StiffnessMedium,
                                                                                ),
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            DragAxisLock.None -> {}
                                                        }
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        if (animatingOut || state.submitting) return@detectDragGestures
                                                        change.consume()
                                                        accumX += dragAmount.x
                                                        accumY += dragAmount.y
                                                        if (axisLock == DragAxisLock.None) {
                                                            if (abs(accumX) >= dragSlopPx || abs(accumY) >= dragSlopPx) {
                                                                axisLock =
                                                                    if (abs(accumX) >= abs(accumY)) {
                                                                        DragAxisLock.Horizontal
                                                                    } else {
                                                                        DragAxisLock.Vertical
                                                                    }
                                                            } else {
                                                                return@detectDragGestures
                                                            }
                                                        }
                                                        scope.launch {
                                                            when (axisLock) {
                                                                DragAxisLock.Horizontal -> {
                                                                    val rawNext = offsetX.value + dragAmount.x
                                                                    val clamped =
                                                                        if (rawNext > 0f && !allowApprove) {
                                                                            (offsetX.value + dragAmount.x * 0.18f)
                                                                                .coerceAtMost(horizontalThresholdPx * 0.34f)
                                                                        } else {
                                                                            rawNext
                                                                        }
                                                                    offsetX.snapTo(clamped)
                                                                }

                                                                DragAxisLock.Vertical -> {
                                                                    val rawNext = offsetY.value + dragAmount.y
                                                                    val clamped =
                                                                        when {
                                                                            rawNext < 0f && !state.canGoNext -> {
                                                                                (offsetY.value + dragAmount.y * 0.22f)
                                                                                    .coerceAtLeast(-verticalThresholdPx * 0.45f)
                                                                            }

                                                                            rawNext > 0f && !state.canGoPrevious -> {
                                                                                (offsetY.value + dragAmount.y * 0.22f)
                                                                                    .coerceAtMost(verticalThresholdPx * 0.45f)
                                                                            }

                                                                            else -> {
                                                                                rawNext
                                                                            }
                                                                        }
                                                                    offsetY.snapTo(clamped)
                                                                }

                                                                DragAxisLock.None -> {}
                                                            }
                                                        }
                                                    },
                                                )
                                            },
                                )
                            }

                            // 紧贴卡片舞台下方的专属动作区（属于当前单张卡片，按钮共享同一飞出与翻卡动效）
                            QuickReviewCardControls(
                                allowApprove = allowApprove,
                                canGoPrevious = state.canGoPrevious,
                                canGoNext = state.canGoNext,
                                enabled = !state.submitting && !animatingOut,
                                onReject = { triggerHorizontalDecision(approved = false, flyDistancePx = flyOutX) },
                                onApprove = { triggerHorizontalDecision(approved = true, flyDistancePx = flyOutX) },
                                onPrevious = { triggerVerticalStep(goNext = false, flyDistanceY = flyOutY) },
                                onNext = { triggerVerticalStep(goNext = true, flyDistanceY = flyOutY) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 顶部轻量单行进度与本次处理状态条。 */
@Composable
private fun QuickReviewStatusRow(state: ExpressionQuickReviewUiState) {
    val queuePosition =
        if (state.queue.isNotEmpty()) {
            "第 ${state.safeIndex + 1} / ${state.queue.size} 张"
        } else {
            "队列为空"
        }
    val poolSummary =
        when (state.mode) {
            ExpressionQuickReviewMode.UncheckedRandom -> "库中未精选 ${state.stats.unchecked}"
            ExpressionQuickReviewMode.PassedLatest -> "库中已精选 ${state.stats.userChecked}"
        }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MaiText(
            text = "$queuePosition · $poolSummary",
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (state.sessionApprovedCount > 0) {
            MaiText(
                text = "+${state.sessionApprovedCount} 精选",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.SuccessText,
                maxLines = 1,
            )
        }
        if (state.sessionRejectedCount > 0) {
            MaiText(
                text = "-${state.sessionRejectedCount} 删除",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.DangerText,
                maxLines = 1,
            )
        }
    }
}

/** 单张物理审核卡：边框色、表面着色与方向印章全部内嵌在卡片本体中，随外层 graphicsLayer 整体移动旋转。 */
@Composable
private fun QuickReviewDeckCard(
    item: ExpressionItem,
    cardHeight: Dp,
    approveProgress: Float,
    rejectProgress: Float,
    verticalHint: String?,
    onEdit: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(10.dp)
    val baseBorder = MaiColor.border
    val borderColor: Color =
        when {
            approveProgress > 0.02f -> lerp(baseBorder, MaiColor.success, approveProgress)
            rejectProgress > 0.02f -> lerp(baseBorder, MaiColor.danger, rejectProgress)
            item.isUserCurated -> MaiColor.success.copy(alpha = 0.7f)
            else -> baseBorder
        }
    val borderWidth: Dp = if (approveProgress > 0.05f || rejectProgress > 0.05f) 1.8.dp else 1.dp
    val tintOverlay: Color =
        when {
            approveProgress > 0.02f -> MaiColor.success.copy(alpha = 0.08f * approveProgress)
            rejectProgress > 0.02f -> MaiColor.danger.copy(alpha = 0.08f * rejectProgress)
            else -> Color.Transparent
        }

    Box(
        modifier =
            modifier
                .height(cardHeight)
                .shadow(elevation = 6.dp, shape = cardShape, clip = false)
                .clip(cardShape)
                .background(MaiColor.surface)
                .background(tintOverlay)
                .border(width = borderWidth, color = borderColor, shape = cardShape),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部元信息行：来源聊天 + 已精选标 + 卡片专属编辑按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiTag(
                    text = if (item.isGlobal) "全局" else item.chatName.ifBlank { item.chatId },
                    tone = if (item.isGlobal) MaiTagTone.Status(MaiStatus.Info) else MaiTagTone.Neutral,
                )
                if (item.isUserCurated) {
                    MaiTag(
                        text = "已精选",
                        tone = MaiTagTone.Status(MaiStatus.Success),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                MaiText(
                    text = "#${item.id}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                if (onEdit != null) {
                    MaiIconButton(
                        icon = MaiIcons.Action.edit,
                        contentDescription = stringResource(R.string.learning_action_edit),
                        onClick = onEdit,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }

            // 正文区：大号情境标题 + 柔和微凹风格框，支持超长文本平滑滚动
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MaiText(
                    text = item.situation.ifBlank { "（无情境说明）" },
                    role = MaiTextRole.Title,
                )

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaiColor.surfaceSunken)
                            .border(
                                width = 1.dp,
                                color = MaiColor.border.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp),
                            ).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiText(
                        text = "风格",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.AccentText,
                    )
                    MaiText(
                        text = item.style.ifBlank { "（无表达风格）" },
                        role = MaiTextRole.Subtitle,
                    )
                }
            }

            // 底部简洁时间戳
            val timeText = formatShortEpochMillis(item.lastActiveEpochMillis ?: item.createdEpochMillis)
            val footerRight = if (item.isAiApproved) "AI 审核入库" else ""
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MaiText(
                    text = timeText.ifBlank { "暂无时间记录" },
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
                if (footerRight.isNotBlank()) {
                    MaiText(
                        text = footerRight,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
            }
        }

        // 右滑动态印章（左上角浮现，与卡片整体随动）
        if (approveProgress > 0.08f) {
            SwipeStampOverlay(
                label = "精选通过",
                icon = MaiIcons.Status.success,
                color = MaiColor.success,
                rotationDeg = -11f,
                alpha = ((approveProgress - 0.08f) / 0.72f).coerceIn(0f, 1f),
                modifier = Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 56.dp),
            )
        }

        // 左滑动态印章（右上角浮现，与卡片整体随动）
        if (rejectProgress > 0.08f) {
            SwipeStampOverlay(
                label = "拒绝删除",
                icon = MaiIcons.Navigation.close,
                color = MaiColor.danger,
                rotationDeg = 11f,
                alpha = ((rejectProgress - 0.08f) / 0.72f).coerceIn(0f, 1f),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 18.dp, top = 56.dp),
            )
        }

        // 纵滑切卡轻提示胶囊
        if (verticalHint != null) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaiColor.surface)
                        .border(1.dp, MaiColor.border, RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                MaiText(
                    text = verticalHint,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.AccentText,
                )
            }
        }
    }
}

/** 拖动时浮现在卡片表面的动态倾斜印章。 */
@Composable
private fun SwipeStampOverlay(
    label: String,
    icon: MaiIconRef,
    color: Color,
    rotationDeg: Float,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .alpha(alpha)
                .rotate(rotationDeg)
                .clip(RoundedCornerShape(6.dp))
                .background(MaiColor.surface.copy(alpha = 0.92f))
                .border(width = 2.dp, color = color, shape = RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        MaiText(
            text = label,
            role = MaiTextRole.Subtitle,
            tone = if (color == MaiColor.success) MaiTextTone.SuccessText else MaiTextTone.DangerText,
        )
    }
}

/**
 * 紧贴卡片舞台正下方的单卡专属操作组：拒绝删除、上一条/下一条切卡、精选通过。
 */
@Composable
private fun QuickReviewCardControls(
    allowApprove: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    enabled: Boolean,
    onReject: () -> Unit,
    onApprove: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 拒绝删除（红圆主控钮）
        CardActionCircleButton(
            icon = MaiIcons.Navigation.close,
            label = "拒绝删除",
            tint = MaiColor.danger,
            enabled = enabled,
            onClick = onReject,
        )

        Spacer(modifier = Modifier.width(20.dp))

        // 中央紧凑上一条 / 下一条切换胶囊
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaiColor.surface)
                    .border(1.dp, MaiColor.border, RoundedCornerShape(999.dp))
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            StepNavChipButton(
                icon = MaiIcons.Navigation.collapse,
                label = "上一条",
                enabled = enabled && canGoPrevious,
                onClick = onPrevious,
            )
            Box(
                modifier =
                    Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(MaiColor.border.copy(alpha = 0.6f)),
            )
            StepNavChipButton(
                icon = MaiIcons.Navigation.expand,
                label = "下一条",
                enabled = enabled && canGoNext,
                onClick = onNext,
            )
        }

        if (allowApprove) {
            Spacer(modifier = Modifier.width(20.dp))

            // 精选通过（绿圆主控钮）
            CardActionCircleButton(
                icon = MaiIcons.Status.success,
                label = "精选通过",
                tint = MaiColor.success,
                enabled = enabled,
                onClick = onApprove,
            )
        }
    }
}

@Composable
private fun CardActionCircleButton(
    icon: MaiIconRef,
    label: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val activeTint = if (enabled) tint else MaiColor.contentSecondary.copy(alpha = 0.4f)
    val bgColor = if (enabled) tint.copy(alpha = 0.12f) else MaiColor.surfaceSunken
    val borderColor = if (enabled) tint.copy(alpha = 0.8f) else MaiColor.border.copy(alpha = 0.5f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
                    .clickable(
                        enabled = enabled,
                        role = Role.Button,
                        onClickLabel = label,
                        onClick = onClick,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            MaiIcon(
                ref = icon,
                contentDescription = label,
                tint = activeTint,
                modifier = Modifier.size(22.dp),
            )
        }
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
        )
    }
}

@Composable
private fun StepNavChipButton(
    icon: MaiIconRef,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = onClick,
                ).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = label,
            tint = if (enabled) MaiColor.content else MaiColor.contentSecondary.copy(alpha = 0.35f),
            modifier = Modifier.size(14.dp),
        )
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
        )
    }
}

package io.github.chinokou.maipanel.core.ui.drawer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.navigation.MaiBackHandler
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 页面内左侧抽屉（docs/ARCHITECTURE.md §11.3、§11.5）。
 *
 * 从内容区左侧滑入，遮罩覆盖内容区；支持跟随手指平滑拖动、按滑动位移距离阈值判定收起、点击遮罩与系统返回关闭。
 * 只负责内容，不参与导航记录。
 *
 * @param open 是否打开。
 * @param onDismiss 关闭回调。
 * @param modifier 修饰符。
 * @param content 抽屉内容，按安全区留白。
 */
@Composable
public fun MaiSideDrawer(
    open: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val drawerWidthDp: Dp = minOf(maxWidth * DRAWER_WIDTH_FRACTION, DRAWER_MAX_WIDTH)
        val drawerWidthPx: Float = with(density) { drawerWidthDp.toPx() }
        val thresholdPx: Float = minOf(with(density) { 48.dp.toPx() }, drawerWidthPx * 0.2f)

        val offsetX = remember { Animatable(if (open) 0f else -drawerWidthPx) }

        LaunchedEffect(open, drawerWidthPx) {
            if (drawerWidthPx <= 0f) return@LaunchedEffect
            if (open) {
                if (offsetX.value < 0f) {
                    offsetX.animateTo(
                        targetValue = 0f,
                        animationSpec =
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                    )
                }
            } else {
                if (offsetX.value > -drawerWidthPx) {
                    offsetX.animateTo(
                        targetValue = -drawerWidthPx,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    )
                }
            }
        }

        val isVisible = open || offsetX.value > -drawerWidthPx
        if (!isVisible) {
            return@BoxWithConstraints
        }

        val progress =
            if (drawerWidthPx > 0f) {
                ((offsetX.value + drawerWidthPx) / drawerWidthPx).coerceIn(0f, 1f)
            } else {
                0f
            }

        MaiBackHandler(enabled = open) {
            coroutineScope.launch {
                offsetX.animateTo(
                    targetValue = -drawerWidthPx,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                )
                currentOnDismiss()
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress }
                    .background(MaiColor.floatShadow)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    targetValue = -drawerWidthPx,
                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                )
                                currentOnDismiss()
                            }
                        }
                    },
        )

        var dragTargetPx by remember { mutableFloatStateOf(0f) }

        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .width(drawerWidthDp)
                    .align(Alignment.CenterStart)
                    .pointerInput(drawerWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragTargetPx = offsetX.value
                            },
                            onDragEnd = {
                                val currentX = offsetX.value
                                val movedDistance = -currentX
                                val shouldClose = movedDistance >= thresholdPx || currentX <= -drawerWidthPx * 0.2f

                                coroutineScope.launch {
                                    if (shouldClose) {
                                        offsetX.animateTo(
                                            targetValue = -drawerWidthPx,
                                            animationSpec =
                                                tween(
                                                    durationMillis = 180,
                                                    easing = FastOutLinearInEasing,
                                                ),
                                        )
                                        currentOnDismiss()
                                    } else {
                                        offsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec =
                                                spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec =
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                    )
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragTargetPx = (dragTargetPx + dragAmount).coerceIn(-drawerWidthPx, 0f)
                                coroutineScope.launch {
                                    offsetX.snapTo(dragTargetPx)
                                }
                            },
                        )
                    },
        ) {
            MaiSurface(
                kind = MaiSurfaceKind.Panel,
                dock = MaiSurfaceDock.Start,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .offset { IntOffset(x = offsetX.value.roundToInt(), y = 0) }
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        },
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(MaiSpacing.page),
                    content = content,
                )
            }
        }
    }
}

private const val DRAWER_WIDTH_FRACTION: Float = 0.78f

private val DRAWER_MAX_WIDTH: Dp = 280.dp

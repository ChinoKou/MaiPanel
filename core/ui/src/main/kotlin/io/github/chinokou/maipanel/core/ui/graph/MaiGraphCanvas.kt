package io.github.chinokou.maipanel.core.ui.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceDock
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * 交互式关系图画布组件（docs/ARCHITECTURE.md §11.5、§11.6 第 5 条）。
 *
 * 采用圆角文字胶囊节点与按度数优先级的屏幕空间防重叠绘制，选中节点时自动高亮一跳邻居与连线；
 * 底部内置与 `MaiPaginationBar` 视觉统一的贴底控制栏，统一承载状态摘要与缩放居中按键组。
 */
@Composable
public fun MaiGraphCanvas(
    data: MaiGraphData,
    selection: MaiGraphSelection,
    onSelect: (MaiGraphSelection) -> Unit,
    modifier: Modifier = Modifier,
    layoutMode: MaiGraphLayoutMode = MaiGraphLayoutMode.ForceDirected,
    focusNodeId: String? = null,
    focusRequestToken: Int = 0,
    statusSummary: String = "",
    footerLeadingActionLabel: String? = null,
    onFooterLeadingAction: (() -> Unit)? = null,
    fitLabel: String = "居中",
    zoomInLabel: String = "+",
    zoomOutLabel: String = "−",
) {
    var layout by remember { mutableStateOf<MaiGraphLayoutResult?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var fittedOnce by remember { mutableStateOf(false) }

    fun fitToViewport(target: MaiGraphLayoutResult) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val scaleX = (canvasSize.width * 0.90f) / target.width
        val scaleY = (canvasSize.height * 0.86f) / target.height
        val rawFit = min(scaleX, scaleY)
        val nextScale = rawFit.coerceIn(MIN_SCALE, 1.25f)
        scale = nextScale
        panX = canvasSize.width * 0.5f - target.centerX * nextScale
        panY = canvasSize.height * 0.5f - target.centerY * nextScale
    }

    LaunchedEffect(data, layoutMode) {
        val computed =
            withContext(Dispatchers.Default) {
                MaiGraphLayoutEngine.computeLayout(data = data, mode = layoutMode)
            }
        layout = computed
        fittedOnce = false
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            fitToViewport(computed)
            fittedOnce = true
        }
    }

    LaunchedEffect(canvasSize, layout) {
        val current = layout
        if (!fittedOnce && current != null && canvasSize.width > 0 && canvasSize.height > 0) {
            fitToViewport(current)
            fittedOnce = true
        }
    }

    LaunchedEffect(focusNodeId, focusRequestToken, layout) {
        val current = layout ?: return@LaunchedEffect
        val targetId = focusNodeId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val node = current.nodeMap[targetId] ?: return@LaunchedEffect
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            val nextScale = scale.coerceIn(0.95f, 1.55f)
            scale = nextScale
            panX = canvasSize.width * 0.5f - node.x * nextScale
            panY = canvasSize.height * 0.5f - node.y * nextScale
        }
    }

    val textMeasurer: TextMeasurer = rememberTextMeasurer()
    val nodeLabelStyle: TextStyle = MaiTypography.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 15.sp)
    val edgeLabelStyle: TextStyle = MaiTypography.label.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium)

    val entityFillColor: Color = MaiColor.info
    val relationFillColor: Color = MaiColor.warning
    val evidenceFillColor: Color = MaiColor.success
    val focusFillColor: Color = MaiColor.accent
    val capsuleTextColor: Color = Color.White
    val surfaceColor: Color = MaiColor.surface
    val edgeBaseColor: Color = MaiColor.contentSecondary
    val edgeLabelTextColor: Color = MaiColor.content
    val selectedStrokeColor: Color = MaiColor.accent
    val borderOnSurface: Color = MaiColor.border
    val secondaryDomainColor: Color = MaiColor.domain(MaiDomain.Memory)

    val isLayered = layoutMode == MaiGraphLayoutMode.LayeredHierarchy

    Column(modifier = modifier.fillMaxSize()) {
        MaiSurface(
            kind = MaiSurfaceKind.Screen,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { size -> canvasSize = size },
            ) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .pointerInput(layout) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    val prevScale = scale
                                    val nextScale = (prevScale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                                    val zoomFactor = nextScale / prevScale
                                    panX = centroid.x - (centroid.x - panX) * zoomFactor + pan.x
                                    panY = centroid.y - (centroid.y - panY) * zoomFactor + pan.y
                                    scale = nextScale
                                }
                            }.pointerInput(layout, scale, panX, panY) {
                                detectTapGestures(
                                    onTap = { tap ->
                                        val current = layout ?: return@detectTapGestures
                                        val worldX = (tap.x - panX) / scale
                                        val worldY = (tap.y - panY) / scale
                                        val hit =
                                            MaiGraphLayoutEngine.hitTest(
                                                layout = current,
                                                worldX = worldX,
                                                worldY = worldY,
                                                nodeTouchSlop = (16f / scale).coerceIn(10f, 34f),
                                                edgeTouchThreshold = (16f / scale).coerceIn(10f, 28f),
                                            )
                                        onSelect(hit)
                                    },
                                    onDoubleTap = {
                                        layout?.let(::fitToViewport)
                                    },
                                )
                            },
                ) {
                    val current = layout ?: return@Canvas
                    val invScale = 1f / scale
                    val margin = 120f * invScale
                    val visLeft = (-panX) * invScale - margin
                    val visTop = (-panY) * invScale - margin
                    val visRight = (size.width - panX) * invScale + margin
                    val visBottom = (size.height - panY) * invScale + margin

                    val visibleNodes =
                        MaiGraphLayoutEngine.queryVisibleNodes(
                            layout = current,
                            left = visLeft,
                            top = visTop,
                            right = visRight,
                            bottom = visBottom,
                        )
                    val visibleIds = visibleNodes.mapTo(HashSet(visibleNodes.size)) { it.node.id }

                    val selectedNodeId = (selection as? MaiGraphSelection.Node)?.nodeId
                    val selectedEdgeId = (selection as? MaiGraphSelection.Edge)?.edgeId
                    val hasActiveSelection = selectedNodeId != null || selectedEdgeId != null

                    val neighborIds = HashSet<String>()
                    if (selectedNodeId != null) {
                        neighborIds += selectedNodeId
                        for (edge in current.edges) {
                            if (edge.sourceId == selectedNodeId) neighborIds += edge.targetId
                            if (edge.targetId == selectedNodeId) neighborIds += edge.sourceId
                        }
                    } else if (selectedEdgeId != null) {
                        val targetEdge = current.edges.firstOrNull { it.id == selectedEdgeId }
                        if (targetEdge != null) {
                            neighborIds += targetEdge.sourceId
                            neighborIds += targetEdge.targetId
                        }
                    }

                    val showAllEdgeLabels = current.edges.size <= 36 || scale >= 0.78f
                    val placedEdgeLabelRects = ArrayList<Rect>(min(current.edges.size, 64))
                    for (edge in current.edges) {
                        if (edge.sourceId !in visibleIds && edge.targetId !in visibleIds) continue
                        val from = current.nodeMap[edge.sourceId] ?: continue
                        val to = current.nodeMap[edge.targetId] ?: continue
                        val start = Offset(from.x * scale + panX, from.y * scale + panY)
                        val end = Offset(to.x * scale + panX, to.y * scale + panY)
                        val isEdgeHighlighted =
                            edge.id == selectedEdgeId ||
                                (selectedNodeId != null && (edge.sourceId == selectedNodeId || edge.targetId == selectedNodeId))
                        val alpha =
                            when {
                                isEdgeHighlighted -> 0.96f
                                hasActiveSelection -> 0.16f
                                else -> (0.48f + min(edge.weight, 4f) * 0.1f).coerceAtMost(0.86f)
                            }
                        val baseLineColor =
                            when {
                                isEdgeHighlighted -> selectedStrokeColor
                                isLayered && from.node.category == MaiGraphNodeCategory.Evidence -> evidenceFillColor
                                isLayered && from.node.category == MaiGraphNodeCategory.Secondary -> relationFillColor
                                else -> edgeBaseColor
                            }
                        val lineColor = baseLineColor.copy(alpha = alpha)
                        val strokeWidth =
                            ((1.5f + edge.weight.coerceIn(0.5f, 4f) * 0.65f) * if (isEdgeHighlighted) 1.5f else 1f)
                                .coerceIn(1.4f, 5.5f)

                        if (isLayered) {
                            drawLayeredCurve(
                                start = start,
                                end = end,
                                color = lineColor,
                                strokeWidth = strokeWidth,
                            )
                        } else {
                            drawLine(
                                color = lineColor,
                                start = start,
                                end = end,
                                strokeWidth = strokeWidth,
                                cap = StrokeCap.Round,
                            )
                        }

                        if (edge.directed) {
                            val targetInset =
                                if (isLayered) {
                                    (to.halfHeight * scale).coerceAtLeast(16f)
                                } else {
                                    (min(to.halfWidth, to.halfHeight) * scale).coerceAtLeast(14f)
                                }
                            drawArrowHead(
                                start = start,
                                end = end,
                                targetInsetPx = targetInset,
                                color = lineColor,
                            )
                        }

                        if (edge.label.isNotBlank() && (isEdgeHighlighted || (!hasActiveSelection && showAllEdgeLabels))) {
                            val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
                            val measured =
                                textMeasurer.measure(
                                    text = edge.label,
                                    style =
                                        edgeLabelStyle.copy(
                                            color = if (isEdgeHighlighted) selectedStrokeColor else edgeLabelTextColor,
                                        ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    constraints = Constraints(maxWidth = 156),
                                )
                            val padH = 6.dp.toPx()
                            val padV = 2.dp.toPx()
                            val bgWidth = measured.size.width + padH * 2f
                            val bgHeight = measured.size.height + padV * 2f
                            val rect =
                                Rect(
                                    left = mid.x - bgWidth * 0.5f,
                                    top = mid.y - bgHeight * 0.5f,
                                    right = mid.x + bgWidth * 0.5f,
                                    bottom = mid.y + bgHeight * 0.5f,
                                )
                            val overlaps = !isEdgeHighlighted && placedEdgeLabelRects.any { it.overlaps(rect) }
                            if (!overlaps) {
                                placedEdgeLabelRects += rect
                                drawRoundRect(
                                    color = surfaceColor.copy(alpha = if (isEdgeHighlighted) 0.96f else 0.88f),
                                    topLeft = Offset(rect.left, rect.top),
                                    size = Size(bgWidth, bgHeight),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                )
                                drawRoundRect(
                                    color = if (isEdgeHighlighted) selectedStrokeColor else borderOnSurface.copy(alpha = 0.5f),
                                    topLeft = Offset(rect.left, rect.top),
                                    size = Size(bgWidth, bgHeight),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                    style = Stroke(width = 1.dp.toPx()),
                                )
                                drawText(
                                    textLayoutResult = measured,
                                    topLeft = Offset(rect.left + padH, rect.top + padV),
                                )
                            }
                        }
                    }

                    val prioritizedNodes =
                        visibleNodes.sortedWith(
                            compareByDescending<MaiGraphPositionedNode> { it.node.id == selectedNodeId }
                                .thenByDescending { it.node.id in neighborIds }
                                .thenByDescending { it.node.category == MaiGraphNodeCategory.Focus || it.node.emphasized }
                                .thenByDescending { it.node.weight },
                        )
                    val occupiedCapsuleRects = ArrayList<Rect>(prioritizedNodes.size)
                    val dotNodesToDrawFirst = ArrayList<MaiGraphPositionedNode>()
                    val capsuleNodesToDraw = ArrayList<Pair<MaiGraphPositionedNode, Rect>>()

                    val minCapsuleH = 26.dp.toPx()
                    val minCapsuleW = 54.dp.toPx()
                    val maxCapsuleW = if (isLayered) 186.dp.toPx() else 148.dp.toPx()

                    for (item in prioritizedNodes) {
                        val center = Offset(item.x * scale + panX, item.y * scale + panY)
                        val isSelected = item.node.id == selectedNodeId
                        val isNeighbor = item.node.id in neighborIds
                        val isPriority =
                            isSelected || isNeighbor || item.node.category == MaiGraphNodeCategory.Focus || item.node.emphasized

                        val targetW = (item.halfWidth * 2f * scale).coerceIn(minCapsuleW, maxCapsuleW)
                        val targetH =
                            (item.halfHeight * 2f * scale).coerceIn(
                                minCapsuleH,
                                if (isLayered && item.node.category == MaiGraphNodeCategory.Evidence) 56.dp.toPx() else 42.dp.toPx(),
                            )
                        val rect =
                            Rect(
                                left = center.x - targetW * 0.5f,
                                top = center.y - targetH * 0.5f,
                                right = center.x + targetW * 0.5f,
                                bottom = center.y + targetH * 0.5f,
                            )
                        val paddedRect = rect.inflate(4f)
                        val collides = occupiedCapsuleRects.any { it.overlaps(paddedRect) }

                        if (isPriority || !collides || scale >= 0.92f) {
                            occupiedCapsuleRects += paddedRect
                            capsuleNodesToDraw += item to rect
                        } else {
                            dotNodesToDrawFirst += item
                        }
                    }

                    for (item in dotNodesToDrawFirst) {
                        val center = Offset(item.x * scale + panX, item.y * scale + panY)
                        val baseFill =
                            categoryFillColor(
                                category = item.node.category,
                                entityColor = entityFillColor,
                                relationColor = relationFillColor,
                                evidenceColor = evidenceFillColor,
                                focusColor = focusFillColor,
                            )
                        val alpha = if (hasActiveSelection) 0.22f else 0.72f
                        val dotRadius = (5.dp.toPx() + min(item.node.weight, 4f) * 0.8f).coerceIn(4.dp.toPx(), 9.dp.toPx())
                        drawCircle(
                            color = baseFill.copy(alpha = alpha),
                            radius = dotRadius,
                            center = center,
                        )
                        drawCircle(
                            color = surfaceColor.copy(alpha = alpha),
                            radius = dotRadius,
                            center = center,
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                    }

                    for ((item, rect) in capsuleNodesToDraw.asReversed()) {
                        val isSelected = item.node.id == selectedNodeId
                        val isNeighbor = item.node.id in neighborIds
                        val isDimmed = hasActiveSelection && !isSelected && !isNeighbor
                        val alpha = if (isDimmed) 0.24f else 0.96f
                        val baseFill =
                            categoryFillColor(
                                category = item.node.category,
                                entityColor = entityFillColor,
                                relationColor = relationFillColor,
                                evidenceColor = evidenceFillColor,
                                focusColor = focusFillColor,
                            )
                        val corner =
                            if (isLayered && item.node.category == MaiGraphNodeCategory.Evidence) {
                                10.dp.toPx()
                            } else {
                                min(rect.height * 0.5f, 16.dp.toPx())
                            }

                        if (!isDimmed) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = if (isSelected) 0.24f else 0.12f),
                                topLeft = Offset(rect.left + 1.5.dp.toPx(), rect.top + 2.dp.toPx()),
                                size = Size(rect.width, rect.height),
                                cornerRadius = CornerRadius(corner, corner),
                            )
                        }

                        if (isSelected) {
                            val halo = rect.inflate(3.dp.toPx())
                            drawRoundRect(
                                color = secondaryDomainColor.copy(alpha = 0.28f),
                                topLeft = Offset(halo.left, halo.top),
                                size = Size(halo.width, halo.height),
                                cornerRadius = CornerRadius(corner + 3.dp.toPx(), corner + 3.dp.toPx()),
                            )
                        }

                        drawRoundRect(
                            color = baseFill.copy(alpha = alpha),
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                            cornerRadius = CornerRadius(corner, corner),
                        )
                        drawRoundRect(
                            color =
                                when {
                                    isSelected -> Color.White
                                    isNeighbor -> Color.White.copy(alpha = 0.85f)
                                    else -> Color.White.copy(alpha = if (isDimmed) 0.2f else 0.45f)
                                },
                            topLeft = Offset(rect.left, rect.top),
                            size = Size(rect.width, rect.height),
                            cornerRadius = CornerRadius(corner, corner),
                            style = Stroke(width = if (isSelected) 2.2.dp.toPx() else 1.2.dp.toPx()),
                        )

                        val textPadH = 8.dp.toPx()
                        val textPadV = 4.dp.toPx()
                        val availW = (rect.width - textPadH * 2f).toInt().coerceAtLeast(16)
                        val availH = (rect.height - textPadV * 2f).toInt().coerceAtLeast(12)
                        val maxLines = if (isLayered && item.node.category == MaiGraphNodeCategory.Evidence) 2 else 1
                        val measured =
                            textMeasurer.measure(
                                text = item.node.label,
                                style =
                                    nodeLabelStyle.copy(
                                        color = capsuleTextColor.copy(alpha = if (isDimmed) 0.55f else 1f),
                                        textAlign = TextAlign.Center,
                                    ),
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis,
                                constraints = Constraints(maxWidth = availW, maxHeight = availH),
                            )
                        drawText(
                            textLayoutResult = measured,
                            topLeft =
                                Offset(
                                    x = rect.left + (rect.width - measured.size.width) * 0.5f,
                                    y = rect.top + (rect.height - measured.size.height) * 0.5f,
                                ),
                        )
                    }
                }
            }
        }

        // 与 MaiPaginationBar 一致的贴底控制栏：左统计/返回动作 + 右一体式凹槽缩放与居中按键组
        GraphBottomControlBar(
            statusSummary = statusSummary,
            leadingActionLabel = footerLeadingActionLabel,
            onLeadingAction = onFooterLeadingAction,
            zoomOutLabel = zoomOutLabel,
            fitLabel = fitLabel,
            zoomInLabel = zoomInLabel,
            onZoomOut = { scale = (scale / 1.25f).coerceIn(MIN_SCALE, MAX_SCALE) },
            onFit = { layout?.let(::fitToViewport) },
            onZoomIn = { scale = (scale * 1.25f).coerceIn(MIN_SCALE, MAX_SCALE) },
        )
    }
}

@Composable
private fun GraphBottomControlBar(
    statusSummary: String,
    leadingActionLabel: String?,
    onLeadingAction: (() -> Unit)?,
    zoomOutLabel: String,
    fitLabel: String,
    zoomInLabel: String,
    onZoomOut: () -> Unit,
    onFit: () -> Unit,
    onZoomIn: () -> Unit,
) {
    MaiSurface(
        kind = MaiSurfaceKind.Panel,
        dock = MaiSurfaceDock.Bottom,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
        ) {
            MaiDivider(engraved = false)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaiSpacing.inline, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (!leadingActionLabel.isNullOrBlank() && onLeadingAction != null) {
                    Box(
                        modifier =
                            Modifier
                                .height(CONTROL_BAR_HEIGHT)
                                .clip(MaiShape.field)
                                .background(MaiColor.accent.copy(alpha = 0.14f))
                                .border(1.dp, MaiColor.accent.copy(alpha = 0.7f), MaiShape.field)
                                .clickable(role = Role.Button, onClick = onLeadingAction)
                                .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiText(
                            text = leadingActionLabel,
                            role = MaiTextRole.Label,
                            tone = MaiTextTone.AccentText,
                            maxLines = 1,
                        )
                    }
                }
                if (statusSummary.isNotBlank()) {
                    MaiText(
                        text = statusSummary,
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                // 与翻页底栏同款一体式凹槽控制条：缩小 | 居中 | 放大
                Row(
                    modifier =
                        Modifier
                            .height(CONTROL_BAR_HEIGHT)
                            .clip(MaiShape.field)
                            .background(MaiColor.surfaceSunken)
                            .border(1.dp, MaiColor.border.copy(alpha = 0.7f), MaiShape.field),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(38.dp)
                                .clickable(role = Role.Button, onClick = onZoomOut),
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiText(text = zoomOutLabel, role = MaiTextRole.Subtitle, maxLines = 1)
                    }
                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .clickable(role = Role.Button, onClick = onFit)
                                .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiText(text = fitLabel, role = MaiTextRole.Label, maxLines = 1)
                    }
                    Box(modifier = Modifier.width(1.dp).height(16.dp).background(MaiColor.divider))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .width(38.dp)
                                .clickable(role = Role.Button, onClick = onZoomIn),
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiText(text = zoomInLabel, role = MaiTextRole.Subtitle, maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun categoryFillColor(
    category: MaiGraphNodeCategory,
    entityColor: Color,
    relationColor: Color,
    evidenceColor: Color,
    focusColor: Color,
): Color =
    when (category) {
        MaiGraphNodeCategory.Focus -> focusColor
        MaiGraphNodeCategory.Primary -> entityColor
        MaiGraphNodeCategory.Secondary -> relationColor
        MaiGraphNodeCategory.Evidence -> evidenceColor
    }

private fun DrawScope.drawLayeredCurve(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float,
) {
    val midY = (start.y + end.y) * 0.5f
    val path =
        Path().apply {
            moveTo(start.x, start.y)
            cubicTo(start.x, midY, end.x, midY, end.x, end.y)
        }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawArrowHead(
    start: Offset,
    end: Offset,
    targetInsetPx: Float,
    color: Color,
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy)
    if (dist <= targetInsetPx + 10f) return
    val angle = atan2(dy.toDouble(), dx.toDouble())
    val tipX = end.x - (dx / dist) * targetInsetPx
    val tipY = end.y - (dy / dist) * targetInsetPx
    val arrowLen = 10f
    val spread = 0.45
    val leftX = tipX - arrowLen * cos(angle - spread).toFloat()
    val leftY = tipY - arrowLen * sin(angle - spread).toFloat()
    val rightX = tipX - arrowLen * cos(angle + spread).toFloat()
    val rightY = tipY - arrowLen * sin(angle + spread).toFloat()
    val path =
        Path().apply {
            moveTo(tipX, tipY)
            lineTo(leftX, leftY)
            lineTo(rightX, rightY)
            close()
        }
    drawPath(path = path, color = color)
}

private val CONTROL_BAR_HEIGHT = 34.dp
private const val MIN_SCALE: Float = 0.2f
private const val MAX_SCALE: Float = 3.2f

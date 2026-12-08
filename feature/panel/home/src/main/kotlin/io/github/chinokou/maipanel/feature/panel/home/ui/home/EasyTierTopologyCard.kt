package io.github.chinokou.maipanel.feature.panel.home.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.format.MaiFormatters
import io.github.chinokou.maipanel.feature.panel.home.R
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val WORLD_WIDTH: Float = 520f
private const val WORLD_HEIGHT: Float = 320f
private const val DEFAULT_FILL_FACTOR: Float = 1.02f
private const val MIN_ZOOM_RATIO: Float = 0.48f
private const val MAX_ZOOM_RATIO: Float = 3.4f

private sealed interface TopologySelection {
    data class Node(
        val id: String,
    ) : TopologySelection

    data class Edge(
        val id: String,
    ) : TopologySelection
}

private data class PlacedNode(
    val node: HomeBridgeTopologyNodeUi,
    val x: Float,
    val y: Float,
    val halfWidth: Float,
    val halfHeight: Float,
)

private data class RoutedWorldEdge(
    val edge: HomeBridgeTopologyEdgeUi,
    val source: PlacedNode,
    val target: PlacedNode,
    val start: Offset,
    val control: Offset,
    val end: Offset,
    val midPoint: Offset,
)

private data class EdgeBadgeChip(
    val text: String,
    val color: Color,
    val bgColor: Color?,
    val bold: Boolean,
)

private data class TopologyLayoutSnapshot(
    val nodes: List<PlacedNode>,
    val edges: List<RoutedWorldEdge>,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
) {
    val width: Float
        get() = (maxX - minX).coerceAtLeast(1f)

    val height: Float
        get() = (maxY - minY).coerceAtLeast(1f)

    val centerX: Float
        get() = (minX + maxX) * 0.5f

    val centerY: Float
        get() = (minY + maxY) * 0.5f
}

/**
 * EasyTier 网络状态弹窗内的交互式网络拓扑预览卡（置于「本机节点」上方）。
 *
 * 借鉴 `core:ui` 中 `MaiGraphCanvas` 的交互与屏幕空间防重叠策略：
 * - 双指捏合以质心为锚点顺滑缩放，放大后单指平移画布、双击居中复位；
 * - 节点与连线标签按优先级和屏幕空间防碰撞动态显隐：默认仅展现核心信息不拥挤，双指放大后自动展开更多标签细节。
 */
@Composable
internal fun EasyTierTopologyCard(
    topology: HomeBridgeTopologyUi,
    modifier: Modifier = Modifier,
) {
    var onlyActivePaths: Boolean by remember { mutableStateOf(false) }
    var selection: TopologySelection? by remember { mutableStateOf(null) }

    val filteredPair: Pair<List<HomeBridgeTopologyNodeUi>, List<HomeBridgeTopologyEdgeUi>> =
        remember(topology, onlyActivePaths) {
            val visibleEdges: List<HomeBridgeTopologyEdgeUi> =
                if (onlyActivePaths) {
                    topology.edges.filter { edge -> edge.isActivePath }
                } else {
                    topology.edges
                }
            val referencedIds: Set<String> =
                buildSet {
                    visibleEdges.forEach { edge ->
                        add(edge.source)
                        add(edge.target)
                    }
                }
            val visibleNodes: List<HomeBridgeTopologyNodeUi> =
                topology.nodes.filter { node ->
                    if (!onlyActivePaths) {
                        true
                    } else {
                        node.role != HomeBridgeTopologyNodeRole.Relay || node.id in referencedIds
                    }
                }
            val visibleIds: Set<String> = visibleNodes.mapTo(mutableSetOf()) { it.id }
            val finalEdges: List<HomeBridgeTopologyEdgeUi> =
                visibleEdges.filter { edge -> edge.source in visibleIds && edge.target in visibleIds }
            visibleNodes to finalEdges
        }
    val layoutSnapshot: TopologyLayoutSnapshot =
        remember(filteredPair) {
            computeTopologyLayout(filteredPair.first, filteredPair.second)
        }

    val activeRelayIds: Set<String> =
        remember(filteredPair.second) {
            buildSet {
                filteredPair.second.filter { it.isActivePath }.forEach { edge ->
                    add(edge.source)
                    add(edge.target)
                }
            }
        }
    val hasSecondaryEdges: Boolean =
        remember(topology.edges) {
            topology.edges.any { edge ->
                !edge.isActivePath && edge.kind != HomeBridgeTopologyEdgeKind.ConnectorPending
            }
        }
    val nodeById: Map<String, HomeBridgeTopologyNodeUi> =
        remember(topology.nodes) { topology.nodes.associateBy { it.id } }

    val selectedNode: HomeBridgeTopologyNodeUi? =
        (selection as? TopologySelection.Node)?.let { sel -> nodeById[sel.id] }
    val selectedEdge: HomeBridgeTopologyEdgeUi? =
        (selection as? TopologySelection.Edge)?.let { sel -> topology.edges.firstOrNull { it.id == sel.id } }

    MaiRecessedCard(
        modifier = modifier,
        contentPadding = PaddingValues(MaiSpacing.listItem),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MaiText(
                    text = stringResource(R.string.home_easytier_topology_title),
                    role = MaiTextRole.Label,
                    maxLines = 1,
                )

                if (hasSecondaryEdges) {
                    TopologyFilterToggle(
                        onlyActivePaths = onlyActivePaths,
                        onChange = { next ->
                            onlyActivePaths = next
                            selection = null
                        },
                    )
                }
            }

            TopologyZoomableCanvas(
                layout = layoutSnapshot,
                activeRelayIds = activeRelayIds,
                selection = selection,
                onSelect = { nextSelection ->
                    selection = if (selection == nextSelection) null else nextSelection
                },
            )

            if (selectedNode != null) {
                MaiDivider()
                SelectedNodeDetailStrip(
                    node = selectedNode,
                    onClose = { selection = null },
                )
            } else if (selectedEdge != null) {
                MaiDivider()
                SelectedEdgeDetailStrip(
                    edge = selectedEdge,
                    nodeById = nodeById,
                    onClose = { selection = null },
                )
            }
        }
    }
}

@Composable
private fun TopologyFilterToggle(
    onlyActivePaths: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            Modifier
                .clip(MaiShape.pill)
                .background(MaiColor.surface)
                .border(width = lineWidth, color = MaiColor.border, shape = MaiShape.pill)
                .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterPillButton(
            text = stringResource(R.string.home_easytier_topology_filter_all),
            selected = !onlyActivePaths,
            onClick = { onChange(false) },
        )
        FilterPillButton(
            text = stringResource(R.string.home_easytier_topology_filter_active),
            selected = onlyActivePaths,
            onClick = { onChange(true) },
        )
    }
}

@Composable
private fun FilterPillButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .clip(MaiShape.pill)
                .background(if (selected) MaiColor.surfaceSunken else Color.Transparent)
                .clickable(role = Role.Tab, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        MaiText(
            text = text,
            role = MaiTextRole.Caption,
            tone = if (selected) MaiTextTone.Content else MaiTextTone.Secondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun TopologyZoomableCanvas(
    layout: TopologyLayoutSnapshot,
    activeRelayIds: Set<String>,
    selection: TopologySelection?,
    onSelect: (TopologySelection?) -> Unit,
) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val surfaceColor: Color = MaiColor.surface
    val sunkenColor: Color = MaiColor.surfaceSunken
    val borderColor: Color = MaiColor.border
    val contentColor: Color = MaiColor.content
    val secondaryColor: Color = MaiColor.contentSecondary
    val accentColor: Color = MaiColor.accent
    val successColor: Color = MaiColor.success
    val infoColor: Color = MaiColor.info
    val warningColor: Color = MaiColor.warning
    val dangerColor: Color = MaiColor.danger
    val canvasDesc: String = stringResource(R.string.home_easytier_topology_canvas_desc)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var defaultScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var fittedNodeIds by remember { mutableStateOf<List<String>>(emptyList()) }

    fun fitToViewport(target: TopologyLayoutSnapshot) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return
        val scaleX: Float = canvasSize.width.toFloat() / target.width
        val scaleY: Float = canvasSize.height.toFloat() / target.height
        val baseFit: Float = min(scaleX, scaleY).coerceAtLeast(0.1f)
        val nextScale: Float = baseFit * DEFAULT_FILL_FACTOR
        defaultScale = nextScale
        scale = nextScale
        panX = canvasSize.width * 0.5f - target.centerX * nextScale
        panY = canvasSize.height * 0.5f - target.centerY * nextScale
    }

    val currentNodeIds: List<String> = remember(layout.nodes) { layout.nodes.map { it.node.id } }
    LaunchedEffect(canvasSize, currentNodeIds) {
        if (canvasSize.width > 0 && canvasSize.height > 0 && fittedNodeIds != currentNodeIds) {
            fitToViewport(layout)
            fittedNodeIds = currentNodeIds
        }
    }

    val zoomRatio: Float = if (defaultScale > 0.001f) scale / defaultScale else 1f
    val isTransformed: Boolean =
        canvasSize.width > 0 &&
            (
                abs(zoomRatio - 1f) > 0.04f ||
                    abs(panX - (canvasSize.width * 0.5f - layout.centerX * scale)) > 8f ||
                    abs(panY - (canvasSize.height * 0.5f - layout.centerY * scale)) > 8f
            )

    val textMeasurer: TextMeasurer = rememberTextMeasurer()
    val lossTemplate: String = stringResource(R.string.home_easytier_loss_suffix, 0f)
    val lossLabelPrefix: String = remember(lossTemplate) { lossTemplate.substringBefore("0").trim() }
    val nodeLabelStyle =
        TextStyle(
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 11.5.sp,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum",
        )
    val edgeLabelStyle =
        TextStyle(
            fontSize = 8.8.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 10.5.sp,
            fontFeatureSettings = "tnum",
        )

    val pulseTransition = rememberInfiniteTransition(label = "easytier-topology-pulse")
    val pulseProgress: Float by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "easytier-topology-flow",
    )

    val selectedNodeId: String? = (selection as? TopologySelection.Node)?.id
    val selectedEdgeId: String? = (selection as? TopologySelection.Edge)?.id
    val hasSelection: Boolean = selectedNodeId != null || selectedEdgeId != null

    val neighborIds: Set<String> =
        remember(selection, layout.edges) {
            when (selection) {
                null -> {
                    emptySet()
                }

                is TopologySelection.Node -> {
                    buildSet {
                        add(selection.id)
                        layout.edges.forEach { item ->
                            if (item.edge.source == selection.id) add(item.edge.target)
                            if (item.edge.target == selection.id) add(item.edge.source)
                        }
                    }
                }

                is TopologySelection.Edge -> {
                    layout.edges.firstOrNull { it.edge.id == selection.id }?.let { item ->
                        setOf(item.edge.source, item.edge.target)
                    } ?: emptySet()
                }
            }
        }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(226.dp)
                .clip(MaiShape.card)
                .background(surfaceColor)
                .border(width = lineWidth, color = borderColor, shape = MaiShape.card)
                .onSizeChanged { nextSize -> canvasSize = nextSize }
                .semantics { contentDescription = canvasDesc },
    ) {
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    // 不把 scale/pan 放进 pointerInput key，避免手势过程重启中断；
                    // 双指缩放或放大态拖动立即 consume，避免被外层 verticalScroll 抢走。
                    .pointerInput(layout) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var gestureStarted = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount: Int = event.changes.count { it.pressed }
                                if (pressedCount == 0) break

                                val zoomChange: Float = event.calculateZoom()
                                val panChange: Offset = event.calculatePan()
                                val isMultiTouch: Boolean = pressedCount >= 2
                                val isZoomedIn: Boolean = defaultScale > 0.001f && scale > defaultScale * 1.04f
                                val isHorizontalPan: Boolean =
                                    abs(panChange.x) > 2f && abs(panChange.x) > abs(panChange.y) * 1.15f

                                if (isMultiTouch || isHorizontalPan || (isZoomedIn && hypot(panChange.x, panChange.y) > 2f)) {
                                    gestureStarted = true
                                }
                                if (gestureStarted) {
                                    val centroid: Offset = event.calculateCentroid(useCurrent = true)
                                    val prevScale: Float = scale
                                    val minAllowed: Float = (defaultScale * MIN_ZOOM_RATIO).coerceAtLeast(0.1f)
                                    val maxAllowed: Float = (defaultScale * MAX_ZOOM_RATIO).coerceAtLeast(minAllowed + 0.5f)
                                    val nextScale: Float = (prevScale * zoomChange).coerceIn(minAllowed, maxAllowed)
                                    val appliedZoom: Float = nextScale / prevScale
                                    panX = centroid.x - (centroid.x - panX) * appliedZoom + panChange.x
                                    panY = centroid.y - (centroid.y - panY) * appliedZoom + panChange.y
                                    scale = nextScale
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) {
                                            change.consume()
                                        }
                                    }
                                }
                            }
                        }
                    }.pointerInput(layout) {
                        detectTapGestures(
                            onDoubleTap = { fitToViewport(layout) },
                            onTap = { tap ->
                                val worldX: Float = (tap.x - panX) / scale
                                val worldY: Float = (tap.y - panY) / scale
                                val hitSlop: Float = (16f / scale).coerceIn(8f, 28f)

                                val hitNode: PlacedNode? =
                                    layout.nodes.firstOrNull { item ->
                                        abs(worldX - item.x) <= item.halfWidth + hitSlop &&
                                            abs(worldY - item.y) <= item.halfHeight + hitSlop
                                    }
                                if (hitNode != null) {
                                    onSelect(TopologySelection.Node(hitNode.node.id))
                                    return@detectTapGestures
                                }

                                val edgeThreshold: Float = (22f / scale).coerceIn(12f, 34f)
                                val hitEdge: RoutedWorldEdge? =
                                    layout.edges
                                        .minByOrNull { item ->
                                            minDistanceToCurve(
                                                point = Offset(worldX, worldY),
                                                p0 = item.start,
                                                ctrl = item.control,
                                                p2 = item.end,
                                            )
                                        }?.takeIf { item ->
                                            minDistanceToCurve(
                                                point = Offset(worldX, worldY),
                                                p0 = item.start,
                                                ctrl = item.control,
                                                p2 = item.end,
                                            ) <= edgeThreshold
                                        }
                                if (hitEdge != null) {
                                    onSelect(TopologySelection.Edge(hitEdge.edge.id))
                                } else {
                                    onSelect(null)
                                }
                            },
                        )
                    },
        ) {
            fun toScreen(world: Offset): Offset = Offset(world.x * scale + panX, world.y * scale + panY)

            val dashedEffect: PathEffect = PathEffect.dashPathEffect(floatArrayOf(4.5f * density, 4f * density), 0f)
            val sortedEdges: List<RoutedWorldEdge> =
                layout.edges.sortedBy { item -> if (item.edge.isActivePath) 1 else 0 }

            // 第 1 层：绘制连线（非主路径在下，主路径在上）
            sortedEdges.forEach { item ->
                val edge: HomeBridgeTopologyEdgeUi = item.edge
                val isHighlighted: Boolean =
                    edge.id == selectedEdgeId ||
                        (selectedNodeId != null && (edge.source == selectedNodeId || edge.target == selectedNodeId))
                val color: Color =
                    edgeSemanticColor(
                        edge = edge,
                        success = successColor,
                        info = infoColor,
                        warning = warningColor,
                        danger = dangerColor,
                        muted = secondaryColor,
                    )
                val alpha: Float =
                    when {
                        isHighlighted -> 0.96f
                        hasSelection -> 0.14f
                        edge.isActivePath -> 0.94f
                        else -> 0.45f
                    }
                val startPx: Offset = toScreen(item.start)
                val ctrlPx: Offset = toScreen(item.control)
                val endPx: Offset = toScreen(item.end)
                val path =
                    Path().apply {
                        moveTo(startPx.x, startPx.y)
                        quadraticTo(ctrlPx.x, ctrlPx.y, endPx.x, endPx.y)
                    }

                if (edge.isActivePath && (!hasSelection || isHighlighted)) {
                    drawPath(
                        path = path,
                        color = color.copy(alpha = alpha * 0.2f),
                        style = Stroke(width = 4.6f * density, cap = StrokeCap.Round),
                    )
                }

                drawPath(
                    path = path,
                    color = color.copy(alpha = alpha),
                    style =
                        Stroke(
                            width =
                                when {
                                    isHighlighted -> 2.4f * density
                                    edge.isActivePath -> 2.0f * density
                                    else -> 1.15f * density
                                },
                            cap = StrokeCap.Round,
                            pathEffect = if (edge.isActivePath || isHighlighted) null else dashedEffect,
                        ),
                )

                if (edge.isActivePath && (!hasSelection || isHighlighted)) {
                    val dotPos: Offset = quadBezierPoint(startPx, ctrlPx, endPx, pulseProgress)
                    drawCircle(
                        color = surfaceColor.copy(alpha = 0.95f),
                        radius = 2.8f * density,
                        center = dotPos,
                    )
                    drawCircle(
                        color = color,
                        radius = 1.8f * density,
                        center = dotPos,
                    )
                }
            }

            // 第 2 层：节点按优先级做屏幕空间防碰撞（缩小或拥挤时自动降级为紧凑色点，放大后自动展开完整名称胶囊）
            val prioritizedNodes: List<PlacedNode> =
                layout.nodes.sortedWith(
                    compareByDescending<PlacedNode> { it.node.id == selectedNodeId }
                        .thenByDescending { it.node.id in neighborIds }
                        .thenByDescending { it.node.isLocalDevice || it.node.role == HomeBridgeTopologyNodeRole.Host }
                        .thenByDescending { it.node.id in activeRelayIds },
                )
            val occupiedNodeRects = ArrayList<Rect>(prioritizedNodes.size)
            val dotNodes = ArrayList<PlacedNode>()
            val capsuleNodes = ArrayList<Pair<PlacedNode, Rect>>()

            val minCapW: Float = 56.dp.toPx()
            val maxCapW: Float = 112.dp.toPx()
            val minCapH: Float = 24.dp.toPx()
            val maxCapH: Float = 30.dp.toPx()

            for (item in prioritizedNodes) {
                val center: Offset = toScreen(Offset(item.x, item.y))
                val isCoreNode: Boolean =
                    item.node.id == selectedNodeId ||
                        item.node.id in neighborIds ||
                        item.node.isLocalDevice ||
                        item.node.role == HomeBridgeTopologyNodeRole.Host ||
                        item.node.id in activeRelayIds

                val targetW: Float = (item.halfWidth * 2f * scale).coerceIn(minCapW, maxCapW)
                val targetH: Float = (item.halfHeight * 2f * scale).coerceIn(minCapH, maxCapH)
                val rect =
                    Rect(
                        left = center.x - targetW * 0.5f,
                        top = center.y - targetH * 0.5f,
                        right = center.x + targetW * 0.5f,
                        bottom = center.y + targetH * 0.5f,
                    )
                val padded: Rect = rect.inflate(3.dp.toPx())
                val collides: Boolean = occupiedNodeRects.any { it.overlaps(padded) }
                // 核心节点优先展开；其余中转节点在未缩小且不碰撞时即可展开胶囊，缩小时自动收拢为圆点
                val allowCapsule: Boolean = isCoreNode || (!collides && zoomRatio >= 0.96f)
                if (allowCapsule && (!collides || isCoreNode)) {
                    occupiedNodeRects += padded
                    capsuleNodes += item to rect
                } else {
                    dotNodes += item
                }
            }

            // 降级为简洁色点的非核心中转节点
            for (item in dotNodes) {
                val center: Offset = toScreen(Offset(item.x, item.y))
                val isDimmed: Boolean = hasSelection && item.node.id !in neighborIds
                val alpha: Float = if (isDimmed) 0.22f else 0.85f
                val dotFill: Color =
                    when {
                        item.node.isLocalDevice -> successColor
                        item.node.role == HomeBridgeTopologyNodeRole.Host -> accentColor
                        else -> warningColor
                    }
                val r: Float = 5.5.dp.toPx()
                drawCircle(color = dotFill.copy(alpha = alpha), radius = r, center = center)
                drawCircle(
                    color = surfaceColor.copy(alpha = alpha),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }

            // 展开为单行居中圆角胶囊的节点
            for ((item, rect) in capsuleNodes.asReversed()) {
                val node: HomeBridgeTopologyNodeUi = item.node
                val isSelected: Boolean = node.id == selectedNodeId
                val isDimmed: Boolean = hasSelection && !isSelected && node.id !in neighborIds
                val alpha: Float = if (isDimmed) 0.24f else 0.98f
                val corner = CornerRadius(rect.height * 0.5f, rect.height * 0.5f)

                val borderStrokeColor: Color =
                    when {
                        isSelected -> accentColor
                        node.isLocalDevice -> successColor
                        node.role == HomeBridgeTopologyNodeRole.Host -> accentColor
                        node.id in activeRelayIds -> warningColor
                        else -> borderColor
                    }
                val tintFill: Color =
                    when {
                        node.isLocalDevice -> successColor.copy(alpha = 0.14f)
                        node.role == HomeBridgeTopologyNodeRole.Host -> accentColor.copy(alpha = 0.14f)
                        node.id in activeRelayIds -> warningColor.copy(alpha = 0.12f)
                        else -> sunkenColor
                    }

                drawRoundRect(
                    color = surfaceColor.copy(alpha = alpha),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = tintFill.copy(alpha = tintFill.alpha * alpha),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = borderStrokeColor.copy(alpha = alpha),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = corner,
                    style = Stroke(width = (if (isSelected) 1.8f else 1.2f).dp.toPx()),
                )

                val dotRadius: Float = 2.3.dp.toPx()
                val dotX: Float = rect.left + 6.5.dp.toPx()
                val dotY: Float = rect.center.y
                val statusDotColor: Color =
                    when {
                        node.isLocalDevice -> successColor
                        node.role == HomeBridgeTopologyNodeRole.Host -> accentColor
                        node.isOnline -> warningColor
                        else -> secondaryColor
                    }
                drawCircle(
                    color = statusDotColor.copy(alpha = alpha),
                    radius = dotRadius,
                    center = Offset(dotX, dotY),
                )

                val textLeft: Float = dotX + dotRadius + 3.dp.toPx()
                val availW: Int = (rect.right - textLeft - 5.5.dp.toPx()).toInt().coerceAtLeast(16)
                val availH: Int = (rect.height - 3.dp.toPx()).toInt().coerceAtLeast(10)
                val measured =
                    textMeasurer.measure(
                        text = node.label,
                        style = nodeLabelStyle.copy(color = contentColor.copy(alpha = alpha)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = availW, maxHeight = availH),
                    )
                drawText(
                    textLayoutResult = measured,
                    topLeft =
                        Offset(
                            x = textLeft + ((availW - measured.size.width).coerceAtLeast(0)) * 0.5f,
                            y = rect.top + (rect.height - measured.size.height) * 0.5f,
                        ),
                )
            }

            // 第 3 层：按缩放层级（LOD）与屏幕空间防重叠绘制分段彩色链路微徽标组
            // - 属性徽标（P2P / 协议 / 丢包 / FEC）居左成组，延迟数值居右收尾；
            // - 备选直连边在默认缩放（zoomRatio >= 0.96f）且屏幕不重叠时自然展现，缩小时自动收起。
            val showSecondaryLabels: Boolean = zoomRatio >= 0.96f
            val placedLabelRects = ArrayList<Rect>(sortedEdges.size)
            val labelOrder: List<RoutedWorldEdge> =
                sortedEdges.sortedWith(
                    compareByDescending<RoutedWorldEdge> { it.edge.id == selectedEdgeId }
                        .thenByDescending {
                            selectedNodeId != null && (it.edge.source == selectedNodeId || it.edge.target == selectedNodeId)
                        }.thenByDescending { it.edge.isActivePath },
                )

            val chipPadH: Float = 4.5.dp.toPx()
            val chipPadV: Float = 1.6.dp.toPx()
            val chipGap: Float = 3.dp.toPx()
            val outerPadH: Float = 4.dp.toPx()
            val outerPadV: Float = 2.4.dp.toPx()

            for (item in labelOrder) {
                val edge: HomeBridgeTopologyEdgeUi = item.edge
                val isHighlighted: Boolean =
                    edge.id == selectedEdgeId ||
                        (selectedNodeId != null && (edge.source == selectedNodeId || edge.target == selectedNodeId))
                val shouldShow: Boolean =
                    when {
                        isHighlighted -> true
                        hasSelection -> false
                        edge.isActivePath -> true
                        else -> showSecondaryLabels
                    }
                if (!shouldShow) continue

                val detailed: Boolean = edge.isActivePath || isHighlighted || zoomRatio >= 1.05f
                val chips: List<EdgeBadgeChip> =
                    buildEdgeBadgeChips(
                        edge = edge,
                        detailed = detailed,
                        lossPrefix = lossLabelPrefix,
                        success = successColor,
                        info = infoColor,
                        warning = warningColor,
                        danger = dangerColor,
                        accent = accentColor,
                        muted = secondaryColor,
                    )
                if (chips.isEmpty()) continue

                val color: Color =
                    edgeSemanticColor(
                        edge = edge,
                        success = successColor,
                        info = infoColor,
                        warning = warningColor,
                        danger = dangerColor,
                        muted = secondaryColor,
                    )

                val measuredChips =
                    chips.map { chip ->
                        val layoutRes =
                            textMeasurer.measure(
                                text = chip.text,
                                style =
                                    edgeLabelStyle.copy(
                                        color = chip.color,
                                        fontWeight = if (chip.bold) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                constraints = Constraints(maxWidth = 88.dp.toPx().toInt()),
                            )
                        val w: Float =
                            if (chip.bgColor != null) {
                                layoutRes.size.width + chipPadH * 2f
                            } else {
                                layoutRes.size.width + 2.dp.toPx()
                            }
                        Triple(chip, layoutRes, w)
                    }

                val maxTextH: Int = measuredChips.maxOf { (_, res, _) -> res.size.height }
                val innerH: Float = maxTextH + chipPadV * 2f
                val totalInnerW: Float =
                    measuredChips.sumOf { (_, _, w) -> w.toDouble() }.toFloat() +
                        (measuredChips.size - 1).coerceAtLeast(0) * chipGap
                val bgW: Float = totalInnerW + outerPadH * 2f
                val bgH: Float = innerH + outerPadV * 2f
                val centerPx: Offset = toScreen(item.midPoint)
                val rect =
                    Rect(
                        left = centerPx.x - bgW * 0.5f,
                        top = centerPx.y - bgH * 0.5f,
                        right = centerPx.x + bgW * 0.5f,
                        bottom = centerPx.y + bgH * 0.5f,
                    )

                val overlapsLabel: Boolean = placedLabelRects.any { it.overlaps(rect.inflate(2.dp.toPx())) }
                val overlapsNode: Boolean =
                    !edge.isActivePath && !isHighlighted && occupiedNodeRects.any { it.overlaps(rect) }
                if (overlapsLabel || overlapsNode) continue

                placedLabelRects += rect
                val outerRadius = CornerRadius(bgH * 0.5f, bgH * 0.5f)
                drawRoundRect(
                    color = surfaceColor.copy(alpha = 0.96f),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(bgW, bgH),
                    cornerRadius = outerRadius,
                )
                drawRoundRect(
                    color = if (edge.isActivePath || isHighlighted) color else borderColor.copy(alpha = 0.72f),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(bgW, bgH),
                    cornerRadius = outerRadius,
                    style = Stroke(width = (if (edge.isActivePath || isHighlighted) 1.15f else 0.75f).dp.toPx()),
                )

                var cursorX: Float = rect.left + outerPadH
                val innerTop: Float = rect.top + outerPadV
                val innerRadius = CornerRadius(innerH * 0.5f, innerH * 0.5f)
                for ((chip, textRes, chipW) in measuredChips) {
                    if (chip.bgColor != null) {
                        drawRoundRect(
                            color = chip.bgColor,
                            topLeft = Offset(cursorX, innerTop),
                            size = Size(chipW, innerH),
                            cornerRadius = innerRadius,
                        )
                    }
                    drawText(
                        textLayoutResult = textRes,
                        topLeft =
                            Offset(
                                x = cursorX + (chipW - textRes.size.width) * 0.5f,
                                y = rect.top + (bgH - textRes.size.height) * 0.5f,
                            ),
                    )
                    cursorX += chipW + chipGap
                }
            }
        }

        // 仅在缩放或平移偏离默认居中态时浮现紧凑复位图标
        if (isTransformed) {
            val resetDesc: String = stringResource(R.string.home_easytier_topology_reset_view)
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(surfaceColor.copy(alpha = 0.92f))
                        .border(width = lineWidth, color = borderColor, shape = RoundedCornerShape(7.dp))
                        .clickable(role = Role.Button, onClick = { fitToViewport(layout) })
                        .semantics { contentDescription = resetDesc }
                        .padding(5.dp),
            ) {
                MaiIcon(
                    ref = MaiIcons.Action.refresh,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = secondaryColor,
                )
            }
        }
    }
}

@Composable
private fun SelectedNodeDetailStrip(
    node: HomeBridgeTopologyNodeUi,
    onClose: () -> Unit,
) {
    val roleLabel: String =
        when {
            node.isLocalDevice -> stringResource(R.string.home_easytier_topology_role_local)
            node.role == HomeBridgeTopologyNodeRole.Host -> stringResource(R.string.home_easytier_topology_role_host)
            node.role == HomeBridgeTopologyNodeRole.Relay -> stringResource(R.string.home_easytier_topology_role_relay)
            else -> stringResource(R.string.home_easytier_topology_role_client)
        }
    val metaParts: List<String> =
        buildList {
            if (node.ipv4.isNotBlank()) add(node.ipv4)
            if (node.version.isNotBlank()) add("EasyTier ${formatShortVersion(node.version)}")
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiText(
                    text = node.label,
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                MaiTag(text = roleLabel, tone = MaiTagTone.Neutral)
            }
            if (metaParts.isNotEmpty()) {
                MaiText(
                    text = metaParts.joinToString(" · "),
                    role = MaiTextRole.Code,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier =
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose)
                    .padding(4.dp),
        ) {
            MaiIcon(
                ref = MaiIcons.Navigation.close,
                contentDescription = stringResource(R.string.home_action_close),
                modifier = Modifier.size(15.dp),
                tint = MaiColor.contentSecondary,
            )
        }
    }
}

@Composable
private fun SelectedEdgeDetailStrip(
    edge: HomeBridgeTopologyEdgeUi,
    nodeById: Map<String, HomeBridgeTopologyNodeUi>,
    onClose: () -> Unit,
) {
    val srcLabel: String = nodeById[edge.source]?.label ?: edge.source
    val dstLabel: String = nodeById[edge.target]?.label ?: edge.target
    val kindLabel: String =
        when (edge.kind) {
            HomeBridgeTopologyEdgeKind.P2pDirect -> stringResource(R.string.home_easytier_topology_kind_p2p)
            HomeBridgeTopologyEdgeKind.RelayLink -> stringResource(R.string.home_easytier_topology_kind_relay)
            HomeBridgeTopologyEdgeKind.ClientMesh -> stringResource(R.string.home_easytier_topology_kind_mesh)
            HomeBridgeTopologyEdgeKind.ConnectorPending -> stringResource(R.string.home_easytier_topology_kind_pending)
        }
    val sourceLabel: String =
        when (edge.metricsSource) {
            HomeBridgeTopologyEdgeSource.HostDirect -> stringResource(R.string.home_easytier_topology_src_host)
            HomeBridgeTopologyEdgeSource.ClientReport -> stringResource(R.string.home_easytier_topology_src_client)
            HomeBridgeTopologyEdgeSource.PeerCenterOnly -> stringResource(R.string.home_easytier_topology_src_peer_center)
            HomeBridgeTopologyEdgeSource.Connector -> stringResource(R.string.home_easytier_topology_src_connector)
        }
    val fecText: String = stringResource(R.string.home_easytier_topology_fec_on)

    val detailItems: List<String> =
        buildList {
            add(sourceLabel)
            if (edge.protocols.isNotEmpty()) {
                add(edge.protocols.joinToString("/").uppercase(Locale.US))
            }
            edge.latencyMillis?.let { lat ->
                val fwd: Double? = edge.forwardLatencyMillis
                val rev: Double? = edge.reverseLatencyMillis
                if (fwd != null && rev != null && abs(fwd - rev) >= 6.0) {
                    add("${formatLatCompact(fwd)}/${formatLatCompact(rev)}ms")
                } else {
                    add("${formatLatCompact(lat)}ms")
                }
            }
            edge.lossRate?.takeIf { it > 0.001f }?.let { loss ->
                add(String.format(Locale.US, "%.1f%%", loss * 100f))
            }
            if (edge.fecActive) {
                add(fecText)
            }
            val rx: Long? = edge.rxBytes
            val tx: Long? = edge.txBytes
            if (rx != null && tx != null && (rx > 0L || tx > 0L)) {
                add("↓${MaiFormatters.formatByteSize(rx)} ↑${MaiFormatters.formatByteSize(tx)}")
            }
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MaiText(
                    text = "$srcLabel ↔ $dstLabel",
                    role = MaiTextRole.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                MaiTag(
                    text = kindLabel,
                    tone =
                        if (edge.kind == HomeBridgeTopologyEdgeKind.P2pDirect) {
                            MaiTagTone.Status(MaiStatus.Success)
                        } else {
                            MaiTagTone.Status(MaiStatus.Info)
                        },
                )
            }
            MaiText(
                text = detailItems.joinToString(" · "),
                role = MaiTextRole.Code,
                tone = MaiTextTone.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier =
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose)
                    .padding(4.dp),
        ) {
            MaiIcon(
                ref = MaiIcons.Navigation.close,
                contentDescription = stringResource(R.string.home_action_close),
                modifier = Modifier.size(15.dp),
                tint = MaiColor.contentSecondary,
            )
        }
    }
}

private fun computeTopologyLayout(
    nodes: List<HomeBridgeTopologyNodeUi>,
    edges: List<HomeBridgeTopologyEdgeUi>,
): TopologyLayoutSnapshot {
    if (nodes.isEmpty()) {
        return TopologyLayoutSnapshot(emptyList(), emptyList(), 0f, WORLD_WIDTH, 0f, WORLD_HEIGHT)
    }

    val hostNodes: List<HomeBridgeTopologyNodeUi> = nodes.filter { it.role == HomeBridgeTopologyNodeRole.Host }
    val clientNodes: List<HomeBridgeTopologyNodeUi> =
        nodes
            .filter { it.role == HomeBridgeTopologyNodeRole.Client }
            .sortedByDescending { it.isLocalDevice }
    val relayNodes: List<HomeBridgeTopologyNodeUi> = nodes.filter { it.role == HomeBridgeTopologyNodeRole.Relay }

    val placed = mutableListOf<PlacedNode>()
    val cx: Float = WORLD_WIDTH * 0.5f
    val cy: Float = WORLD_HEIGHT * 0.5f

    if (clientNodes.isEmpty() || hostNodes.isEmpty()) {
        val centerNode: HomeBridgeTopologyNodeUi = hostNodes.firstOrNull() ?: clientNodes.firstOrNull() ?: nodes.first()
        placed += PlacedNode(centerNode, cx, cy, halfWidth = 58f, halfHeight = 18f)
        val around: List<HomeBridgeTopologyNodeUi> = nodes.filter { it.id != centerNode.id }
        around.forEachIndexed { idx, node ->
            val angle: Double = -PI / 2.0 + (idx * PI * 2.0) / around.size.coerceAtLeast(1)
            placed +=
                PlacedNode(
                    node = node,
                    x = cx + (cos(angle) * 165.0).toFloat(),
                    y = cy + (sin(angle) * 105.0).toFloat(),
                    halfWidth = 52f,
                    halfHeight = 16f,
                )
        }
    } else {
        // 本机居左、MaiBot 居右，中央保留宽敞直达走廊，中转节点分布于上下外弧
        val leftX: Float = if (relayNodes.isNotEmpty()) 82f else 128f
        val rightX: Float = WORLD_WIDTH - leftX
        if (clientNodes.size == 1) {
            placed += PlacedNode(clientNodes.first(), leftX, cy, halfWidth = 58f, halfHeight = 18f)
        } else {
            val spread: Float = min(180f, (clientNodes.size - 1) * 58f)
            val startY: Float = cy - spread * 0.5f
            clientNodes.forEachIndexed { idx, node ->
                val y: Float = startY + idx * (spread / (clientNodes.size - 1).coerceAtLeast(1))
                placed += PlacedNode(node, leftX, y, halfWidth = 56f, halfHeight = 17f)
            }
        }
        hostNodes.forEachIndexed { idx, node ->
            placed += PlacedNode(node, rightX, cy + idx * 54f, halfWidth = 58f, halfHeight = 18f)
        }

        val upperRelays = mutableListOf<HomeBridgeTopologyNodeUi>()
        val lowerRelays = mutableListOf<HomeBridgeTopologyNodeUi>()
        relayNodes.forEachIndexed { idx, node ->
            if (idx % 2 == 0) upperRelays += node else lowerRelays += node
        }

        fun placeArc(
            band: List<HomeBridgeTopologyNodeUi>,
            isUpper: Boolean,
        ) {
            if (band.isEmpty()) return
            val minX: Float = if (band.size == 1) cx else 186f
            val maxX: Float = if (band.size == 1) cx else WORLD_WIDTH - 186f
            val baseY: Float = if (isUpper) 50f else WORLD_HEIGHT - 50f
            band.forEachIndexed { idx, node ->
                val t: Float = if (band.size == 1) 0.5f else idx.toFloat() / (band.size - 1)
                val x: Float = minX + (maxX - minX) * t
                val drop: Float = if (band.size > 2) abs(t - 0.5f) * 28f else 0f
                val y: Float = if (isUpper) baseY + drop else baseY - drop
                placed += PlacedNode(node, x, y, halfWidth = 52f, halfHeight = 16f)
            }
        }
        placeArc(upperRelays, isUpper = true)
        placeArc(lowerRelays, isUpper = false)
    }

    val nodeMap: Map<String, PlacedNode> = placed.associateBy { it.node.id }
    val routedEdges = mutableListOf<RoutedWorldEdge>()
    edges.forEachIndexed { idx, edge ->
        val rawA: PlacedNode = nodeMap[edge.source] ?: return@forEachIndexed
        val rawB: PlacedNode = nodeMap[edge.target] ?: return@forEachIndexed
        val (src, dst) =
            if (rawA.x < rawB.x || (abs(rawA.x - rawB.x) < 1f && rawA.y <= rawB.y)) {
                rawA to rawB
            } else {
                rawB to rawA
            }

        val dx: Float = dst.x - src.x
        val dy: Float = dst.y - src.y
        val dist: Float = hypot(dx, dy).coerceAtLeast(1f)
        val nx: Float = -dy / dist
        val ny: Float = dx / dist
        val midX: Float = (src.x + dst.x) * 0.5f
        val midY: Float = (src.y + dst.y) * 0.5f
        val others: List<PlacedNode> = placed.filter { it.node.id != src.node.id && it.node.id != dst.node.id }

        val sign: Float = if (idx % 2 == 0) 1f else -1f
        val defaultBend: Float =
            if (edge.kind == HomeBridgeTopologyEdgeKind.P2pDirect) 0f else min(16f, dist * 0.06f) * sign
        val candidates: FloatArray =
            floatArrayOf(defaultBend, -defaultBend, 40f * sign, -40f * sign, 72f * sign, -72f * sign, 108f * sign, -108f * sign)

        // 连线直接连接两端节点中心：节点圆点与不透明胶囊位于连线上层，无论展开或收拢为圆点端头都严密贴合。
        val startCenter = Offset(src.x, src.y)
        val endCenter = Offset(dst.x, dst.y)
        var chosenCtrl = Offset(midX + nx * defaultBend, midY + ny * defaultBend)
        for (bend in candidates) {
            val ctrl = Offset(midX + nx * bend, midY + ny * bend)
            if (!curveIntersectsOthers(startCenter, ctrl, endCenter, others)) {
                chosenCtrl = ctrl
                break
            }
        }

        routedEdges +=
            RoutedWorldEdge(
                edge = edge,
                source = src,
                target = dst,
                start = startCenter,
                control = chosenCtrl,
                end = endCenter,
                midPoint = quadBezierPoint(startCenter, chosenCtrl, endCenter, 0.5f),
            )
    }

    val minX: Float = placed.minOf { it.x - it.halfWidth } - 22f
    val maxX: Float = placed.maxOf { it.x + it.halfWidth } + 22f
    val minY: Float = placed.minOf { it.y - it.halfHeight } - 22f
    val maxY: Float = placed.maxOf { it.y + it.halfHeight } + 22f

    return TopologyLayoutSnapshot(
        nodes = placed,
        edges = routedEdges,
        minX = minX,
        maxX = maxX,
        minY = minY,
        maxY = maxY,
    )
}

private fun quadBezierPoint(
    p0: Offset,
    ctrl: Offset,
    p2: Offset,
    t: Float,
): Offset {
    val inv: Float = 1f - t
    return Offset(
        x = inv * inv * p0.x + 2f * inv * t * ctrl.x + t * t * p2.x,
        y = inv * inv * p0.y + 2f * inv * t * ctrl.y + t * t * p2.y,
    )
}

private fun curveIntersectsOthers(
    p0: Offset,
    ctrl: Offset,
    p2: Offset,
    others: List<PlacedNode>,
): Boolean {
    for (step in 1..7) {
        val pt: Offset = quadBezierPoint(p0, ctrl, p2, step / 8f)
        for (node in others) {
            if (abs(pt.x - node.x) < node.halfWidth + 10f && abs(pt.y - node.y) < node.halfHeight + 8f) {
                return true
            }
        }
    }
    return false
}

private fun minDistanceToCurve(
    point: Offset,
    p0: Offset,
    ctrl: Offset,
    p2: Offset,
): Float {
    var best: Float = Float.POSITIVE_INFINITY
    for (step in 0..8) {
        val sample: Offset = quadBezierPoint(p0, ctrl, p2, step / 8f)
        val d: Float = hypot(point.x - sample.x, point.y - sample.y)
        if (d < best) best = d
    }
    return best
}

private fun protocolSemanticColor(
    proto: String,
    success: Color,
    info: Color,
    warning: Color,
    accent: Color,
    muted: Color,
): Color {
    val key: String = proto.trim().lowercase(Locale.US)
    return when {
        key == "udp" || key.endsWith("-udp") -> success
        key == "tcp" || key.endsWith("-tcp") -> warning
        key == "wss" || key == "ws" || key == "wg" -> accent
        key.startsWith("https") || key.contains("txt") -> info
        else -> muted
    }
}

private fun buildEdgeBadgeChips(
    edge: HomeBridgeTopologyEdgeUi,
    detailed: Boolean,
    lossPrefix: String,
    success: Color,
    info: Color,
    warning: Color,
    danger: Color,
    accent: Color,
    muted: Color,
): List<EdgeBadgeChip> {
    if (edge.kind == HomeBridgeTopologyEdgeKind.ConnectorPending) return emptyList()
    val chips = mutableListOf<EdgeBadgeChip>()

    if (detailed && edge.kind == HomeBridgeTopologyEdgeKind.P2pDirect) {
        chips += EdgeBadgeChip(text = "P2P", color = success, bgColor = success.copy(alpha = 0.16f), bold = true)
    }

    if (edge.protocols.isNotEmpty()) {
        val proto: String = edge.protocols.first()
        val protoColor: Color =
            protocolSemanticColor(
                proto = proto,
                success = success,
                info = info,
                warning = warning,
                accent = accent,
                muted = muted,
            )
        chips +=
            EdgeBadgeChip(
                text = proto.uppercase(Locale.US),
                color = protoColor,
                bgColor = protoColor.copy(alpha = 0.16f),
                bold = true,
            )
    }

    val loss: Float? = edge.lossRate
    if (loss != null && loss > 0.005f && (detailed || loss >= 0.05f)) {
        val lossColor: Color = if (loss >= 0.15f) danger else warning
        val pctText: String = String.format(Locale.US, "%.1f%%", loss * 100f).replace(".0%", "%")
        val text: String = if (lossPrefix.isNotEmpty()) "$lossPrefix $pctText" else pctText
        chips += EdgeBadgeChip(text = text, color = lossColor, bgColor = lossColor.copy(alpha = 0.16f), bold = true)
    }

    if (detailed && edge.fecActive) {
        chips += EdgeBadgeChip(text = "FEC", color = success, bgColor = success.copy(alpha = 0.16f), bold = true)
    }

    edge.latencyMillis?.let { lat ->
        val fwd: Double? = edge.forwardLatencyMillis
        val rev: Double? = edge.reverseLatencyMillis
        val latText: String =
            if (detailed && fwd != null && rev != null && abs(fwd - rev) >= 6.0) {
                "${formatLatCompact(fwd)}/${formatLatCompact(rev)}ms"
            } else {
                "${formatLatCompact(lat)}ms"
            }
        val latColor: Color =
            edgeSemanticColor(
                edge = edge,
                success = success,
                info = info,
                warning = warning,
                danger = danger,
                muted = muted,
            )
        chips += EdgeBadgeChip(text = latText, color = latColor, bgColor = null, bold = true)
    }

    return chips
}

private fun edgeSemanticColor(
    edge: HomeBridgeTopologyEdgeUi,
    success: Color,
    info: Color,
    warning: Color,
    danger: Color,
    muted: Color,
): Color {
    if (edge.kind == HomeBridgeTopologyEdgeKind.ConnectorPending) return warning
    if (edge.lossRate != null && edge.lossRate >= 0.2f) return danger
    val lat: Double = edge.latencyMillis ?: return if (edge.kind == HomeBridgeTopologyEdgeKind.P2pDirect) success else muted
    return when {
        lat < 30.0 -> success
        lat < 80.0 -> info
        lat < 150.0 -> warning
        else -> danger
    }
}

private fun formatLatCompact(latencyMillis: Double): String =
    if (latencyMillis >= 100.0) {
        latencyMillis.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", latencyMillis).removeSuffix(".0")
    }

private fun formatShortVersion(version: String): String {
    val cleaned: String = version.trim().removePrefix("v").removePrefix("V")
    if (cleaned.isEmpty()) return ""
    return "v${cleaned.substringBefore('-')}"
}

package io.github.chinokou.maipanel.core.ui.graph

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 关系图布局与空间网格索引引擎（docs/ARCHITECTURE.md §11.6 第 5 条）。
 *
 * 纯 Kotlin 实现，确定性计算：
 * - 力导向布局先按连通分量分别布局，再将各分量紧凑装箱，避免无连线小分量被斥力推离主图。
 * - 三层证据流布局按段落、关系、实体三层自动分排换行，适配竖屏浏览。
 */
public object MaiGraphLayoutEngine {
    /**
     * 计算 [data] 的全部节点坐标、胶囊尺寸、边界框与空间查询索引。
     *
     * 所有坐标均为世界坐标系逻辑像素单位；对无节点或单节点图安全返回有效边界。
     */
    public fun computeLayout(
        data: MaiGraphData,
        mode: MaiGraphLayoutMode = MaiGraphLayoutMode.ForceDirected,
        iterations: Int = DEFAULT_ITERATIONS,
    ): MaiGraphLayoutResult {
        val uniqueNodes: List<MaiGraphNode> = data.nodes.distinctBy { it.id }
        val validIds: Set<String> = uniqueNodes.mapTo(HashSet()) { it.id }
        val validEdges: List<MaiGraphEdge> =
            data.edges.filter { edge -> edge.sourceId in validIds && edge.targetId in validIds }

        if (uniqueNodes.isEmpty()) {
            return MaiGraphLayoutResult(
                nodes = emptyList(),
                edges = emptyList(),
                nodeMap = emptyMap(),
                minX = -100f,
                maxX = 100f,
                minY = -100f,
                maxY = 100f,
                spatialIndex = MaiGraphSpatialIndex(cellSize = CELL_SIZE, buckets = emptyMap()),
            )
        }

        val positioned: List<MaiGraphPositionedNode> =
            when (mode) {
                MaiGraphLayoutMode.ForceDirected -> computeForceDirectedPacked(uniqueNodes, validEdges, iterations)
                MaiGraphLayoutMode.RadialHierarchy -> computeRadialHierarchy(uniqueNodes, validEdges)
                MaiGraphLayoutMode.LayeredHierarchy -> computeLayeredHierarchy(uniqueNodes, validEdges)
            }

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        val nodeMap = LinkedHashMap<String, MaiGraphPositionedNode>(positioned.size)
        for (item in positioned) {
            nodeMap[item.node.id] = item
            minX = min(minX, item.x - item.halfWidth)
            maxX = max(maxX, item.x + item.halfWidth)
            minY = min(minY, item.y - item.halfHeight)
            maxY = max(maxY, item.y + item.halfHeight)
        }
        val padding = 72f
        val spatialIndex = MaiGraphSpatialIndex.build(positioned, cellSize = CELL_SIZE)
        return MaiGraphLayoutResult(
            nodes = positioned,
            edges = validEdges,
            nodeMap = nodeMap,
            minX = minX - padding,
            maxX = maxX + padding,
            minY = minY - padding,
            maxY = maxY + padding,
            spatialIndex = spatialIndex,
        )
    }

    /** 查询与视口矩形相交的可见节点列表。 */
    public fun queryVisibleNodes(
        layout: MaiGraphLayoutResult,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): List<MaiGraphPositionedNode> = layout.spatialIndex.queryRect(left, top, right, bottom)

    /** 在世界坐标 ([worldX], [worldY]) 命中检测最近的节点胶囊或边。 */
    public fun hitTest(
        layout: MaiGraphLayoutResult,
        worldX: Float,
        worldY: Float,
        nodeTouchSlop: Float = 18f,
        edgeTouchThreshold: Float = 14f,
    ): MaiGraphSelection {
        val searchX = MAX_HALF_WIDTH + nodeTouchSlop
        val searchY = MAX_HALF_HEIGHT + nodeTouchSlop
        val candidates =
            layout.spatialIndex.queryRect(
                left = worldX - searchX,
                top = worldY - searchY,
                right = worldX + searchX,
                bottom = worldY + searchY,
            )
        var bestNode: MaiGraphPositionedNode? = null
        var bestNodeScore = Float.POSITIVE_INFINITY
        for (candidate in candidates) {
            val dx = abs(worldX - candidate.x)
            val dy = abs(worldY - candidate.y)
            val hitW = candidate.halfWidth + nodeTouchSlop
            val hitH = candidate.halfHeight + nodeTouchSlop
            if (dx <= hitW && dy <= hitH) {
                val nx = dx / hitW.coerceAtLeast(1f)
                val ny = dy / hitH.coerceAtLeast(1f)
                val score = hypot(nx, ny)
                if (score < bestNodeScore) {
                    bestNode = candidate
                    bestNodeScore = score
                }
            }
        }
        if (bestNode != null) {
            return MaiGraphSelection.Node(bestNode.node.id)
        }

        var bestEdge: MaiGraphEdge? = null
        var bestEdgeDist = edgeTouchThreshold
        for (edge in layout.edges) {
            val from = layout.nodeMap[edge.sourceId] ?: continue
            val to = layout.nodeMap[edge.targetId] ?: continue
            val dist = pointToSegmentDistance(worldX, worldY, from.x, from.y, to.x, to.y)
            if (dist < bestEdgeDist) {
                bestEdgeDist = dist
                bestEdge = edge
            }
        }
        return if (bestEdge != null) MaiGraphSelection.Edge(bestEdge.id) else MaiGraphSelection.None
    }

    /**
     * 先按无向连通分量分组，每个分量内部独立力导向舒展，再按紧凑环绕/货架装箱排布，
     * 消除无边相连的小分量被主图斥力推远的问题。
     */
    private fun computeForceDirectedPacked(
        nodes: List<MaiGraphNode>,
        edges: List<MaiGraphEdge>,
        iterations: Int,
    ): List<MaiGraphPositionedNode> {
        if (nodes.size == 1) {
            val single = nodes.single()
            val dims = capsuleSizeFor(single, layered = false)
            return listOf(MaiGraphPositionedNode(single, 0f, 0f, dims.radius, dims.halfWidth, dims.halfHeight))
        }

        val adjacency = HashMap<String, MutableList<String>>(nodes.size)
        for (edge in edges) {
            if (edge.sourceId != edge.targetId) {
                adjacency.getOrPut(edge.sourceId) { ArrayList(4) }.add(edge.targetId)
                adjacency.getOrPut(edge.targetId) { ArrayList(4) }.add(edge.sourceId)
            }
        }

        val nodeById = nodes.associateBy { it.id }
        val visited = HashSet<String>(nodes.size)
        val components = ArrayList<List<MaiGraphNode>>()
        val isolatedNodes = ArrayList<MaiGraphNode>()

        for (node in nodes) {
            if (!visited.add(node.id)) continue
            val neighbors = adjacency[node.id]
            if (neighbors.isNullOrEmpty()) {
                isolatedNodes += node
                continue
            }
            val comp = ArrayList<MaiGraphNode>()
            val queue = ArrayDeque<String>()
            queue.addLast(node.id)
            while (queue.isNotEmpty()) {
                val curId = queue.removeFirst()
                nodeById[curId]?.let { comp += it }
                for (nextId in adjacency[curId].orEmpty()) {
                    if (visited.add(nextId)) {
                        queue.addLast(nextId)
                    }
                }
            }
            components += comp
        }

        // 所有独立孤立节点合并为一个紧凑网格分量，避免几百个单节点各自成块。
        if (isolatedNodes.isNotEmpty() && components.isEmpty()) {
            return layoutGridBlock(isolatedNodes)
        }

        components.sortWith(
            compareByDescending<List<MaiGraphNode>> { it.size }
                .thenBy { it.minOf { n -> n.id } },
        )

        val blocks = ArrayList<BlockBounds>(components.size + if (isolatedNodes.isNotEmpty()) 1 else 0)
        for (compNodes in components) {
            val compIdSet = compNodes.mapTo(HashSet(compNodes.size)) { it.id }
            val compEdges = edges.filter { it.sourceId in compIdSet && it.targetId in compIdSet }
            val laidOut = computeSingleComponentForce(compNodes, compEdges, iterations)
            blocks += measureBlock(laidOut)
        }
        if (isolatedNodes.isNotEmpty()) {
            blocks += measureBlock(layoutGridBlock(isolatedNodes))
        }

        if (blocks.size == 1) {
            return blocks.single().items
        }

        // 紧凑装箱：主分量放中心，其余小分量紧挨着主分量下方按多列紧凑排列，保持整体长宽比舒展。
        val primary = blocks.first()
        val result = ArrayList<MaiGraphPositionedNode>(nodes.size)
        val primaryOffsetX = -(primary.minX + primary.width * 0.5f)
        val primaryOffsetY = -(primary.minY + primary.height * 0.5f)
        for (item in primary.items) {
            result += item.copy(x = sanitizeCoord(item.x + primaryOffsetX), y = sanitizeCoord(item.y + primaryOffsetY))
        }

        val gap = 88f
        val maxRowWidth = max(primary.width * 1.15f, 760f)
        var cursorX = -maxRowWidth * 0.5f
        var cursorY = primary.height * 0.5f + gap
        var currentRowHeight = 0f

        for (idx in 1 until blocks.size) {
            val block = blocks[idx]
            if (cursorX > -maxRowWidth * 0.5f && cursorX + block.width > maxRowWidth * 0.5f) {
                cursorX = -maxRowWidth * 0.5f
                cursorY += currentRowHeight + gap
                currentRowHeight = 0f
            }
            val shiftX = cursorX - block.minX
            val shiftY = cursorY - block.minY
            for (item in block.items) {
                result += item.copy(x = sanitizeCoord(item.x + shiftX), y = sanitizeCoord(item.y + shiftY))
            }
            cursorX += block.width + gap
            currentRowHeight = max(currentRowHeight, block.height)
        }

        // 整体再次居中归一化
        val meanX = result.sumOf { it.x.toDouble() }.toFloat() / result.size
        val meanY = result.sumOf { it.y.toDouble() }.toFloat() / result.size
        return result.map { item ->
            item.copy(
                x = sanitizeCoord(item.x - meanX),
                y = sanitizeCoord(item.y - meanY),
            )
        }
    }

    private fun layoutGridBlock(nodes: List<MaiGraphNode>): List<MaiGraphPositionedNode> {
        val cols = max(3, ceil(sqrt(nodes.size.toDouble())).toInt())
        val cellW = 196f
        val cellH = 84f
        val rows = ceil(nodes.size.toDouble() / cols).toInt()
        return nodes.mapIndexed { index, node ->
            val col = index % cols
            val row = index / cols
            val dims = capsuleSizeFor(node, layered = false)
            val x = (col - (cols - 1) * 0.5f) * cellW
            val y = (row - (rows - 1) * 0.5f) * cellH
            MaiGraphPositionedNode(node, sanitizeCoord(x), sanitizeCoord(y), dims.radius, dims.halfWidth, dims.halfHeight)
        }
    }

    private fun measureBlock(items: List<MaiGraphPositionedNode>): BlockBounds {
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (item in items) {
            minX = min(minX, item.x - item.halfWidth)
            maxX = max(maxX, item.x + item.halfWidth)
            minY = min(minY, item.y - item.halfHeight)
            maxY = max(maxY, item.y + item.halfHeight)
        }
        return BlockBounds(
            items = items,
            width = (maxX - minX).coerceAtLeast(1f),
            height = (maxY - minY).coerceAtLeast(1f),
            minX = minX,
            minY = minY,
        )
    }

    private data class BlockBounds(
        val items: List<MaiGraphPositionedNode>,
        val width: Float,
        val height: Float,
        val minX: Float,
        val minY: Float,
    )

    private fun computeSingleComponentForce(
        nodes: List<MaiGraphNode>,
        edges: List<MaiGraphEdge>,
        iterations: Int,
    ): List<MaiGraphPositionedNode> {
        val degreeMap = computeDegreeMap(edges)
        val orderedNodes =
            nodes.sortedWith(
                compareByDescending<MaiGraphNode> { it.category == MaiGraphNodeCategory.Focus || it.emphasized }
                    .thenByDescending { degreeMap[it.id] ?: 0f }
                    .thenByDescending { it.weight }
                    .thenBy { it.id },
            )
        val count = orderedNodes.size
        if (count == 1) {
            val single = orderedNodes.single()
            val dims = capsuleSizeFor(single, layered = false)
            return listOf(MaiGraphPositionedNode(single, 0f, 0f, dims.radius, dims.halfWidth, dims.halfHeight))
        }
        if (count == 2) {
            val d0 = capsuleSizeFor(orderedNodes[0], layered = false)
            val d1 = capsuleSizeFor(orderedNodes[1], layered = false)
            val halfSpan = max(120f, d0.halfWidth + d1.halfWidth + 56f) * 0.5f
            return listOf(
                MaiGraphPositionedNode(orderedNodes[0], -halfSpan, 0f, d0.radius, d0.halfWidth, d0.halfHeight),
                MaiGraphPositionedNode(orderedNodes[1], halfSpan, 0f, d1.radius, d1.halfWidth, d1.halfHeight),
            )
        }

        val indexById = HashMap<String, Int>(count)
        val xs = FloatArray(count)
        val ys = FloatArray(count)
        val dimsList = ArrayList<CapsuleDims>(count)
        // 为高连接度星形簇分配充裕的初始展开半径，避免邻居挤成一团。
        val maxDegree = degreeMap.values.maxOrNull() ?: 1f
        val starSpread = sqrt(maxDegree) * 95f
        val initialRing = max(210f, max(sqrt(count.toFloat()) * 118f, starSpread))

        for (i in 0 until count) {
            val node = orderedNodes[i]
            indexById[node.id] = i
            dimsList += capsuleSizeFor(node, layered = false)
            if (i == 0 && (degreeMap[node.id] ?: 0f) >= 4f) {
                xs[i] = 0f
                ys[i] = 0f
            } else {
                val angle = i * GOLDEN_ANGLE
                val radialScale = 0.28f + 0.72f * sqrt((i + 0.35f) / count.toFloat())
                xs[i] = (cos(angle) * initialRing * radialScale).toFloat()
                ys[i] = (sin(angle) * initialRing * radialScale * 0.92f).toFloat()
            }
        }

        val edgeIndices = ArrayList<IntArray>(edges.size)
        val edgeWeights = FloatArray(edges.size)
        var validEdgeCount = 0
        for (edge in edges) {
            val u = indexById[edge.sourceId] ?: continue
            val v = indexById[edge.targetId] ?: continue
            if (u != v) {
                edgeIndices += intArrayOf(u, v)
                edgeWeights[validEdgeCount] = edge.weight.coerceIn(0.6f, 3.5f)
                validEdgeCount += 1
            }
        }

        val idealDist = max(175f, sqrt((initialRing * initialRing * 2.2f) / count.toFloat()))
        val dispX = FloatArray(count)
        val dispY = FloatArray(count)
        val steps =
            if (count > 220) {
                iterations.coerceIn(18, 42)
            } else {
                iterations.coerceIn(24, 90)
            }
        var temperature = initialRing * 0.36f
        val cooling = temperature / (steps + 1)

        repeat(steps) {
            dispX.fill(0f)
            dispY.fill(0f)

            for (i in 0 until count) {
                val di = dimsList[i]
                for (j in i + 1 until count) {
                    val dj = dimsList[j]
                    var dx = xs[i] - xs[j]
                    var dy = ys[i] - ys[j]
                    var dist = hypot(dx, dy)
                    if (dist < 0.01f) {
                        dx = 0.01f * ((i - j).coerceAtLeast(1))
                        dy = 0.01f
                        dist = hypot(dx, dy)
                    }
                    val minSepX = di.halfWidth + dj.halfWidth + 34f
                    val minSepY = di.halfHeight + dj.halfHeight + 30f
                    val overlapX = minSepX - abs(dx)
                    val overlapY = minSepY - abs(dy)
                    val repulse = (idealDist * idealDist * 1.15f) / dist
                    var fx = (dx / dist) * repulse
                    var fy = (dy / dist) * repulse
                    if (overlapX > 0f && overlapY > 0f) {
                        val push = max(overlapX, overlapY) * 2.6f
                        fx += (if (dx >= 0f) 1f else -1f) * push * 0.72f
                        fy += (if (dy >= 0f) 1f else -1f) * push * 0.90f
                    }
                    dispX[i] += fx
                    dispY[i] += fy
                    dispX[j] -= fx
                    dispY[j] -= fy
                }
            }

            // 温和边引力：避免高连接度枢纽把全部邻居拉成一团。
            for (eIdx in edgeIndices.indices) {
                val pair = edgeIndices[eIdx]
                val u = pair[0]
                val v = pair[1]
                val dx = xs[u] - xs[v]
                val dy = ys[u] - ys[v]
                val dist = hypot(dx, dy).coerceAtLeast(0.01f)
                val wFactor = 0.55f + min(edgeWeights[eIdx], 2.5f) * 0.14f
                val attract = ((dist * dist) / (idealDist * 1.35f)) * wFactor
                val fx = (dx / dist) * attract
                val fy = (dy / dist) * attract
                dispX[u] -= fx
                dispY[u] -= fy
                dispX[v] += fx
                dispY[v] += fy
            }

            for (i in 0 until count) {
                dispX[i] -= xs[i] * 0.03f
                dispY[i] -= ys[i] * 0.03f
            }

            for (i in 0 until count) {
                val d = hypot(dispX[i], dispY[i])
                if (d > 0.0001f) {
                    val step = min(d, temperature)
                    xs[i] += (dispX[i] / d) * step
                    ys[i] += (dispY[i] / d) * step
                }
            }
            temperature = (temperature - cooling).coerceAtLeast(1.8f)
        }

        val meanX = xs.sum() / count
        val meanY = ys.sum() / count
        return List(count) { i ->
            val dims = dimsList[i]
            MaiGraphPositionedNode(
                node = orderedNodes[i],
                x = sanitizeCoord(xs[i] - meanX),
                y = sanitizeCoord(ys[i] - meanY),
                radius = dims.radius,
                halfWidth = dims.halfWidth,
                halfHeight = dims.halfHeight,
            )
        }
    }

    /**
     * 三层证据子图布局（竖屏紧凑多行网格分层）：
     * 上层放原文段落（Evidence），中层放具体关系三元组（Secondary），下层放实体（Focus / Primary）。
     * 每层按合适列数自动分排，避免节点数较多时拉成过长的水平长条。
     */
    private fun computeLayeredHierarchy(
        nodes: List<MaiGraphNode>,
        edges: List<MaiGraphEdge>,
    ): List<MaiGraphPositionedNode> {
        val degreeMap = computeDegreeMap(edges)
        val importanceComparator =
            compareByDescending<MaiGraphNode> { it.category == MaiGraphNodeCategory.Focus || it.emphasized }
                .thenByDescending { degreeMap[it.id] ?: 0f }
                .thenBy { it.label }

        val evidenceNodes = nodes.filter { it.category == MaiGraphNodeCategory.Evidence }.sortedWith(importanceComparator)
        val relationNodes = nodes.filter { it.category == MaiGraphNodeCategory.Secondary }.sortedWith(importanceComparator)
        val entityNodes =
            nodes
                .filter { it.category == MaiGraphNodeCategory.Primary || it.category == MaiGraphNodeCategory.Focus }
                .sortedWith(importanceComparator)

        val result = ArrayList<MaiGraphPositionedNode>(nodes.size)
        val placedIds = HashSet<String>(nodes.size)

        val layerGap = 140f

        fun placeGridLayer(
            layerNodes: List<MaiGraphNode>,
            startY: Float,
            maxCols: Int,
            cellW: Float,
            cellH: Float,
        ): Float {
            if (layerNodes.isEmpty()) return startY
            val cols = min(layerNodes.size, maxCols).coerceAtLeast(1)
            val rows = ceil(layerNodes.size.toDouble() / cols).toInt()
            layerNodes.forEachIndexed { index, node ->
                val row = index / cols
                val col = index % cols
                val rowItemCount = if (row == rows - 1) layerNodes.size - row * cols else cols
                val dims = capsuleSizeFor(node, layered = true)
                val x = (col - (rowItemCount - 1) * 0.5f) * cellW
                val y = startY + row * cellH
                result +=
                    MaiGraphPositionedNode(
                        node = node,
                        x = sanitizeCoord(x),
                        y = sanitizeCoord(y),
                        radius = dims.radius,
                        halfWidth = dims.halfWidth,
                        halfHeight = dims.halfHeight,
                    )
                placedIds += node.id
            }
            return startY + (rows - 1) * cellH + layerGap
        }

        var cursorY = 0f
        cursorY = placeGridLayer(evidenceNodes, cursorY, maxCols = 4, cellW = 242f, cellH = 92f)
        cursorY = placeGridLayer(relationNodes, cursorY, maxCols = 4, cellW = 226f, cellH = 82f)
        cursorY = placeGridLayer(entityNodes, cursorY, maxCols = 5, cellW = 192f, cellH = 78f)

        val remaining = nodes.filter { it.id !in placedIds }
        if (remaining.isNotEmpty()) {
            placeGridLayer(remaining, cursorY, maxCols = 4, cellW = 200f, cellH = 80f)
        }

        val minY = result.minOf { it.y }
        val maxY = result.maxOf { it.y }
        val midY = (minY + maxY) * 0.5f
        return result.map { item -> item.copy(y = sanitizeCoord(item.y - midY)) }
    }

    private fun computeRadialHierarchy(
        nodes: List<MaiGraphNode>,
        @Suppress("UNUSED_PARAMETER") edges: List<MaiGraphEdge>,
    ): List<MaiGraphPositionedNode> {
        val focusNodes = nodes.filter { it.category == MaiGraphNodeCategory.Focus || it.emphasized }
        val focusIds = focusNodes.mapTo(HashSet()) { it.id }
        val primaryRing = nodes.filter { it.id !in focusIds && it.category == MaiGraphNodeCategory.Primary }
        val secondaryRing = nodes.filter { it.id !in focusIds && it.category == MaiGraphNodeCategory.Secondary }
        val evidenceRing = nodes.filter { it.id !in focusIds && it.category == MaiGraphNodeCategory.Evidence }

        val result = ArrayList<MaiGraphPositionedNode>(nodes.size)
        placeRing(focusNodes, radius = if (focusNodes.size <= 1) 0f else 88f, startAngle = 0.0, into = result)
        val r1 = if (focusNodes.isEmpty()) 112f else 188f
        placeRing(secondaryRing, radius = r1, startAngle = -PI / 2.0, into = result)
        val r2 = if (secondaryRing.isEmpty()) r1 else r1 + 148f
        placeRing(primaryRing, radius = r2, startAngle = -PI / 3.0, into = result)
        val r3 = if (primaryRing.isEmpty()) r2 else r2 + 152f
        placeRing(evidenceRing, radius = r3, startAngle = -PI / 6.0, into = result)
        return result
    }

    private fun placeRing(
        items: List<MaiGraphNode>,
        radius: Float,
        startAngle: Double,
        into: MutableList<MaiGraphPositionedNode>,
    ) {
        if (items.isEmpty()) return
        if (items.size == 1 && radius <= 0.01f) {
            val single = items.single()
            val dims = capsuleSizeFor(single, layered = false)
            into += MaiGraphPositionedNode(single, 0f, 0f, dims.radius, dims.halfWidth, dims.halfHeight)
            return
        }
        val effectiveRadius = max(radius, items.size * 34f)
        val step = (2.0 * PI) / items.size.toDouble()
        items.forEachIndexed { index, node ->
            val angle = startAngle + index * step
            val dims = capsuleSizeFor(node, layered = false)
            into +=
                MaiGraphPositionedNode(
                    node = node,
                    x = sanitizeCoord((cos(angle) * effectiveRadius).toFloat()),
                    y = sanitizeCoord((sin(angle) * effectiveRadius).toFloat()),
                    radius = dims.radius,
                    halfWidth = dims.halfWidth,
                    halfHeight = dims.halfHeight,
                )
        }
    }

    private fun computeDegreeMap(edges: List<MaiGraphEdge>): Map<String, Float> {
        val map = HashMap<String, Float>()
        for (edge in edges) {
            val w = edge.weight.coerceAtLeast(1f)
            map[edge.sourceId] = (map[edge.sourceId] ?: 0f) + w
            map[edge.targetId] = (map[edge.targetId] ?: 0f) + w
        }
        return map
    }

    private data class CapsuleDims(
        val halfWidth: Float,
        val halfHeight: Float,
        val radius: Float,
    )

    private fun capsuleSizeFor(
        node: MaiGraphNode,
        layered: Boolean,
    ): CapsuleDims {
        if (layered) {
            val hw =
                when (node.category) {
                    MaiGraphNodeCategory.Evidence -> 104f
                    MaiGraphNodeCategory.Secondary -> 96f
                    MaiGraphNodeCategory.Focus -> 86f
                    MaiGraphNodeCategory.Primary -> 78f
                }
            val hh = if (node.category == MaiGraphNodeCategory.Evidence) 32f else 26f
            return CapsuleDims(halfWidth = hw, halfHeight = hh, radius = max(hw, hh))
        }
        val textUnits =
            node.label
                .take(12)
                .sumOf { ch -> if (ch.code > 127) 2L else 1L }
                .toFloat()
        val weightBonus =
            (node.weight.coerceIn(0f, 8f) * 2.2f) + if (node.emphasized || node.category == MaiGraphNodeCategory.Focus) 10f else 0f
        val hw = (30f + textUnits * 4.4f + weightBonus * 0.5f).coerceIn(38f, MAX_HALF_WIDTH)
        val hh =
            when (node.category) {
                MaiGraphNodeCategory.Focus -> 26f
                MaiGraphNodeCategory.Primary -> 21f + min(node.weight, 6f) * 0.7f
                MaiGraphNodeCategory.Secondary -> 20f
                MaiGraphNodeCategory.Evidence -> 24f
            }.coerceIn(19f, MAX_HALF_HEIGHT)
        return CapsuleDims(halfWidth = hw, halfHeight = hh, radius = (hw + hh) * 0.5f)
    }

    private fun sanitizeCoord(value: Float): Float = if (value.isFinite()) value else 0f

    private fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 0.0001f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot(px - projX, py - projY)
    }

    private const val DEFAULT_ITERATIONS: Int = 64
    private const val CELL_SIZE: Float = 180f
    private const val MAX_HALF_WIDTH: Float = 108f
    private const val MAX_HALF_HEIGHT: Float = 36f
    private const val GOLDEN_ANGLE: Double = 2.399963229728653
}

/** 二维均匀网格空间索引，用于快速视口裁剪与命中查询。 */
internal class MaiGraphSpatialIndex(
    private val cellSize: Float,
    private val buckets: Map<Long, List<MaiGraphPositionedNode>>,
) {
    fun queryRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ): List<MaiGraphPositionedNode> {
        if (buckets.isEmpty()) return emptyList()
        val rectMinX = min(left, right)
        val rectMaxX = max(left, right)
        val rectMinY = min(top, bottom)
        val rectMaxY = max(top, bottom)
        val minCx = floor(rectMinX / cellSize).toInt()
        val maxCx = floor(rectMaxX / cellSize).toInt()
        val minCy = floor(rectMinY / cellSize).toInt()
        val maxCy = floor(rectMaxY / cellSize).toInt()

        val seen = HashSet<String>()
        val result = ArrayList<MaiGraphPositionedNode>()
        for (cx in minCx..maxCx) {
            for (cy in minCy..maxCy) {
                val list = buckets[packCell(cx, cy)] ?: continue
                for (item in list) {
                    if (
                        seen.add(item.node.id) &&
                        item.x + item.halfWidth >= rectMinX &&
                        item.x - item.halfWidth <= rectMaxX &&
                        item.y + item.halfHeight >= rectMinY &&
                        item.y - item.halfHeight <= rectMaxY
                    ) {
                        result += item
                    }
                }
            }
        }
        return result
    }

    companion object {
        fun build(
            nodes: List<MaiGraphPositionedNode>,
            cellSize: Float,
        ): MaiGraphSpatialIndex {
            val map = HashMap<Long, MutableList<MaiGraphPositionedNode>>()
            for (item in nodes) {
                val minCx = floor((item.x - item.halfWidth) / cellSize).toInt()
                val maxCx = floor((item.x + item.halfWidth) / cellSize).toInt()
                val minCy = floor((item.y - item.halfHeight) / cellSize).toInt()
                val maxCy = floor((item.y + item.halfHeight) / cellSize).toInt()
                for (cx in minCx..maxCx) {
                    for (cy in minCy..maxCy) {
                        map.getOrPut(packCell(cx, cy)) { ArrayList(4) }.add(item)
                    }
                }
            }
            return MaiGraphSpatialIndex(cellSize = cellSize, buckets = map)
        }

        private fun packCell(
            cx: Int,
            cy: Int,
        ): Long = (cx.toLong() shl 32) or (cy.toLong() and 0xFFFFFFFFL)
    }
}

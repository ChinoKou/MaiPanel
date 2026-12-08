package io.github.chinokou.maipanel.core.ui.graph

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MaiGraphLayoutEngineTest {
    @Test
    fun forceDirectedLayoutIsDeterministicAndFinite() {
        val data =
            MaiGraphData(
                nodes =
                    (1..24).map { idx ->
                        MaiGraphNode(
                            id = "n-$idx",
                            label = "节点 $idx",
                            category = if (idx == 1) MaiGraphNodeCategory.Focus else MaiGraphNodeCategory.Primary,
                            weight = (idx % 4).toFloat(),
                        )
                    },
                edges =
                    (1..23).map { idx ->
                        MaiGraphEdge(
                            id = "e-$idx",
                            sourceId = "n-1",
                            targetId = "n-${idx + 1}",
                            label = "关联",
                        )
                    },
            )
        val first = MaiGraphLayoutEngine.computeLayout(data, MaiGraphLayoutMode.ForceDirected)
        val second = MaiGraphLayoutEngine.computeLayout(data, MaiGraphLayoutMode.ForceDirected)

        assertEquals(24, first.nodes.size)
        assertEquals(first.nodes.map { it.x to it.y }, second.nodes.map { it.x to it.y })
        assertTrue(first.nodes.all { it.x.isFinite() && it.y.isFinite() && it.radius > 0f })
        assertTrue(first.width > 100f && first.height > 100f)
    }

    @Test
    fun radialHierarchyPlacesFocusNearOriginAndHitTestFindsNodesAndEdges() {
        val data =
            MaiGraphData(
                nodes =
                    listOf(
                        MaiGraphNode(id = "focus", label = "焦点", category = MaiGraphNodeCategory.Focus, emphasized = true),
                        MaiGraphNode(id = "rel", label = "关系", category = MaiGraphNodeCategory.Secondary),
                        MaiGraphNode(id = "ev", label = "证据", category = MaiGraphNodeCategory.Evidence),
                    ),
                edges =
                    listOf(
                        MaiGraphEdge(id = "e1", sourceId = "focus", targetId = "rel", directed = true),
                        MaiGraphEdge(id = "e2", sourceId = "rel", targetId = "ev", directed = true),
                    ),
            )
        val layout = MaiGraphLayoutEngine.computeLayout(data, MaiGraphLayoutMode.RadialHierarchy)
        val focus = requireNotNull(layout.nodeMap["focus"])
        val rel = requireNotNull(layout.nodeMap["rel"])

        assertEquals(0f, focus.x)
        assertEquals(0f, focus.y)

        val hitNode = MaiGraphLayoutEngine.hitTest(layout, focus.x + 2f, focus.y - 2f)
        assertEquals("focus", assertIs<MaiGraphSelection.Node>(hitNode).nodeId)

        val midX = (focus.x + rel.x) * 0.5f
        val midY = (focus.y + rel.y) * 0.5f
        val hitEdge = MaiGraphLayoutEngine.hitTest(layout, midX, midY)
        assertEquals("e1", assertIs<MaiGraphSelection.Edge>(hitEdge).edgeId)

        val visible =
            MaiGraphLayoutEngine.queryVisibleNodes(
                layout = layout,
                left = -40f,
                top = -40f,
                right = 40f,
                bottom = 40f,
            )
        assertEquals(listOf("focus"), visible.map { it.node.id })
    }

    @Test
    fun layeredHierarchySeparatesEvidenceRelationsAndEntitiesIntoThreeRows() {
        val data =
            MaiGraphData(
                nodes =
                    listOf(
                        MaiGraphNode(id = "p1", label = "原文段落证据", category = MaiGraphNodeCategory.Evidence),
                        MaiGraphNode(id = "r1", label = "实体甲 关联 实体乙", category = MaiGraphNodeCategory.Secondary),
                        MaiGraphNode(id = "e1", label = "实体甲", category = MaiGraphNodeCategory.Focus, emphasized = true),
                        MaiGraphNode(id = "e2", label = "实体乙", category = MaiGraphNodeCategory.Primary),
                    ),
                edges =
                    listOf(
                        MaiGraphEdge(id = "ev1", sourceId = "p1", targetId = "r1", label = "支撑", directed = true),
                        MaiGraphEdge(id = "ev2", sourceId = "r1", targetId = "e1", label = "主体", directed = true),
                        MaiGraphEdge(id = "ev3", sourceId = "r1", targetId = "e2", label = "客体", directed = true),
                    ),
            )
        val layout = MaiGraphLayoutEngine.computeLayout(data, MaiGraphLayoutMode.LayeredHierarchy)
        val p1 = requireNotNull(layout.nodeMap["p1"])
        val r1 = requireNotNull(layout.nodeMap["r1"])
        val e1 = requireNotNull(layout.nodeMap["e1"])

        assertTrue(p1.y < r1.y && r1.y < e1.y)
        assertTrue(p1.halfWidth > 60f && e1.halfWidth > 50f)
        val hitCapsuleEdge = MaiGraphLayoutEngine.hitTest(layout, p1.x + p1.halfWidth - 4f, p1.y)
        assertEquals("p1", assertIs<MaiGraphSelection.Node>(hitCapsuleEdge).nodeId)
    }

    @Test
    fun disconnectedComponentsArePackedCompactlyNearPrimaryCluster() {
        val primaryNodes =
            (1..20).map { idx ->
                MaiGraphNode(id = "main-$idx", label = "主节点$idx")
            }
        val primaryEdges =
            (2..20).map { idx ->
                MaiGraphEdge(id = "me-$idx", sourceId = "main-1", targetId = "main-$idx", label = "关联")
            }
        val smallNodes =
            listOf(
                MaiGraphNode(id = "small-a", label = "小簇A"),
                MaiGraphNode(id = "small-b", label = "小簇B"),
            )
        val smallEdges = listOf(MaiGraphEdge(id = "se-1", sourceId = "small-a", targetId = "small-b", label = "同行"))
        val layout =
            MaiGraphLayoutEngine.computeLayout(
                data = MaiGraphData(nodes = primaryNodes + smallNodes, edges = primaryEdges + smallEdges),
                mode = MaiGraphLayoutMode.ForceDirected,
            )
        val smallA = requireNotNull(layout.nodeMap["small-a"])
        val smallB = requireNotNull(layout.nodeMap["small-b"])
        val pairDist = kotlin.math.hypot(smallA.x - smallB.x, smallA.y - smallB.y)
        assertTrue(pairDist < 360f, "同分量内两节点间距应保持紧凑，实际 $pairDist")
        assertTrue(layout.height < 2200f && layout.width < 2200f, "多分量装箱后整体画布尺寸应保持紧凑")
    }

    @Test
    fun emptyGraphProducesSafeBoundsAndNoneHitTest() {
        val layout = MaiGraphLayoutEngine.computeLayout(MaiGraphData())
        assertTrue(layout.nodes.isEmpty())
        assertEquals(MaiGraphSelection.None, MaiGraphLayoutEngine.hitTest(layout, 0f, 0f))
    }
}

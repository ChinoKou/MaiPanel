package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeCreateResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphNodeDeleteResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphNodeDetailResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphNodeRenameResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphSearchItemKind
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphSearchResponseDto
import io.github.chinokou.maipanel.core.contract.memory.kind
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 记忆图谱 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryGraphDtoTest {
    @Test
    fun graphSnapshot() {
        val graph: MemoryGraphResponseDto = decode("graph")

        assertTrue(graph.success)
        assertEquals(3, graph.nodes.size)
        assertEquals("张老师", graph.nodes.first().id)
        assertEquals("person", (graph.nodes.first().attributes["entity_type"] as JsonPrimitive).content)
        assertEquals(2, graph.edges.size)
        val edge: MemoryGraphEdgeDto = graph.edges.first()
        assertEquals("张老师", edge.source)
        assertEquals("唱歌", edge.target)
        assertEquals(2, edge.relationHashes.size)
        assertEquals(listOf("喜欢", "常常"), edge.predicates)
        assertEquals(2, edge.relationCount)
        assertEquals(3, edge.evidenceCount)
        assertEquals("喜欢 +2", edge.label)
        assertEquals(3, graph.totalNodes)
        assertEquals(2, graph.totalEdges)
    }

    @Test
    fun graphEmpty() {
        val graph: MemoryGraphResponseDto = decode("graph-empty")

        assertTrue(graph.success)
        assertTrue(graph.nodes.isEmpty())
        assertTrue(graph.edges.isEmpty())
        assertEquals(0, graph.totalNodes)
        assertEquals(0, graph.totalEdges)
    }

    @Test
    fun graphLargeKeepsTotalCount() {
        val graph: MemoryGraphResponseDto = decode("graph-large")

        assertEquals(120, graph.nodes.size)
        assertEquals(8000, graph.totalNodes)
        assertEquals(3, graph.edges.size)
        assertEquals(12000, graph.totalEdges)
        assertTrue(graph.totalNodes > graph.nodes.size, "节点被 limit 截断，总量仍保留全量")
    }

    @Test
    fun graphError() {
        val graph: MemoryGraphResponseDto = decode("graph-error")

        assertFalse(graph.success)
        assertEquals("记忆图谱内核尚未就绪", graph.message)
        assertTrue(graph.nodes.isEmpty())
    }

    @Test
    fun edgeDetailWithEvidenceSubgraph() {
        val detail: MemoryGraphEdgeDetailResponseDto = decode("edge-detail")

        assertTrue(detail.success)
        val edge: MemoryGraphEdgeDto = assertNotNull(detail.edge)
        assertEquals("喜欢 +2", edge.label)
        assertEquals(2, detail.relations.size)
        assertEquals("张老师 喜欢 唱歌", detail.relations.first().text)
        assertEquals(0.92, detail.relations.first().confidence)
        assertEquals(2, detail.relations.first().paragraphCount)
        val paragraph = detail.paragraphs.single()
        assertTrue(paragraph.content.contains("社区活动中心"), "段落正文按原样保留")
        assertTrue(paragraph.isStale, "过时段落带标记")
        assertEquals(1, paragraph.staleRelationMarks.size)
        val evidence = assertNotNull(detail.evidenceGraph)
        assertEquals(3, evidence.nodes.size)
        assertEquals(2, evidence.edges.size)
        assertEquals(listOf("张老师", "唱歌"), evidence.focusEntities)
        assertEquals("paragraph", evidence.nodes.first().type)
    }

    @Test
    fun nodeDetail() {
        val detail: MemoryGraphNodeDetailResponseDto = decode("node-detail")

        assertTrue(detail.success)
        val node = assertNotNull(detail.node)
        assertEquals("张老师", node.id)
        assertEquals("entity", node.type)
        assertEquals(4, node.appearanceCount)
        assertEquals(2, node.activeEvidenceCount)
        assertEquals(1, detail.relations.size)
        assertEquals(1, detail.paragraphs.size)
        assertEquals(listOf("张老师"), assertNotNull(detail.evidenceGraph).focusEntities)
    }

    @Test
    fun graphSearchMixedKinds() {
        val search: MemoryGraphSearchResponseDto = decode("graph-search")

        assertTrue(search.success)
        assertEquals("张", search.query)
        assertEquals(50, search.limit)
        assertEquals(2, search.count)
        assertEquals(2, search.items.size)
        val entity = search.items.first()
        assertEquals(MemoryGraphSearchItemKind.Entity, entity.kind())
        assertEquals("name", entity.matchedField)
        assertEquals(4, entity.appearanceCount)
        assertNull(entity.confidence)
        val relation = search.items.last()
        assertEquals(MemoryGraphSearchItemKind.Relation, relation.kind())
        assertEquals("张老师 喜欢 唱歌", relation.title)
        assertEquals(0.92, relation.confidence)
        assertTrue(relation.entityHash.isEmpty(), "关系命中项没有实体字段")
    }

    @Test
    fun edgeCreateIdempotentResult() {
        val created: MemoryGraphEdgeCreateResponseDto = decode("edge-create")

        assertTrue(created.success)
        assertFalse(created.created, "三元组已存在时只做更新")
        assertTrue(created.reactivated)
        assertEquals("v5_ab12cd34", assertNotNull(created.operation).operationId)
        assertEquals("graph_create_edge", assertNotNull(created.operation).action)
        assertEquals("completed", created.projection?.status)
        assertEquals(0, created.projection?.queued)
        val vector = assertNotNull(created.vectorProjection)
        assertEquals("completed", vector.status)
        assertTrue(vector.written)
        assertFalse(vector.alreadyExists)
        assertEquals(
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
            assertNotNull(created.edge).hash,
        )
    }

    @Test
    fun nodeRenameMapsRelationHashes() {
        val renamed: MemoryGraphNodeRenameResponseDto = decode("node-rename")

        assertTrue(renamed.success)
        assertTrue(renamed.renamed)
        assertEquals("张老师", renamed.oldName)
        assertEquals("张老师（语文）", renamed.newName)
        assertEquals(
            "7777777777777777777777777777777777777777777777777777777777777777",
            renamed.relationHashMap["0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"],
        )
        val vector = assertNotNull(renamed.vectorProjection)
        assertEquals("failed", vector.status)
        assertNotNull(vector.rebuild, "失败时带重建信息，权威数据已改好")
    }

    @Test
    fun nodeDeleteReceipt() {
        val deleted: MemoryGraphNodeDeleteResponseDto = decode("node-delete")

        assertTrue(deleted.success)
        assertEquals("entity", deleted.mode)
        assertEquals("del_entity_ab12", deleted.operationId)
        assertEquals(1, deleted.counts.entities)
        assertEquals(2, deleted.counts.relations)
        assertEquals(1, deleted.deletedEntityCount)
        assertTrue(deleted.deleted)
        assertEquals("张老师", deleted.node)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/graph", name))
}

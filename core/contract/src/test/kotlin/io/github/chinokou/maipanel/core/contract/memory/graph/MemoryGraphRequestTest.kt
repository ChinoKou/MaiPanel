package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryAutoSaveRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryDeleteRestoreRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryEpisodeRebuildRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryGraphEdgeCreateRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryLifecycleRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryMaintenanceTargetRequestDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorRebuildRequestDto
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 记忆域第二组请求体的编码用例（docs/ARCHITECTURE.md §2 第 6 条、§6.4 第 3 条）。 */
class MemoryGraphRequestTest {
    @Test
    fun createEdgeKeepsRequiredTripleAndOmitsDefaults() {
        val encoded: String =
            ContractJson.encodeToString(
                MemoryGraphEdgeCreateRequestDto(
                    subject = "张老师",
                    predicate = "喜欢",
                    objectName = "唱歌",
                ),
            )

        assertTrue(encoded.contains("\"subject\":\"张老师\""))
        assertTrue(encoded.contains("\"predicate\":\"喜欢\""))
        assertTrue(encoded.contains("\"object\":\"唱歌\""))
        assertFalse(encoded.contains("confidence"), "默认置信度交给服务端")
        assertFalse(encoded.contains("updated_by"))
    }

    @Test
    fun deleteRequestCarriesModeAndSelector() {
        val encoded: String =
            ContractJson.encodeToString(
                MemoryDeleteRequestDto(
                    mode = "paragraph",
                    selector = JsonPrimitive("红烧排骨"),
                    reason = "清理",
                ),
            )

        assertTrue(encoded.contains("\"mode\":\"paragraph\""))
        assertTrue(encoded.contains("\"selector\":\"红烧排骨\""), "字符串选择器按 query 处理")
        assertTrue(encoded.contains("\"reason\":\"清理\""))
        assertFalse(encoded.contains("requested_by"), "操作者标识缺省时交给服务端默认值")
    }

    @Test
    fun deleteRestorePrefersOperationId() {
        val encoded: String =
            ContractJson.encodeToString(MemoryDeleteRestoreRequestDto(operationId = "del_ab12cd34"))

        assertEquals("{\"operation_id\":\"del_ab12cd34\"}", encoded)
    }

    @Test
    fun lifecycleRequestOmitsNullStrength() {
        val encoded: String =
            ContractJson.encodeToString(MemoryLifecycleRequestDto(target = "张老师 喜欢 唱歌"))

        assertEquals("{\"target\":\"张老师 喜欢 唱歌\"}", encoded)
    }

    @Test
    fun vectorRebuildEncodesOnlyChangedFields() {
        val dryRun: String = ContractJson.encodeToString(MemoryVectorRebuildRequestDto(dryRun = true))

        assertEquals("{\"dry_run\":true}", dryRun)
        val withRelations: String =
            ContractJson.encodeToString(MemoryVectorRebuildRequestDto(includeRelations = false))

        assertEquals("{\"include_relations\":false}", withRelations)
    }

    @Test
    fun episodeRebuildEncodesSources() {
        val encoded: String =
            ContractJson.encodeToString(MemoryEpisodeRebuildRequestDto(sources = listOf("chat_summary:group_100")))

        assertEquals("{\"sources\":[\"chat_summary:group_100\"]}", encoded)
    }

    @Test
    fun maintenanceTargetOmitsNullHours() {
        val encoded: String = ContractJson.encodeToString(MemoryMaintenanceTargetRequestDto(target = "hash_ab12"))

        assertEquals("{\"target\":\"hash_ab12\"}", encoded)
    }

    @Test
    fun autoSaveEnablesSwitch() {
        assertEquals("{\"enabled\":false}", ContractJson.encodeToString(MemoryAutoSaveRequestDto(enabled = false)))
    }
}

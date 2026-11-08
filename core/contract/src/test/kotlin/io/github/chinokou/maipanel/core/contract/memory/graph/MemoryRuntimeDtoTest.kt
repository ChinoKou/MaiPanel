package io.github.chinokou.maipanel.core.contract.memory.graph

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.memory.MemoryAutoSaveResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryConfigRawResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryConfigSaveResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryConfigSchemaResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryRuntimeConfigResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemorySelfCheckResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorPoolMode
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorRebuildResponseDto
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorSpaceState
import io.github.chinokou.maipanel.core.contract.memory.MemoryVectorSpacesResponseDto
import io.github.chinokou.maipanel.core.contract.memory.configuredModeKind
import io.github.chinokou.maipanel.core.contract.memory.effectiveModeKind
import io.github.chinokou.maipanel.core.contract.memory.stateKind
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 运行时配置与运行时 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class MemoryRuntimeDtoTest {
    @Test
    fun runtimeConfigSnapshot() {
        val config: MemoryRuntimeConfigResponseDto = decode("runtime-config")

        assertTrue(config.success)
        assertEquals("hybrid", config.retrievalMode)
        assertEquals("matched", config.embeddingFingerprintStatus)
        assertTrue(config.runtimeReady)
        assertTrue(config.retrievalReady)
        assertFalse(config.degraded)
        assertEquals(true, config.capabilities["embedding"])
        assertEquals(6, config.availableChannels.size)
        assertTrue(config.unavailableChannels.isEmpty())
        val pools = assertNotNull(config.vectorPools)
        assertEquals("dual", pools.configuredMode)
        assertEquals(MemoryVectorPoolMode.Dual, pools.configuredModeKind())
        assertEquals(MemoryVectorPoolMode.Dual, pools.effectiveModeKind())
        assertEquals(1280L, assertNotNull(pools.singlePool).numVectors)
        assertEquals(1024, assertNotNull(pools.graphPool).dimension)
        assertNotNull(pools.autoMigration)
        assertEquals(960, config.paragraphVectorBackfillDone)
        assertEquals(20, config.fuzzyModifyCandidateLimit)
        val degradedSince: Double = assertNotNull(config.embeddingDegradedSince)
        val lastCheck: Double = assertNotNull(config.embeddingLastCheck)
        assertTrue(lastCheck > degradedSince, "降级起点与最近检查相隔很久，按秒原值保留")
        assertEquals(
            "openai",
            (assertNotNull(config.embeddingFingerprint)["provider"] as JsonPrimitive).content,
        )
    }

    @Test
    fun selfCheckReport() {
        val check: MemorySelfCheckResponseDto = decode("self-check")

        assertTrue(check.success)
        val report = check.report
        assertTrue(report.ok)
        assertEquals("ok", report.code)
        assertEquals(1024, report.encodedDimension)
        assertEquals(321.5, report.elapsedMs)
        assertEquals("自检样本文本", report.sampleText)
        assertEquals(1762400000.0, report.checkedAt)
    }

    @Test
    fun vectorRebuildResult() {
        val rebuild: MemoryVectorRebuildResponseDto = decode("vectors-rebuild")

        assertTrue(rebuild.success)
        assertFalse(rebuild.dryRun)
        assertEquals(960L, rebuild.counts.paragraphs)
        assertEquals(320L, rebuild.counts.relations)
        val stats = assertNotNull(rebuild.stats)
        assertEquals(960L, stats.paragraphs.done)
        assertEquals(1L, stats.relations.failed)
        assertEquals(1489L, rebuild.done)
        assertEquals(1L, rebuild.failed)
        assertEquals(1, rebuild.errors.size)
        assertEquals(84213.25, rebuild.elapsedMs)
        assertTrue(assertNotNull(rebuild.selfCheck).ok)
        assertNotNull(rebuild.migration)
        assertEquals("", rebuild.advice)
        assertNull(rebuild.message)
    }

    @Test
    fun vectorRebuildConflictIsBusinessFailure() {
        val rebuild: MemoryVectorRebuildResponseDto = decode("vectors-rebuild-conflict")

        assertFalse(rebuild.success)
        assertEquals("vector_rebuild_running", rebuild.message)
        assertEquals("已有向量重建任务正在运行", rebuild.detail)
        assertEquals(0L, rebuild.total)
    }

    @Test
    fun vectorSpacesAndStates() {
        val spaces: MemoryVectorSpacesResponseDto = decode("vectors-spaces")

        assertTrue(spaces.success)
        assertEquals(3, spaces.items.size)
        assertEquals(MemoryVectorSpaceState.Active, spaces.items.first().stateKind())
        assertEquals(MemoryVectorSpaceState.Syncing, spaces.items[1].stateKind())
        assertEquals(MemoryVectorSpaceState.Saved, spaces.items.last().stateKind())
        assertFalse(spaces.items.first().canDelete, "生效中的空间不可删")
        assertTrue(spaces.items.last().canDelete)
        assertEquals(
            960L,
            spaces.items
                .last()
                .counts.paragraph,
        )
        assertEquals(20971520L, spaces.items.last().sizeBytes)
        val newest: Double = assertNotNull(spaces.items.first().lastUsedAt)
        val oldest: Double = assertNotNull(spaces.items.last().lastUsedAt)
        assertTrue(newest > oldest, "按最近使用时间倒序")
    }

    @Test
    fun autoSaveSwitch() {
        val autoSave: MemoryAutoSaveResponseDto = decode("auto-save")

        assertTrue(autoSave.success)
        assertTrue(autoSave.autoSave)
    }

    @Test
    fun configSaveResult() {
        val saved: MemoryConfigSaveResponseDto = decode("config-save")

        assertTrue(saved.success)
        assertEquals("配置已保存", saved.message)
        assertEquals("config/bot_config.toml.bak.20261108", saved.backupPath)
        assertEquals("config/bot_config.toml", saved.configPath)
    }

    @Test
    fun configRawText() {
        val raw: MemoryConfigRawResponseDto = decode("config-raw")

        assertTrue(raw.success)
        assertTrue(raw.config.startsWith("[a_memorix]"))
        assertTrue(raw.config.contains("mode = \"hybrid\""))
        assertTrue(raw.exists)
        assertFalse(raw.usingDefault)
        assertEquals("config/bot_config.toml", raw.path)
    }

    @Test
    fun configSchema() {
        val schema: MemoryConfigSchemaResponseDto = decode("config-schema")

        assertTrue(schema.success)
        assertEquals("a_memorix", schema.schema.pluginId)
        assertEquals("A_Memorix", schema.schema.pluginInfo.name)
        assertEquals(2, schema.schema.sections.size)
        assertNotNull(schema.schema.sections["retrieval"])
        assertEquals("auto", schema.schema.layout.type)
        assertEquals(2, schema.schema.layout.tabs.size)
        assertEquals("config/bot_config.toml", schema.path)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("memory/graph", name))
}

package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CapturedConfigTest {
    @Test
    fun modelFormExposesEditableSections() {
        val schema = ContractJson.decodeFromString<ConfigSchemaResponseDto>(Fixtures.read("config", "model-schema-real")).schema
        assertTrue(schema.nested.keys.containsAll(listOf("models", "api_providers", "model_task_config")), "模型管理缺少编辑分区")
    }

    @Test
    fun renamedCopyRemainsSeparateFromActiveConfig() {
        val result = ContractJson.decodeFromString<ModelConfigVersionsDto>(Fixtures.read("config", "model-versions-real"))
        assertTrue(result.activeVersion.active)
        val copy = result.versions.single { it.label == "MaiPanel renamed" }
        assertEquals(false, copy.active)
        assertTrue(copy.id.isNotEmpty() && copy.id != result.activeVersion.id)
    }
}

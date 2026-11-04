package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模型列表响应的 fixtures 解码（契约快照 `models.md` 的 list-by-url）。 */
class ModelsDtoTest {
    @Test
    fun listByUrlDecodesModels() {
        val dto: ModelListDto = ContractJson.decodeFromString(ModelListDto.serializer(), Fixtures.read("models", "list-by-url"))

        assertTrue(dto.success)
        assertNull(dto.message)
        assertEquals(2, dto.count)
        assertEquals(2, dto.models.size)
        assertEquals("deepseek-chat", dto.models.first().id)
        assertEquals("deepseek-chat", dto.models.first().name)
        assertEquals("deepseek", dto.models.first().ownedBy)
    }

    @Test
    fun missingOptionalFieldsUseDefaults() {
        val dto: ModelListDto = ContractJson.decodeFromString(ModelListDto.serializer(), """{"success": true}""")

        assertEquals(emptyList(), dto.models)
        assertEquals(0, dto.count)
        assertNull(dto.message)
    }
}

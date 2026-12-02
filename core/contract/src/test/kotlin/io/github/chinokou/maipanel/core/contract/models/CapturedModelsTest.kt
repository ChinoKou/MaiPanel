package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CapturedModelsTest {
    @Test
    fun testModelDecodesRealToolCallAndUsage() {
        val dto = ContractJson.decodeFromString<ModelTestDto>(Fixtures.read("models", "test-model-real"))
        assertTrue(dto.success, "真实模型测试样本应为成功")
        assertTrue(dto.toolCallOk, "工具调用回报应通过验证")
        assertTrue(dto.modelName.isNotBlank(), "模型名称不能为空")
        assertTrue(dto.toolCalls.isNotEmpty(), "应包含工具调用记录")
        assertEquals("maibot_model_test_report", dto.toolCalls.first().name)
        assertTrue(dto.totalTokens > 0L, "token 汇总应大于 0")
    }
}

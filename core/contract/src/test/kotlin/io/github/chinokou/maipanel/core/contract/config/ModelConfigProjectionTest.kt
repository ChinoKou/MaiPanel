package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 模型配置的 VLM 任务只读投影（契约快照 `config.md` §3）。 */
class ModelConfigProjectionTest {
    @Test
    fun fixtureModelConfigHasNoVlmTask() {
        val dto: ModelConfigResponseDto = decode(Fixtures.read("config", "model-config"))

        assertFalse(dto.config.hasConfiguredVlmTask(), "fixture 的 model_task_config 没有 vlm 项")
    }

    @Test
    fun vlmTaskWithModelsIsConfigured() {
        val dto: ModelConfigResponseDto =
            decode(
                """{"success": true, "config": {"model_task_config": {"vlm": {"model_list": ["vlm-model"]}}}}""",
            )

        assertTrue(dto.config.hasConfiguredVlmTask())
    }

    @Test
    fun blankOrEmptyModelListIsNotConfigured() {
        val blank: ModelConfigResponseDto =
            decode("""{"success": true, "config": {"model_task_config": {"vlm": {"model_list": ["  "]}}}}""")
        assertFalse(blank.config.hasConfiguredVlmTask())

        val empty: ModelConfigResponseDto =
            decode("""{"success": true, "config": {"model_task_config": {"vlm": {"model_list": []}}}}""")
        assertFalse(empty.config.hasConfiguredVlmTask())

        val missingTask: ModelConfigResponseDto =
            decode("""{"success": true, "config": {"model_task_config": {"planner": {"model_list": ["chat"]}}}}""")
        assertFalse(missingTask.config.hasConfiguredVlmTask())
    }

    private fun decode(text: String): ModelConfigResponseDto = ContractJson.decodeFromString(ModelConfigResponseDto.serializer(), text)
}

package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 配置域响应 DTO 的 fixtures 解码（docs/ARCHITECTURE.md §11.8）。 */
class ConfigDtoTest {
    @Test
    fun botConfigKeepsWholeTree() {
        val text: String = Fixtures.read("config", "bot-config")
        val dto: BotConfigDto = ContractJson.decodeFromString(BotConfigDto.serializer(), text)

        assertTrue(dto.success)
        assertEquals(setOf("inner", "bot", "personality", "chat", "mcp"), dto.config.keys, "整棵树应原样保留")
        val bot: JsonObject = dto.config["bot"]?.jsonObject ?: error("缺少 bot 节")
        assertEquals("麦麦", bot["nickname"]?.jsonPrimitive?.content)
        val personality: JsonObject = dto.config["personality"]?.jsonObject ?: error("缺少 personality 节")
        assertEquals(1, personality["profiles"]?.jsonArray?.size, "人格快照应保留为数组")
    }

    @Test
    fun botConfigWithoutMessageDecodes() {
        val text: String = """{"success": true, "config": {"bot": {"nickname": "麦麦"}}}"""
        val dto: BotConfigDto = ContractJson.decodeFromString(BotConfigDto.serializer(), text)

        assertNull(dto.message)
        assertEquals(setOf("bot"), dto.config.keys)
    }

    @Test
    fun featureStatusProjectsMemorySwitch() {
        val enabled: BotConfigDto =
            decodeBot("""{"success": true, "config": {"a_memorix": {"plugin": {"enabled": true}}, "bot": {}}}""")
        assertEquals(FeatureSwitchState.Enabled, enabled.featureStatus.memoryEnabled)
        assertEquals(setOf("a_memorix", "bot"), enabled.config.keys, "功能结论不改变配置树")

        val disabled: BotConfigDto =
            decodeBot("""{"success": true, "config": {"a_memorix": {"plugin": {"enabled": false}}, "bot": {}}}""")
        assertEquals(FeatureSwitchState.Disabled, disabled.featureStatus.memoryEnabled)
    }

    @Test
    fun featureStatusIsUnknownWhenMissingOrNotBoolean() {
        val missing: BotConfigDto = decodeBot("""{"success": true, "config": {"bot": {}}}""")
        assertEquals(FeatureSwitchState.Unknown, missing.featureStatus.memoryEnabled)

        val wrongType: BotConfigDto =
            decodeBot("""{"success": true, "config": {"a_memorix": {"plugin": {"enabled": "yes"}}}}""")
        assertEquals(FeatureSwitchState.Unknown, wrongType.featureStatus.memoryEnabled)

        val fixture: BotConfigDto =
            ContractJson.decodeFromString(BotConfigDto.serializer(), Fixtures.read("config", "bot-config"))
        assertEquals(FeatureSwitchState.Unknown, fixture.featureStatus.memoryEnabled, "fixture 没有记忆节")
    }

    private fun decodeBot(text: String): BotConfigDto = ContractJson.decodeFromString(BotConfigDto.serializer(), text)

    @Test
    fun modelConfigDecodesProvidersAndRest() {
        val text: String = Fixtures.read("config", "model-config")
        val dto: ModelConfigResponseDto = ContractJson.decodeFromString(ModelConfigResponseDto.serializer(), text)

        assertTrue(dto.success)
        assertEquals(1, dto.config.apiProviders.size, "应解析一个提供商")
        assertEquals(
            "DeepSeek",
            dto.config.apiProviders
                .single()
                .name,
        )
        assertEquals(
            "openai",
            dto.config.apiProviders
                .single()
                .clientType,
        )
        assertTrue(
            "max_retry" in
                dto.config.apiProviders
                    .single()
                    .extras,
            "其余提供商键应放进 extras",
        )
        assertEquals(
            3,
            dto.config.rest["models"]
                ?.jsonArray
                ?.size,
            "models 应放进 rest",
        )
        assertTrue("model_task_config" in dto.config.rest)
    }

    @Test
    fun schemaResponseDecodesFieldsAndNested() {
        val text: String = Fixtures.read("config", "bot-schema")
        val dto: ConfigSchemaResponseDto = ContractJson.decodeFromString(ConfigSchemaResponseDto.serializer(), text)

        assertTrue(dto.success)
        assertEquals("Config", dto.schema.className)
        assertEquals(setOf("bot", "personality"), dto.schema.nested.keys)
        val botSchema: ConfigSchemaDto = dto.schema.nested["bot"] ?: error("缺少 bot schema")
        assertEquals("基础", botSchema.uiLabel)
        assertEquals(5, botSchema.fields.size)
        val nickname: FieldSchemaDto = botSchema.fields.single { field -> field.name == "nickname" }
        assertEquals("input", nickname.widget)
        assertEquals("麦麦", nickname.default?.jsonPrimitive?.content)
        val personalitySchema: ConfigSchemaDto = dto.schema.nested["personality"] ?: error("缺少 personality schema")
        val profiles: FieldSchemaDto = personalitySchema.fields.single { field -> field.name == "profiles" }
        assertEquals("array", profiles.type)
        assertEquals("object", profiles.items?.type)
        assertEquals("PersonalityProfile", personalitySchema.nested["profiles"]?.className)
    }
}

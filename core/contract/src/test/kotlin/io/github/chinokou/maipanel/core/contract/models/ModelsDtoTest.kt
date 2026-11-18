package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模型域响应的 fixtures 解码。 */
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
        assertNull(dto.provider)
    }

    @Test
    fun missingOptionalFieldsUseDefaults() {
        val dto: ModelListDto = ContractJson.decodeFromString(ModelListDto.serializer(), """{"success": true}""")

        assertEquals(emptyList(), dto.models)
        assertEquals(0, dto.count)
        assertTrue(dto.models.isEmpty(), "缺省模型列表为空")
        assertNull(dto.message)
    }

    @Test
    fun listEchoesProvider() {
        val dto: ModelListDto = decode("list")

        assertTrue(dto.success)
        assertEquals("DeepSeek", dto.provider)
        assertEquals(2, dto.models.size)
        assertEquals("deepseek-reasoner", dto.models.last().id)
    }

    @Test
    fun clientTypes() {
        val dto: ClientTypesDto = decode("client-types")

        assertTrue(dto.success)
        assertEquals(3, dto.count)
        val builtin: ClientTypeDto = dto.clientTypes.first()
        assertEquals("openai", builtin.clientType)
        assertEquals("", builtin.ownerPluginId)
        assertTrue(builtin.builtin)
        val pluginType: ClientTypeDto = dto.clientTypes.last()
        assertEquals("sample_plugin_client", pluginType.clientType)
        assertEquals("sample_plugin", pluginType.ownerPluginId)
        assertFalse(pluginType.builtin)
    }

    @Test
    fun clientTypesMissingFieldsUseDefaults() {
        val dto: ClientTypesDto = ContractJson.decodeFromString("""{"success":true,"client_types":[{}]}""")

        val type: ClientTypeDto = dto.clientTypes.single()
        assertEquals("", type.clientType)
        assertEquals("", type.version)
        assertFalse(type.builtin)
        assertEquals(0, dto.count)
    }

    @Test
    fun connectionTestSucceeded() {
        val dto: ConnectionTestDto = decode("test-connection")

        assertTrue(dto.networkOk)
        assertEquals(true, dto.apiKeyValid)
        assertEquals(123.45, dto.latencyMillis)
        assertNull(dto.error)
        assertEquals(200, dto.httpStatus)
        assertEquals(ApiKeyState.Valid, dto.apiKeyState())
    }

    @Test
    fun connectionTestNetworkFailed() {
        val dto: ConnectionTestDto = decode("test-connection-failed")

        assertFalse(dto.networkOk)
        assertNull(dto.apiKeyValid)
        assertNull(dto.latencyMillis)
        assertNull(dto.httpStatus)
        assertEquals("连接失败: 无法解析该地址", dto.error)
        assertEquals(ApiKeyState.Undetermined, dto.apiKeyState())
    }

    @Test
    fun apiKeyStateKeepsTriState() {
        assertEquals(ApiKeyState.Valid, ConnectionTestDto(apiKeyValid = true).apiKeyState())
        assertEquals(ApiKeyState.Invalid, ConnectionTestDto(apiKeyValid = false).apiKeyState())
        assertEquals(ApiKeyState.Undetermined, ConnectionTestDto(apiKeyValid = null).apiKeyState())
    }

    @Test
    fun testModelChat() {
        val dto: ModelTestDto = decode("test-model")

        assertTrue(dto.success)
        assertEquals("deepseek-chat", dto.modelName)
        assertTrue(dto.toolCallOk)
        assertEquals("测试完成", dto.response)
        assertFalse(dto.visualTested)
        val call: ModelTestToolCallDto = dto.toolCalls.single()
        assertEquals("maibot_model_test_report", call.name)
        assertEquals(
            "ok",
            call.arguments
                .getValue("status")
                .toString()
                .trim('"'),
        )
        assertEquals(850.12, dto.latencyMillis)
        assertEquals(150L, dto.totalTokens)
        assertEquals("chat", dto.testKind)
        assertEquals(ModelTestKind.Chat, dto.testKindValue())
        assertNull(dto.embeddingDimension)
        assertTrue(dto.embeddingPairs.isEmpty())
    }

    @Test
    fun testModelFailureDecodesDiagnostics() {
        val dto: ModelTestDto = decode("test-model-failed")

        assertFalse(dto.success)
        assertFalse(dto.toolCallOk)
        assertEquals(0L, dto.totalTokens)
        assertTrue(dto.error.orEmpty().contains("Timeout"))
    }

    @Test
    fun testModelEmbedding() {
        val dto: ModelTestDto = decode("test-model-embedding")

        assertEquals(ModelTestKind.TextEmbedding, dto.testKindValue())
        assertEquals(1024, dto.embeddingDimension)
        assertEquals(2, dto.embeddingPairs.size)
        assertEquals(0.9987, dto.embeddingPairs.first().similarity)
        assertEquals(0L, dto.promptTokens)
    }

    @Test
    fun testModelJudgedFailureStillParses() {
        val dto: ModelTestDto =
            ContractJson.decodeFromString(
                """{"success":false,"model_name":"deepseek-chat","error":"模型未按要求调用测试工具"}""",
            )

        assertFalse(dto.success)
        assertEquals("模型未按要求调用测试工具", dto.error)
        assertEquals(ModelTestKind.Chat, dto.testKindValue(), "缺省按对话测试")
    }

    @Test
    fun unknownTestKindBecomesUnknown() {
        assertEquals(ModelTestKind.Replyer, parseModelTestKind("replyer"))
        assertEquals(ModelTestKind.ImageEmbedding, parseModelTestKind("image_embedding"))
        assertEquals(ModelTestKind.Unknown, parseModelTestKind("vision"))
        assertEquals(ModelTestKind.Unknown, parseModelTestKind(null))
        assertEquals(ModelTestKind.Chat, parseModelTestKind("CHAT"))
    }

    @Test
    fun testModelRequestWritesModelName() {
        val json: String = ContractJson.encodeToString(TestModelRequestDto(modelName = "deepseek-chat"))

        assertEquals("""{"model_name":"deepseek-chat"}""", json)
    }

    @Test
    fun providerTemplateMatchesNormalizedUrlAndAllowedClientTypes() {
        val deepSeekOpenAi = ProviderTemplates.match("https://API.DEEPSEEK.COM/", "openai")
        assertNotNull(deepSeekOpenAi)
        assertEquals("deepseek", deepSeekOpenAi.id)
        assertFalse(deepSeekOpenAi.isClientTypeLocked)
        assertEquals(listOf("openai", "openai_responses"), deepSeekOpenAi.allowedClientTypes)

        val deepSeekResponses = ProviderTemplates.match("https://api.deepseek.com", "openai_responses")
        assertNotNull(deepSeekResponses)
        assertEquals("deepseek", deepSeekResponses.id)

        assertNull(ProviderTemplates.match("https://api.deepseek.com", "gemini"))

        val gemini = ProviderTemplates.byId("gemini")
        assertNotNull(gemini)
        assertTrue(gemini.isClientTypeLocked)
        assertEquals(listOf("gemini"), gemini.allowedClientTypes)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("models", name))
}

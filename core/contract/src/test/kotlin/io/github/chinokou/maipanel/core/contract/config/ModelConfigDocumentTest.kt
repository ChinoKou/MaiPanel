package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 模型配置文档的解码、编码与密钥表示（docs/ARCHITECTURE.md §11.8、R5）。 */
class ModelConfigDocumentTest {
    private val fixtureConfig: JsonObject =
        ContractJson
            .parseToJsonElement(Fixtures.read("config", "model-config"))
            .jsonObject
            .getValue("config")
            .jsonObject

    @Test
    fun fixtureRoundTripKeepsKeysAndValues() {
        val document: ModelConfigDocument =
            ContractJson
                .decodeFromString(
                    ModelConfigResponseDto.serializer(),
                    Fixtures.read("config", "model-config"),
                ).config

        val encoded: JsonObject =
            ContractJson.parseToJsonElement(ContractJson.encodeToString(ModelConfigDocument.serializer(), document)).jsonObject

        assertEquals(fixtureConfig, encoded, "编码后的键与值应与 fixture 一致")
    }

    @Test
    fun apiKeyDecodesToMaskedSecret() {
        val document: ModelConfigDocument =
            ContractJson
                .decodeFromString(
                    ModelConfigResponseDto.serializer(),
                    Fixtures.read("config", "model-config"),
                ).config
        val provider: ApiProviderEntry = document.apiProviders.single()

        assertEquals("Secret(***)", provider.apiKey?.toString(), "凭证的 toString 必须是掩码")
        assertEquals(
            "sk-deepseek-test",
            encodedProvider(provider)["api_key"]?.jsonPrimitive?.content,
            "编码时写出原值供服务端使用",
        )
    }

    @Test
    fun missingOrEmptyApiKeyDecodesToNull() {
        val noAuth: ModelConfigDocument =
            ContractJson
                .decodeFromString(
                    ModelConfigResponseDto.serializer(),
                    Fixtures.read("config", "model-config-no-auth"),
                ).config
        assertNull(noAuth.apiProviders.single().apiKey, "auth_type = none 的提供商没有密钥")

        val emptyKey: ModelConfigDocument = decodeProviders("""{"api_providers": [{"name": "x", "base_url": "y", "api_key": ""}]}""")
        assertNull(emptyKey.apiProviders.single().apiKey, "空串应解码为没有密钥")

        val noKey: ModelConfigDocument = decodeProviders("""{"api_providers": [{"name": "x", "base_url": "y"}]}""")
        assertNull(noKey.apiProviders.single().apiKey, "缺失的 api_key 应解码为没有密钥")
    }

    @Test
    fun emptyApiKeyIsOmittedWhenEncoding() {
        val document: ModelConfigDocument = decodeProviders("""{"api_providers": [{"name": "x", "base_url": "y"}]}""")
        val encoded: JsonObject =
            ContractJson.parseToJsonElement(ContractJson.encodeToString(ModelConfigDocument.serializer(), document)).jsonObject
        val provider: JsonObject =
            encoded
                .getValue("api_providers")
                .jsonArray
                .single()
                .jsonObject

        assertTrue("api_key" !in provider, "空密钥编码时应省略该键")
    }

    @Test
    fun documentWithoutProvidersDecodesToEmptyList() {
        val document: ModelConfigDocument = decodeProviders("""{"models": [], "model_task_config": {}}""")

        assertTrue(document.apiProviders.isEmpty())
        assertEquals(setOf("models", "model_task_config"), document.rest.keys)
    }

    @Test
    fun providerExtrasKeepUnknownKeys() {
        val document: ModelConfigDocument =
            decodeProviders(
                """{"api_providers": [{"name": "x", "base_url": "y", "client_type": "gemini", "auth_type": "header", "auth_header_name": "x-api-key"}]}""",
            )
        val provider: ApiProviderEntry = document.apiProviders.single()

        assertEquals("gemini", provider.clientType)
        assertEquals("header", provider.extras["auth_type"]?.jsonPrimitive?.content)
        assertEquals("x-api-key", provider.extras["auth_header_name"]?.jsonPrimitive?.content)
    }

    @Test
    fun botConfigDecodesAtContractBoundary() {
        val dto: BotConfigDto = ContractJson.decodeFromString(BotConfigDto.serializer(), Fixtures.read("config", "bot-config"))

        assertEquals(setOf("inner", "bot", "personality", "chat", "mcp"), dto.config.keys, "主配置保留整棵树")
        assertTrue(dto.config["bot"]?.jsonObject?.get("nickname") is JsonPrimitive)
    }

    @Test
    fun innerVersionReadsModelConfigVersion() {
        val document: ModelConfigDocument = modelDocumentOfFixture()

        assertEquals("1.3.19", document.innerVersion())
        assertNull(decodeProviders("""{"models": []}""").innerVersion(), "没有 inner 节时版本为 null")
        assertNull(decodeProviders("""{"inner": {"version": 3}}""").innerVersion(), "版本不是字符串时为 null")
        assertNull(decodeProviders("""{"inner": "1.3.19"}""").innerVersion(), "inner 不是对象时为 null")
    }

    @Test
    fun webSectionAndTaskAssignmentsAreExposed() {
        val document: ModelConfigDocument = modelDocumentOfFixture()

        assertEquals(setOf("search"), document.webSection()?.keys)
        assertEquals(setOf("planner", "replyer", "embedding", "utils", "a_memorix"), document.taskAssignments()?.keys)
        assertNull(decodeProviders("""{"models": []}""").webSection())
        assertNull(decodeProviders("""{"web": []}""").webSection(), "web 不是对象时为 null")
    }

    @Test
    fun modelEntriesKeepOrderAndIgnoreNonObjects() {
        val document: ModelConfigDocument = modelDocumentOfFixture()

        assertEquals(
            listOf("deepseek-chat", "deepseek-reasoner", "text-embedding-3-small"),
            document.modelEntries().map { entry -> entry["model_identifier"]?.jsonPrimitive?.content },
        )
        val mixed: ModelConfigDocument =
            decodeProviders("""{"models": ["deepseek-chat", {"model_identifier": "local-llm"}, 3]}""")
        assertEquals(1, mixed.modelEntries().size, "数组中非对象的项被忽略")
        assertEquals(
            "local-llm",
            mixed
                .modelEntries()
                .single()["model_identifier"]
                ?.jsonPrimitive
                ?.content,
        )
        assertTrue(decodeProviders("""{"models": {}}""").modelEntries().isEmpty(), "models 不是数组时为空列表")
    }

    @Test
    fun providerNamesKeepConfigurationOrder() {
        val document: ModelConfigDocument =
            decodeProviders(
                """{"api_providers": [{"name": "DeepSeek", "base_url": "https://api.deepseek.com"},
                {"name": "本地推理", "base_url": "http://127.0.0.1:11434/v1"}]}""",
            )

        assertEquals(listOf("DeepSeek", "本地推理"), document.providerNames())
    }

    private fun modelDocumentOfFixture(): ModelConfigDocument = decodeProviders(fixtureConfig.toString())

    private fun decodeProviders(text: String): ModelConfigDocument = ContractJson.decodeFromString(ModelConfigDocument.serializer(), text)

    private fun encodedProvider(provider: ApiProviderEntry): JsonObject {
        val document: ModelConfigDocument = ModelConfigDocument(apiProviders = listOf(provider), rest = JsonObject(emptyMap()))
        val encoded: JsonObject =
            ContractJson.parseToJsonElement(ContractJson.encodeToString(ModelConfigDocument.serializer(), document)).jsonObject
        return encoded
            .getValue("api_providers")
            .jsonArray
            .single()
            .jsonObject
    }
}

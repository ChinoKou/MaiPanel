package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 联网服务节（`web`）的类型化读写（docs/ARCHITECTURE.md §11.8）。 */
class WebConfigDtoTest {
    @Test
    fun parsesFixtureAndKeepsUnknownKeys() {
        val dto: ModelConfigResponseDto =
            ContractJson.decodeFromString(ModelConfigResponseDto.serializer(), Fixtures.read("config", "model-config-full"))
        val web: WebConfigDto = dto.config.webConfig() ?: error("缺少 web 节")

        assertEquals(4000, web.previewChars)
        val service: WebServiceConfig = web.services.getValue("search-main")
        assertEquals("tavily", service.adapter)
        assertEquals("https://api.tavily.com", service.baseUrl)
        assertEquals(60.0, service.timeoutSeconds)
        assertEquals(Secret.of("placeholder-web-key"), service.apiKey)
    }

    @Test
    fun missingOrMalformedFieldsUseDefaultsAndUnknownsAreKept() {
        val web: WebConfigDto =
            WebConfigParser.parse(
                JsonObject(
                    mapOf(
                        "preview_chars" to JsonPrimitive("not-a-number"),
                        "future" to JsonPrimitive("保留"),
                        "services" to
                            JsonObject(
                                mapOf(
                                    "s" to JsonObject(mapOf("adapter" to JsonPrimitive("exa"), "custom" to JsonPrimitive("keep"))),
                                ),
                            ),
                    ),
                ),
            )

        assertEquals(DEFAULT_WEB_PREVIEW_CHARS, web.previewChars)
        assertEquals("保留", web.unknown["future"]?.jsonPrimitive?.content)
        val service: WebServiceConfig = web.services.getValue("s")
        assertEquals("exa", service.adapter)
        assertEquals(DEFAULT_WEB_TIMEOUT_SECONDS, service.timeoutSeconds)
        assertEquals("keep", service.unknown["custom"]?.jsonPrimitive?.content)
    }

    @Test
    fun missingServicesIsEmptyAndEncodingOmitsMissingSecret() {
        val web: WebConfigDto = WebConfigParser.parse(JsonObject(mapOf("preview_chars" to JsonPrimitive(800))))
        assertTrue(web.services.isEmpty())
        assertEquals(800, web.previewChars)

        val encoded: JsonObject = web.encode()
        assertEquals(800, encoded["preview_chars"]?.jsonPrimitive?.content?.toInt())
        assertEquals(JsonObject(emptyMap()), encoded["services"]?.jsonObject)
    }

    @Test
    fun typedSecretIsNotWrittenWhenNull() {
        val web: WebConfigDto =
            WebConfigDto(
                previewChars = 1000,
                services = mapOf("s" to WebServiceConfig(adapter = "tavily", apiKey = null)),
            )

        val encoded: JsonObject = web.encode()
        val service: JsonObject = encoded["services"]?.jsonObject?.get("s")?.jsonObject ?: error("缺少服务")
        assertTrue("api_key" !in service, "没有密钥时不写 api_key 键")
        assertEquals("basic", service["search_depth"]?.jsonPrimitive?.content)
    }

    @Test
    fun documentWritesReplaceWholeWebSection() {
        val document: ModelConfigDocument =
            ModelConfigDocument(
                apiProviders = emptyList(),
                rest =
                    JsonObject(
                        mapOf(
                            "web" to JsonObject(mapOf("preview_chars" to JsonPrimitive(4000))),
                            "models" to JsonPrimitive("keep"),
                        ),
                    ),
            )
        val web: WebConfigDto = (document.webConfig() ?: WebConfigDto()).copy(previewChars = 2000)
        val updated: ModelConfigDocument = document.withWebConfig(web)

        assertEquals(2000, updated.webConfig()?.previewChars)
        assertEquals(JsonPrimitive("keep"), updated.rest["models"], "其余节保持不变")
        assertNull(updated.webConfig()?.services?.get("missing"))
    }
}

package io.github.chinokou.maipanel.feature.apps.botsettings.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.config.BotConfigDto
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 麦麦设置的领域入口（docs/ARCHITECTURE.md §7.1）。 */
@OptIn(ExperimentalCoroutinesApi::class) // TestScope 与协程调度器是协程库的实验 API。
class ConfigRepositoryTest {
    @Test
    fun readsWholeTreeAndSchema() =
        repositoryTest { environment, repository ->
            environment.routeBotSchema(body = Fixtures.read("config", "bot-schema-real"))
            environment.routeBotConfig(body = Fixtures.read("config", "bot-config-full"))

            val schema: ConfigSchemaDto = assertIs<ApiResult.Success<ConfigSchemaDto>>(repository.botSchema()).value
            val config: BotConfigDto = assertIs<ApiResult.Success<BotConfigDto>>(repository.botConfig()).value

            assertTrue("expression" in schema.nested)
            assertEquals(
                setOf("inner", "bot", "personality", "chat", "expression", "jargon", "a_memorix", "debug", "mcp"),
                config.config.keys,
            )
            assertEquals(
                "麦麦",
                config.config["bot"]
                    ?.jsonObject
                    ?.get("nickname")
                    ?.jsonPrimitive
                    ?.content,
            )
        }

    @Test
    fun writesRawAndSection() =
        repositoryTest { environment, repository ->
            environment.routeBotRawSave()
            environment.routeBotSection(section = "bot", body = Fixtures.read("config", "section-saved"))

            assertIs<ApiResult.Success<Unit>>(repository.saveBotRaw("[bot]\nnickname = \"麦子\""))
            assertIs<ApiResult.Success<Unit>>(
                repository.updateBotSection("bot", JsonObject(mapOf("nickname" to JsonPrimitive("麦子")))),
            )

            val posts: List<String> =
                environment.requests().filter { request -> request.method == "POST" }.map { request -> request.url.encodedPath }
            assertEquals(listOf("/api/webui/config/bot/raw", "/api/webui/config/bot/section/bot"), posts)
        }

    @Test
    fun failurePropagates() =
        repositoryTest { environment, repository ->
            environment.server.on("GET", "/api/webui/config/bot") { FakeResponse(status = 500, body = """{"detail": "读取失败"}""") }

            val result: ApiResult<BotConfigDto> = repository.botConfig()

            assertIs<ApiError.Http>(assertIs<ApiResult.Failure>(result).error)
        }

    private fun repositoryTest(block: suspend (TestSessionEnvironment, ConfigRepository) -> Unit) =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                environment.routeHandshake()
                environment.seedProfile()
                environment.controller.connect()
                block(environment, ConfigRepository(environment.controller))
            } finally {
                environment.close()
            }
        }
}

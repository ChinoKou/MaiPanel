package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MemoryRuntimeRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: MemoryRuntimeRepository

    @Before
    fun setUp() {
        runBlocking {
            environment = TestSessionEnvironment()
            repository = MemoryRuntimeRepository(sessionController = environment.controller)
            environment.routeHandshake()
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }
        }
    }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun evaluatesAllSevenHealthLevelsByPriority() {
        assertEquals(
            MemoryHealthLevel.Disabled,
            computeMemoryHealthLevel(false, true, true, true, true, true, true, true),
        )
        assertEquals(
            MemoryHealthLevel.Unavailable,
            computeMemoryHealthLevel(true, false, true, true, true, true, true, true),
        )
        assertEquals(
            MemoryHealthLevel.RebuildRequired,
            computeMemoryHealthLevel(true, true, true, true, true, true, true, true),
        )
        assertEquals(
            MemoryHealthLevel.Migrating,
            computeMemoryHealthLevel(true, true, true, false, true, true, true, true),
        )
        assertEquals(
            MemoryHealthLevel.Recovering,
            computeMemoryHealthLevel(true, true, true, false, false, true, true, true),
        )
        assertEquals(
            MemoryHealthLevel.Degraded,
            computeMemoryHealthLevel(true, true, false, false, false, false, false, false),
        )
        assertEquals(
            MemoryHealthLevel.Ready,
            computeMemoryHealthLevel(true, true, true, false, false, false, false, false),
        )
    }

    @Test
    fun managesRuntimeConfigSelfCheckVectorsAndPluginConfigEditor(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/runtime/config") {
                FakeResponse(
                    body =
                        """{"success":true,"memory_enabled":true,"runtime_ready":true,"retrieval_ready":true,""" +
                            """"vector_rebuild_required":true,"retrieval_mode":"hybrid",""" +
                            """"embedding_dimension":1024,"stored_vector_dimension":768,""" +
                            """"auto_save":true,"data_dir":"/data/memory",""" +
                            """"available_channels":["paragraph","graph"],"unavailable_channels":["image"]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/runtime/self-check") {
                FakeResponse(
                    body =
                        """{"success":true,"report":{"ok":true,"code":"ok","message":"embedding 正常",""" +
                            """"configured_dimension":1024,"encoded_dimension":1024,""" +
                            """"vector_store_dimension":1024,"elapsed_ms":18.5}}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/runtime/vectors/spaces") {
                FakeResponse(
                    body =
                        """{"success":true,"items":[{"space_id":"sp_1","state":"active","can_delete":false,""" +
                            """"vector_count":500,"size_bytes":8192,""" +
                            """"embedding_fingerprint":{"model":"bge-m3","provider":"openai","dimension":1024}}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/runtime/vectors/rebuild") {
                FakeResponse(
                    body =
                        """{"success":true,"dry_run":true,"counts":{"paragraphs":20,"entities":10,"relations":5},""" +
                            """"total":35,"done":0,"failed":0}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/config") {
                FakeResponse(body = """{"success":true,"path":"/cfg/memory.toml","config":{"enabled":true}}""")
            }
            environment.server.on("GET", "/api/webui/memory/config/raw") {
                FakeResponse(body = """{"success":true,"path":"/cfg/memory.toml","config":"enabled = true\n","using_default":false}""")
            }
            environment.server.on("GET", "/api/webui/memory/config/schema") {
                FakeResponse(
                    body =
                        """{"success":true,"schema":{"plugin_info":{"name":"A_Memorix","version":"2.0"},""" +
                            """"sections":{"retrieval":{},"storage":{}}}}""",
                )
            }
            environment.server.on("PUT", "/api/webui/memory/config") {
                FakeResponse(body = """{"success":true,"message":"配置已热重载","config_path":"/cfg/memory.toml"}""")
            }
            environment.server.on("PUT", "/api/webui/memory/config/raw") {
                FakeResponse(body = """{"success":true,"message":"原始 TOML 已保存","config_path":"/cfg/memory.toml"}""")
            }

            val overview = assertIs<ApiResult.Success<MemoryRuntimeOverview>>(repository.runtimeConfig()).value
            assertEquals(MemoryHealthLevel.RebuildRequired, overview.healthLevel)
            assertEquals(1024, overview.embeddingDimension)
            assertEquals(listOf("paragraph", "graph"), overview.availableChannels)

            val report = assertIs<ApiResult.Success<MemorySelfCheckReport>>(repository.selfCheck()).value
            assertTrue(report.ok)
            assertEquals(1024, report.encodedDimension)

            val spaces = assertIs<ApiResult.Success<List<MemoryVectorSpaceItem>>>(repository.vectorSpaces()).value
            assertEquals(1, spaces.size)
            assertEquals("bge-m3", spaces.first().model)

            val dryRun = assertIs<ApiResult.Success<MemoryVectorRebuildSummary>>(repository.rebuildVectors(dryRun = true)).value
            assertTrue(dryRun.dryRun)
            assertEquals(35L, dryRun.total)

            val bundle = assertIs<ApiResult.Success<MemoryPluginConfigBundle>>(repository.loadPluginConfigBundle()).value
            assertEquals("A_Memorix", bundle.pluginName)
            assertEquals(2, bundle.schemaSectionNames.size)

            val badJson = assertIs<ApiResult.Failure>(repository.updateMemoryConfigJson("not json"))
            assertIs<ApiError.Contract>(badJson.error)

            val okJson = assertIs<ApiResult.Success<String>>(repository.updateMemoryConfigJson("""{"enabled":true}""")).value
            assertEquals("配置已热重载", okJson)

            val okToml = assertIs<ApiResult.Success<String>>(repository.updateMemoryConfigRaw("enabled = true\n")).value
            assertEquals("原始 TOML 已保存", okToml)
        }

    @Test
    fun replaysCapturedRuntimeConfigRealFixture() {
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/runtime/config") {
                FakeResponse(body = Fixtures.read("memory", "runtime-config-real"))
            }
            environment.server.on("GET", "/api/webui/memory/runtime/vectors/spaces") {
                FakeResponse(body = Fixtures.read("memory", "vector-spaces-real"))
            }

            assertIs<ApiResult.Success<MemoryRuntimeOverview>>(repository.runtimeConfig())
            assertIs<ApiResult.Success<List<MemoryVectorSpaceItem>>>(repository.vectorSpaces())
        }
    }
}

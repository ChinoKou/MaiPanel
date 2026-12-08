package io.github.chinokou.maipanel.feature.apps.learning.domain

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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ExpressionRepositoryTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: ExpressionRepository

    @Before
    fun setUp() =
        runBlocking {
            environment = TestSessionEnvironment()
            repository = ExpressionRepository(sessionController = environment.controller)
            environment.routeHandshake()
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }
            Unit
        }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun loadsListStatsReviewClustersVectorSpacesAndLegacyPreviewByFile() =
        runBlocking {
            environment.server.on("GET", "/api/webui/expression/list") {
                FakeResponse(
                    body =
                        """{"success":true,"total":2,"page":1,"page_size":20,"data":[""" +
                            """{"id":10,"situation":"被夸奖时","style":"开心谦虚地回应","last_active_time":1730000000.0,""" +
                            """"chat_id":"qq_g1","chat_name":"测试群","checked":true,"modified_by":"user"},""" +
                            """{"id":11,"situation":"打招呼","style":"元气问候","last_active_time":0.0,""" +
                            """"chat_id":"","checked":false,"modified_by":"ai"}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/expression/review/stats") {
                FakeResponse(body = """{"total":10,"unchecked":3,"passed":7,"ai_checked":4,"user_checked":3}""")
            }
            environment.server.on("GET", "/api/webui/expression/clusters") {
                FakeResponse(
                    body =
                        """{"success":true,"index_exists":true,"sample_count":12,"embedding_model":"bge-m3",""" +
                            """"clusters":[{"embedding_profile_marker":"p1","cluster_id":1,"size":2,"members":[""" +
                            """{"id":10,"situation":"被夸奖时","style":"开心谦虚","count":5,"checked":true}]}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/expression/runtime/vectors/spaces") {
                FakeResponse(
                    body =
                        """{"success":true,"state":"ready","target_space_id":"s1","items":[""" +
                            """{"space_id":"s1","embedding_fingerprint":{"model":"bge-m3","provider":"openai","dimension":1024},""" +
                            """"state":"active","can_delete":false,"vector_count":120,"counts":{"expression":120},"size_bytes":4096},""" +
                            """{"space_id":"s2","embedding_fingerprint":{"model":"old-emb","dimension":512},""" +
                            """"state":"saved","can_delete":true,"vector_count":20,"counts":{"expression":20},"size_bytes":1024}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/expression/legacy-import/preview-file") {
                FakeResponse(
                    body =
                        """{"success":true,"db_path":"/tmp/upload.db","total_count":5,"matched_count":3,"unmatched_count":2,""" +
                            """"groups":[{"old_chat_id":"old_1","expression_count":3,"platform":"qq","chat_type":"group",""" +
                            """"matched":true,"matched_session_id":"qq_g1","matched_chat_name":"测试群","matched_sessions":[""" +
                            """{"session_id":"qq_g1","chat_name":"测试群"}]}]}""",
                )
            }

            val pageRes =
                repository.loadList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    chatId = null,
                    chatIds = null,
                    reviewFilter = ExpressionReviewFilter.All,
                    sortBy = ExpressionSortBy.Time,
                    includeLegacy = true,
                )
            val page = assertIs<ApiResult.Success<ExpressionPageResult>>(pageRes).value
            assertEquals(2, page.items.size)
            assertEquals(ExpressionModifierKind.User, page.items[0].modifier)
            assertTrue(page.items[1].isGlobal)

            val reviewStats = assertIs<ApiResult.Success<ExpressionReviewStatsSummary>>(repository.loadReviewStats()).value
            assertEquals(3, reviewStats.unchecked)

            val clusters = assertIs<ApiResult.Success<ExpressionClustersSnapshot>>(repository.loadClusters()).value
            assertTrue(clusters.indexExists)
            assertEquals(1, clusters.clusters.size)

            val spaces = assertIs<ApiResult.Success<ExpressionVectorSpacesSnapshot>>(repository.loadVectorSpaces()).value
            assertEquals(2, spaces.items.size)
            assertEquals("bge-m3", spaces.items[0].model)
            assertEquals(1024, spaces.items[0].dimension)
            assertTrue(spaces.items[1].canDelete)

            val dummyDb = tempFolder.newFile("legacy.db")
            dummyDb.writeBytes(byteArrayOf(1, 2, 3, 4))
            val previewRes = repository.previewLegacyImportByFile(dummyDb, "legacy.db")
            val preview = assertIs<ApiResult.Success<LegacyExpressionPreview>>(previewRes).value
            assertEquals("/tmp/upload.db", preview.dbPath)
            assertEquals(5, preview.totalCount)
            assertEquals(1, preview.groups.size)
        }

    @Test
    fun parsesExportImportJsonAndMapsBusinessAndValidationFailures(): Unit =
        runBlocking {
            environment.server.on("POST", "/api/webui/expression/export") {
                FakeResponse(
                    body =
                        """{"success":true,"version":1,"type":"expression","source_chat_name":"开发群","count":1,""" +
                            """"expressions":[{"situation":"写完需求","style":"长舒一口气","content_list":"[\"搞定了\"]","count":2,"checked":true}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/expression/") {
                FakeResponse(status = 422, body = """{"detail":[{"loc":["body","situation"],"msg":"field required","type":"missing"}]}""")
            }
            environment.server.on("DELETE", "/api/webui/expression/runtime/vectors/spaces/s1") {
                FakeResponse(body = """{"success":false,"message":"正在使用中，无法删除"}""")
            }

            val exported =
                assertIs<ApiResult.Success<ExpressionExportDocument>>(
                    repository.exportExpressions(chatId = "qq_g1", chatIds = null, ids = null),
                ).value
            assertEquals(1, exported.count)
            val parsed = repository.parseImportJson(exported.jsonContent)
            assertNotNull(parsed)
            assertEquals(1, parsed.size)
            assertEquals(listOf("搞定了"), parsed.first().contentList)

            val validationFailure =
                assertIs<ApiResult.Failure>(
                    repository.createExpression(situation = "", style = "a", chatId = null, isGlobal = true),
                )
            assertIs<ApiError.Validation>(validationFailure.error)

            val businessFailure = assertIs<ApiResult.Failure>(repository.deleteVectorSpace("s1"))
            assertIs<ApiError.Business>(businessFailure.error)
        }

    @Test
    fun replaysCapturedExpressionRealFixtures() {
        runBlocking {
            environment.server.on("GET", "/api/webui/expression/list") {
                FakeResponse(body = Fixtures.read("corpus", "expression-list-real"))
            }
            environment.server.on("GET", "/api/webui/expression/stats/summary") {
                FakeResponse(body = Fixtures.read("corpus", "expression-stats-real"))
            }
            environment.server.on("GET", "/api/webui/expression/review/stats") {
                FakeResponse(body = Fixtures.read("corpus", "expression-review-stats-real"))
            }
            environment.server.on("GET", "/api/webui/expression/clusters") {
                FakeResponse(body = Fixtures.read("corpus", "expression-clusters-real"))
            }
            environment.server.on("GET", "/api/webui/expression/runtime/vectors/spaces") {
                FakeResponse(body = Fixtures.read("corpus", "expression-vector-spaces-real"))
            }

            assertIs<ApiResult.Success<ExpressionPageResult>>(
                repository.loadList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    chatId = null,
                    chatIds = null,
                    reviewFilter = ExpressionReviewFilter.All,
                    sortBy = ExpressionSortBy.Time,
                    includeLegacy = false,
                ),
            )
            assertIs<ApiResult.Success<ExpressionStatsSummary>>(repository.loadStats(includeLegacy = false))
            assertIs<ApiResult.Success<ExpressionReviewStatsSummary>>(repository.loadReviewStats())
            assertIs<ApiResult.Success<ExpressionClustersSnapshot>>(repository.loadClusters())
            assertIs<ApiResult.Success<ExpressionVectorSpacesSnapshot>>(repository.loadVectorSpaces())
        }
    }
}

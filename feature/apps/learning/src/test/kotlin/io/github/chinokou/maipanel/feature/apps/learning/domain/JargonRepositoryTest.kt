package io.github.chinokou.maipanel.feature.apps.learning.domain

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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class JargonRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: JargonRepository

    @Before
    fun setUp() =
        runBlocking {
            environment = TestSessionEnvironment()
            repository = JargonRepository(sessionController = environment.controller)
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
    fun loadsListBatchSetsStatusExportsAndImportsJargons() =
        runBlocking {
            environment.server.on("GET", "/api/webui/jargon/list") {
                FakeResponse(
                    body =
                        """{"success":true,"total":1,"page":1,"page_size":20,"data":[""" +
                            """{"id":5,"content":"yyds","meaning":"永远的神","session_ids":["qq_g1","qq_g2"],""" +
                            """"chat_names":["群A","群B"],"count":12,"is_jargon":true,"is_complete":true,""" +
                            """"is_global":false,"created_by":"MANUAL","updated_timestamp":"2026-12-01 12:00:00"}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/jargon/batch/set-jargon") {
                FakeResponse(body = """{"success":true,"message":"已更新 2 条"}""")
            }
            environment.server.on("POST", "/api/webui/jargon/export") {
                FakeResponse(
                    body =
                        """{"success":true,"version":1,"type":"jargon","include_chat_info":true,"count":1,""" +
                            """"jargons":[{"content":"yyds","meaning":"永远的神","count":12,""" +
                            """"is_jargon":true,"is_complete":true,"created_by":"MANUAL"}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/jargon/import") {
                FakeResponse(body = """{"success":true,"imported_count":1,"skipped_count":0,"failed_count":0}""")
            }

            val page =
                assertIs<ApiResult.Success<JargonPageResult>>(
                    repository.loadList(
                        page = 1,
                        pageSize = 20,
                        search = null,
                        sessionId = "qq_g1",
                        sessionIds = null,
                        statusFilter = JargonStatusFilter.ConfirmedJargon,
                        completeFilter = JargonCompleteFilter.Complete,
                        isGlobal = true,
                        sortBy = JargonSortBy.Time,
                    ),
                ).value
            assertEquals(1, page.items.size)
            assertEquals(JargonCreatorKind.Manual, page.items.first().creator)
            // 仅全局筛选自动忽略 session_id，且与状态/推断进度正交叠加
            val listReq = environment.server.requests().last { it.url.encodedPath == "/api/webui/jargon/list" }
            assertEquals(null, listReq.url.queryParameter("session_id"))
            assertEquals("true", listReq.url.queryParameter("is_global"))
            assertEquals("confirmed_jargon", listReq.url.queryParameter("jargon_status"))
            assertEquals("true", listReq.url.queryParameter("is_complete"))

            val setRes = assertIs<ApiResult.Success<String>>(repository.batchSetJargon(listOf(5L, 6L), true)).value
            assertTrue(setRes.contains("2"))

            val exported =
                assertIs<ApiResult.Success<JargonExportDocument>>(
                    repository.exportJargons(ids = listOf(5L), sessionIds = null, includeChatInfo = true),
                ).value
            val parsed = repository.parseImportJson(exported.jsonContent)
            assertNotNull(parsed)
            assertEquals("yyds", parsed.first().content)

            val importRes =
                assertIs<ApiResult.Success<JargonImportOutcome>>(
                    repository.importJargons(
                        targetSessionIds = listOf("qq_g1"),
                        isGlobal = false,
                        items = parsed,
                        conflictMode = JargonConflictMode.Overwrite,
                    ),
                ).value
            assertEquals(1, importRes.importedCount)
        }

    @Test
    fun replaysCapturedJargonRealFixtures() {
        runBlocking {
            environment.server.on("GET", "/api/webui/jargon/list") {
                FakeResponse(body = Fixtures.read("corpus", "jargon-list-real"))
            }
            environment.server.on("GET", "/api/webui/jargon/stats/summary") {
                FakeResponse(body = Fixtures.read("corpus", "jargon-stats-real"))
            }

            assertIs<ApiResult.Success<JargonPageResult>>(
                repository.loadList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    sessionId = null,
                    sessionIds = null,
                    statusFilter = JargonStatusFilter.All,
                    completeFilter = JargonCompleteFilter.All,
                    isGlobal = null,
                    sortBy = JargonSortBy.Time,
                ),
            )
            assertIs<ApiResult.Success<JargonStatsSummary>>(repository.loadStats())
        }
    }
}

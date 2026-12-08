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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MemoryRecordsRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: MemoryRecordsRepository

    @Before
    fun setUp() {
        runBlocking {
            environment = TestSessionEnvironment()
            repository = MemoryRecordsRepository(sessionController = environment.controller)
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
    fun searchesRecordsAggregatesQueriesAndLoadsFactRecordDetail(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/records/search") {
                FakeResponse(
                    body =
                        """{"success":true,"query":"咖啡","include_inactive":true,"count":2,""" +
                            """"counts":{"paragraph":1,"entity":0,"relation":0,"fact":1,"episode":0},""" +
                            """"items":[{"type":"paragraph","id":"p1","title":"下午茶","summary":"小明爱喝拿铁",""" +
                            """"source":"chat:g1","status":"active"},""" +
                            """{"type":"fact","id":"f1","title":"饮品偏好","summary":"小明喜欢拿铁","source":"person:u1","status":"active"}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/query/aggregate") {
                FakeResponse(
                    body =
                        """{"success":true,"summary":"小明喜欢拿铁咖啡","filtered":true,""" +
                            """"hits":[{"content":"小明常点冰拿铁","score":0.92,"type":"paragraph",""" +
                            """"source":"chat:g1","hash":"h1","title":"聊天记录"}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/records/fact/f1") {
                FakeResponse(
                    body =
                        """{"success":true,"record":{"type":"fact","id":"f1","title":"饮品偏好","summary":"喜欢拿铁","status":"active"},""" +
                            """"related":{"paragraphs":[{"type":"paragraph","id":"p1","title":"段1"},""" +
                            """{"type":"paragraph","id":"p1","title":"段1重复"}],""" +
                            """"entities":[],"relations":[],"facts":[],"episodes":[],"profiles":[]},""" +
                            """"projection":{"graph_pending_count":1,"graph_jobs":[""" +
                            """{"relation_hash":"rh1","desired_active":1,"status":"pending","attempt_count":1}]},""" +
                            """"available_actions":["edit","retract"]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/facts/f1") {
                FakeResponse(
                    body =
                        """{"success":true,"claim":{"claim_id":"f1","scope_type":"person","scope_id":"u1","fact_key":"drink_pref",""" +
                            """"value_text":"拿铁","polarity":"affirm","cardinality":"single",""" +
                            """"stability":"stable","profile_section":"preferences",""" +
                            """"authority":"user_explicit","status":"active","confidence":0.95}}""",
                )
            }

            val search =
                assertIs<ApiResult.Success<MemoryRecordSearchResult>>(
                    repository.searchRecords(
                        query = " 咖啡 ",
                        types = setOf(MemoryRecordKind.Paragraph, MemoryRecordKind.Fact),
                        limit = 20,
                        includeInactive = true,
                    ),
                ).value
            assertEquals(2, search.items.size)
            assertEquals(1, search.counts.fact)
            val recordsReq = environment.server.requests().last { it.url.encodedPath == "/api/webui/memory/records/search" }
            assertEquals("咖啡", recordsReq.url.queryParameter("query"))
            assertEquals("true", recordsReq.url.queryParameter("include_inactive"))

            val agg =
                assertIs<ApiResult.Success<MemoryAggregateResult>>(
                    repository.aggregateQuery(query = "拿铁", limit = 10, chatId = "g1"),
                ).value
            assertTrue(agg.filtered)
            assertEquals(1, agg.hits.size)

            val detail =
                assertIs<ApiResult.Success<MemoryRecordDetail>>(
                    repository.recordDetail(recordType = "fact", recordId = "f1"),
                ).value
            assertEquals(1, detail.relatedParagraphs.size)
            assertNotNull(detail.factClaim)
            assertEquals("drink_pref", detail.factClaim.factKey)
            assertEquals(1, detail.graphPendingCount)
            assertTrue("retract" in detail.availableActions)
        }

    @Test
    fun managesFactLifecycleSourcesAndSurfacesValidationError(): Unit =
        runBlocking {
            environment.server.on("POST", "/api/webui/memory/facts") {
                FakeResponse(
                    body =
                        """{"success":true,"refresh_queued":true,"claim":{"claim_id":"f2","scope_type":"person","scope_id":"u1",""" +
                            """"fact_key":"city","value_text":"上海","status":"active","confidence":0.9}}""",
                )
            }
            environment.server.on("PATCH", "/api/webui/memory/facts/f2") {
                FakeResponse(
                    body =
                        """{"success":true,"replaced":true,"previous_claim_id":"f2","refresh_queued":true,""" +
                            """"claim":{"claim_id":"f3","scope_type":"person","scope_id":"u1",""" +
                            """"fact_key":"city","value_text":"杭州","status":"active"}}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/facts/f3/retract") {
                FakeResponse(body = """{"success":true,"refresh_queued":true,"claim":{"claim_id":"f3","status":"retracted"}}""")
            }
            environment.server.on("POST", "/api/webui/memory/facts/f3/restore") {
                FakeResponse(body = """{"success":true,"refresh_queued":true,"claim":{"claim_id":"f3","status":"active"}}""")
            }
            environment.server.on("GET", "/api/webui/memory/sources") {
                FakeResponse(
                    body =
                        """{"success":true,"items":[{"source":"chat:g1","count":12,"paragraph_count":8,""" +
                            """"source_kind":"chat_stream","chat_id":"g1","chat_name":"研发群"}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/sources/delete") {
                FakeResponse(
                    body =
                        """{"success":true,"mode":"source","operation_id":"op_1",""" +
                            """"deleted_count":8,"deleted_paragraph_count":8}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/sources/batch-delete") {
                FakeResponse(status = 422, body = """{"detail":[{"loc":["body","sources"],"msg":"empty","type":"value_error"}]}""")
            }

            val draft =
                MemoryFactDraft(
                    scopeType = "person",
                    scopeId = "u1",
                    factKey = "city",
                    valueText = "上海",
                    reason = "用户自述",
                )
            val created = assertIs<ApiResult.Success<MemoryFactMutationResult>>(repository.createFactClaim(draft)).value
            assertEquals("f2", created.claim?.claimId)
            assertTrue(created.refreshQueued)

            val updated =
                assertIs<ApiResult.Success<MemoryFactMutationResult>>(
                    repository.updateFactClaim("f2", draft.copy(valueText = "杭州")),
                ).value
            assertTrue(updated.replaced)
            assertEquals("f2", updated.previousClaimId)
            assertEquals("f3", updated.claim?.claimId)

            val retracted = assertIs<ApiResult.Success<MemoryFactMutationResult>>(repository.retractFactClaim("f3", "作废")).value
            assertEquals("retracted", retracted.claim?.status)
            val restored = assertIs<ApiResult.Success<MemoryFactMutationResult>>(repository.restoreFactClaim("f3", "恢复")).value
            assertEquals("active", restored.claim?.status)

            val sources = assertIs<ApiResult.Success<List<MemorySourceItem>>>(repository.sources()).value
            assertEquals(1, sources.size)
            assertEquals("研发群", sources.first().chatName)

            val receipt = assertIs<ApiResult.Success<MemorySourceDeleteReceipt>>(repository.deleteSource("chat:g1")).value
            assertEquals("op_1", receipt.operationId)
            assertEquals(8, receipt.deletedParagraphCount)

            val failed = assertIs<ApiResult.Failure>(repository.deleteSources(emptyList()))
            assertIs<ApiError.Validation>(failed.error)
        }

    @Test
    fun replaysCapturedSourcesRealFixture() {
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/sources") {
                FakeResponse(body = Fixtures.read("memory", "sources-real"))
            }

            val sourcesRes = repository.sources()
            assertTrue(sourcesRes is ApiResult.Success || (sourcesRes is ApiResult.Failure && sourcesRes.error is ApiError.Business))
        }
    }
}

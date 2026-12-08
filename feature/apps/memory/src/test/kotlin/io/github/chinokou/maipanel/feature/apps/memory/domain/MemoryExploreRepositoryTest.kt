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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MemoryExploreRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: MemoryExploreRepository

    @Before
    fun setUp() {
        runBlocking {
            environment = TestSessionEnvironment()
            repository = MemoryExploreRepository(sessionController = environment.controller)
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
    fun parsesTimelineJumpTargetsAndImageWorkflows(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/timeline") {
                FakeResponse(
                    body =
                        """{"success":true,"chat":{"chat_id":"g1","chat_name":"研发群"},""" +
                            """"summary":{"total":2,"by_type":{"profile":1,"paragraph":1}},"items":[""" +
                            """{"event_id":"e1","event_type":"profile_updated","category":"profile",""" +
                            """"title":"画像更新","jump_target":{"tab":"profiles","params":{"person_id":"p_1"}}},""" +
                            """{"event_id":"e2","event_type":"paragraph_added","category":"paragraph",""" +
                            """"title":"新增段","jump_target":{"tab":"graph","params":{"paragraph_hash":"ph_9"}}}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/images/status") {
                FakeResponse(
                    body =
                        """{"success":true,"status":"ready","dimension":512,"enabled":true,""" +
                            """"stats":{"asset_count":10,"observation_count":12,"link_count":4,"pending_job_count":1},""" +
                            """"index_progress":{"total":10,"ready":9,"remaining":1}}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/images") {
                FakeResponse(
                    body =
                        """{"success":true,"status":"ready","items":[{"asset_id":"img_1","width":800,""" +
                            """"height":600,"mime_type":"image/png","occurrence_count":2}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/images/img_1") {
                FakeResponse(
                    body =
                        """{"success":true,"asset":{"asset_id":"img_1","width":800,"height":600,"mime_type":"image/png"},""" +
                            """"occurrences":[{"occurrence_id":"occ_1","asset_id":"img_1","chat_id":"g1","chat_name":"研发群"}],""" +
                            """"observations":[{"observation_id":"obs_1","occurrence_id":"occ_1","text":"一只橘猫","version":1}],""" +
                            """"links":[{"link_id":"lnk_1","occurrence_id":"occ_1","target_type":"paragraph",""" +
                            """"target_id":"p1","status":"active"}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/images/img_1/search") {
                FakeResponse(
                    body =
                        """{"success":true,"status":"ready","query_asset_id":"img_1",""" +
                            """"timings_ms":{"total":12.5,"embedding":4.0,"vector_search":6.5},""" +
                            """"hits":[{"asset_id":"img_2","match_kind":"similar","similarity":0.88,"width":640,"height":480}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/images/observations") {
                FakeResponse(
                    body =
                        """{"success":true,"observation":{"observation_id":"obs_2",""" +
                            """"occurrence_id":"occ_1","text":"补充说明","version":2}}""",
                )
            }
            environment.server.on("DELETE", "/api/webui/memory/images/links/lnk_1") {
                FakeResponse(body = """{"success":true,"invalidated":1}""")
            }
            environment.server.on("POST", "/api/webui/memory/images/reindex") {
                FakeResponse(body = """{"success":true,"claimed":3,"processed":3}""")
            }
            environment.server.on("POST", "/api/webui/memory/images/backfill") {
                FakeResponse(
                    body =
                        """{"success":true,"preview":true,"scanned_messages":50,""" +
                            """"processed_messages":12,"failed_messages":0,"next_before_id":100}""",
                )
            }

            val timeline = assertIs<ApiResult.Success<MemoryTimelinePage>>(repository.timeline(chatId = "g1", limit = 30)).value
            assertEquals(2, timeline.items.size)
            val profileJump = assertIs<MemoryNavigationTarget.OpenProfileDetail>(timeline.items[0].jumpTarget)
            assertEquals("p_1", profileJump.personId)
            val graphJump = assertIs<MemoryNavigationTarget.OpenGraphFocus>(timeline.items[1].jumpTarget)
            assertEquals("ph_9", graphJump.paragraphHash)

            val st = assertIs<ApiResult.Success<MemoryImageStatusSummary>>(repository.imageStatus()).value
            assertEquals(10, st.assetCount)
            assertEquals(1, st.indexRemaining)

            val list = assertIs<ApiResult.Success<MemoryImageListResult>>(repository.images(limit = 20, offset = 0)).value
            assertEquals(1, list.items.size)
            assertTrue(
                list.items
                    .first()
                    .contentPath
                    .contains("img_1"),
            )

            val detail = assertNotNull(assertIs<ApiResult.Success<MemoryImageAssetDetail?>>(repository.imageAsset("img_1")).value)
            assertEquals(1, detail.observations.size)

            val sim = assertIs<ApiResult.Success<MemoryImageSearchResult>>(repository.searchImages("img_1", threshold = 0.7)).value
            assertEquals(1, sim.hits.size)
            assertEquals(12.5, sim.totalMs)

            val obs =
                assertIs<ApiResult.Success<MemoryImageObservation?>>(
                    repository.createImageObservation("occ_1", "补充说明", "obs_1"),
                ).value
            assertEquals(2, obs?.version)
            assertEquals(1, assertIs<ApiResult.Success<Int>>(repository.invalidateImageLink("lnk_1")).value)
            assertEquals(3 to 3, assertIs<ApiResult.Success<Pair<Int, Int>>>(repository.reindexImages()).value)
            val bf = assertIs<ApiResult.Success<MemoryImageBackfillResult>>(repository.backfillImages(preview = true)).value
            assertEquals(100, bf.nextBeforeId)
        }

    @Test
    fun fallsBackToLocalGraphSearchWhenRemoteSearchUnavailableAndMutatesGraph(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/graph") {
                FakeResponse(
                    body =
                        """{"success":true,"total_nodes":2,"total_edges":1,""" +
                            """"nodes":[{"id":"小明","name":"小明"},{"id":"拿铁","name":"拿铁"}],""" +
                            """"edges":[{"id":"e1","source":"小明","target":"拿铁","label":"喜欢","weight":0.9}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/graph/search") {
                FakeResponse(status = 404, body = """{"detail":"not found"}""")
            }
            environment.server.on("POST", "/api/webui/memory/graph/node") {
                FakeResponse(body = """{"success":true,"node":{"id":"美式","name":"美式"}}""")
            }
            environment.server.on("POST", "/api/webui/memory/graph/edge") {
                FakeResponse(
                    body =
                        """{"success":true,"edge":{"hash":"rh2","subject":"小明",""" +
                            """"predicate":"偶尔喝","object":"美式","confidence":0.6}}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/graph/edge/weight") {
                FakeResponse(body = """{"success":true,"updated":1}""")
            }

            val snap = assertIs<ApiResult.Success<MemoryGraphSnapshot>>(repository.graph(limit = 60)).value
            assertEquals(2, snap.nodes.size)
            assertEquals(1, snap.edges.size)

            val fallback =
                assertIs<ApiResult.Success<MemoryGraphSearchResult>>(
                    repository.searchGraphWithFallback(query = "拿铁", limit = 20, loadedSnapshot = snap),
                ).value
            assertTrue(fallback.isLocalFallback)
            assertTrue(fallback.items.any { it.isEntity && it.entityName == "拿铁" })
            assertTrue(fallback.items.any { !it.isEntity && it.objectName == "拿铁" })

            val emptyResult =
                assertIs<ApiResult.Success<MemoryGraphSearchResult>>(
                    repository.searchGraphWithFallback(query = "   ", limit = 20, loadedSnapshot = snap),
                ).value
            assertFalse(emptyResult.isLocalFallback)
            assertTrue(emptyResult.items.isEmpty())

            assertEquals("美式", assertIs<ApiResult.Success<String>>(repository.createNode("美式", "补充实体")).value)
            assertEquals("rh2", assertIs<ApiResult.Success<String>>(repository.createEdge("小明", "偶尔喝", "美式", 0.6, "测试")).value)
            assertEquals(1, assertIs<ApiResult.Success<Int>>(repository.updateEdgeWeight("rh2", "小明", "美式", 0.8, "提高权重")).value)
        }

    @Test
    fun replaysCapturedGraphAndImageStatusRealFixtures(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/graph") {
                FakeResponse(body = Fixtures.read("memory", "graph-real"))
            }
            environment.server.on("GET", "/api/webui/memory/images/status") {
                FakeResponse(body = Fixtures.read("memory", "images-status-real"))
            }

            val graphRes = repository.graph(limit = 60)
            assertTrue(graphRes is ApiResult.Success || (graphRes is ApiResult.Failure && graphRes.error is ApiError.Business))
            val imgRes = repository.imageStatus()
            assertTrue(imgRes is ApiResult.Success || (imgRes is ApiResult.Failure && imgRes.error is ApiError.Business))
        }
}

package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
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

class MemoryGovernanceRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: MemoryGovernanceRepository

    @Before
    fun setUp() {
        runBlocking {
            environment = TestSessionEnvironment()
            repository = MemoryGovernanceRepository(sessionController = environment.controller)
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
    fun previewsExecutesRollsBackCorrectionsAndInspectsFeedbacks(): Unit =
        runBlocking {
            environment.server.on("POST", "/api/webui/memory/corrections/preview") {
                FakeResponse(
                    body =
                        """{"success":true,"plan_id":"plan_1","requires_confirmation":true,""" +
                            """"preview":{"scope":"memory","request_text":"把生日改为10月8日",""" +
                            """"cascade_preview":{"counts":{"relations":2,"relations_mark_inactive":1,"entities":1}}}}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/corrections/execute") {
                FakeResponse(
                    body =
                        """{"success":true,"execution":{"success":true,"stored_ids":["s1"],""" +
                            """"superseded_targets":[{"hash":"t1"}],"refreshed_profiles":[{"person_id":"p1"}]}}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/corrections/plans/plan_1/rollback") {
                FakeResponse(
                    body =
                        """{"success":true,"plan":{"plan_id":"plan_1","status":"rolled_back",""" +
                            """"scope":"memory","request_text":"把生日改为10月8日"}}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/feedback-corrections") {
                FakeResponse(
                    body =
                        """{"success":true,"items":[{"task_id":42,"query_text":"小明住哪","decision":"update",""" +
                            """"decision_confidence":0.85,"task_status":"completed","rollback_status":"none",""" +
                            """"affected_relations":2}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/feedback-corrections/42/rollback") {
                FakeResponse(body = """{"success":true,"already_rolled_back":false,"result":{"restored_relation_hashes":["rh1"]}}""")
            }

            val preview =
                assertIs<ApiResult.Success<MemoryCorrectionPlanDetail>>(
                    repository.previewCorrection(requestText = "把生日改为10月8日", scope = "memory"),
                ).value
            assertEquals("plan_1", preview.summary.planId)
            assertEquals(2, preview.cascade.relationsTotal)
            assertEquals(1, preview.cascade.markInactive)

            val executed = assertIs<ApiResult.Success<MemoryCorrectionExecutionSummary>>(repository.executeCorrection("plan_1")).value
            assertEquals(1, executed.storedCount)
            assertEquals(1, executed.supersededCount)

            val rolledBack =
                assertIs<ApiResult.Success<MemoryCorrectionRollbackSummary>>(
                    repository.rollbackCorrectionPlan("plan_1", "误操作"),
                ).value
            assertEquals("rolled_back", rolledBack.plan?.summary?.status)

            val feedbacks = assertIs<ApiResult.Success<List<MemoryFeedbackSummary>>>(repository.feedbackCorrections(limit = 20)).value
            assertEquals(1, feedbacks.size)
            assertEquals(42L, feedbacks.first().taskId)

            val (alreadyRolledBack, restoredCount) =
                assertIs<ApiResult.Success<Pair<Boolean, Int>>>(repository.rollbackFeedbackCorrection(42L, "恢复原状")).value
            assertEquals(false, alreadyRolledBack)
            assertEquals(1, restoredCount)
        }

    @Test
    fun operatesLifecycleTwoStageDeleteEpisodesAndRetrievalTuning(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/v5/status") {
                FakeResponse(
                    body =
                        """{"success":true,"active_count":10,"inactive_count":2,"deleted_count":1,""" +
                            """"pinned_count":3,"temp_protected_count":1,""" +
                            """"config":{"half_life_hours":168.0,"prune_threshold":0.1,"freeze_duration_hours":24.0},""" +
                            """"items":[{"hash":"rh1","subject":"小明","predicate":"喜欢",""" +
                            """"object":"拿铁","state":"active","reinforcement_count":4}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/v5/reinforce") {
                FakeResponse(body = """{"success":true,"count":1,"hashes":["rh1"],"detail":"已强化"}""")
            }
            environment.server.on("POST", "/api/webui/memory/delete/preview") {
                FakeResponse(
                    body =
                        """{"success":true,"mode":"source","item_count":3,""" +
                            """"counts":{"entities":1,"relations":1,"paragraphs":1,"sources":1}}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/delete/execute") {
                FakeResponse(
                    body = """{"success":true,"mode":"source","operation_id":"del_1","deleted_count":3,"deleted_paragraph_count":1}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/episodes/status") {
                FakeResponse(body = """{"success":true,"counts":{"pending":2,"running":1,"done":5,"failed":0}}""")
            }
            environment.server.on("POST", "/api/webui/memory/episodes/process-pending") {
                FakeResponse(body = """{"success":true,"processed":2,"failed":0}""")
            }
            environment.server.on("GET", "/api/webui/memory/retrieval_tuning/profile") {
                FakeResponse(
                    body =
                        """{"success":true,"runtime_profile":{"retrieval":{"top_k_final":5}},""" +
                            """"persistable_profile":{"retrieval":{"top_k_final":8}},"toml":"top_k_final = 5"}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/retrieval_tuning/tasks") {
                FakeResponse(
                    body =
                        """{"success":true,"task":{"task_id":"tune_1","status":"queued",""" +
                            """"objective":"balanced","intensity":"quick","rounds_total":4}}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/retrieval_tuning/tasks/tune_1/rounds") {
                FakeResponse(
                    body =
                        """{"success":true,"total":1,"offset":0,"limit":50,""" +
                            """"items":[{"round_index":1,"score":0.82,"latency_ms":120.0}]}""",
                )
            }

            val lifecycle = assertIs<ApiResult.Success<MemoryLifecycleOverview>>(repository.lifecycleStatus(target = "rh1")).value
            assertEquals(10, lifecycle.activeCount)
            assertEquals(1, lifecycle.items.size)

            val reinforced = assertIs<ApiResult.Success<MemoryMaintenanceActionReceipt>>(repository.v5Reinforce("rh1", 1.2, "重要记忆")).value
            assertEquals(1, reinforced.affectedCount)

            val selector = MemoryDeleteSelectorSpec.Sources(listOf("chat:g1"))
            val delPreview = assertIs<ApiResult.Success<MemoryDeletePreview>>(repository.previewDelete("source", selector)).value
            assertEquals(3, delPreview.totalItemCount)
            val delReceipt =
                assertIs<ApiResult.Success<MemoryDeleteExecuteReceipt>>(
                    repository.executeDelete("source", selector, "清理测试"),
                ).value
            assertEquals("del_1", delReceipt.operationId)

            val epStatus = assertIs<ApiResult.Success<MemoryEpisodeQueueStatus>>(repository.episodeStatus()).value
            assertEquals(2, epStatus.pending)
            val epProc = assertIs<ApiResult.Success<MemoryEpisodeRebuildSummary>>(repository.processPendingEpisodes(limit = 5)).value
            assertEquals(2, epProc.processed)
            assertEquals(0, epProc.failed)

            val tuningProfile = assertIs<ApiResult.Success<MemoryTuningProfileOverview>>(repository.tuningProfile()).value
            assertTrue(tuningProfile.comparisons.any { it.key == "retrieval.top_k_final" && it.differs })

            val invalidApply = assertIs<ApiResult.Failure>(repository.applyTuningProfile("[1,2,3]", "非法数组"))
            assertIs<ApiError.Contract>(invalidApply.error)

            val createdTask =
                assertIs<ApiResult.Success<MemoryTuningTaskSummary?>>(
                    repository.createTuningTask("balanced", "quick", 4, 20, 5, false),
                ).value
            assertEquals("tune_1", createdTask?.taskId)

            val rounds = assertIs<ApiResult.Success<MemoryTuningRoundsPage>>(repository.tuningRounds("tune_1")).value
            assertNotNull(rounds.items.firstOrNull())
            assertEquals(0.82, rounds.items.first().score)
        }
}

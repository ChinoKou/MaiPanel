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

class MemoryProfilesRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: MemoryProfilesRepository

    @Before
    fun setUp() {
        runBlocking {
            environment = TestSessionEnvironment()
            repository = MemoryProfilesRepository(sessionController = environment.controller)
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
    fun queriesProfilesManagesOverridesAliasesAndEvidence(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/profiles") {
                FakeResponse(
                    body =
                        """{"success":true,"items":[{"person_id":"p_1","person_name":"小橘","user_nickname":"橘子",""" +
                            """"profile_version":3,"profile_text":"喜欢猫","has_manual_override":true,""" +
                            """"manual_override":{"override_text":"非常喜欢橘猫","updated_by":"admin"}}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/profiles/query") {
                FakeResponse(
                    body =
                        """{"success":true,"person_id":"p_1","person_name":"小橘","profile_version":4,"profile_text":"非常喜欢橘猫",""" +
                            """"auto_profile_text":"喜欢猫","has_manual_override":true,"manual_override_text":"非常喜欢橘猫",""" +
                            """"aliases":["橘子","阿橘"],"uncertain_fact_count":1,""" +
                            """"uncertain_candidates":[{"claim_id":"c1","text":"可能住在北京"}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/profiles/override") {
                FakeResponse(body = """{"success":true,"override":{"override_text":"手工覆写文本"}}""")
            }
            environment.server.on("DELETE", "/api/webui/memory/profiles/override/p_1") {
                FakeResponse(body = """{"success":true,"deleted":true}""")
            }
            environment.server.on("GET", "/api/webui/memory/profiles/p_1/aliases") {
                FakeResponse(
                    body =
                        """{"success":true,"person_id":"p_1","primary_name":"小橘","derived_aliases":["橘子"],""" +
                            """"suggested_aliases":["橘宝"],"manual_aliases":["阿橘"],"effective_aliases":["橘子","阿橘"],"has_override":true}""",
                )
            }
            environment.server.on("PUT", "/api/webui/memory/profiles/p_1/aliases") {
                FakeResponse(
                    body =
                        """{"success":true,"person_id":"p_1","primary_name":"小橘",""" +
                            """"manual_aliases":["阿橘","橘宝"],"effective_aliases":["阿橘","橘宝"],"refresh_queued":true}""",
                )
            }
            environment.server.on("GET", "/api/webui/memory/profiles/p_1/evidence") {
                FakeResponse(
                    body =
                        """{"success":true,"person_id":"p_1","person_name":"小橘","evidence_count":1,""" +
                            """"evidence":[{"evidence_key":"ev1","evidence_type":"paragraph",""" +
                            """"hash":"h1","content":"家里养了橘猫","deletable":true}]}""",
                )
            }
            environment.server.on("POST", "/api/webui/memory/profiles/p_1/evidence/correct") {
                FakeResponse(body = """{"success":true,"operation_id":"op_ev_1"}""")
            }

            val list = assertIs<ApiResult.Success<List<MemoryProfileSummary>>>(repository.profiles(limit = 20)).value
            assertEquals(1, list.size)
            assertTrue(list.first().hasManualOverride)

            val detail =
                assertIs<ApiResult.Success<MemoryProfileDetail>>(
                    repository.queryProfile(personId = "p_1", forceRefresh = true),
                ).value
            assertEquals(4, detail.profileVersion)
            assertEquals(1, detail.uncertainCandidates.size)
            assertEquals("c1", detail.uncertainCandidates.first().claimId)

            val overridden = assertIs<ApiResult.Success<String>>(repository.overrideProfile("p_1", "手工覆写文本")).value
            assertEquals("手工覆写文本", overridden)
            val deleted = assertIs<ApiResult.Success<Boolean>>(repository.deleteProfileOverride("p_1")).value
            assertTrue(deleted)

            val aliases = assertIs<ApiResult.Success<MemoryProfileAliases>>(repository.profileAliases("p_1")).value
            assertEquals(listOf("橘宝"), aliases.suggestedAliases)

            val written =
                assertIs<ApiResult.Success<MemoryProfileAliases>>(
                    repository.writeProfileAliases("p_1", listOf(" 阿橘 ", "橘宝", "阿橘")),
                ).value
            assertTrue(written.refreshQueued)
            assertEquals(listOf("阿橘", "橘宝"), written.manualAliases)

            val evidence = assertIs<ApiResult.Success<MemoryProfileEvidencePage>>(repository.profileEvidence("p_1")).value
            assertEquals(1, evidence.items.size)
            val opId =
                assertIs<ApiResult.Success<String>>(
                    repository.correctProfileEvidence("p_1", "paragraph", "h1", "过时信息"),
                ).value
            assertEquals("op_ev_1", opId)
        }

    @Test
    fun managesBasicPersonDirectoryViaCorpusApi(): Unit =
        runBlocking {
            environment.server.on("GET", "/api/webui/person/stats/summary") {
                FakeResponse(body = """{"success":true,"data":{"total":5,"known":3,"unknown":2,"platforms":{"qq":4,"telegram":1}}}""")
            }
            environment.server.on("GET", "/api/webui/person/list") {
                FakeResponse(
                    body =
                        """{"success":true,"total":1,"page":1,"page_size":30,"data":[""" +
                            """{"id":1,"person_id":"p_1","person_name":"小橘","platform":"qq",""" +
                            """"user_id":"10001","nickname":"橘子","is_known":true}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/person/p_1") {
                FakeResponse(
                    body =
                        """{"success":true,"data":{"id":1,"person_id":"p_1","person_name":"小橘",""" +
                            """"platform":"qq","user_id":"10001","is_known":true}}""",
                )
            }
            environment.server.on("PATCH", "/api/webui/person/p_1") {
                FakeResponse(
                    body =
                        """{"success":true,"data":{"id":1,"person_id":"p_1","person_name":"小橘子",""" +
                            """"platform":"qq","user_id":"10001","is_known":true}}""",
                )
            }
            environment.server.on("DELETE", "/api/webui/person/p_1") {
                FakeResponse(body = """{"success":true,"message":"已删除"}""")
            }
            environment.server.on("POST", "/api/webui/person/batch/delete") {
                FakeResponse(body = """{"success":true,"deleted_count":2,"failed_count":0,"failed_ids":[],"message":"批量删除成功"}""")
            }

            val stats = assertIs<ApiResult.Success<BasicPersonStats>>(repository.personStats()).value
            assertEquals(5, stats.total)
            assertEquals(4, stats.platforms["qq"])

            val page = assertIs<ApiResult.Success<BasicPersonPage>>(repository.personList(page = 1, search = "小橘")).value
            assertEquals(1, page.items.size)
            assertNotNull(assertIs<ApiResult.Success<BasicPersonItem?>>(repository.personDetail("p_1")).value)

            val updated =
                assertIs<ApiResult.Success<BasicPersonItem?>>(
                    repository.updatePerson("p_1", "小橘子", "改名", null, null, true),
                ).value
            assertEquals("小橘子", updated?.personName)

            assertEquals("已删除", assertIs<ApiResult.Success<String>>(repository.deletePerson("p_1")).value)
            val batch =
                assertIs<ApiResult.Success<BasicPersonBatchDeleteResult>>(
                    repository.batchDeletePersons(listOf("p_2", "p_3")),
                ).value
            assertEquals(2, batch.deletedCount)
        }

    @Test
    fun replaysCapturedProfilesAndPersonsRealFixtures() {
        runBlocking {
            environment.server.on("GET", "/api/webui/memory/profiles") {
                FakeResponse(body = Fixtures.read("memory", "profiles-list-real"))
            }
            environment.server.on("GET", "/api/webui/person/list") {
                FakeResponse(body = Fixtures.read("corpus", "person-list-real"))
            }

            val profilesRes = repository.profiles(limit = 20)
            assertTrue(profilesRes is ApiResult.Success || (profilesRes is ApiResult.Failure && profilesRes.error is ApiError.Business))
            assertIs<ApiResult.Success<BasicPersonPage>>(repository.personList(page = 1, pageSize = 20))
        }
    }
}

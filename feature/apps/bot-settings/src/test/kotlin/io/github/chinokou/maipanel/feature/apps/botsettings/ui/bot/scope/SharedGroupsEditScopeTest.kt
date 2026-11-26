package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_PAGE_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.repositoryOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.specOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.withConfigEnvironment
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 共享组编辑域：三个提交单元、一个字段的请求体与独立标红（docs/ARCHITECTURE.md §11.8）。 */
class SharedGroupsEditScopeTest {
    @Test
    fun savesThreeUnitsInKindOrderWithOneFieldEach() =
        withConfigEnvironment { environment ->
            environment.routeChatSessions()
            SharedGroupKind.entries.forEach { kind -> environment.routeBotSection(section = kind.section) }
            val scope = newScope(environment)
            scope.activate()
            makeAllKindsDirty(scope)

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertTrue(outcome.failures.isEmpty())
            assertEquals(
                SharedGroupKind.entries.map { kind -> "/api/webui/config/bot/section/${kind.section}" },
                postPaths(environment),
            )
            val bodies: List<JsonObject> = sectionBodies(environment)
            bodies.zip(SharedGroupKind.entries).forEach { (body, kind) ->
                assertEquals(setOf(kind.field), body.keys, "${kind.name} 单元只带本类别的字段")
            }
            assertTrue(!scope.state.value.hasDraft)
            assertIs<CapsuleState.Saved>(scope.state.value.capsule)
        }

    @Test
    fun eachUnitFailureIsRecordedIndependently() =
        withConfigEnvironment { environment ->
            environment.routeChatSessions()
            val jargonFails = booleanArrayOf(true)
            environment.server.on("POST", "/api/webui/config/bot/section/expression") {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            environment.server.on("POST", "/api/webui/config/bot/section/jargon") {
                if (jargonFails[0]) {
                    FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
                } else {
                    FakeResponse(body = Fixtures.read("config", "section-saved"))
                }
            }
            environment.server.on("POST", "/api/webui/config/bot/section/a_memorix") {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            val scope = newScope(environment)
            scope.activate()
            makeAllKindsDirty(scope)

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertEquals(listOf(SharedGroupKind.Jargon.name), outcome.failures.map { failure -> failure.unitId })
            assertEquals(setOf("jargon"), outcome.failures.single().sections)
            assertEquals(setOf(SHARED_GROUPS_PAGE_ID), scope.state.value.failedPageIds)
            assertTrue(scope.state.value.hasDraft, "失败类别保留草稿")
            assertIs<CapsuleState.Failed>(scope.state.value.capsule)

            jargonFails[0] = false
            val retry = scope.submit(includeAdvancedErrors = true)
            assertTrue(retry.failures.isEmpty())
            assertTrue(
                scope.state.value.failedPageIds
                    .isEmpty(),
            )
            assertTrue(!scope.state.value.hasDraft)
            assertEquals(2, postCount(environment, "/api/webui/config/bot/section/jargon"), "重试只重提失败类别")
        }

    @Test
    fun allThreeUnitFailuresAreRecorded() =
        withConfigEnvironment { environment ->
            environment.routeChatSessions()
            SharedGroupKind.entries.forEach { kind ->
                environment.server.on("POST", "/api/webui/config/bot/section/${kind.section}") {
                    FakeResponse(status = 500, body = """{"detail": "${kind.name} 失败"}""")
                }
            }
            val scope = newScope(environment)
            scope.activate()
            makeAllKindsDirty(scope)

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertEquals(
                SharedGroupKind.entries.map { kind -> kind.name },
                outcome.failures.map { failure -> failure.unitId },
                "三个单元各自记录失败",
            )
            assertEquals(
                SharedGroupKind.entries.map { kind -> setOf(kind.section) },
                outcome.failures.map { failure -> failure.sections },
            )
            assertEquals(setOf(SHARED_GROUPS_PAGE_ID), scope.state.value.failedPageIds)
            assertTrue(scope.state.value.hasDraft)
            assertIs<CapsuleState.Failed>(scope.state.value.capsule)

            scope.discard()
            assertTrue(
                scope.state.value.failures
                    .isEmpty(),
            )
            assertTrue(
                scope.state.value.failedPageIds
                    .isEmpty(),
            )
        }

    @Test
    fun discardReturnsAllKindsToBaseline() =
        withConfigEnvironment { environment ->
            environment.routeChatSessions()
            val scope = newScope(environment)
            scope.activate()
            makeAllKindsDirty(scope)
            assertTrue(scope.state.value.hasDraft)

            scope.discard()
            assertTrue(!scope.state.value.hasDraft)
            assertTrue(
                scope.state.value.dirtyPageIds
                    .isEmpty(),
            )
            assertTrue(
                scope.state.value.failures
                    .isEmpty(),
            )
            assertIs<CapsuleState.Synced>(scope.state.value.capsule)
        }

    private fun newScope(environment: TestSessionEnvironment): SharedGroupsEditScope =
        SharedGroupsEditScope(spec = specOf(SHARED_GROUPS_TAB_ID), repository = repositoryOf(environment))

    private fun makeAllKindsDirty(scope: SharedGroupsEditScope) {
        SharedGroupKind.entries.forEach { kind ->
            scope.handle(EditScopeCommand.SelectSharedKind(kind = kind))
            scope.handle(EditScopeCommand.AddGroup)
        }
    }

    private fun postPaths(environment: TestSessionEnvironment): List<String> =
        environment
            .requests()
            .filter { request -> request.method == "POST" }
            .map { request -> request.url.encodedPath }

    private fun postCount(
        environment: TestSessionEnvironment,
        path: String,
    ): Int =
        environment.requests().count { request ->
            request.method == "POST" && request.url.encodedPath == path
        }

    private fun sectionBodies(environment: TestSessionEnvironment): List<JsonObject> =
        environment
            .requests()
            .filter { request -> request.method == "POST" }
            .map { request -> ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject }
}

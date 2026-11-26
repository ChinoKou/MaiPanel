package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.field
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.repositoryOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.specOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.withConfigEnvironment
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 图形编辑域（docs/ARCHITECTURE.md §11.8）。 */
class GraphicalEditScopeTest {
    @Test
    fun activationReadsConfigOnceAndExposesCurrentPageForm() =
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            assertIs<ContentState.Content<Unit>>(scope.state.value.load)
            assertEquals(1, configReads(environment), "激活一次只读取一次主配置")
            val content = assertIs<EditScopeContent.Graphical>(scope.state.value.content)
            assertEquals("bot", content.section)
            assertTrue(content.form?.fields?.any { view -> view.field.path == field("bot.nickname") } == true)
            assertTrue(!scope.state.value.hasDraft)
        }

    @Test
    fun activationExposesPlatformOptionsWithoutBotDraft() =
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            assertEquals(listOf("qq"), scope.state.value.platformOptions, "平台列表来自 bot.platform 与 bot.platforms")
            assertTrue(!scope.state.value.hasDraft, "平台列表不建草稿")
            assertTrue(
                scope.state.value.dirtyPageIds
                    .isEmpty(),
            )
        }

    @Test
    fun dirtyPagesFollowSubpageWriteScopes() =
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("chat.reply_timing.talk_value"), JsonPrimitive(0.6)))
            assertEquals(setOf("chat.reply_timing"), scope.state.value.dirtyPageIds)
            scope.handle(EditScopeCommand.UpdateField(field("chat.max_context_size"), JsonPrimitive(12)))
            assertEquals(setOf("chat.reply_timing", "chat.root"), scope.state.value.dirtyPageIds)
            assertTrue(scope.state.value.hasDraft)
        }

    @Test
    fun serialSubmitContinuesAfterFailureAndJumpsToFirstFailedPage() =
        withConfigEnvironment { environment ->
            val botFails = booleanArrayOf(true)
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                if (botFails[0]) {
                    FakeResponse(status = 500, body = """{"detail": "更新配置节失败: 模拟"}""")
                } else {
                    FakeResponse(body = Fixtures.read("config", "section-saved"))
                }
            }
            environment.server.on("POST", "/api/webui/config/bot/section/chat") {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("麦子")))
            scope.handle(EditScopeCommand.UpdateField(field("chat.max_context_size"), JsonPrimitive(12)))

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertEquals(
                listOf("/api/webui/config/bot/section/bot", "/api/webui/config/bot/section/chat"),
                postPaths(environment),
                "第一个分区失败后仍要提交后续分区",
            )
            assertEquals(listOf("bot"), outcome.failures.map { failure -> failure.unitId })
            assertEquals(setOf("bot.root"), scope.state.value.failedPageIds)
            assertTrue(scope.state.value.hasDraft, "失败分区的草稿保留")
            assertIs<CapsuleState.Failed>(scope.state.value.capsule)
            val jump = assertNotNull(outcome.jump)
            assertEquals("bot.root", jump.pageId)
            assertNotNull(jump.field, "失败页面内有修改项时加强高亮")

            botFails[0] = false
            val retry = scope.submit(includeAdvancedErrors = true)
            assertTrue(retry.failures.isEmpty())
            assertTrue(
                scope.state.value.failedPageIds
                    .isEmpty(),
            )
            assertTrue(!scope.state.value.hasDraft)
            assertIs<CapsuleState.Saved>(scope.state.value.capsule)
        }

    @Test
    fun failureMarksOnlyDirtySubpageAndJumpsToMainPage() =
        withConfigEnvironment { environment ->
            environment.server.on("POST", "/api/webui/config/bot/section/chat") {
                FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
            }
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("chat.reply_timing.talk_value"), JsonPrimitive(0.6)))

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertEquals(setOf("chat.reply_timing"), scope.state.value.failedPageIds, "只标红有修改的二级页")
            val jump = assertNotNull(outcome.jump)
            assertEquals("chat.root", jump.pageId, "跳转到失败分区的主页面")
            assertNull(jump.field, "主页面没有修改项时不加强高亮")
        }

    @Test
    fun baselineChangeRequiresConfirmationAndResubmitsOnlyThatUnit() =
        withConfigEnvironment(
            configBodies =
                listOf(
                    Fixtures.read("config", "bot-config-full"),
                    """{"success": true, "config": {"bot": {"nickname": "服务端新值"}}}""",
                    """{"success": true, "config": {"bot": {"nickname": "服务端新值"}}}""",
                ),
        ) { environment ->
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("本地值")))

            val awaiting = scope.submit(includeAdvancedErrors = true)
            assertTrue(awaiting.awaitingConfirmation)
            assertEquals(1, scope.state.value.pendingBaseline.size)
            assertEquals(emptyList(), postPaths(environment), "确认前不写入")
            val content = assertIs<EditScopeContent.Graphical>(scope.state.value.content)
            assertTrue(content.pendingDiff.isNotEmpty())
            assertTrue(scope.state.value.hasDraft, "确认前保留草稿")

            val confirmed = scope.submit(includeAdvancedErrors = true, confirmedBaseline = true)
            assertTrue(confirmed.failures.isEmpty())
            assertEquals(listOf("/api/webui/config/bot/section/bot"), postPaths(environment))
            assertTrue(!scope.state.value.hasDraft)
        }

    @Test
    fun discardClearsFailuresAndDraft() =
        withConfigEnvironment { environment ->
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
            }
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("麦子")))
            scope.submit(includeAdvancedErrors = true)
            assertIs<CapsuleState.Failed>(scope.state.value.capsule)
            assertTrue(
                scope.state.value.failedPageIds
                    .isNotEmpty(),
            )

            scope.discard()
            assertTrue(
                scope.state.value.failures
                    .isEmpty(),
            )
            assertTrue(
                scope.state.value.failedPageIds
                    .isEmpty(),
            )
            assertTrue(
                scope.state.value.dirtyPageIds
                    .isEmpty(),
            )
            assertTrue(!scope.state.value.hasDraft)
            assertIs<CapsuleState.Synced>(scope.state.value.capsule)
        }

    @Test
    fun deactivateDropsDraftAndContent() =
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, tabId = ALL_SECTIONS_TAB_ID)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("麦子")))
            scope.deactivate()
            assertTrue(!scope.state.value.hasDraft)
            assertTrue(
                scope.state.value.dirtyPageIds
                    .isEmpty(),
            )
            assertIs<EditScopeContent.None>(scope.state.value.content)
            assertIs<ContentState.Loading>(scope.state.value.load)
        }

    private fun newScope(
        environment: TestSessionEnvironment,
        tabId: String,
    ): GraphicalEditScope = GraphicalEditScope(spec = specOf(tabId), schema = testSchema(), repository = repositoryOf(environment))

    private fun configReads(environment: TestSessionEnvironment): Int =
        environment.requests().count { request ->
            request.method == "GET" && request.url.encodedPath == "/api/webui/config/bot"
        }

    private fun postPaths(environment: TestSessionEnvironment): List<String> =
        environment
            .requests()
            .filter { request -> request.method == "POST" }
            .map { request -> request.url.encodedPath }
}

package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.field
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.repositoryOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.specOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.withConfigEnvironment
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 编辑域契约：全部实现跑同一组断言（docs/ARCHITECTURE.md §9）。
 *
 * 断言覆盖激活、脏、保存、失败、丢弃与胶囊优先级；实现差异只体现在编辑动作与失败开关上。
 */
class EditScopeContractTest {
    @Test
    fun graphicalScopeFollowsContract() =
        withConfigEnvironment { environment ->
            val failure = booleanArrayOf(false)
            environment.server.on("POST", "/api/webui/config/bot/section/bot") {
                if (failure[0]) {
                    FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
                } else {
                    FakeResponse(body = Fixtures.read("config", "section-saved"))
                }
            }
            val scope =
                GraphicalEditScope(spec = specOf(ALL_SECTIONS_TAB_ID), schema = testSchema(), repository = repositoryOf(environment))
            contractCase(
                scope = scope,
                edit = { scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("合约"))) },
                setFailure = { value -> failure[0] = value },
            )
        }

    @Test
    fun sourceScopeFollowsContract() =
        withConfigEnvironment { environment ->
            val failure = booleanArrayOf(false)
            environment.server.on("POST", "/api/webui/config/bot/raw") {
                if (failure[0]) {
                    FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
                } else {
                    FakeResponse(body = Fixtures.read("config", "section-saved"))
                }
            }
            val scope = SourceEditScope(spec = specOf(SOURCE_TAB_ID), repository = repositoryOf(environment))
            contractCase(
                scope = scope,
                edit = {
                    val text = assertIs<EditScopeContent.Source>(scope.state.value.content).text
                    scope.handle(EditScopeCommand.ReplaceText(text + "\n# 合约"))
                },
                setFailure = { value -> failure[0] = value },
            )
        }

    @Test
    fun sharedGroupsScopeFollowsContract() =
        withConfigEnvironment { environment ->
            environment.routeChatSessions()
            val failure = booleanArrayOf(false)
            environment.server.on("POST", "/api/webui/config/bot/section/expression") {
                if (failure[0]) {
                    FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
                } else {
                    FakeResponse(body = Fixtures.read("config", "section-saved"))
                }
            }
            val scope = SharedGroupsEditScope(spec = specOf(SHARED_GROUPS_TAB_ID), repository = repositoryOf(environment))
            contractCase(
                scope = scope,
                edit = {
                    scope.handle(EditScopeCommand.SelectSharedKind(SharedGroupKind.Expression))
                    scope.handle(EditScopeCommand.AddGroup)
                },
                setFailure = { value -> failure[0] = value },
            )
        }

    @Test
    fun identityComposedScopeFollowsContract() =
        composedContractCase(
            page = ComposedPages.Identity,
            editPath = "bot.nickname",
            editValue = JsonPrimitive("合约"),
        )

    @Test
    fun chatComposedScopeFollowsContract() =
        composedContractCase(
            page = ComposedPages.Chat,
            editPath = "chat.enable_reply_at",
            editValue = JsonPrimitive(false),
        )

    @Test
    fun memoryComposedScopeFollowsContract() =
        composedContractCase(
            page = ComposedPages.Memory,
            editPath = "a_memorix.plugin.enabled",
            editValue = JsonPrimitive(false),
        )

    @Test
    fun messagesComposedScopeFollowsContract() =
        composedContractCase(
            page = ComposedPages.Messages,
            editPath = "message_receive.ban_words",
            editValue = JsonArray(listOf(JsonPrimitive("违禁词"))),
        )

    private fun composedContractCase(
        page: ComposedPageSpec,
        editPath: String,
        editValue: JsonElement,
    ) = withConfigEnvironment { environment ->
        val failure = booleanArrayOf(false)
        val firstSection: String = field(editPath).segments.first()
        environment.server.on("POST", "/api/webui/config/bot/section/$firstSection") {
            if (failure[0]) {
                FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
            } else {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
        }
        val scope =
            ComposedEditScope(
                spec = specOf(page.tabId),
                schema = testSchema(),
                repository = repositoryOf(environment),
                page = page,
            )
        contractCase(
            scope = scope,
            edit = { scope.handle(EditScopeCommand.UpdateField(field(editPath), editValue)) },
            setFailure = { value -> failure[0] = value },
        )
    }

    private suspend fun contractCase(
        scope: EditScope,
        edit: () -> Unit,
        setFailure: (Boolean) -> Unit,
    ) {
        scope.activate()
        assertIs<ContentState.Content<Unit>>(scope.state.value.load)
        assertTrue(!scope.state.value.hasDraft)
        assertIs<CapsuleState.Synced>(scope.state.value.capsule)

        edit()
        assertTrue(scope.state.value.hasDraft, "编辑后有草稿")
        assertIs<CapsuleState.Unsaved>(scope.state.value.capsule)
        assertTrue(
            scope.state.value.dirtyPageIds
                .isNotEmpty(),
            "编辑后页面变脏",
        )

        val saved = save(scope)
        assertTrue(saved.failures.isEmpty())
        assertTrue(!scope.state.value.hasDraft, "保存后草稿清空")
        assertIs<CapsuleState.Saved>(scope.state.value.capsule)

        edit()
        setFailure(true)
        val failed = save(scope)
        assertTrue(failed.failures.isNotEmpty(), "失败按单元记录")
        assertTrue(scope.state.value.hasDraft, "失败后保留草稿")
        assertIs<CapsuleState.Failed>(scope.state.value.capsule)

        scope.discard()
        assertTrue(
            scope.state.value.failures
                .isEmpty(),
            "放弃后失败清空",
        )
        assertTrue(!scope.state.value.hasDraft)
        assertIs<CapsuleState.Synced>(scope.state.value.capsule)
        setFailure(false)
    }

    private suspend fun save(scope: EditScope): ScopeSubmitOutcome {
        val first: ScopeSubmitOutcome = scope.submit(includeAdvancedErrors = true)
        return if (first.awaitingConfirmation) {
            scope.submit(includeAdvancedErrors = true, confirmedBaseline = true)
        } else {
            first
        }
    }
}

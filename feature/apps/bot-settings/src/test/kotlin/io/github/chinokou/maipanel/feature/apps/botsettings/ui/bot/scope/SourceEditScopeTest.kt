package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.repositoryOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.specOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.withConfigEnvironment
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 源文件编辑域（docs/ARCHITECTURE.md §11.6 第 6 条）。 */
class SourceEditScopeTest {
    @Test
    fun diffIsShownBeforeWritingAndConfirmedSaveKeepsBaseline() =
        withConfigEnvironment { environment ->
            environment.server.on("POST", "/api/webui/config/bot/raw") {
                FakeResponse(body = Fixtures.read("config", "section-saved"))
            }
            val scope = newScope(environment)
            scope.activate()
            val original: String = textOf(scope)
            scope.handle(EditScopeCommand.ReplaceText(original + "\n# 修改"))

            val awaiting = scope.submit(includeAdvancedErrors = true)
            assertTrue(awaiting.awaitingConfirmation)
            val diff: RawDiffUi = assertNotNull(diffOf(scope))
            assertEquals(1, diff.addedLines)
            assertEquals(0, diff.removedLines)
            assertTrue(diff.lines.single().startsWith("+"))
            assertEquals(emptyList(), postPaths(environment), "确认前不写入")

            val confirmed = scope.submit(includeAdvancedErrors = true, confirmedBaseline = true)
            assertTrue(confirmed.failures.isEmpty())
            assertEquals(listOf("/api/webui/config/bot/raw"), postPaths(environment))
            assertTrue(!scope.state.value.hasDraft)
            assertIs<CapsuleState.Saved>(scope.state.value.capsule)
            assertEquals(original + "\n# 修改", textOf(scope))
        }

    @Test
    fun failureKeepsLocalTextAndOldBaseline() =
        withConfigEnvironment { environment ->
            environment.server.on("POST", "/api/webui/config/bot/raw") {
                FakeResponse(status = 400, body = """{"detail": "TOML 格式错误: 第 1 行"}""")
            }
            val scope = newScope(environment)
            scope.activate()
            val original: String = textOf(scope)
            scope.handle(EditScopeCommand.ReplaceText(original + "\n# 坏修改"))
            scope.submit(includeAdvancedErrors = true)
            val outcome = scope.submit(includeAdvancedErrors = true, confirmedBaseline = true)

            assertEquals(1, outcome.failures.size)
            assertEquals(original + "\n# 坏修改", textOf(scope), "失败时保留本地文本")
            assertTrue(scope.state.value.hasDraft, "失败后草稿仍在")
            assertIs<CapsuleState.Failed>(scope.state.value.capsule)

            scope.discard()
            assertEquals(original, textOf(scope), "放弃后回到旧基线")
            assertThatNotDirty(scope)
        }

    @Test
    fun refreshKeepsLocalTextAndUpdatesBaseline() =
        withConfigEnvironment { environment ->
            val scope = newScope(environment)
            scope.activate()
            val original: String = textOf(scope)
            scope.handle(EditScopeCommand.ReplaceText(original + "\n# 本地"))
            scope.refresh()
            assertEquals(original + "\n# 本地", textOf(scope), "刷新保留未保存文本")
            assertTrue(scope.state.value.hasDraft)
            scope.discard()
            assertEquals(original, textOf(scope))
        }

    private fun newScope(environment: TestSessionEnvironment): SourceEditScope =
        SourceEditScope(spec = specOf(SOURCE_TAB_ID), repository = repositoryOf(environment))

    private fun textOf(scope: SourceEditScope): String = assertIs<EditScopeContent.Source>(scope.state.value.content).text

    private fun diffOf(scope: SourceEditScope): RawDiffUi? = assertIs<EditScopeContent.Source>(scope.state.value.content).diff

    private fun postPaths(environment: TestSessionEnvironment): List<String> =
        environment
            .requests()
            .filter { request -> request.method == "POST" }
            .map { request -> request.url.encodedPath }

    private fun assertThatNotDirty(scope: SourceEditScope) {
        assertTrue(!scope.state.value.hasDraft)
        assertTrue(
            scope.state.value.dirtyPageIds
                .isEmpty(),
        )
        assertTrue(
            scope.state.value.failures
                .isEmpty(),
        )
    }
}

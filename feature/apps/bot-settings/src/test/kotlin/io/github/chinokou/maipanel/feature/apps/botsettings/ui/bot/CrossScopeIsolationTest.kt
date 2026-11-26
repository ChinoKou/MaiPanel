package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ComposedEditScope
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeCommand
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.GraphicalEditScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 同一分区跨编辑域出现时互不合并（docs/ARCHITECTURE.md §11.8）。 */
class CrossScopeIsolationTest {
    @Test
    fun sameSectionDraftsStayIndependentAndFailuresDoNotCrossScopes() =
        withConfigEnvironment { environment ->
            val chatFails = booleanArrayOf(true)
            environment.server.on("POST", "/api/webui/config/bot/section/chat") {
                if (chatFails[0]) {
                    FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
                } else {
                    FakeResponse(body = Fixtures.read("config", "section-saved"))
                }
            }
            val chat =
                ComposedEditScope(
                    spec = specOf("common.chat"),
                    schema = testSchema(),
                    repository = repositoryOf(environment),
                    page = ComposedPages.Chat,
                )
            val all = GraphicalEditScope(spec = specOf(ALL_SECTIONS_TAB_ID), schema = testSchema(), repository = repositoryOf(environment))
            chat.activate()
            all.activate()

            chat.handle(EditScopeCommand.UpdateField(field("chat.max_context_size"), JsonPrimitive(12)))
            all.handle(EditScopeCommand.UpdateField(field("chat.max_context_size"), JsonPrimitive(20)))
            assertTrue(chat.state.value.hasDraft)
            assertTrue(all.state.value.hasDraft)

            val chatOutcome = chat.submit(includeAdvancedErrors = true)
            assertEquals(1, chatOutcome.failures.size)
            assertTrue(
                all.state.value.failures
                    .isEmpty(),
                "失败不跨域",
            )
            assertTrue(all.state.value.hasDraft, "另一个域的草稿不受影响")

            chatFails[0] = false
            val allOutcome = all.submit(includeAdvancedErrors = true)
            assertTrue(allOutcome.failures.isEmpty())

            val bodies: List<JsonObject> =
                environment
                    .requests()
                    .filter { request -> request.method == "POST" }
                    .map { request -> ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject }
            assertEquals(12, bodies[0]["max_context_size"]?.jsonPrimitive?.content?.toInt())
            assertEquals(20, bodies[1]["max_context_size"]?.jsonPrimitive?.content?.toInt(), "两个域各自提交自己的草稿，不合并")

            chat.deactivate()
            assertTrue(!chat.state.value.hasDraft)
            assertTrue(
                chat.state.value.dirtyPageIds
                    .isEmpty(),
            )
            chat.activate()
            assertTrue(!chat.state.value.hasDraft, "重新进入编辑域时从服务端重新读取基线")
        }
}

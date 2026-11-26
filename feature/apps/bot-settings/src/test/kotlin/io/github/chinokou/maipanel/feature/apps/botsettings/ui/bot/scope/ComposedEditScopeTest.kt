package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed.ComposedBlockStatus
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed.status
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.field
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageId
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.repositoryOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.specOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.withConfigEnvironment
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 组合编辑域：草稿、块状态、提交单元与命令（docs/ARCHITECTURE.md §11.8）。 */
class ComposedEditScopeTest {
    @Test
    fun activationReadsConfigOnceAndDraftsCoverEverySection() {
        ComposedPages.all.forEach { spec ->
            withConfigEnvironment { environment ->
                val scope = newScope(environment = environment, spec = spec)
                scope.activate()
                assertIs<ContentState.Content<Unit>>(scope.state.value.load)
                assertEquals(1, configReads(environment), "${spec.pageId} 激活只读取一次主配置")
                val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
                assertEquals(spec.pageId, content.pageId)
                assertEquals(spec.sections, content.sections.map { section -> section.section })
                assertEquals(spec.blocks.map { block -> block.id }.toSet(), content.blocks.keys)
                assertTrue(!scope.state.value.hasDraft)
                assertIs<CapsuleState.Synced>(scope.state.value.capsule)
            }
        }
    }

    @Test
    fun editingAFieldMarksItsPageAndBlockDirty() {
        ComposedPages.all.forEach { spec ->
            withConfigEnvironment { environment ->
                val scope = newScope(environment = environment, spec = spec)
                scope.activate()
                val edit: Edit = requireNotNull(editsOf(spec)[spec.sections.first()])
                scope.handle(EditScopeCommand.UpdateField(edit.path, edit.value))

                assertTrue(scope.state.value.hasDraft, "${spec.pageId} 编辑后有草稿")
                assertEquals(setOf(spec.pageId.value), scope.state.value.dirtyPageIds)
                assertIs<CapsuleState.Unsaved>(scope.state.value.capsule)
                val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
                val block = assertNotNull(spec.blockOf(edit.path))
                assertEquals(true, content.blocks[block.id]?.dirty, "${spec.pageId} 的块 ${block.id} 应标为已修改")
                spec.blocks
                    .filter { candidate -> candidate.id != block.id }
                    .forEach { other -> assertEquals(false, content.blocks[other.id]?.dirty) }
            }
        }
    }

    @Test
    fun messagesPageSubmitsAllSectionsInOrderWithSectionBodies() {
        withConfigEnvironment { environment ->
            ComposedPages.Messages.sections.forEach { section -> routeSectionSave(environment = environment, section = section) }
            val scope = newScope(environment = environment, spec = ComposedPages.Messages)
            scope.activate()
            val edits: Map<String, Edit> = editsOf(ComposedPages.Messages)
            ComposedPages.Messages.sections.forEach { section ->
                val edit: Edit = requireNotNull(edits[section])
                scope.handle(EditScopeCommand.UpdateField(edit.path, edit.value))
            }

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertTrue(outcome.failures.isEmpty(), "提交失败：${outcome.failures}")
            assertEquals(
                ComposedPages.Messages.sections.map { section -> "/api/webui/config/bot/section/$section" },
                postPaths(environment),
            )
            val bodies: List<JsonObject> = postBodies(environment)
            bodies.zip(ComposedPages.Messages.sections).forEach { (body, section) ->
                val edit: Edit = requireNotNull(edits[section])
                assertEquals(
                    edit.value,
                    valueAt(body, edit.path.segments.drop(1)),
                    "$section 的提交体应包含修改后的 ${edit.path}",
                )
            }
            assertTrue(!scope.state.value.hasDraft)
            assertIs<CapsuleState.Saved>(scope.state.value.capsule)
        }
    }

    @Test
    fun failedUnitDoesNotStopLaterUnitsAndMarksOnlyDirtyBlocks() {
        withConfigEnvironment { environment ->
            ComposedPages.Messages.sections.forEach { section ->
                if (section == "visual") {
                    environment.server.on("POST", "/api/webui/config/bot/section/$section") {
                        FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
                    }
                } else {
                    routeSectionSave(environment = environment, section = section)
                }
            }
            val scope = newScope(environment = environment, spec = ComposedPages.Messages)
            scope.activate()
            val edits: Map<String, Edit> = editsOf(ComposedPages.Messages)
            listOf("message_receive", "visual", "response_post_process").forEach { section ->
                val edit: Edit = requireNotNull(edits[section])
                scope.handle(EditScopeCommand.UpdateField(edit.path, edit.value))
            }

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertEquals(listOf("visual"), outcome.failures.map { failure -> failure.unitId })
            assertEquals(
                listOf(
                    "/api/webui/config/bot/section/message_receive",
                    "/api/webui/config/bot/section/visual",
                    "/api/webui/config/bot/section/response_post_process",
                ),
                postPaths(environment),
                "失败单元之后仍要提交后续单元",
            )
            assertEquals(setOf(ComposedPageId.Messages.value), scope.state.value.failedPageIds)
            val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            assertEquals(false, content.blocks["message-filter"]?.failed, "已保存的单元对应块不标红")
            assertEquals(true, content.blocks["visual"]?.failed)
            assertEquals(false, content.blocks["reply-processing"]?.failed, "后续单元写成功后不再标红")
            assertTrue(scope.state.value.hasDraft, "失败单元的草稿保留")
            val jump = assertNotNull(outcome.jump)
            assertEquals(ComposedPageId.Messages.value, jump.pageId)
            assertNotNull(jump.field)
        }
    }

    @Test
    fun discardClearsDraftFailuresAndBlockStates() {
        withConfigEnvironment { environment ->
            environment.server.on("POST", "/api/webui/config/bot/section/a_memorix") {
                FakeResponse(status = 500, body = """{"detail": "模拟失败"}""")
            }
            val scope = newScope(environment = environment, spec = ComposedPages.Memory)
            scope.activate()
            val edit: Edit = requireNotNull(editsOf(ComposedPages.Memory)["a_memorix"])
            scope.handle(EditScopeCommand.UpdateField(edit.path, edit.value))
            scope.submit(includeAdvancedErrors = true)
            assertIs<CapsuleState.Failed>(scope.state.value.capsule)

            scope.discard()
            assertTrue(!scope.state.value.hasDraft)
            assertTrue(
                scope.state.value.failures
                    .isEmpty(),
            )
            assertTrue(
                scope.state.value.dirtyPageIds
                    .isEmpty(),
            )
            assertTrue(
                scope.state.value.failedPageIds
                    .isEmpty(),
            )
            val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            assertTrue(content.blocks.values.none { block -> block.dirty || block.failed || block.invalid })
            assertIs<CapsuleState.Synced>(scope.state.value.capsule)
        }
    }

    @Test
    fun refreshKeepsModifiedValues() {
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, spec = ComposedPages.Identity)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("本地值")))
            scope.refresh()

            val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            val view =
                assertNotNull(
                    content.sections
                        .first { section -> section.section == "bot" }
                        .form
                        .fieldView(field("bot.nickname")),
                )
            assertEquals(JsonPrimitive("本地值"), view.state.current)
            assertTrue(scope.state.value.hasDraft)
        }
    }

    @Test
    fun updateFieldOutsideSpecIsProgrammingError() {
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, spec = ComposedPages.Identity)
            scope.activate()
            assertFailsWith<IllegalArgumentException> {
                scope.handle(EditScopeCommand.UpdateField(field("bot.platform"), JsonPrimitive("qq")))
            }
            assertFailsWith<IllegalArgumentException> {
                scope.handle(EditScopeCommand.UpdateField(field("chat.max_context_size"), JsonPrimitive(12)))
            }
        }
    }

    @Test
    fun dismissPendingSaveClearsEveryPendingDiff() {
        withConfigEnvironment(
            configBodies =
                listOf(
                    Fixtures.read("config", "bot-config-full"),
                    """{"success": true, "config": {"bot": {"nickname": "服务端新值"}}}""",
                ),
        ) { environment ->
            routeSectionSave(environment = environment, section = "bot")
            val scope = newScope(environment = environment, spec = ComposedPages.Identity)
            scope.activate()
            scope.handle(EditScopeCommand.UpdateField(field("bot.nickname"), JsonPrimitive("本地值")))

            val awaiting = scope.submit(includeAdvancedErrors = true)
            assertTrue(awaiting.awaitingConfirmation)
            assertEquals(1, scope.state.value.pendingBaseline.size)
            val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            assertTrue(content.pendingDiff.isNotEmpty())
            assertTrue(postPaths(environment).isEmpty(), "确认前不写入")

            scope.handle(EditScopeCommand.DismissPendingSave)
            assertTrue(
                scope.state.value.pendingBaseline
                    .isEmpty(),
            )
            val dismissed = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            assertTrue(dismissed.pendingDiff.isEmpty())
            assertTrue(scope.state.value.hasDraft, "关闭差异确认保留草稿")
        }
    }

    @Test
    fun memoryActivationExposesPlatformOptionsWithoutBotDraft() =
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, spec = ComposedPages.Memory)
            scope.activate()
            assertEquals(listOf("qq"), scope.state.value.platformOptions)
            assertTrue(!scope.state.value.hasDraft, "平台列表不建草稿")
            assertTrue(
                scope.state.value.dirtyPageIds
                    .isEmpty(),
            )
            val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            assertTrue(content.sections.none { section -> section.section == "bot" })
        }

    @Test
    fun blockStatusDotPriorityIsFailureThenInvalidThenDirty() {
        assertEquals(ComposedBlockStatus.None, ComposedBlockUi().status())
        assertEquals(ComposedBlockStatus.Dirty, ComposedBlockUi(dirty = true).status())
        assertEquals(ComposedBlockStatus.Invalid, ComposedBlockUi(dirty = true, invalid = true).status())
        assertEquals(
            ComposedBlockStatus.Failed,
            ComposedBlockUi(dirty = true, invalid = true, failed = true).status(),
        )
        assertEquals(ComposedBlockStatus.Invalid, ComposedBlockUi(invalid = true).status())
        assertEquals(ComposedBlockStatus.Failed, ComposedBlockUi(failed = true).status())
    }

    @Test
    fun identityPromptEditsMarkPromptBlockDirtyAndSubmitChatSection() {
        withConfigEnvironment { environment ->
            routeSectionSave(environment = environment, section = "chat")
            val scope = newScope(environment = environment, spec = ComposedPages.Identity)
            scope.activate()
            val promptPath = field("chat.reply_style.group_chat_prompt")
            scope.handle(EditScopeCommand.UpdateField(promptPath, JsonPrimitive("测试群聊提示词")))

            val content = assertIs<EditScopeContent.Composed>(scope.state.value.content)
            assertEquals(true, content.blocks["prompt"]?.dirty)
            assertEquals(false, content.blocks["name"]?.dirty)
            assertEquals(false, content.blocks["persona"]?.dirty)

            val outcome = scope.submit(includeAdvancedErrors = true)
            assertTrue(outcome.failures.isEmpty())
            assertEquals(listOf("/api/webui/config/bot/section/chat"), postPaths(environment))
            assertEquals(
                JsonPrimitive("测试群聊提示词"),
                valueAt(postBodies(environment).single(), listOf("reply_style", "group_chat_prompt")),
            )
        }
    }

    @Test
    fun chatPageRejectsPromptMovedToIdentity() {
        withConfigEnvironment { environment ->
            val scope = newScope(environment = environment, spec = ComposedPages.Chat)
            scope.activate()
            assertFailsWith<IllegalArgumentException> {
                scope.handle(EditScopeCommand.UpdateField(field("chat.reply_style.group_chat_prompt"), JsonPrimitive("越界提示词")))
            }
        }
    }

    private fun newScope(
        environment: TestSessionEnvironment,
        spec: ComposedPageSpec,
    ): ComposedEditScope =
        ComposedEditScope(
            spec = specOf(spec.tabId),
            schema = testSchema(),
            repository = repositoryOf(environment),
            page = spec,
        )

    private fun routeSectionSave(
        environment: TestSessionEnvironment,
        section: String,
    ) {
        environment.server.on("POST", "/api/webui/config/bot/section/$section") {
            FakeResponse(body = Fixtures.read("config", "section-saved"))
        }
    }

    private fun configReads(environment: TestSessionEnvironment): Int =
        environment.requests().count { request ->
            request.method == "GET" && request.url.encodedPath == "/api/webui/config/bot"
        }

    private fun postPaths(environment: TestSessionEnvironment): List<String> =
        environment
            .requests()
            .filter { request -> request.method == "POST" }
            .map { request -> request.url.encodedPath }

    private fun postBodies(environment: TestSessionEnvironment): List<JsonObject> =
        environment
            .requests()
            .filter { request -> request.method == "POST" }
            .map { request -> ContractJson.parseToJsonElement(request.body?.utf8().orEmpty()).jsonObject }

    private fun valueAt(
        root: JsonElement,
        segments: List<String>,
    ): JsonElement? {
        var current: JsonElement = root
        segments.forEach { segment ->
            val element: JsonObject = current as? JsonObject ?: return null
            current = element[segment] ?: return null
        }
        return current
    }

    private fun editsOf(spec: ComposedPageSpec): Map<String, Edit> =
        when (spec.pageId) {
            ComposedPageId.Identity -> {
                mapOf(
                    "bot" to Edit(field("bot.nickname"), JsonPrimitive("本地值")),
                    "personality" to Edit(field("personality.personality"), JsonPrimitive("测试人设")),
                    "chat" to Edit(field("chat.reply_style.group_chat_prompt"), JsonPrimitive("测试提示词")),
                )
            }

            ComposedPageId.Chat -> {
                mapOf("chat" to Edit(field("chat.enable_reply_at"), JsonPrimitive(false)))
            }

            ComposedPageId.Memory -> {
                mapOf(
                    "a_memorix" to Edit(field("a_memorix.plugin.enabled"), JsonPrimitive(false)),
                    "expression" to Edit(field("expression.learning_list"), JsonArray(emptyList())),
                    "jargon" to Edit(field("jargon.learning_list"), JsonArray(emptyList())),
                    "emoji" to Edit(field("emoji.steal_emoji"), JsonPrimitive(false)),
                )
            }

            ComposedPageId.Messages -> {
                mapOf(
                    "voice" to Edit(field("voice.enable_asr"), JsonPrimitive(true)),
                    "message_receive" to
                        Edit(
                            field("message_receive.ban_words"),
                            JsonArray(listOf(JsonPrimitive("违禁词"))),
                        ),
                    "visual" to Edit(field("visual.handle_oversized_images"), JsonPrimitive(false)),
                    "response_post_process" to
                        Edit(
                            field("response_post_process.enable_response_post_process"),
                            JsonPrimitive(false),
                        ),
                    "response_splitter" to Edit(field("response_splitter.enable"), JsonPrimitive(false)),
                    "chinese_typo" to Edit(field("chinese_typo.enable"), JsonPrimitive(false)),
                )
            }
        }

    private data class Edit(
        val path: FieldPath,
        val value: JsonElement,
    )
}

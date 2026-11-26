package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope

import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.field
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testConfig
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 单个分区的草稿（docs/ARCHITECTURE.md §11.8）。 */
class SectionDraftTest {
    @Test
    fun formUsesRootedPathsAndReportsModifications() {
        val draft = newDraft("bot")
        draft.updateField(field("bot.nickname"), JsonPrimitive("麦子"))
        assertEquals(listOf(field("bot.nickname")), draft.modifiedPaths())
        val submission: JsonObject = draft.submissionOf()
        assertEquals("麦子", submission["nickname"]?.jsonPrimitive?.content)
        assertTrue(draft.isDirty())
    }

    @Test
    fun serverBaselineKeepsLocalEditsAndBuildsDiff() {
        val draft = newDraft("bot")
        draft.updateField(field("bot.nickname"), JsonPrimitive("本地"))
        val server: JsonObject =
            JsonObject(
                mapOf(
                    "nickname" to JsonPrimitive("服务端"),
                    "alias_names" to JsonPrimitive("服务端别名"),
                ),
            )
        draft.applyServerBaseline(server)
        assertTrue(draft.isDirty(), "基线变化后保留本地修改")
        assertEquals(listOf(field("bot.nickname")), draft.modifiedPaths())
        assertTrue(draft.pendingDiff.isNotEmpty(), "基线变化应产生差异")
        assertEquals("本地", draft.submissionOf()["nickname"]?.jsonPrimitive?.content)
    }

    @Test
    fun rebaseKeepsLocalEditsWithoutDiffEntry() {
        val draft = newDraft("bot")
        draft.updateField(field("bot.nickname"), JsonPrimitive("本地"))
        draft.rebase(JsonObject(mapOf("nickname" to JsonPrimitive("服务端"))))
        assertTrue(draft.isDirty())
        assertTrue(draft.pendingDiff.isEmpty())
        assertEquals("本地", draft.submissionOf()["nickname"]?.jsonPrimitive?.content)
    }

    @Test
    fun serverValidationErrorsLandOnFields() {
        val draft = newDraft("bot")
        draft.applyServerErrors(
            listOf(FieldError(location = listOf("body", "bot", "nickname"), message = "不能为空", type = "value_error")),
        )
        val state = assertNotNull(draft.formView().fieldState(FieldPath.parse("bot.nickname")))
        assertEquals("不能为空", state.serverError)
    }

    @Test
    fun discardReturnsToBaseline() {
        val draft = newDraft("bot")
        val original: String =
            assertNotNull(draft.formView().fieldState(FieldPath.parse("bot.nickname")))
                .current
                ?.let { value ->
                    value.toString()
                }.orEmpty()
        draft.updateField(field("bot.nickname"), JsonPrimitive("本地"))
        draft.discard()
        assertTrue(!draft.isDirty())
        assertEquals(
            original,
            draft
                .formView()
                .fieldState(FieldPath.parse("bot.nickname"))
                ?.current
                ?.toString(),
        )
    }

    private fun newDraft(section: String): SectionDraft =
        SectionDraft(
            section = section,
            schema = testSchema(),
            initialSection = testConfig()[section]?.jsonObject ?: JsonObject(emptyMap()),
            onChanged = {},
        )
}

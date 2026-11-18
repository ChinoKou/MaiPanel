package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 对象列表、键值对、原始 JSON 与表单投影（docs/ARCHITECTURE.md §11.8）。 */
class FormControlTest {
    @Test
    fun adapterPicksStructuredControls() {
        val schema: ConfigSchemaDto =
            ConfigSchemaDto(
                fields =
                    listOf(
                        FieldSchemaDto(name = "groups", type = "array"),
                        FieldSchemaDto(name = "headers", type = "object"),
                        FieldSchemaDto(name = "prompt", type = "string", widget = "textarea", textareaRows = 6),
                        FieldSchemaDto(name = "raw", type = "array"),
                        FieldSchemaDto(name = "advanced_value", type = "string", advanced = true),
                    ),
                nested = mapOf("groups" to ConfigSchemaDto(fields = listOf(FieldSchemaDto(name = "name", type = "string")))),
            )

        val fields: List<FormField> = formFieldsOf(schema, FieldPath(listOf("bot")))

        val groups: FormField = fields.single { field -> field.path.segments.last() == "groups" }
        assertTrue(groups.control is FormControl.ObjectList)
        val headers: FormField = fields.single { field -> field.path.segments.last() == "headers" }
        assertEquals(FormControl.KeyValuePairs, headers.control)
        val prompt: FormField = fields.single { field -> field.path.segments.last() == "prompt" }
        assertEquals(FormControl.TextArea(rows = 6), prompt.control)
        val raw: FormField = fields.single { field -> field.path.segments.last() == "raw" }
        assertEquals(FormControl.RawJson, raw.control)
        val advanced: FormField = fields.single { field -> field.path.segments.last() == "advanced_value" }
        assertTrue(advanced.advanced)
    }

    @Test
    fun objectListAndKeyValueSubmitWholeValues() {
        val fields: List<FormField> =
            listOf(
                FormField(
                    path = FieldPath(listOf("bot", "groups")),
                    label = "分组",
                    control = FormControl.ObjectList(ConfigSchemaDto(fields = listOf(FieldSchemaDto(name = "name", type = "string")))),
                ),
                FormField(
                    path = FieldPath(listOf("bot", "headers")),
                    label = "键值对",
                    control = FormControl.KeyValuePairs,
                ),
            )
        val baseline: JsonObject =
            JsonObject(
                mapOf(
                    "bot" to
                        JsonObject(
                            mapOf(
                                "groups" to JsonArray(listOf(JsonObject(mapOf("name" to JsonPrimitive("a"))))),
                                "headers" to JsonObject(mapOf("X-Test" to JsonPrimitive("1"))),
                            ),
                        ),
                ),
            )
        var state: FormState = FormState(baseline = baseline, fields = fields)

        state = state.update(FieldPath(listOf("bot", "groups")), JsonArray(listOf(JsonObject(mapOf("name" to JsonPrimitive("b"))))))
        state = state.update(FieldPath(listOf("bot", "headers")), JsonObject(mapOf("X-New" to JsonPrimitive("2"))))

        val submitted: JsonObject = (state.toSubmission()["bot"] as? JsonObject) ?: error("缺少 bot 节")
        assertEquals(
            "b",
            submitted["groups"]
                ?.jsonArray
                ?.single()
                ?.jsonObject
                ?.get("name")
                ?.jsonPrimitive
                ?.content,
        )
        assertEquals(
            "2",
            submitted["headers"]
                ?.jsonObject
                ?.get("X-New")
                ?.jsonPrimitive
                ?.content,
        )
    }

    @Test
    fun rawJsonInvalidKeepsTextAndReportsOffset() {
        val field: FormField =
            FormField(path = FieldPath(listOf("bot", "raw")), label = "JSON", control = FormControl.RawJson)
        val baseline: JsonObject = JsonObject(mapOf("bot" to JsonObject(mapOf("raw" to JsonObject(emptyMap())))))
        val state: FormState =
            FormState(
                baseline = baseline,
                fields = listOf(field),
            ).update(FieldPath(listOf("bot", "raw")), JsonPrimitive("{\"a\": }"))

        val error = state.fieldState(FieldPath(listOf("bot", "raw")))?.localError
        assertTrue(error is FormError.InvalidJson)
        assertTrue("解析失败应给出可标出的位置", (error as FormError.InvalidJson).offset >= 0)
        assertEquals("{\"a\": }", state.rawText(FieldPath(listOf("bot", "raw"))))
    }

    @Test
    fun viewStateHidesPasswordAndTracksModified() {
        val fields: List<FormField> =
            listOf(
                FormField(path = FieldPath(listOf("bot", "nickname")), label = "昵称", control = FormControl.Text),
                FormField(path = FieldPath(listOf("bot", "api_key")), label = "密钥", control = FormControl.Password),
            )
        val baseline: JsonObject =
            JsonObject(mapOf("bot" to JsonObject(mapOf("nickname" to JsonPrimitive("麦麦"), "api_key" to JsonPrimitive("saved")))))
        val state: FormState =
            FormState(baseline = baseline, fields = fields)
                .update(FieldPath(listOf("bot", "nickname")), JsonPrimitive("麦子"))
                .update(FieldPath(listOf("bot", "api_key")), JsonPrimitive("new-secret"))

        val view: FormViewState = state.viewState()

        assertEquals(
            "麦子",
            view
                .fieldState(FieldPath(listOf("bot", "nickname")))
                ?.current
                ?.jsonPrimitive
                ?.content,
        )
        assertNull("密码值不进入投影", view.fieldState(FieldPath(listOf("bot", "api_key")))?.current)
        assertTrue("密码输入按已修改显示", view.fieldView(FieldPath(listOf("bot", "api_key")))?.modified == true)
        assertNotNull(view.fieldView(FieldPath(listOf("bot", "nickname"))))
    }
}

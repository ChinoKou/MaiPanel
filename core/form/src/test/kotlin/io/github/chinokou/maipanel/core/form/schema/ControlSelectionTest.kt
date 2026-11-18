package io.github.chinokou.maipanel.core.form.schema

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldItemsDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldFormat
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.sliderSteps
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 控件选择与本地校验（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
class ControlSelectionTest {
    private val root: FieldPath = FieldPath(listOf("bot"))

    @Test
    fun everyWidgetMapsToItsControl() {
        val fields: Map<String, FormControl> =
            listOf(
                FieldSchemaDto(name = "text", type = "string", widget = "input"),
                FieldSchemaDto(name = "number", type = "number", widget = "number"),
                FieldSchemaDto(name = "password", type = "string", widget = "password"),
                FieldSchemaDto(name = "switch", type = "boolean", widget = "switch"),
                FieldSchemaDto(name = "textarea", type = "string", widget = "textarea", textareaRows = 6),
                FieldSchemaDto(name = "select", type = "select", widget = "select", options = listOf("a", "b")),
                FieldSchemaDto(name = "slider", type = "number", widget = "slider", minValue = 0.0, maxValue = 2.0),
                FieldSchemaDto(
                    name = "discrete",
                    type = "string",
                    widget = "discrete-slider",
                    options = listOf("low", "high"),
                ),
                FieldSchemaDto(name = "tags", type = "array", widget = "tags", items = FieldItemsDto("string")),
                FieldSchemaDto(name = "comma", type = "string", widget = "comma-list"),
                FieldSchemaDto(name = "talk", type = "string", widget = "talk-time"),
                FieldSchemaDto(name = "custom", type = "object", widget = "custom"),
            ).let { list ->
                formFieldsOf(ConfigSchemaDto(fields = list), root, language = "zh_CN")
                    .associate { field -> field.path.segments.last() to field.control }
            }

        assertEquals(FormControl.Text, fields.getValue("text"))
        assertEquals(FormControl.Number(integer = false), fields.getValue("number"))
        assertEquals(FormControl.Password, fields.getValue("password"))
        assertEquals(FormControl.Switch, fields.getValue("switch"))
        assertEquals(FormControl.TextArea(rows = 6), fields.getValue("textarea"))
        assertEquals(FormControl.Select, fields.getValue("select"))
        assertEquals(FormControl.Slider, fields.getValue("slider"))
        assertEquals(FormControl.DiscreteSlider, fields.getValue("discrete"))
        assertEquals(FormControl.Tags, fields.getValue("tags"))
        assertEquals(FormControl.CommaList, fields.getValue("comma"))
        assertEquals(FormControl.Text, fields.getValue("talk"))
        assertEquals(FormControl.KeyValuePairs, fields.getValue("custom"))
    }

    @Test
    fun missingOrUnknownWidgetFallsBackToType() {
        val fields: List<FormField> =
            formFieldsOf(
                ConfigSchemaDto(
                    fields =
                        listOf(
                            FieldSchemaDto(name = "plain", type = "string"),
                            FieldSchemaDto(name = "flag", type = "boolean"),
                            FieldSchemaDto(name = "count", type = "integer"),
                            FieldSchemaDto(name = "ratio", type = "number"),
                            FieldSchemaDto(name = "choice", type = "select", options = listOf("a")),
                            FieldSchemaDto(name = "object", type = "object", widget = "unknown-widget"),
                            FieldSchemaDto(name = "array", type = "array", widget = "unknown-widget"),
                        ),
                ),
                root,
                language = "zh_CN",
            )

        assertEquals(FormControl.Text, fields.single { it.path.segments.last() == "plain" }.control)
        assertEquals(FormControl.Switch, fields.single { it.path.segments.last() == "flag" }.control)
        assertEquals(
            FormControl.Number(integer = true),
            fields.single { it.path.segments.last() == "count" }.control,
        )
        assertEquals(
            FormControl.Number(integer = false),
            fields.single { it.path.segments.last() == "ratio" }.control,
        )
        assertEquals(FormControl.Select, fields.single { it.path.segments.last() == "choice" }.control)
        assertEquals(FormControl.KeyValuePairs, fields.single { it.path.segments.last() == "object" }.control)
        assertEquals(FormControl.RawJson, fields.single { it.path.segments.last() == "array" }.control)
    }

    @Test
    fun emptySchemaIsOneRawJsonField() {
        val fields: List<FormField> =
            formFieldsOf(
                schema = ConfigSchemaDto(className = "Empty", uiLabel = "空配置"),
                root = FieldPath(listOf("bot")),
                language = "zh_CN",
            )

        val field: FormField = fields.single()
        assertEquals(FormControl.RawJson, field.control)
        assertEquals(FieldPath(listOf("bot")), field.path)
        assertEquals("空配置", field.label)
    }

    @Test
    fun talkTimeCarriesFormatValidation() {
        val field: FormField =
            formFieldsOf(
                ConfigSchemaDto(fields = listOf(FieldSchemaDto(name = "chat_time", type = "string", widget = "talk-time"))),
                root,
                language = "zh_CN",
            ).single()

        assertEquals(FieldFormat.TalkTime, field.format)
        val state: FormState = FormState(baseline = JsonObject(emptyMap()), fields = listOf(field))
        val path: FieldPath = field.path

        assertTrue(state.update(path, JsonPrimitive("08:00-23:00")).fieldState(path)?.localError == null)
        assertTrue(state.update(path, JsonPrimitive("*")).fieldState(path)?.localError == null)
        assertTrue(state.update(path, JsonPrimitive("")).fieldState(path)?.localError == null)
        assertEquals(
            io.github.chinokou.maipanel.core.form.model.FormError.TalkTimeFormat,
            state.update(path, JsonPrimitive("8点")).fieldState(path)?.localError,
        )
    }

    @Test
    fun passwordControlDoesNotShowBaselineValue() {
        val field: FormField =
            formFieldsOf(
                ConfigSchemaDto(fields = listOf(FieldSchemaDto(name = "secret", type = "string", widget = "password"))),
                root,
                language = "zh_CN",
            ).single()
        val baseline: JsonObject = buildJsonObject { put("bot", buildJsonObject { put("secret", "hunter2") }) }

        val state: FormState = FormState(baseline = baseline, fields = listOf(field))

        assertEquals(FormControl.Password, field.control)
        assertNull(state.fieldState(field.path)?.current)
        assertNull(state.fieldState(field.path)?.baseline)
    }

    @Test
    fun sliderStepsComeFromStepSize() {
        val field: FormField =
            formFieldsOf(
                ConfigSchemaDto(
                    fields =
                        listOf(
                            FieldSchemaDto(
                                name = "temperature",
                                type = "number",
                                widget = "slider",
                                minValue = 0.0,
                                maxValue = 1.0,
                                step = 0.1,
                            ),
                        ),
                ),
                root,
                language = "zh_CN",
            ).single()

        assertEquals(FormControl.Slider, field.control)
        assertEquals(0.0..1.0, field.range)
        assertEquals("0 到 1 按 0.1 步长应有 9 个停顿", 9, field.sliderSteps())
    }
}

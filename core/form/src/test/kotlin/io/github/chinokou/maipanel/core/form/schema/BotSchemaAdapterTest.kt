package io.github.chinokou.maipanel.core.form.schema

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaResponseDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 真实 schema 的表单字段生成（docs/ARCHITECTURE.md §11.8 第 2 条）。 */
class BotSchemaAdapterTest {
    private val schema: ConfigSchemaDto = fixtureSchema()

    @Test
    fun botSectionFieldsFollowSchema() {
        val fields: List<FormField> =
            formFieldsOf(schema = botSchema(), root = FieldPath(listOf("bot")), language = "zh_CN")

        assertEquals(
            listOf("platform", "qq_account", "platforms", "nickname", "alias_names"),
            fields.map { field -> field.path.segments.last() },
        )
        assertEquals("机器人昵称", fields.single { field -> field.path.segments.last() == "nickname" }.label)
        assertEquals(
            "数组字段按原始 JSON 编辑",
            FormControl.RawJson,
            fields.single { field -> field.path.segments.last() == "platforms" }.control,
        )
        assertTrue(fields.single { field -> field.path.segments.last() == "alias_names" }.advanced)
        assertEquals(FieldPath(listOf("bot", "nickname")), fields.first { field -> field.path.segments.last() == "nickname" }.path)
    }

    @Test
    fun personalityFieldsFollowSchema() {
        val fields: List<FormField> =
            formFieldsOf(schema = personalitySchema(), root = FieldPath(listOf("personality")), language = "zh_CN")

        val profiles: FormField = fields.single { field -> field.path.segments.last() == "profiles" }
        assertEquals("profiles", profiles.path.segments.last())
        assertEquals("对象数组按原始 JSON 编辑", FormControl.RawJson, profiles.control)
        assertEquals(
            FormControl.TextArea(rows = 1),
            fields.single { field -> field.path.segments.last() == "personality" }.control,
        )
        val probability: FormField = fields.single { field -> field.path.segments.last() == "multiple_probability" }
        assertEquals(FormControl.Slider, probability.control)
        assertEquals(0.0..1.0, probability.range)
        assertEquals(0.0, probability.minValue)
        assertEquals(1.0, probability.maxValue)
        assertTrue(probability.advanced)
    }

    @Test
    fun objectWithNestedSchemaBecomesGroupOnly() {
        val nested: ConfigSchemaDto =
            ConfigSchemaDto(
                fields = listOf(FieldSchemaDto(name = "inner", type = "string", label = null)),
            )
        val rootSchema: ConfigSchemaDto =
            ConfigSchemaDto(
                fields =
                    listOf(
                        FieldSchemaDto(name = "group", type = "object", label = JsonPrimitive("分组")),
                        FieldSchemaDto(name = "plain", type = "string"),
                    ),
                nested = mapOf("group" to nested),
            )

        val fields: List<FormField> = formFieldsOf(schema = rootSchema, root = FieldPath(listOf("bot")), language = "zh_CN")

        assertEquals(listOf("inner", "plain"), fields.map { field -> field.path.segments.last() })
        assertEquals("分组", fields.first().section)
        assertEquals(null, fields.first { field -> field.path.segments.last() == "plain" }.section)
    }

    @Test
    fun arrayWithNestedSchemaStaysRawJson() {
        val element: ConfigSchemaDto = ConfigSchemaDto(fields = listOf(FieldSchemaDto(name = "name", type = "string")))
        val rootSchema: ConfigSchemaDto =
            ConfigSchemaDto(
                fields = listOf(FieldSchemaDto(name = "profiles", type = "array", items = null)),
                nested = mapOf("profiles" to element),
            )

        val fields: List<FormField> = formFieldsOf(schema = rootSchema, root = FieldPath(listOf("personality")), language = "zh_CN")

        val profiles: FormField = fields.single()
        assertEquals(FormControl.RawJson, profiles.control)
        assertEquals("数组字段不生成单实例分组", null, profiles.section)
    }

    private fun botSchema(): ConfigSchemaDto = schema.nested.getValue("bot")

    private fun personalitySchema(): ConfigSchemaDto = schema.nested.getValue("personality")

    private fun fixtureSchema(): ConfigSchemaDto =
        ContractJson
            .decodeFromString(
                ConfigSchemaResponseDto.serializer(),
                Fixtures.read("config", "bot-schema"),
            ).schema
}

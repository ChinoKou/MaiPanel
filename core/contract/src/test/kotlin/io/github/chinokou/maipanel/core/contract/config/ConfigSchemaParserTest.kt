package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** schema 字段的标签、控件建议、类型与联动归一（docs/ARCHITECTURE.md §11.8、§11.9 第 1 条）。 */
class ConfigSchemaParserTest {
    @Test
    fun localizedLabelReadsEveryLanguage() {
        val field: FieldSchemaDto =
            FieldSchemaDto(
                name = "nickname",
                type = "string",
                label =
                    buildJsonObject {
                        put("zh_CN", "机器人昵称")
                        put("en_US", "Bot nickname")
                        put("ja_JP", "ボットのニックネーム")
                    },
            )

        assertEquals(
            mapOf("zh_CN" to "机器人昵称", "en_US" to "Bot nickname", "ja_JP" to "ボットのニックネーム"),
            field.localizedLabel(),
        )
    }

    @Test
    fun localizedLabelPutsPlainStringInEmptyKey() {
        val field: FieldSchemaDto = FieldSchemaDto(name = "nickname", type = "string", label = JsonPrimitive("昵称"))

        assertEquals(mapOf("" to "昵称"), field.localizedLabel())
    }

    @Test
    fun localizedLabelIgnoresNonStringValues() {
        val field: FieldSchemaDto =
            FieldSchemaDto(
                name = "nickname",
                type = "string",
                label = buildJsonObject { put("zh_CN", 1) },
            )

        assertEquals(emptyMap(), field.localizedLabel())
    }

    @Test
    fun localizedLabelWithoutLabelIsEmpty() {
        val field: FieldSchemaDto = FieldSchemaDto(name = "nickname", type = "string")

        assertEquals(emptyMap(), field.localizedLabel())
    }

    @Test
    fun widgetHintKeepsUnknownValues() {
        assertEquals("slider", FieldSchemaDto(name = "temperature", type = "number", widget = "slider").widgetHint())
        assertEquals(
            "unknown-widget",
            FieldSchemaDto(name = "custom", type = "object", widget = "unknown-widget").widgetHint(),
        )
        assertNull(FieldSchemaDto(name = "platform", type = "string").widgetHint())
        assertNull(FieldSchemaDto(name = "platform", type = "string", widget = "  ").widgetHint())
    }

    @Test
    fun defaultValueIsNullWhenMissing() {
        assertNull(FieldSchemaDto(name = "platforms", type = "array").defaultValue())
        assertEquals(
            "麦麦",
            FieldSchemaDto(name = "nickname", type = "string", default = JsonPrimitive("麦麦")).defaultValue()?.let { element ->
                (element as JsonPrimitive).content
            },
        )
    }

    @Test
    fun fieldKindClassifiesEveryKnownType() {
        val kinds: List<Pair<String, ConfigFieldKind>> =
            listOf(
                "array" to ConfigFieldKind.ArrayKind,
                "object" to ConfigFieldKind.ObjectKind,
                "boolean" to ConfigFieldKind.BooleanKind,
                "integer" to ConfigFieldKind.IntegerKind,
                "number" to ConfigFieldKind.NumberKind,
                "string" to ConfigFieldKind.StringKind,
                "select" to ConfigFieldKind.SelectKind,
            )

        kinds.forEach { (type, expected) ->
            val kind: ConfigFieldKind = fieldOf(type).fieldKind()
            assertEquals(expected, kind, "类型 $type 的分类不符")
            assertTrue(kind.isRenderable(), "已知类型应可渲染：$type")
        }
    }

    @Test
    fun unknownFieldTypeKeepsRawNameAndIsNotRenderable() {
        val kind: ConfigFieldKind = fieldOf("trace-enum").fieldKind()

        assertEquals(ConfigFieldKind.UnknownKind("trace-enum"), kind)
        assertFalse(kind.isRenderable(), "不识别的字段类型应标为不可渲染")
    }

    @Test
    fun sectionSchemaDecodesFlagsOptionsAndUnknownType() {
        val dto: ConfigSchemaResponseDto =
            ContractJson.decodeFromString(
                ConfigSchemaResponseDto.serializer(),
                Fixtures.read("config", "schema-section"),
            )
        val schema: ConfigSchemaDto = dto.schema

        assertEquals("bot", schema.subTabParent())
        assertEquals(true, schema.uiUseSubTabs)
        assertEquals("调试", schema.uiLabel)
        assertEquals(180, schema.uiOrder)
        assertEquals(8, schema.fields.size)
        assertTrue(schema.nested.isEmpty(), "浅 schema 的 nested 恒为空")

        val retro: FieldSchemaDto = schema.fieldNamed("replyer_retro_prompt") ?: error("缺少复古锁字段")
        assertTrue(retro.isReadOnly(), "复古提示词锁字段应标记为只读")
        assertFalse(retro.isHidden())
        assertEquals(false, retro.defaultValue()?.jsonPrimitive?.booleanOrNull)

        val logLevel: FieldSchemaDto = schema.fieldNamed("log_level") ?: error("缺少枚举字段")
        assertEquals(ConfigFieldKind.SelectKind, logLevel.fieldKind())
        assertEquals(listOf("debug", "info", "warning", "error"), logLevel.selectOptionValues())
        assertEquals("调试", logLevel.selectOptionLabel("debug"))
        assertEquals("输出最详细的调试信息", logLevel.selectOptionDescription("debug"))
        assertNull(logLevel.selectOptionDescription("info"), "没有说明的枚举值返回 null")
        assertEquals("unknown-option", logLevel.selectOptionLabel("unknown-option"), "没有标签时退回枚举值本身")

        val trace: FieldSchemaDto = schema.fieldNamed("trace_mode") ?: error("缺少未知类型字段")
        assertEquals(ConfigFieldKind.UnknownKind("trace-enum"), trace.fieldKind())

        assertTrue(schema.fieldNamed("internal_flag")?.isHidden() == true)
        assertNull(schema.fieldNamed("missing"), "不存在的字段返回 null")
        assertNull(schema.nestedSchemaOf(retro), "没有 nested 项的字段联动为空")
    }

    @Test
    fun nestedSchemaLinksObjectFields() {
        val dto: ConfigSchemaResponseDto =
            ContractJson.decodeFromString(
                ConfigSchemaResponseDto.serializer(),
                Fixtures.read("config", "bot-schema"),
            )
        val root: ConfigSchemaDto = dto.schema
        val personalityField: FieldSchemaDto = root.fieldNamed("personality") ?: error("缺少 personality 字段")
        val personalitySchema: ConfigSchemaDto =
            root.nestedSchemaOf(personalityField) ?: error("对象字段应联动到子配置 schema")

        assertEquals("PersonalityConfig", personalitySchema.className)
        val profilesField: FieldSchemaDto = personalitySchema.fieldNamed("profiles") ?: error("缺少 profiles 字段")
        val profiles: ConfigSchemaDto =
            personalitySchema.nestedSchemaOf(profilesField) ?: error("配置类数组字段应联动到元素类 schema")
        assertEquals("PersonalityProfile", profiles.className)
        assertEquals("object", profilesField.items?.type, "配置类数组的元素类型是 object")
    }

    @Test
    fun schemaWithoutUiParentHasNoSubTabOwner() {
        val schema: ConfigSchemaDto = ConfigSchemaDto(className = "Config", uiParent = "  ")

        assertNull(schema.subTabParent())
        assertTrue(ConfigSchemaDto().nested.isEmpty(), "缺省 nested 为空")
    }

    private fun fieldOf(type: String): FieldSchemaDto = FieldSchemaDto(name = "value", type = type)
}

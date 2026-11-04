package io.github.chinokou.maipanel.core.contract.config

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** schema 字段的标签与控件建议归一（docs/ARCHITECTURE.md §11.9 第 1 条、§11.8 第 2 条）。 */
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
}

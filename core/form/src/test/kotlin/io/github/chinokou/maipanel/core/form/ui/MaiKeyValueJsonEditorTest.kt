package io.github.chinokou.maipanel.core.form.ui

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 双模对象参数编辑器的 JSON 格式化、复杂度判断与严格解析测试。 */
class MaiKeyValueJsonEditorTest {
    @Test
    fun formatPrettyJsonObjectHandlesEmptyAndNestedObjects() {
        assertEquals("{}", formatPrettyJsonObject(JsonObject(emptyMap())))
        val nested: JsonObject =
            buildJsonObject {
                put("enable_thinking", true)
                put("budget", 4096)
            }
        val formatted: String = formatPrettyJsonObject(nested)
        assertTrue(formatted.contains("\"enable_thinking\": true"))
        assertTrue(formatted.contains("\"budget\": 4096"))
    }

    @Test
    fun containsComplexJsonValuesDetectsNonStringEntries() {
        val simple: JsonObject =
            buildJsonObject {
                put("X-Title", "MaiPanel")
                put("Accept", "application/json")
            }
        assertFalse(containsComplexJsonValues(simple))

        val withBoolean: JsonObject = buildJsonObject { put("enable_thinking", true) }
        assertTrue(containsComplexJsonValues(withBoolean))

        val withNumber: JsonObject = buildJsonObject { put("top_k", 40) }
        assertTrue(containsComplexJsonValues(withNumber))

        val withNested: JsonObject =
            buildJsonObject {
                put("thinking", buildJsonObject { put("type", "enabled") })
            }
        assertTrue(containsComplexJsonValues(withNested))

        val withArray: JsonObject =
            buildJsonObject {
                put("stop", JsonArray(listOf(JsonPrimitive("END"))))
            }
        assertTrue(containsComplexJsonValues(withArray))
    }

    @Test
    fun parseJsonObjectStrictValidatesBlankObjectsNonObjectsAndSyntaxErrors() {
        val blankResult: JsonObjectParseResult = parseJsonObjectStrict("   \n  ")
        assertTrue(blankResult is JsonObjectParseResult.Valid)
        assertEquals(JsonObject(emptyMap()), (blankResult as JsonObjectParseResult.Valid).value)

        val validResult: JsonObjectParseResult =
            parseJsonObjectStrict("""{"thinking": {"type": "enabled", "budget_tokens": 2048}, "top_k": 20}""")
        assertTrue(validResult is JsonObjectParseResult.Valid)
        assertEquals(2, (validResult as JsonObjectParseResult.Valid).value.size)

        assertTrue(parseJsonObjectStrict("""["a", "b"]""") is JsonObjectParseResult.NotObject)
        assertTrue(parseJsonObjectStrict("123") is JsonObjectParseResult.NotObject)

        val syntaxError: JsonObjectParseResult = parseJsonObjectStrict("""{"a": }""")
        assertTrue(syntaxError is JsonObjectParseResult.SyntaxError)
        assertTrue((syntaxError as JsonObjectParseResult.SyntaxError).reason.isNotBlank())
    }
}

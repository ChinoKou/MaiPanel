package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.common.json.StructuredJsonNode
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContractJsonPrettyTest {
    @Test
    fun parsesStructuredTreeAndFormatsTwoSpaceIndentedJson() {
        val raw = """{"name":"web_fetch","count":3,"enabled":true,"empty":null,"tags":["net","read"]}"""
        val doc = parseStructuredJsonDocument(raw)
        assertTrue(doc.hasStructuredTree)
        val root = assertIs<StructuredJsonNode.ObjectNode>(doc.root)
        assertEquals(5, root.entries.size)
        assertEquals(StructuredJsonNode.StringNode("web_fetch"), root.entries[0].second)
        assertEquals(StructuredJsonNode.NumberNode("3"), root.entries[1].second)
        assertEquals(StructuredJsonNode.BooleanNode(true), root.entries[2].second)
        assertEquals(StructuredJsonNode.NullNode, root.entries[3].second)
        val tags = assertIs<StructuredJsonNode.ArrayNode>(root.entries[4].second)
        assertEquals(listOf(StructuredJsonNode.StringNode("net"), StructuredJsonNode.StringNode("read")), tags.items)

        assertTrue(doc.prettyText.contains("  \"name\": \"web_fetch\""))
        assertTrue(doc.prettyText.contains("\n"))
    }

    @Test
    fun unwrapsSingleEmbeddedJsonStringAndFallsBackSafelyForPlainText() {
        val embedded = JsonPrimitive("""{"url":"https://example.com","retry":false}""")
        val doc = parseStructuredJsonFromElement(embedded)
        val obj = assertIs<StructuredJsonNode.ObjectNode>(doc.root)
        assertEquals(StructuredJsonNode.StringNode("https://example.com"), obj.entries.first().second)
        assertTrue(doc.prettyText.contains("  \"url\": \"https://example.com\""))

        val invalid = parseStructuredJsonDocument("not-a-json-payload")
        assertNull(invalid.root)
        assertFalse(invalid.hasStructuredTree)
        assertEquals("not-a-json-payload", invalid.prettyText)

        val formattedObj = formatPrettyJsonElement(JsonObject(mapOf("ok" to JsonPrimitive(true))))
        assertTrue(formattedObj.contains("  \"ok\": true"))
        assertEquals("", formatPrettyJson("   "))
    }
}

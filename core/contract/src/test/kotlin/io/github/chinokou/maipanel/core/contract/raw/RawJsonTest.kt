package io.github.chinokou.maipanel.core.contract.raw

import io.github.chinokou.maipanel.core.common.json.MaiJsonNode
import io.github.chinokou.maipanel.core.common.json.PrimitiveKind
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * 原始 JSON 解析入口（docs/ARCHITECTURE.md §11.5、§11.6 第 9 条）。
 *
 * 解析结果保留数字与字符串的原文、对象的文档顺序；非法 JSON 返回带位置与路径的失败。
 */
class RawJsonTest {
    @Test
    fun largeIntegerKeepsOriginalText() {
        val root: MaiJsonNode = parsed("""{"value": 123456789012345678901234567890}""")

        val primitive: MaiJsonNode.Primitive = root.primitiveOf("value")
        assertEquals("123456789012345678901234567890", primitive.text)
        assertEquals(PrimitiveKind.Number, primitive.kind)
    }

    @Test
    fun highPrecisionDecimalKeepsOriginalText() {
        val root: MaiJsonNode = parsed("""{"value": 0.1000000000000000055511151231257827}""")

        val primitive: MaiJsonNode.Primitive = root.primitiveOf("value")
        assertEquals("0.1000000000000000055511151231257827", primitive.text)
        assertEquals(PrimitiveKind.Number, primitive.kind)
    }

    @Test
    fun objectKeysKeepDocumentOrder() {
        val root: MaiJsonNode = parsed("""{"second": 2, "first": 1, "third": 3}""")

        val objectNode = assertIs<MaiJsonNode.Object>(root)
        assertEquals(listOf("second", "first", "third"), objectNode.entries.map { entry -> entry.key })
    }

    @Test
    fun stringAndBooleanAndNullPrimitivesKeepTheirKind() {
        val root: MaiJsonNode = parsed("""{"text": "a\nb", "flag": false, "nothing": null}""")

        val text: MaiJsonNode.Primitive = root.primitiveOf("text")
        assertEquals("a\nb", text.text)
        assertEquals(PrimitiveKind.String, text.kind)
        assertEquals(PrimitiveKind.Boolean, root.primitiveOf("flag").kind)
        assertEquals(PrimitiveKind.Null, root.primitiveOf("nothing").kind)
        assertEquals("null", root.primitiveOf("nothing").text)
    }

    @Test
    fun arrayItemsKeepOrder() {
        val root: MaiJsonNode = parsed("""{"items": [3, 1, 2]}""")

        val objectNode = assertIs<MaiJsonNode.Object>(root)
        val items: MaiJsonNode = objectNode.entries.single().value
        val array = assertIs<MaiJsonNode.Array>(items)
        assertEquals(listOf("3", "1", "2"), array.items.map { item -> assertIs<MaiJsonNode.Primitive>(item).text })
    }

    @Test
    fun invalidJsonReportsOffset() {
        val result: RawJsonResult = parseRawJson("""{"a": }""".encodeToByteArray())

        val invalid = assertIs<RawJsonResult.Invalid>(result)
        assertEquals(6, invalid.offset)
        assertTrue(invalid.message.isNotEmpty(), "非法 JSON 的失败没有说明")
    }

    @Test
    fun invalidJsonReportsPath() {
        val result: RawJsonResult = parseRawJson("""{"item": {"name": 1,}}""".encodeToByteArray())

        val invalid = assertIs<RawJsonResult.Invalid>(result)
        assertTrue(invalid.offset >= 0, "非法 JSON 没有给出字符位置")
        assertTrue(invalid.message.isNotEmpty(), "非法 JSON 的失败没有说明")
        assertTrue(invalid.path.orEmpty().startsWith("$"), "非法 JSON 的路径不是 JSONPath：${invalid.path}")
    }

    @Test
    fun emptyInputIsInvalid() {
        val invalid = assertIs<RawJsonResult.Invalid>(parseRawJson(ByteArray(0)))

        assertEquals(-1, invalid.offset)
        assertTrue(invalid.message.isNotEmpty(), "空输入没有说明")
    }

    private fun parsed(json: String): MaiJsonNode = assertIs<RawJsonResult.Parsed>(parseRawJson(json.encodeToByteArray())).root

    private fun MaiJsonNode.primitiveOf(key: String): MaiJsonNode.Primitive {
        val objectNode = assertIs<MaiJsonNode.Object>(this)
        val entry: MaiJsonNode.Object.Entry = objectNode.entries.single { candidate -> candidate.key == key }
        return assertIs<MaiJsonNode.Primitive>(entry.value)
    }
}

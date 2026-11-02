package io.github.chinokou.maipanel.core.contract.error

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 错误响应体解析的用例（docs/ARCHITECTURE.md §6.4、§6.2 的宽容解析）。 */
class ErrorBodiesTest {
    @Test
    fun stringDetail() {
        val parsed: ParsedError = parseErrorBody("""{"detail": "Token 无效或已过期"}""")

        assertEquals("Token 无效或已过期", parsed.message)
        assertTrue(parsed.fieldErrors.isEmpty())
    }

    @Test
    fun arrayDetail() {
        val parsed: ParsedError =
            parseErrorBody(
                """{"detail": [
                    {"loc": ["body", "token"], "msg": "字段必填", "type": "missing"},
                    {"loc": ["body", "items", 0], "msg": "长度超限"}
                ]}""",
            )

        assertNull(parsed.message)
        assertEquals(2, parsed.fieldErrors.size)
        val first = parsed.fieldErrors[0]
        assertEquals(listOf("body", "token"), first.location)
        assertEquals("字段必填", first.message)
        assertEquals("missing", first.type)
        val second = parsed.fieldErrors[1]
        assertEquals(listOf("body", "items", "0"), second.location)
        assertEquals("长度超限", second.message)
        assertNull(second.type)
    }

    @Test
    fun missingDetail() {
        val parsed: ParsedError = parseErrorBody("""{"other": 1}""")

        assertNull(parsed.message)
        assertTrue(parsed.fieldErrors.isEmpty())
    }

    @Test
    fun notJson() {
        val parsed: ParsedError = parseErrorBody("oops")

        assertNull(parsed.message)
        assertTrue(parsed.fieldErrors.isEmpty())
    }
}

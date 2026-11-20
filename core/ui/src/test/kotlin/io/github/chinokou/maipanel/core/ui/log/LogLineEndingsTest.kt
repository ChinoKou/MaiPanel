package io.github.chinokou.maipanel.core.ui.log

import org.junit.Test
import kotlin.test.assertEquals

/** 日志正文换行保留与规范化测试。 */
class LogLineEndingsTest {
    @Test
    fun normalizeLineEndingsPreservesExplicitLineBreaks() {
        val raw: String = "--------\r\n最近1小时统计\r\n在线 1小时\r花费 0.00¥\n--------"
        val expected: String = "--------\n最近1小时统计\n在线 1小时\n花费 0.00¥\n--------"

        assertEquals(expected, normalizeLogMessageLineEndings(raw))
    }
}

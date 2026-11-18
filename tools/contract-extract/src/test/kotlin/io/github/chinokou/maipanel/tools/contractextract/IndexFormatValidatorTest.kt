package io.github.chinokou.maipanel.tools.contractextract

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 端点索引格式校验的用例，对应 `:tools:gen-endpoints` 接受的输入约束。 */
class IndexFormatValidatorTest {
    private val domains: Set<String> = setOf("auth", "config")

    private fun index(vararg rows: String): String =
        buildString {
            appendLine("# 端点总索引")
            appendLine()
            appendLine("| 文档 | 方法 | 路径 |")
            appendLine("|---|---|---|")
            rows.forEach { row -> appendLine(row) }
        }

    private fun validRow(): String = "| [auth.md](auth.md) | GET | `/api/webui/health` |"

    @Test
    fun acceptsValidIndex() {
        val problems: List<String> =
            IndexFormatValidator.validate(
                index(
                    validRow(),
                    "| [config.md](config.md) | WEBSOCKET | `/api/webui/ws` |",
                ),
                domains,
            )

        assertEquals(emptyList(), problems)
    }

    @Test
    fun rejectsMultipleTables() {
        val markdown: String = index(validRow()) + "\n" + index(validRow())

        val problems: List<String> = IndexFormatValidator.validate(markdown, domains)

        assertTrue(problems.any { problem -> problem.contains("表格数量") })
    }

    @Test
    fun rejectsWrongHeader() {
        val markdown: String =
            """
            | 方法 | 文档 | 路径 |
            |---|---|---|
            ${validRow()}
            """.trimIndent()

        val problems: List<String> = IndexFormatValidator.validate(markdown, domains)

        assertTrue(problems.any { problem -> problem.contains("表头") })
    }

    @Test
    fun rejectsUnknownDomainDocument() {
        val problems: List<String> =
            IndexFormatValidator.validate(
                index("| [memory.md](memory.md) | GET | `/api/webui/memory` |"),
                domains,
            )

        assertTrue(problems.any { problem -> problem.contains("文档格") })
    }

    @Test
    fun rejectsMethodOutsideAllowedList() {
        val problems: List<String> =
            IndexFormatValidator.validate(
                index("| [auth.md](auth.md) | CONNECT | `/api/webui/health` |"),
                domains,
            )

        assertTrue(problems.any { problem -> problem.contains("方法 CONNECT") })
    }

    @Test
    fun rejectsPathWithoutLeadingSlash() {
        val problems: List<String> =
            IndexFormatValidator.validate(
                index("| [auth.md](auth.md) | GET | `api/webui/health` |"),
                domains,
            )

        assertTrue(problems.any { problem -> problem.contains("路径格") })
    }

    @Test
    fun rejectsDuplicateMethodAndPath() {
        val problems: List<String> = IndexFormatValidator.validate(index(validRow(), validRow()), domains)

        assertTrue(problems.any { problem -> problem.contains("重复") })
    }

    @Test
    fun rejectsRowWithoutThreeCells() {
        val problems: List<String> =
            IndexFormatValidator.validate(
                index("| [auth.md](auth.md) | GET |"),
                domains,
            )

        assertTrue(problems.any { problem -> problem.contains("单元格数量") })
    }
}

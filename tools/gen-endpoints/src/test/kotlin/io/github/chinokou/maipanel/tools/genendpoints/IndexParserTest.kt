package io.github.chinokou.maipanel.tools.genendpoints

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 端点索引解析的用例；输入都是内联 Markdown，不读取契约快照（docs/ARCHITECTURE.md §2）。 */
class IndexParserTest {
    private fun table(vararg rows: String): String =
        buildString {
            appendLine("| 文档 | 方法 | 路径 |")
            appendLine("|---|---|---|")
            rows.forEach { row -> appendLine(row) }
        }

    @Test
    fun parsesRows() {
        val rows =
            parseIndex(
                table(
                    "| [chat.md](chat.md) | GET | `/api/chat/history` |",
                    "| [websocket.md](websocket.md) | WEBSOCKET | `/api/webui/ws` |",
                    "| [assets-statistics-page.md](assets-statistics-page.md) | GET | `/maibot_statistics.html` |",
                ),
            )

        assertEquals(3, rows.size)
        assertEquals(listOf(1, 2, 3), rows.map { row -> row.rowNumber })
        assertEquals(
            listOf(
                IndexRow(1, "GET", "/api/chat/history", "chat"),
                IndexRow(2, "WEBSOCKET", "/api/webui/ws", "websocket"),
                IndexRow(3, "GET", "/maibot_statistics.html", "assets-statistics-page"),
            ),
            rows,
        )
    }

    @Test
    fun rejectsWrongHeader() {
        val markdown =
            """
            | 方法 | 文档 | 路径 |
            |---|---|---|
            | [chat.md](chat.md) | GET | `/api/chat/history` |
            """.trimIndent()

        val exception = assertFailsWith<IndexFormatException> { parseIndex(markdown) }

        assertTrue(exception.problems.single().contains("表头"))
    }

    @Test
    fun rejectsTableCount() {
        val noTable = assertFailsWith<IndexFormatException> { parseIndex("只有文字，没有表格。\n") }
        assertTrue(noTable.problems.single().contains("表格数量"))

        val twoTables =
            table("| [chat.md](chat.md) | GET | `/api/chat/history` |") +
                "\n" +
                table("| [chat.md](chat.md) | GET | `/api/chat/info` |")
        val twoTableException = assertFailsWith<IndexFormatException> { parseIndex(twoTables) }
        assertTrue(twoTableException.problems.single().contains("表格数量"))
        assertTrue(twoTableException.problems.single().contains("2"))
    }

    @Test
    fun rejectsEmptyTable() {
        val exception = assertFailsWith<IndexFormatException> { parseIndex(table()) }

        assertTrue(exception.problems.single().contains("没有数据行"))
    }

    @Test
    fun rejectsUnknownMethod() {
        val lowerCase =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.md](chat.md) | get | `/api/chat/history` |"))
            }
        assertTrue(lowerCase.problems.single().contains("第 1 行"))
        assertTrue(lowerCase.problems.single().contains("get"))

        val connect =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.md](chat.md) | CONNECT | `/api/chat/history` |"))
            }
        assertTrue(connect.problems.single().contains("第 1 行"))
        assertTrue(connect.problems.single().contains("CONNECT"))
    }

    @Test
    fun rejectsDuplicate() {
        val exception =
            assertFailsWith<IndexFormatException> {
                parseIndex(
                    table(
                        "| [chat.md](chat.md) | GET | `/api/webui/health` |",
                        "| [chat.md](chat.md) | GET | `/api/webui/health` |",
                    ),
                )
            }

        val problem: String = exception.problems.single()
        assertTrue(problem.contains("1"))
        assertTrue(problem.contains("2"))
        assertTrue(problem.contains("重复"))
    }

    @Test
    fun rejectsDocumentCell() {
        val plainText =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| chat.md | GET | `/api/chat/history` |"))
            }
        assertTrue(plainText.problems.single().contains("第 1 行"))

        val wrongTarget =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.txt](chat.txt) | GET | `/api/chat/history` |"))
            }
        assertTrue(wrongTarget.problems.single().contains("第 1 行"))
    }

    @Test
    fun rejectsDocumentCellWithExtraText() {
        val exception =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.md](chat.md) 附注 | GET | `/api/chat/history` |"))
            }

        assertTrue(exception.problems.single().contains("第 1 行"))
    }

    @Test
    fun rejectsPathCell() {
        val notCode =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.md](chat.md) | GET | /api/webui/health |"))
            }
        assertTrue(notCode.problems.single().contains("第 1 行"))

        val relative =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.md](chat.md) | GET | `api/webui/health` |"))
            }
        assertTrue(relative.problems.single().contains("第 1 行"))
        assertTrue(relative.problems.single().contains("api/webui/health"))
    }

    @Test
    fun rejectsPathCellWithExtraText() {
        val exception =
            assertFailsWith<IndexFormatException> {
                parseIndex(table("| [chat.md](chat.md) | GET | `/api/chat/history` 附注 |"))
            }

        assertTrue(exception.problems.single().contains("第 1 行"))
    }

    @Test
    fun reportsAllProblems() {
        val exception =
            assertFailsWith<IndexFormatException> {
                parseIndex(
                    table(
                        "| [chat.md](chat.md) | get | `/api/chat/history` |",
                        "| chat.md | GET | `/api/chat/info` |",
                        "| [chat.md](chat.md) | GET | `api/chat/persons` |",
                    ),
                )
            }

        assertEquals(3, exception.problems.size)
    }

    @Test
    fun findsNestedTable() {
        val markdown =
            """
            > | 文档 | 方法 | 路径 |
            > |---|---|---|
            > | [chat.md](chat.md) | GET | `/api/chat/history` |
            """.trimIndent()

        val rows = parseIndex(markdown)

        assertEquals(listOf(IndexRow(1, "GET", "/api/chat/history", "chat")), rows)
    }
}

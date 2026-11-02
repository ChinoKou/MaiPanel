package io.github.chinokou.maipanel.tools.genendpoints

import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.Code
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.Text
import org.commonmark.parser.Parser

/** 端点索引的一行数据；[rowNumber] 是数据行在表中的序号，从 1 开始。 */
data class IndexRow(
    val rowNumber: Int,
    val method: String,
    val path: String,
    val documentStem: String,
)

/** 端点索引的格式问题；一次携带全部问题，数据行的问题带行序号。 */
class IndexFormatException(
    val problems: List<String>,
) : Exception(problems.joinToString("\n"))

/**
 * 解析契约快照的端点索引。
 *
 * 表格必须恰好一张，表头依次为 `文档`、`方法`、`路径`；全部问题聚合后一次抛出
 * （docs/ARCHITECTURE.md §2）。
 */
fun parseIndex(markdown: String): List<IndexRow> {
    val document: Node =
        Parser
            .builder()
            .extensions(listOf(TablesExtension.create()))
            .build()
            .parse(markdown)
    val tables: MutableList<TableBlock> = mutableListOf()
    collectTables(document, tables)
    if (tables.size != 1) {
        throw IndexFormatException(listOf("表格数量为 ${tables.size}，必须恰好 1 张"))
    }

    val headerRows: MutableList<TableRow> = mutableListOf()
    val dataRows: MutableList<TableRow> = mutableListOf()
    var section: Node? = tables.single().firstChild
    while (section != null) {
        when (section) {
            is TableHead -> collectRows(section, headerRows)
            is TableBody -> collectRows(section, dataRows)
        }
        section = section.next
    }

    val headerCells: List<String> = headerRows.firstOrNull()?.let(::cellTexts).orEmpty()
    if (headerCells != EXPECTED_HEADER) {
        throw IndexFormatException(
            listOf("表头必须依次为 ${EXPECTED_HEADER.joinToString("、")}，实际为 ${headerCells.joinToString("、")}"),
        )
    }
    if (dataRows.isEmpty()) {
        throw IndexFormatException(listOf("表格没有数据行"))
    }

    val problems: MutableList<String> = mutableListOf()
    val rows: MutableList<IndexRow> = mutableListOf()
    val seen: MutableMap<Pair<String, String>, Int> = mutableMapOf()
    dataRows.forEachIndexed { index, row ->
        val rowNumber: Int = index + 1
        val cells: List<TableCell> = rowCells(row)
        val documentStem: String? = readDocumentStem(cells.getOrNull(0), rowNumber, problems)
        val method: String? = readMethod(cells.getOrNull(1), rowNumber, problems)
        val path: String? = readPath(cells.getOrNull(2), rowNumber, problems)
        if (documentStem == null || method == null || path == null) {
            return@forEachIndexed
        }
        val key: Pair<String, String> = method to path
        val previousRow: Int? = seen[key]
        if (previousRow != null) {
            problems += "第 $previousRow 行与第 $rowNumber 行重复：$method $path"
            return@forEachIndexed
        }
        seen[key] = rowNumber
        rows += IndexRow(rowNumber = rowNumber, method = method, path = path, documentStem = documentStem)
    }
    if (problems.isNotEmpty()) {
        throw IndexFormatException(problems)
    }
    return rows
}

private val EXPECTED_HEADER: List<String> = listOf("文档", "方法", "路径")

private val DOCUMENT_TARGET: Regex = Regex("^[a-z][a-z0-9-]*\\.md$")

/** 递归收集全部表格；表格可能位于引用块、列表项等块级容器中。 */
private fun collectTables(
    node: Node?,
    target: MutableList<TableBlock>,
) {
    var child: Node? = node?.firstChild
    while (child != null) {
        if (child is TableBlock) {
            target += child
        }
        collectTables(child, target)
        child = child.next
    }
}

/** 收集一个表头或表体内的行。 */
private fun collectRows(
    section: Node,
    target: MutableList<TableRow>,
) {
    var child: Node? = section.firstChild
    while (child != null) {
        if (child is TableRow) {
            target += child
        }
        child = child.next
    }
}

private fun rowCells(row: TableRow): List<TableCell> {
    val cells: MutableList<TableCell> = mutableListOf()
    var child: Node? = row.firstChild
    while (child != null) {
        if (child is TableCell) {
            cells += child
        }
        child = child.next
    }
    return cells
}

private fun cellTexts(row: TableRow): List<String> = rowCells(row).map(::cellText)

private fun cellText(cell: TableCell): String {
    val builder: StringBuilder = StringBuilder()
    appendInlineText(cell, builder)
    return builder.toString().trim()
}

private fun appendInlineText(
    node: Node?,
    builder: StringBuilder,
) {
    var child: Node? = node?.firstChild
    while (child != null) {
        when (child) {
            is Text -> builder.append(child.literal.orEmpty())
            is Code -> builder.append(child.literal.orEmpty())
            else -> appendInlineText(child, builder)
        }
        child = child.next
    }
}

/** 只由文字节点组成的单元格内容；含有其他节点时返回 null。 */
private fun plainText(cell: TableCell?): String? {
    val builder: StringBuilder = StringBuilder()
    var child: Node? = cell?.firstChild
    while (child != null) {
        val text: Text = child as? Text ?: return null
        builder.append(text.literal.orEmpty())
        child = child.next
    }
    return builder.toString().trim()
}

/** 单元格除空白文字外只含一个链接时返回该链接，其余情况返回 null。 */
private fun singleLink(cell: TableCell?): Link? {
    var link: Link? = null
    var child: Node? = cell?.firstChild
    while (child != null) {
        val node: Node = child
        child = node.next
        when {
            node is Link -> {
                if (link != null) {
                    return null
                }
                link = node
            }

            node !is Text || !node.literal.orEmpty().isBlank() -> {
                return null
            }
        }
    }
    return link
}

/** 单元格除空白文字外只含一个行内代码时返回该代码，其余情况返回 null。 */
private fun singleCode(cell: TableCell?): Code? {
    var code: Code? = null
    var child: Node? = cell?.firstChild
    while (child != null) {
        val node: Node = child
        child = node.next
        when {
            node is Code -> {
                if (code != null) {
                    return null
                }
                code = node
            }

            node !is Text || !node.literal.orEmpty().isBlank() -> {
                return null
            }
        }
    }
    return code
}

private fun readDocumentStem(
    cell: TableCell?,
    rowNumber: Int,
    problems: MutableList<String>,
): String? {
    val link: Link? = singleLink(cell)
    if (link == null) {
        problems += "第 $rowNumber 行：文档格必须只包含一个链接"
        return null
    }
    val destination: String = link.destination.orEmpty()
    if (!DOCUMENT_TARGET.matches(destination)) {
        problems += "第 $rowNumber 行：文档链接目标 $destination 不是 <领域>.md 形式"
        return null
    }
    return destination.removeSuffix(".md")
}

private fun readMethod(
    cell: TableCell?,
    rowNumber: Int,
    problems: MutableList<String>,
): String? {
    val text: String? = plainText(cell)
    if (text == null) {
        problems += "第 $rowNumber 行：方法格必须是纯文字"
        return null
    }
    if (text !in ENDPOINT_METHOD_ORDER) {
        problems += "第 $rowNumber 行：方法 $text 不在允许的方法列表中"
        return null
    }
    return text
}

private fun readPath(
    cell: TableCell?,
    rowNumber: Int,
    problems: MutableList<String>,
): String? {
    val code: Code? = singleCode(cell)
    if (code == null) {
        problems += "第 $rowNumber 行：路径格必须只包含一个行内代码"
        return null
    }
    val path: String = code.literal.orEmpty()
    if (!path.startsWith("/")) {
        problems += "第 $rowNumber 行：路径 $path 必须以 / 开头"
        return null
    }
    return path
}

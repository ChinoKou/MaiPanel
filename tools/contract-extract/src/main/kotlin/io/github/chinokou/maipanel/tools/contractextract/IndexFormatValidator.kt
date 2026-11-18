package io.github.chinokou.maipanel.tools.contractextract

/**
 * 端点索引的格式校验，对应 `:tools:gen-endpoints` 接受的输入约束（docs/ARCHITECTURE.md §2）：
 * 恰好一张表、表头依次为文档与方法与路径、文档格是单个 `<领域>.md` 链接、方法属于七个取值、
 * 路径格是单个以 `/` 开头的行内代码、方法与路径不重复。
 */
internal object IndexFormatValidator {
    private val METHODS: Set<String> = setOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "WEBSOCKET")
    private val DOCUMENT_CELL: Regex = Regex("^\\[([a-z][a-z0-9-]*)\\.md]\\(\\1\\.md\\)$")
    private val PATH_CELL: Regex = Regex("^`(/.*)`$")

    fun validate(
        markdown: String,
        knownDomains: Set<String>,
    ): List<String> {
        val problems: MutableList<String> = mutableListOf()
        val lines: List<String> = markdown.lines()
        val tables: List<IntRange> = tableBlocks(lines)
        if (tables.size != 1) {
            problems += "表格数量为 ${tables.size}，必须恰好 1 张"
        }
        val table: IntRange = tables.firstOrNull() ?: return problems
        val headerLine: String = lines[table.first]
        val headerCells: List<String> = cells(headerLine)
        if (headerCells != listOf("文档", "方法", "路径")) {
            problems += "表头必须依次为 文档、方法、路径，实际为 ${headerCells.joinToString(separator = "、")}"
        }
        val dataLines: List<String> = lines.subList(table.first + 2, table.last + 1)
        if (dataLines.isEmpty()) problems += "表格没有数据行"
        val seen: MutableSet<Pair<String, String>> = mutableSetOf()
        dataLines.forEachIndexed { offset, line ->
            val rowNumber: Int = offset + 1
            val rowCells: List<String> = cells(line)
            if (rowCells.size != 3) {
                problems += "第 $rowNumber 行：单元格数量为 ${rowCells.size}，必须为 3"
                return@forEachIndexed
            }
            val document: String? =
                DOCUMENT_CELL
                    .find(rowCells[0])
                    ?.groupValues
                    ?.get(1)
            if (document == null || document !in knownDomains) {
                problems += "第 $rowNumber 行：文档格不是指向已生成领域文档的单个链接：${rowCells[0]}"
                return@forEachIndexed
            }
            val method: String = rowCells[1]
            if (method !in METHODS) {
                problems += "第 $rowNumber 行：方法 $method 不在允许的方法列表中"
                return@forEachIndexed
            }
            val path: String? = PATH_CELL.find(rowCells[2])?.groupValues?.get(1)
            if (path == null) {
                problems += "第 $rowNumber 行：路径格不是以 / 开头的单个行内代码：${rowCells[2]}"
                return@forEachIndexed
            }
            if (!seen.add(method to path)) {
                problems += "第 $rowNumber 行：方法与路径重复：$method $path"
            }
        }
        return problems
    }

    /** 连续的非空 `|` 行构成一张表；返回表头行到最后一行的范围。 */
    private fun tableBlocks(lines: List<String>): List<IntRange> {
        val blocks: MutableList<IntRange> = mutableListOf()
        var start = -1
        lines.forEachIndexed { index, line ->
            val isTableLine: Boolean = line.trimStart().startsWith("|")
            if (isTableLine && start < 0) start = index
            if (!isTableLine && start >= 0) {
                blocks += start until index
                start = -1
            }
        }
        if (start >= 0) blocks += start until lines.size
        return blocks
    }

    private fun cells(line: String): List<String> {
        val trimmed: String = line.trim().removePrefix("|").removeSuffix("|")
        return trimmed.split('|').map { cell -> cell.trim() }
    }
}

package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonDocument

private val TOOL_SUMMARY_PREFIX_REGEX: Regex =
    Regex("^\\s*-\\s*\\S+(?:\\s*\\[[^\\]]+\\])*\\s*[:：]\\s*")

/**
 * 整理工具执行结果摘要并提取末尾嵌入的结构化 JSON（若有）。
 *
 * 去掉工具结果开头重复的工具名与状态标签前缀；若正文自身或某行之后紧跟合法 JSON 对象或数组，
 * 交由 `core:contract` 的 [parseStructuredJsonDocument] 生成结构化树与美化文本。
 */
internal fun extractObserveToolSummary(rawSummary: String): Pair<String, StructuredJsonDocument?> {
    val trimmed: String = rawSummary.trim()
    if (trimmed.isEmpty()) return "" to null

    val cleaned: String = trimmed.replaceFirst(TOOL_SUMMARY_PREFIX_REGEX, "").trim()
    if (cleaned.isEmpty()) return "" to null

    if (cleaned.startsWith("{") || cleaned.startsWith("[")) {
        val doc: StructuredJsonDocument = parseStructuredJsonDocument(cleaned)
        if (doc.hasStructuredTree) {
            return "" to doc
        }
        return cleaned to null
    }

    val lines: List<String> = cleaned.lines()
    for (idx in 1 until lines.size) {
        val t: String = lines[idx].trimStart()
        if (!t.startsWith("{") && !t.startsWith("[")) continue
        val jsonCandidate: String = lines.subList(idx, lines.size).joinToString("\n").trim()
        val doc: StructuredJsonDocument = parseStructuredJsonDocument(jsonCandidate)
        if (doc.hasStructuredTree) {
            val leadLines: List<String> =
                lines
                    .subList(0, idx)
                    .dropLastWhile { line ->
                        val trimmedLine: String = line.trim()
                        trimmedLine.isEmpty() ||
                            (trimmedLine.startsWith("[") && trimmedLine.endsWith("]") && trimmedLine.length <= 24)
                    }
            val leadText: String = leadLines.joinToString("\n").trim()
            return leadText to doc
        }
    }

    return cleaned to null
}

package io.github.chinokou.maipanel.tools.contractextract

import java.nio.file.Files
import java.nio.file.Path

/**
 * 按契约快照的索引格式写出端点索引与领域占位文档。
 *
 * 行的顺序固定为：全路径字符串升序 → 方法序号；领域只作为每行的文档标签，不参与分组。
 * 方法与路径重复属于错误，生成时直接失败。
 */
internal object SnapshotWriter {
    private val METHOD_ORDER: List<String> = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "WEBSOCKET")

    fun write(
        snapshotDirectory: Path,
        facts: ContractFacts,
        source: SourceHeader,
    ): Int {
        Files.createDirectories(snapshotDirectory)
        val rows: List<ExtractedRoute> = facts.routes.filter { route -> route.reachable && route.domainDoc != null }
        val duplicates: Map<Pair<String, String>, List<ExtractedRoute>> =
            rows.groupBy { route -> route.method to route.fullPath.orEmpty() }.filter { (_, group) -> group.size > 1 }
        check(duplicates.isEmpty()) {
            "端点索引存在重复（方法 + 路径）：" +
                duplicates.keys.joinToString(separator = "、") { (method, path) -> "$method $path" }
        }
        val sorted: List<ExtractedRoute> =
            rows.sortedWith(
                compareBy(
                    { route -> route.fullPath.orEmpty() },
                    { route -> METHOD_ORDER.indexOf(route.method) },
                ),
            )
        val markdown: String = buildIndex(source = source, rows = sorted)
        val problems: List<String> = IndexFormatValidator.validate(markdown, DomainTable.order.toSet())
        check(problems.isEmpty()) { "生成的端点索引不满足格式约束：\n" + problems.joinToString(separator = "\n") }
        Files.writeString(snapshotDirectory.resolve("endpoint-index.md"), markdown)
        val domains: Set<String> = sorted.mapNotNull { route -> route.domainDoc }.toSet()
        for (domain in DomainTable.order) {
            val file: Path = snapshotDirectory.resolve("$domain.md")
            if (domain in domains) {
                Files.writeString(
                    file,
                    "# $domain\n\n> 由 :tools:contract-extract 生成的占位领域文档；接口细节以维护者整理的真实快照文档为准。\n",
                )
            }
        }
        return sorted.size
    }

    private fun buildIndex(
        source: SourceHeader,
        rows: List<ExtractedRoute>,
    ): String =
        buildString {
            appendLine("# 端点总索引（${source.version}）")
            appendLine()
            appendLine("> 机器生成（Kotlin 静态扫描 ${source.scanRoots}），勿手改；以各领域文档为准。")
            appendLine("> 基线：MaiBot commit `${source.commit}`（${source.version}）。")
            appendLine("> 不含 `/api/webui/agent/**` 与 `/api/webui/plugins/**`（快照头部说明暂不记录）。")
            appendLine()
            appendLine("共 ${rows.size} 条（同路径多方法分行计）。")
            appendLine()
            appendLine("| 文档 | 方法 | 路径 |")
            appendLine("|---|---|---|")
            rows.forEach { route ->
                appendLine("| [${route.domainDoc}.md](${route.domainDoc}.md) | ${route.method} | `${route.fullPath}` |")
            }
        }

    /** 索引头部需要的来源信息。 */
    data class SourceHeader(
        val version: String,
        val commit: String,
        val scanRoots: String,
    )
}

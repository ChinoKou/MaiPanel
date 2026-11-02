package io.github.chinokou.maipanel.tools.genendpoints

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * 生成器的命令行入口：第一个参数为快照目录，第二个参数为输出文件的绝对路径。
 *
 * 输入问题全部写到标准错误并以状态 1 退出；成功时写入生成文件并打印摘要。
 */
fun main(args: Array<String>) {
    if (args.size != 2) {
        printProblems(listOf("用法：<快照目录> <输出文件>"))
        exitProcess(1)
    }
    val snapshotDirectory: Path = Path.of(args[0])
    val outputFile: Path = Path.of(args[1])

    val indexFile: Path = snapshotDirectory.resolve("endpoint-index.md")
    if (!Files.isRegularFile(indexFile)) {
        printProblems(listOf("端点索引不存在：$indexFile"))
        exitProcess(1)
    }
    val markdown: String = Files.readString(indexFile, StandardCharsets.UTF_8)
    val rows: List<IndexRow> =
        try {
            parseIndex(markdown)
        } catch (exception: IndexFormatException) {
            printProblems(exception.problems)
            exitProcess(1)
        }

    val missingDocuments: List<String> =
        rows.mapNotNull { row ->
            val documentFile: Path = snapshotDirectory.resolve("${row.documentStem}.md")
            if (Files.isRegularFile(documentFile)) {
                null
            } else {
                "第 ${row.rowNumber} 行：领域文档不存在：${row.documentStem}.md"
            }
        }
    if (missingDocuments.isNotEmpty()) {
        printProblems(missingDocuments)
        exitProcess(1)
    }

    val generated: String = generateEndpoints(rows)
    val parent: Path? = outputFile.parent
    if (parent != null) {
        Files.createDirectories(parent)
    }
    Files.writeString(outputFile, generated, StandardCharsets.UTF_8)
    printSummary(rows)
}

private fun printProblems(problems: List<String>) {
    problems.forEach { problem -> System.err.println(problem) }
}

private fun printSummary(rows: List<IndexRow>) {
    println("端点总数：${rows.size}")
    val methodCounts: Map<String, Int> = rows.groupingBy { row -> row.method }.eachCount()
    ENDPOINT_METHOD_ORDER.forEach { method ->
        val count: Int? = methodCounts[method]
        if (count != null) {
            println("$method $count")
        }
    }
    println("领域数量：${rows.map { row -> row.documentStem }.distinct().size}")
}

package io.github.chinokou.maipanel.tools.genicons

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

/**
 * 生成器的命令行入口：第一个参数为图标源目录，第二个参数为输出文件的绝对路径。
 *
 * 输入问题全部写到标准错误并以状态 1 退出；成功时写入生成文件并打印摘要。
 */
fun main(args: Array<String>) {
    if (args.size != 2) {
        System.err.println("用法：<图标源目录> <输出文件>")
        exitProcess(1)
    }
    val sourceDirectory: Path = Path.of(args[0])
    val outputFile: Path = Path.of(args[1])
    val sources: List<IconSource> =
        try {
            parseIconSources(directory = sourceDirectory, mirroredIds = MIRRORED_ICON_IDS)
        } catch (exception: IconSourceException) {
            exception.problems.forEach { problem -> System.err.println(problem) }
            exitProcess(1)
        }
    val generated: String = generateIconFile(sources)
    outputFile.parent?.let { parent -> Files.createDirectories(parent) }
    // 行尾跟随运行平台：Windows 的 Spotless 期望 CRLF，Linux 期望 LF。
    val platformText: String = generated.replace("\n", System.lineSeparator())
    Files.writeString(outputFile, platformText, StandardCharsets.UTF_8)
    println("图标数量：${sources.size}")
    println("镜像图标：${sources.count { source -> source.autoMirror }}")
    println("填充路径：${sources.sumOf { source -> source.paths.count { path -> path.filled } }}")
    println("内容校验值：${iconChecksum(sources)}")
}

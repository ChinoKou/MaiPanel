package io.github.chinokou.maipanel.tools.contractextract

import java.nio.file.Path

/** 源码克隆的版本信息；导出产物的头信息从这里取。 */
internal data class GitInfo(
    val repositoryUrl: String,
    val commit: String,
    val describe: String,
) {
    companion object {
        /** 读取锚定克隆的仓库地址、commit 与标签描述。 */
        fun read(sourceRoot: Path): GitInfo =
            GitInfo(
                repositoryUrl = runGit(sourceRoot, "remote", "get-url", "origin"),
                commit = runGit(sourceRoot, "rev-parse", "HEAD"),
                describe = runGit(sourceRoot, "describe", "--tags", "--always"),
            )

        private fun runGit(
            sourceRoot: Path,
            vararg arguments: String,
        ): String {
            val command: List<String> = listOf("git", "-C", sourceRoot.toString()) + arguments.toList()
            val process: Process =
                try {
                    ProcessBuilder(command).redirectErrorStream(true).start()
                } catch (error: java.io.IOException) {
                    throw IllegalStateException("无法执行 git：${command.joinToString(separator = " ")}", error)
                }
            val output: String =
                process.inputStream
                    .bufferedReader()
                    .use { reader -> reader.readText() }
                    .trim()
            val exitCode: Int = process.waitFor()
            check(exitCode == 0) {
                "git 命令失败（退出码 $exitCode）：${command.joinToString(separator = " ")}；输出：$output"
            }
            return output
        }
    }
}

package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.liveinstance.liveInstancePythonExecutable
import java.nio.file.Files
import java.nio.file.Path

internal data class CoreCheckout(
    val source: Path,
    val commit: String,
    val tag: String,
)

internal fun command(
    directory: Path,
    vararg arguments: String,
): String {
    val process = ProcessBuilder(*arguments).directory(directory.toFile()).redirectErrorStream(true).start()
    val output =
        process.inputStream
            .bufferedReader()
            .use { it.readText() }
            .trim()
    check(process.waitFor() == 0) { "${arguments.take(2).joinToString(" ")} 执行失败，请检查本机标签、依赖和网络" }
    return output
}

internal fun checkout(
    root: Path,
    clone: Path,
    version: CoreVersion,
): CoreCheckout {
    val tags = command(clone, "git", "tag", "--list").lineSequence().filter { CoreVersion.parse(it) == version }.toList()
    check(tags.size == 1) { "需要唯一的本机发行标签 $version，找到 $tags" }
    val tag = tags.single()
    val commit = command(clone, "git", "rev-parse", "refs/tags/$tag^{commit}")
    val source =
        if (command(clone, "git", "rev-parse", "HEAD") == commit) {
            clone
        } else {
            val parent = Files.createDirectories(root.resolve(".local/core-sources"))
            val path = parent.resolve(commit)
            if (!Files.exists(path)) command(clone, "git", "worktree", "add", "--detach", path.toString(), commit)
            path
        }
    check(
        command(source, "git", "rev-parse", "HEAD") == commit &&
            command(source, "git", "status", "--porcelain", "--untracked-files=no").isEmpty(),
    ) { "目标源码与提交 $commit 不一致" }
    if (!Files.isRegularFile(liveInstancePythonExecutable(source))) {
        val lock = if (Files.exists(source.resolve("uv.lock"))) listOf("--locked") else emptyList()
        command(source, "uv", "sync", "--no-python-downloads", "--python", "3.12", *lock.toTypedArray())
    }
    return CoreCheckout(source, commit, tag)
}

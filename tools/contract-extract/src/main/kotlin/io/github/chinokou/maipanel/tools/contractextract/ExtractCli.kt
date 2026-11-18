package io.github.chinokou.maipanel.tools.contractextract

import io.github.chinokou.maipanel.core.liveinstance.liveInstanceSourceRoot
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.streams.toList
import kotlin.system.exitProcess

/** 上游锚点：MaiBot v1.3.19 的 commit；源码克隆的 HEAD 与标签必须与它一致。 */
private const val ANCHOR_COMMIT: String = "c6429547af711555e3d4d1b8d04b413572cb616c"

/** 上游锚点版本。 */
private const val ANCHOR_VERSION: String = "1.3.19"

/**
 * `:tools:contract-extract` 的命令行入口。
 *
 * 参数为命令与仓库根绝对路径：`extract` 生成静态事实与端点索引，`compare` 与本机实例比对并捕获
 * schema。源码根与实例目录都来自仓库根 `local.properties`。
 */
public fun main(args: Array<String>) {
    if (args.size != EXPECTED_ARGUMENTS) {
        usageError("参数个数必须是 $EXPECTED_ARGUMENTS，实际 ${args.size}")
    }
    try {
        val repositoryRoot: Path = Paths.get(args[1]).toAbsolutePath().normalize()
        when (args[0]) {
            COMMAND_EXTRACT -> extract(repositoryRoot)
            COMMAND_COMPARE -> CompareContract.run(repositoryRoot)
            else -> usageError("未知命令：${args[0]}")
        }
    } catch (error: IllegalStateException) {
        fail(error)
    } catch (error: IllegalArgumentException) {
        fail(error)
    } catch (error: IOException) {
        fail(error)
    }
}

private fun extract(repositoryRoot: Path) {
    val sourceRoot: Path = liveInstanceSourceRoot(repositoryRoot)
    val git: GitInfo = GitInfo.read(sourceRoot)
    check(git.commit == ANCHOR_COMMIT) {
        "源码根 HEAD 与锚点不一致：$sourceRoot 的 HEAD 是 ${git.commit}，锚点是 $ANCHOR_COMMIT"
    }
    check(git.describe.removePrefix("v") == ANCHOR_VERSION) {
        "源码根标签与锚点版本不一致：git describe 得到 ${git.describe}，锚点版本是 $ANCHOR_VERSION"
    }
    val outputDirectory: Path = repositoryRoot.resolve(OUTPUT_DIRECTORY)
    Files.createDirectories(outputDirectory)

    val routeSources: List<PythonSource> = scan(sourceRoot, listOf("src/webui", "src/files"))
    val configSources: List<PythonSource> =
        scan(sourceRoot, listOf("src")).filter { source -> source.text.contains("ConfigBase") }
    val extraction: RouteExtraction = RouteExtractor(routeSources).extract()
    val configClasses: List<ExtractedConfigClass> = ConfigExtractor(configSources).extract()
    val facts: ContractFacts =
        ContractFacts(
            repositoryUrl = git.repositoryUrl,
            commit = git.commit,
            version = ANCHOR_VERSION,
            routes = extraction.routes,
            routers = extraction.routers,
            includes = extraction.includes,
            unresolved = extraction.unresolved,
            configClasses = configClasses,
        )
    if (extraction.unresolved.isNotEmpty()) {
        extraction.unresolved.forEach { entry ->
            System.err.println("unresolved ${entry.file}:${entry.line} ${entry.reason}")
        }
        throw IllegalStateException("存在 ${extraction.unresolved.size} 条 unresolved 记录，静态导出不成立")
    }
    Files.writeString(outputDirectory.resolve("facts.json"), FactsJson.encode(facts))
    val snapshotRows: Int =
        SnapshotWriter.write(
            snapshotDirectory = outputDirectory.resolve("snapshot"),
            facts = facts,
            source = SnapshotWriter.SourceHeader(version = ANCHOR_VERSION, commit = git.commit, scanRoots = "src/webui + src/files"),
        )
    val reachableCount: Int = extraction.routes.count { route -> route.reachable }
    val configFieldCount: Int = configClasses.sumOf { configClass -> configClass.fields.size }
    println("路由：声明 ${extraction.routes.size} 条，可从根路由到达 $reachableCount 条，写入索引 $snapshotRows 条")
    println("路由器声明：${extraction.routers.size} 个，包含关系 ${extraction.includes.size} 条")
    println("配置类：${configClasses.size} 个，字段 $configFieldCount 个")
    println("产物：facts.json 与 snapshot/ 已写入 $outputDirectory")
    println("unresolved：0 条")
}

private fun scan(
    sourceRoot: Path,
    relativeRoots: List<String>,
): List<PythonSource> {
    val files: List<Path> =
        relativeRoots.flatMap { relativeRoot ->
            val root: Path = sourceRoot.resolve(relativeRoot)
            check(Files.isDirectory(root)) { "源码目录不存在：$root" }
            Files.walk(root).use { stream ->
                stream.filter { path -> Files.isRegularFile(path) && path.toString().endsWith(".py") }.toList()
            }
        }
    return files
        .sortedWith(compareBy { path -> path.toString() })
        .map { path ->
            PythonSource(
                relativePath = sourceRoot.relativize(path).toString().replace('\\', '/'),
                text = Files.readString(path),
            )
        }
}

private fun usageError(message: String): Nothing {
    System.err.println("contract-extract：$message")
    System.err.println("用法：contract-extract <$COMMAND_EXTRACT|$COMMAND_COMPARE> <仓库根绝对路径>")
    exitProcess(USAGE_EXIT_CODE)
}

private fun fail(error: Exception): Nothing {
    System.err.println("contract-extract 失败：${error.message}")
    exitProcess(FAILURE_EXIT_CODE)
}

private const val COMMAND_EXTRACT: String = "extract"
private const val COMMAND_COMPARE: String = "compare"
private const val EXPECTED_ARGUMENTS: Int = 2
private const val USAGE_EXIT_CODE: Int = 2
private const val FAILURE_EXIT_CODE: Int = 1
private const val OUTPUT_DIRECTORY: String = "docs/dev/contract-extract"

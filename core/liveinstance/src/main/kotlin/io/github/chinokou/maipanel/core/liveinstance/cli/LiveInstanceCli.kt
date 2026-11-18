package io.github.chinokou.maipanel.core.liveinstance.cli

import io.github.chinokou.maipanel.core.liveinstance.LiveInstanceProcess
import io.github.chinokou.maipanel.core.liveinstance.LiveInstanceSettings
import java.io.IOException
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.system.exitProcess

/**
 * `startLiveInstance` 与 `stopLiveInstance` 的命令行入口。
 *
 * 参数为命令与仓库根绝对路径；路径之外的配置全部来自 `local.properties`，由命令行进程在执行期读取。
 */
public fun main(args: Array<String>) {
    if (args.size != EXPECTED_ARGUMENTS) {
        usageError("参数个数必须是 $EXPECTED_ARGUMENTS，实际 ${args.size}")
    }
    val command: String = args[0]
    try {
        val repositoryRoot: Path = repositoryRoot(args[1])
        when (command) {
            COMMAND_START -> LiveInstanceProcess.start(LiveInstanceSettings.load(repositoryRoot))
            COMMAND_STOP -> LiveInstanceProcess.stop(LiveInstanceSettings.loadInstanceDirectory(repositoryRoot))
            else -> usageError("未知命令：$command")
        }
    } catch (error: IllegalStateException) {
        fail(error)
    } catch (error: IllegalArgumentException) {
        fail(error)
    } catch (error: IOException) {
        fail(error)
    }
}

private fun repositoryRoot(text: String): Path =
    try {
        Paths.get(text).toAbsolutePath().normalize()
    } catch (error: InvalidPathException) {
        usageError("仓库根路径不合法：$text")
    }

private fun usageError(message: String): Nothing {
    System.err.println("liveInstance：$message")
    System.err.println("用法：liveInstance <$COMMAND_START|$COMMAND_STOP> <仓库根绝对路径>")
    exitProcess(USAGE_EXIT_CODE)
}

private fun fail(error: Exception): Nothing {
    System.err.println("liveInstance 失败：${error.message}")
    exitProcess(FAILURE_EXIT_CODE)
}

private const val COMMAND_START: String = "start"
private const val COMMAND_STOP: String = "stop"
private const val EXPECTED_ARGUMENTS: Int = 2
private const val USAGE_EXIT_CODE: Int = 2
private const val FAILURE_EXIT_CODE: Int = 1

package io.github.chinokou.maipanel.core.liveinstance

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.streams.toList

/**
 * 本机实例进程的启动、健康检查与进程树终止。
 *
 * 启动流程固定为：校验源码根与实例目录 → 清理实例的 `data/` 与 `config/` → 写凭证 → 启动
 * `python bot.py` → 轮询健康检查。健康检查 60 秒没有通过直接失败，并输出进程最近输出；
 * 端口被占用或已有实例在运行时直接失败，不自动结束别人的进程。
 */
internal object LiveInstanceProcess {
    /** 健康检查的上限；超过即失败，不放宽。 */
    private val HEALTH_TIMEOUT: Duration = Duration.ofSeconds(60)

    /** 单次健康请求的超时；实例还在初始化时连接会直接失败，由轮询重试。 */
    private val HEALTH_REQUEST_TIMEOUT: Duration = Duration.ofSeconds(2)

    /** 轮询间隔。 */
    private const val HEALTH_POLL_INTERVAL_MILLIS: Long = 500

    /** 端口占用探测的连接超时。 */
    private const val CONNECT_TIMEOUT_MILLIS: Int = 500

    /** 进程树终止的等待上限；超时后强制终止。 */
    private val TERMINATE_TIMEOUT: Duration = Duration.ofSeconds(10)

    /** 失败时输出的进程日志末尾行数。 */
    private const val LOG_TAIL_LINES: Int = 40

    /** 健康检查的成功状态码。 */
    private const val HEALTH_STATUS_OK: Int = 200

    /** 实例入口脚本，位于源码根。 */
    private const val BOT_ENTRY_POINT: String = "bot.py"

    /** 启动实例并等待健康检查通过，返回实例进程的 PID。 */
    fun start(
        settings: LiveInstanceSettings,
        observer: Path? = null,
    ): Long {
        val instanceDirectory: Path = settings.instanceDirectory
        LiveInstanceLayout.validateSourceRoot(settings.sourceRoot, settings.repositoryRoot)
        val instanceRoot = if (observer == null) instanceDirectory else instanceDirectory.toRealPath().parent
        LiveInstanceLayout.validateInstanceDirectory(instanceRoot, settings.sourceRoot, settings.repositoryRoot)
        val pidFile: Path = instanceDirectory.resolve(LiveInstanceLayout.PID_FILE_NAME)
        runningInstancePid(pidFile)?.let { pid ->
            throw IllegalStateException("已有实例在运行（pid=$pid），先执行 stopLiveInstance：$instanceDirectory")
        }
        check(!portInUse()) {
            "端口 ${LiveInstanceLayout.PORT} 已被占用；不自动结束占用端口的进程，请先处理"
        }
        LiveInstanceLayout.prepareInstanceDirectory(instanceDirectory)
        LiveInstanceLayout.writeCredentials(instanceDirectory)
        val logFile: Path = instanceDirectory.resolve(LiveInstanceLayout.LOG_FILE_NAME)
        val process: Process = launch(settings, logFile, observer)
        Files.writeString(pidFile, process.pid().toString())
        println("实例进程已启动：pid=${process.pid()}，日志：$logFile")
        if (!awaitHealthy(process, observer?.let { instanceDirectory.resolve("registered.json") })) {
            val exitedEarly: Boolean = !process.isAlive
            val exitCode: Int = if (exitedEarly) process.exitValue() else -1
            val tail: String = logTail(logFile)
            terminateInstance(instanceDirectory)
            throw IllegalStateException(
                buildString {
                    if (exitedEarly) {
                        append("实例进程在健康检查通过前退出（exit=$exitCode）。")
                    } else {
                        append("健康检查 ${HEALTH_TIMEOUT.seconds} 秒内没有通过，实例已终止。")
                    }
                    append("日志：$logFile\n")
                    append("进程最近输出：\n")
                    append(tail)
                },
            )
        }
        println(
            "实例健康检查通过：http://${LiveInstanceLayout.HOST}:${LiveInstanceLayout.PORT}" +
                LiveInstanceLayout.HEALTH_PATH,
        )
        return process.pid()
    }

    /** 按 PID 文件终止实例进程树；没有运行中的实例时只报告并返回。 */
    fun stop(instanceDirectory: Path) {
        val pidFile: Path = instanceDirectory.resolve(LiveInstanceLayout.PID_FILE_NAME)
        if (!Files.isRegularFile(pidFile)) {
            println("没有正在运行的实例：不存在 $pidFile")
            return
        }
        val pid: Long = readPid(pidFile)
        terminateInstance(instanceDirectory)
        if (!Files.exists(pidFile)) {
            println("实例进程树已终止：pid=$pid")
        } else {
            println("实例进程已不在运行：pid=$pid")
        }
    }

    /** 启动 Python 进程；工作目录为源码根，实例目录经环境变量传入。 */
    private fun launch(
        settings: LiveInstanceSettings,
        logFile: Path,
        observer: Path?,
    ): Process {
        val launchSpec: PythonLaunchSpec = resolvePythonLaunch(settings.sourceRoot)
        val builder: ProcessBuilder =
            ProcessBuilder(
                launchSpec.executable.toString(),
                BOT_ENTRY_POINT,
            ).directory(settings.sourceRoot.toFile())
                // stdin 接管道：MaiBot 的终端输入只在 stdin 是交互式终端时启用。管道让 1.3.19 的
                // BotConsole 不启动，无控制台环境不会因 prompt_toolkit 找不到控制台而退出。
                .redirectInput(ProcessBuilder.Redirect.PIPE)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.to(logFile.toFile()))
        val environment: MutableMap<String, String> = builder.environment()
        environment["MAIBOT_INSTANCE_DIR"] = settings.instanceDirectory.toString()
        launchSpec.virtualEnv?.let { venv -> environment["VIRTUAL_ENV"] = venv.toString() }
        launchSpec.sitePackages?.let { sitePackages -> environment["MAIPANEL_VENV_SITE_PACKAGES"] = sitePackages.toString() }
        val pythonPathEntries: List<String> =
            listOfNotNull(
                observer?.toString(),
                launchSpec.sitePackages?.toString(),
                environment["PYTHONPATH"]?.takeIf(String::isNotBlank),
            )
        if (pythonPathEntries.isNotEmpty()) {
            environment["PYTHONPATH"] = pythonPathEntries.joinToString(java.io.File.pathSeparator)
        }
        if (observer != null) {
            environment["MAIPANEL_ROUTE_EXPORT"] = settings.instanceDirectory.resolve("registered.json").toString()
            environment["PYTHONDONTWRITEBYTECODE"] = "1"
            environment["HOST"] = LiveInstanceLayout.HOST
            environment["PORT"] = java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress()).use { it.localPort.toString() }
        }
        // 让进程输出即时写入日志文件，健康检查失败时能拿到最近输出。
        environment["PYTHONUNBUFFERED"] = "1"
        return try {
            builder.start()
        } catch (error: IOException) {
            throw IllegalStateException("启动实例进程失败：${launchSpec.executable}", error)
        }
    }

    private data class PythonLaunchSpec(
        val executable: Path,
        val virtualEnv: Path? = null,
        val sitePackages: Path? = null,
    )

    /**
     * 解析实际启动解释器：优先使用 `.venv` 解释器；在 Windows 会话中若虚拟环境转发器无法初始化
     * 标准库 DLL（如 `_ssl`），则直接启动 `pyvenv.cfg` 声明的同一基础解释器并挂载 `.venv/Lib/site-packages`。
     */
    private fun resolvePythonLaunch(sourceRoot: Path): PythonLaunchSpec {
        val venvPython: Path = LiveInstanceLayout.pythonExecutable(sourceRoot)
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)) {
            return PythonLaunchSpec(executable = venvPython)
        }
        val probeOk: Boolean =
            try {
                val probe: Process =
                    ProcessBuilder(venvPython.toString(), "-c", "import ssl")
                        .redirectErrorStream(true)
                        .start()
                probe.waitFor(10, TimeUnit.SECONDS) && probe.exitValue() == 0
            } catch (_: IOException) {
                false
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                false
            }
        if (probeOk) {
            return PythonLaunchSpec(executable = venvPython)
        }
        val venvDir: Path = sourceRoot.resolve(".venv")
        val cfg: Path = venvDir.resolve("pyvenv.cfg")
        val sitePackages: Path = venvDir.resolve("Lib").resolve("site-packages")
        if (!Files.isRegularFile(cfg) || !Files.isDirectory(sitePackages)) {
            return PythonLaunchSpec(executable = venvPython)
        }
        val homeValue: String =
            Files
                .readAllLines(cfg)
                .firstOrNull { line -> line.trim().startsWith("home", ignoreCase = true) && line.contains('=') }
                ?.substringAfter('=')
                ?.trim()
                .orEmpty()
        val basePython: Path? = homeValue.takeIf(String::isNotBlank)?.let { Path.of(it).resolve("python.exe") }
        return if (basePython != null && Files.isRegularFile(basePython)) {
            PythonLaunchSpec(executable = basePython, virtualEnv = venvDir, sitePackages = sitePackages)
        } else {
            PythonLaunchSpec(executable = venvPython)
        }
    }

    /** PID 文件对应的进程仍在运行时返回 PID；文件缺失返回 null，残留文件被删除。 */
    private fun runningInstancePid(pidFile: Path): Long? {
        if (!Files.isRegularFile(pidFile)) return null
        val pid: Long = readPid(pidFile)
        val handle: ProcessHandle? = ProcessHandle.of(pid).orElse(null)
        if (handle != null && handle.isAlive) return pid
        Files.deleteIfExists(pidFile)
        return null
    }

    private fun readPid(pidFile: Path): Long =
        Files
            .readString(pidFile)
            .trim()
            .toLongOrNull()
            ?: throw IllegalStateException("PID 文件内容不是整数：$pidFile")

    /** 轮询健康检查，进程提前退出或超过上限时返回 false。 */
    private fun awaitHealthy(
        process: Process,
        registry: Path?,
    ): Boolean {
        val client: HttpClient =
            HttpClient
                .newBuilder()
                .connectTimeout(HEALTH_REQUEST_TIMEOUT)
                .build()
        val uri: URI =
            URI.create(
                "http://${LiveInstanceLayout.HOST}:${LiveInstanceLayout.PORT}${LiveInstanceLayout.HEALTH_PATH}",
            )
        val request: HttpRequest =
            HttpRequest
                .newBuilder(uri)
                .timeout(HEALTH_REQUEST_TIMEOUT)
                .GET()
                .build()
        val deadline: Long = System.nanoTime() + HEALTH_TIMEOUT.toNanos()
        while (System.nanoTime() < deadline) {
            if (!process.isAlive) return false
            try {
                val response: HttpResponse<String> = client.send(request, HttpResponse.BodyHandlers.ofString())
                if (response.statusCode() == HEALTH_STATUS_OK && (registry == null || Files.isRegularFile(registry))) {
                    return true
                }
            } catch (error: IOException) {
                // 实例仍在初始化，继续轮询。
            } catch (error: InterruptedException) {
                Thread.currentThread().interrupt()
                return false
            }
            try {
                Thread.sleep(HEALTH_POLL_INTERVAL_MILLIS)
            } catch (error: InterruptedException) {
                Thread.currentThread().interrupt()
                return false
            }
        }
        return false
    }

    /** 终止 PID 文件记录的整棵进程树并删除 PID 文件。 */
    private fun terminateInstance(instanceDirectory: Path) {
        val pidFile: Path = instanceDirectory.resolve(LiveInstanceLayout.PID_FILE_NAME)
        if (!Files.isRegularFile(pidFile)) return
        val pid: Long = readPid(pidFile)
        val root: ProcessHandle? = ProcessHandle.of(pid).orElse(null)
        if (root == null || !root.isAlive) {
            Files.deleteIfExists(pidFile)
            return
        }
        val handles: List<ProcessHandle> = root.descendants().toList().asReversed() + root
        val survivors: MutableList<Long> = mutableListOf()
        for (handle in handles) {
            if (!handle.isAlive) continue
            handle.destroy()
            if (!awaitExit(handle)) {
                handle.destroyForcibly()
                if (!awaitExit(handle)) survivors += handle.pid()
            }
        }
        if (survivors.isNotEmpty()) {
            throw IllegalStateException("以下进程无法终止（PID）：${survivors.joinToString(separator = "、")}")
        }
        Files.deleteIfExists(pidFile)
    }

    private fun awaitExit(handle: ProcessHandle): Boolean =
        try {
            handle.onExit().get(TERMINATE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)
            true
        } catch (error: TimeoutException) {
            false
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        } catch (error: ExecutionException) {
            !handle.isAlive
        }

    /** 端口是否已有服务在监听。 */
    private fun portInUse(): Boolean =
        try {
            Socket().use { socket ->
                socket.connect(
                    InetSocketAddress(LiveInstanceLayout.HOST, LiveInstanceLayout.PORT),
                    CONNECT_TIMEOUT_MILLIS,
                )
            }
            true
        } catch (error: IOException) {
            false
        }

    /** 读取进程日志末尾若干行；失败时给出的诊断内容。 */
    private fun logTail(logFile: Path): String {
        if (!Files.isRegularFile(logFile)) return "（没有运行日志：$logFile）"
        return try {
            Files.readAllLines(logFile).takeLast(LOG_TAIL_LINES).joinToString(separator = "\n")
        } catch (error: IOException) {
            throw IllegalStateException("读取运行日志失败：$logFile", error)
        }
    }
}

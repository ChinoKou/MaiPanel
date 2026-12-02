package io.github.chinokou.maipanel.core.liveinstance

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom
import java.util.Comparator

/**
 * 本机实例的目录校验、清理与凭证读写。
 *
 * 源码根与实例目录是两个目录：源码根放克隆与虚拟环境，实例目录只放 `config/` 与 `data/`。
 * 清理只作用于实例目录的 `data/` 与 `config/`，不触碰源码根。
 */
internal object LiveInstanceLayout {
    /** 实例固定监听地址：1.3.19 的默认值，不做端口探测。 */
    const val HOST: String = "127.0.0.1"

    /** 实例固定端口：1.3.19 的默认值，不做端口探测。 */
    const val PORT: Int = 8001

    /** 健康检查路径，免鉴权。 */
    const val HEALTH_PATH: String = "/api/webui/health"

    /** 运行实例的 PID 文件，停实例时按它清理自己启动的进程。 */
    const val PID_FILE_NAME: String = "run.pid"

    /** 实例标准输出的日志文件；健康检查失败时读取末尾内容定位问题。 */
    const val LOG_FILE_NAME: String = "run.log"

    /** 实例端点，方案代码与健康检查共用这一处定义。 */
    fun endpoint(): ServerEndpoint = ServerEndpoint(scheme = Scheme.Http, host = HOST, port = PORT, basePath = "")

    /**
     * 校验源码根：存在 `bot.py`、`src/webui` 与虚拟环境解释器。
     *
     * 任何一项缺失都直接失败，不尝试其他路径。
     */
    fun validateSourceRoot(
        sourceRoot: Path,
        repositoryRoot: Path,
    ) {
        check(Files.isDirectory(sourceRoot)) { "源码根不存在或不是目录：$sourceRoot" }
        check(sourceRoot.startsWith(repositoryRoot)) { "源码根必须位于 MaiPanel 工作区内：$sourceRoot" }
        check(Files.isRegularFile(sourceRoot.resolve("bot.py"))) { "源码根缺少 bot.py：$sourceRoot" }
        check(Files.isDirectory(sourceRoot.resolve("src/webui"))) { "源码根缺少 src/webui：$sourceRoot" }
        val python: Path = pythonExecutable(sourceRoot)
        check(Files.isRegularFile(python)) { "源码根缺少虚拟环境解释器：$python" }
    }

    /** 实例使用的 Python 解释器位置。 */
    fun pythonExecutable(sourceRoot: Path): Path =
        if (isWindowsHost()) {
            sourceRoot.resolve(".venv").resolve("Scripts").resolve("python.exe")
        } else {
            sourceRoot.resolve(".venv").resolve("bin").resolve("python")
        }

    private fun isWindowsHost(): Boolean =
        System
            .getProperty("os.name")
            .orEmpty()
            .startsWith("Windows", ignoreCase = true)

    /**
     * 校验实例目录仅指向工作区的专用实例目录，与源码根互不包含。
     *
     * 后两条保证清理 `data/` 与 `config/` 时不可能碰到源码。
     */
    fun validateInstanceDirectory(
        instanceDirectory: Path,
        sourceRoot: Path,
        repositoryRoot: Path,
    ) {
        check(Files.isDirectory(instanceDirectory)) { "实例目录不存在，请先创建空目录：$instanceDirectory" }
        val actual = checkedInstanceDirectory(repositoryRoot, instanceDirectory)
        val source = sourceRoot.toRealPath()
        check(!actual.startsWith(source) && !source.startsWith(actual)) { "源码与实例目录不能相互包含" }
    }

    fun checkedInstanceDirectory(
        repositoryRoot: Path,
        directory: Path,
    ): Path {
        val allowed = repositoryRoot.toRealPath().resolve(".local/maibot-instance")
        val actual = directory.toRealPath()
        check(actual == allowed) { "实例目录必须指向 $allowed：$actual" }
        return actual
    }

    /** 删除实例目录的 `data/` 与 `config/`，重建空的 `data/`；其他目录保持原样。 */
    fun prepareInstanceDirectory(instanceDirectory: Path) {
        deleteRecursively(instanceDirectory.resolve("data"))
        deleteRecursively(instanceDirectory.resolve("config"))
        Files.createDirectories(instanceDirectory.resolve("data"))
    }

    /**
     * 写入实例凭证文件 `data/webui.json`。
     *
     * `token_source` 必须是 `configured`：`temporary` 状态下 `TokenManager` 会在启动时改写 token，
     * 预置凭证随之失效。`access_token` 为 64 位十六进制 ASCII，满足纯 ASCII 要求。
     */
    fun writeCredentials(instanceDirectory: Path) {
        val credential: WebUiCredential =
            WebUiCredential(
                accessToken = generateAsciiToken(),
                tokenSource = TOKEN_SOURCE_CONFIGURED,
                firstSetupCompleted = true,
            )
        val file: Path = credentialFile(instanceDirectory)
        Files.createDirectories(file.parent)
        Files.writeString(file, CREDENTIAL_JSON.encodeToString(WebUiCredential.serializer(), credential))
    }

    /** 从实例目录读取凭证；读取位置与 [writeCredentials] 一致。 */
    fun readToken(instanceDirectory: Path): Secret {
        val file: Path = credentialFile(instanceDirectory)
        check(Files.isRegularFile(file)) { "实例凭证文件不存在：$file" }
        val credential: WebUiCredential =
            try {
                CREDENTIAL_JSON.decodeFromString(WebUiCredential.serializer(), Files.readString(file))
            } catch (error: SerializationException) {
                throw IllegalStateException("实例凭证文件无法解析：$file", error)
            }
        check(credential.accessToken.isNotBlank()) { "实例凭证文件缺少 access_token：$file" }
        return Secret.of(credential.accessToken)
    }

    private fun credentialFile(instanceDirectory: Path): Path = instanceDirectory.resolve("data").resolve("webui.json")

    private fun generateAsciiToken(): String {
        val bytes: ByteArray = ByteArray(TOKEN_BYTES)
        SECURE_RANDOM.nextBytes(bytes)
        return bytes.joinToString(separator = "") { byte -> (byte.toInt() and BYTE_MASK).toString(16).padStart(2, '0') }
    }

    internal fun deleteRecursively(directory: Path) {
        if (!Files.exists(directory, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return
        var lastError: IOException? = null
        for (attempt in 1..6) {
            try {
                Files.walk(directory).use { paths ->
                    paths
                        .sorted(Comparator.reverseOrder())
                        .forEach { path -> Files.deleteIfExists(path) }
                }
                return
            } catch (error: IOException) {
                lastError = error
                try {
                    Thread.sleep(200L * attempt)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        }
        throw IllegalStateException("删除目录失败：$directory", lastError)
    }

    private const val TOKEN_SOURCE_CONFIGURED: String = "configured"
    private const val TOKEN_BYTES: Int = 32

    /** 从字节取一个十六进制位需要的掩码。 */
    private const val BYTE_MASK: Int = 0xFF
    private val SECURE_RANDOM: SecureRandom = SecureRandom()
    private val CREDENTIAL_JSON: Json =
        Json {
            ignoreUnknownKeys = true
            prettyPrint = true
        }
}

/** `data/webui.json` 的字段；实例启动后由 `TokenManager` 读取。 */
@Serializable
private data class WebUiCredential(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_source") val tokenSource: String,
    @SerialName("first_setup_completed") val firstSetupCompleted: Boolean,
)

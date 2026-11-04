package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.wireName
import io.github.chinokou.maipanel.core.network.raw.RawRequestMarker
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * 请求侧的公共处理：同源检查、basePath 拼接、User-Agent 与 Cookie 注入
 * （docs/ARCHITECTURE.md §6.4、§6.6 第 3 条、R11）。
 *
 * 同源检查在改写路径之前：请求的目标会话端点不一致属于编程错误，就地抛出。
 * 路径拼接作用在编码后的路径上，百分号编码片段与末尾斜杠原样保留。
 *
 * 原始请求（带 [RawRequestMarker]）在拼接 basePath 之后的最终路径上做安全检查：文件传输令牌路径与
 * 编码分隔符、点段、以 `//` 开头的路径都不允许经原始请求发出。
 */
internal class SessionHeadersInterceptor(
    private val endpoint: ServerEndpoint,
    private val userAgent: String,
    private val secretProvider: SecretProvider,
) : Interceptor {
    @ExposedSecretApi
    override fun intercept(chain: Interceptor.Chain): Response {
        val request: Request = chain.request()
        val url: HttpUrl = request.url
        val expectedScheme: String = endpoint.scheme.wireName
        if (url.scheme != expectedScheme || url.host != endpoint.host || url.port != endpoint.port) {
            throw IllegalStateException(
                "请求目标与会话端点不一致：期望 $expectedScheme://${endpoint.host}:${endpoint.port}，" +
                    "实际 ${url.scheme}://${url.host}:${url.port}",
            )
        }

        val path: String = endpoint.basePath + url.encodedPath
        if (request.tag(RawRequestMarker::class) != null) {
            requireRawPathAllowed(path)
        }
        val requestBuilder: Request.Builder =
            request
                .newBuilder()
                .url(url.newBuilder().encodedPath(path).build())
                .header(USER_AGENT_HEADER, userAgent)
        val secret: Secret? = secretProvider.currentSecret()
        if (secret != null) {
            requestBuilder.header(COOKIE_HEADER, "$COOKIE_NAME=${encodeCookieToken(secret.reveal())}")
        }
        return chain.proceed(requestBuilder.build())
    }
}

private const val USER_AGENT_HEADER: String = "User-Agent"
private const val COOKIE_HEADER: String = "Cookie"
private const val COOKIE_NAME: String = "maibot_session"
private const val ASCII_MAX_CODE: Int = 0x7F

/** 文件传输令牌路径；原始请求不允许访问（docs/ARCHITECTURE.md §6.6 第 3 条）。 */
private const val FILE_TRANSFER_PREFIX: String = "/api/files/transfers/"

/** 服务端只接受 ASCII token 原样写入，含非 ASCII 时按 `urllib.parse.quote(safe="")` 的规则编码。 */
internal fun encodeCookieToken(token: String): String =
    if (token.all { character -> character.code <= ASCII_MAX_CODE }) {
        token
    } else {
        // 两参数重载：三参数重载在 Android 上要求 API 33，本模块的字节码也在 Android 上运行。
        URLEncoder
            .encode(token, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
            .replace("*", "%2A")
            .replace("%7E", "~")
    }

/**
 * 原始请求的路径检查：拒绝文件传输令牌路径、编码分隔符与点段、以 `//` 开头的路径。
 *
 * 检查对象是拼接 basePath 之后的最终路径（[path]），编码形式与解码后的形式都要判断。OkHttp 构建
 * `HttpUrl` 时已经把 `.` 与 `..` 归一，点段检查针对未经 OkHttp 归一的路径形态；文件传输前缀在归一
 * 后的路径上判断。
 */
private fun requireRawPathAllowed(path: String) {
    val lowerCasePath: String = path.lowercase()
    require(!lowerCasePath.contains("%2f") && !lowerCasePath.contains("%2e")) {
        "原始请求的路径不允许编码后的分隔符与点段：$path"
    }
    require(!path.startsWith("//")) {
        "原始请求的路径不允许以 // 开头：$path"
    }
    require(path.split('/').none { segment -> segment == "." || segment == ".." }) {
        "原始请求的路径不允许点段：$path"
    }
    val decodedPath: String = percentDecode(path)
    require(!decodedPath.startsWith(FILE_TRANSFER_PREFIX)) {
        "文件传输令牌路径只能由文件传输通道访问：$path"
    }
}

/** 解码百分号编码；只用于路径判断，非法编码已被 OkHttp 拒绝。 */
private fun percentDecode(value: String): String {
    if (!value.contains('%')) {
        return value
    }
    val bytes: MutableList<Byte> = mutableListOf()
    var index: Int = 0
    while (index < value.length) {
        val character: Char = value[index]
        if (character == '%' && index + 2 < value.length) {
            val hex: Int = value.substring(index + 1, index + 3).toIntOrNull(16) ?: -1
            if (hex >= 0) {
                bytes += hex.toByte()
                index += 3
                continue
            }
        }
        val code: ByteArray = character.toString().toByteArray(StandardCharsets.UTF_8)
        bytes += code.toList()
        index += 1
    }
    return bytes.toByteArray().toString(StandardCharsets.UTF_8)
}

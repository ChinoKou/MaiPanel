package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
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
 * （docs/ARCHITECTURE.md §6.4、R11）。
 *
 * 同源检查在改写路径之前：请求的目标会话端点不一致属于编程错误，就地抛出。
 * 路径拼接作用在编码后的路径上，百分号编码片段与末尾斜杠原样保留。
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

private val Scheme.wireName: String
    get() =
        when (this) {
            Scheme.Http -> "http"
            Scheme.Https -> "https"
        }

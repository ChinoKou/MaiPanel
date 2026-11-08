package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.wireName
import io.github.chinokou.maipanel.core.network.raw.RawRequestMarker
import io.github.chinokou.maipanel.core.network.session.CookieToken
import io.github.chinokou.maipanel.core.network.session.SecretProvider
import io.github.chinokou.maipanel.core.network.transfer.TransferTokenGuard
import io.github.chinokou.maipanel.core.network.transfer.TransferTokenMarker
import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * 请求侧的公共处理：同源检查、basePath 拼接、User-Agent 与 Cookie 注入
 * （docs/ARCHITECTURE.md §6.4、§6.6 第 3 条、R11）。
 *
 * 同源检查在改写路径之前：请求的目标会话端点不一致属于编程错误，就地抛出。
 * 路径拼接作用在编码后的路径上，百分号编码片段与末尾斜杠原样保留。
 *
 * 原始请求（带 [RawRequestMarker]）在拼接 basePath 之后的最终路径上做安全检查，规则见
 * [TransferTokenGuard]。文件传输令牌请求（带 [TransferTokenMarker]）不注入 Cookie：令牌处于
 * Cookie 鉴权之外（§6.6 第 3 条）。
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
            TransferTokenGuard.requireRawPathAllowed(finalPath = path)
        }
        val requestBuilder: Request.Builder =
            request
                .newBuilder()
                .url(url.newBuilder().encodedPath(path).build())
                .header(USER_AGENT_HEADER, userAgent)
        val secret: Secret? = secretProvider.currentSecret()
        if (secret != null && request.tag(TransferTokenMarker::class) == null) {
            requestBuilder.header(COOKIE_HEADER, "${CookieToken.NAME}=${CookieToken.encoded(secret.reveal())}")
        }
        return chain.proceed(requestBuilder.build())
    }
}

private const val USER_AGENT_HEADER: String = "User-Agent"
private const val COOKIE_HEADER: String = "Cookie"

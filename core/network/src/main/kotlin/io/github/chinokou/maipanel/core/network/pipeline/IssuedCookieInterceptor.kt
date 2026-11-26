package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.network.session.IssuedSecretSink
import okhttp3.Cookie
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 响应下发的会话 Cookie 的接收（docs/ARCHITECTURE.md §6.4 第 1 条）。
 *
 * 只读取响应头，不使用 CookieJar。名为 `maibot_session`、值非空、持久且未过期的项才交给 [sink]：
 * 删除 Cookie 的响应（修改令牌、重新生成、登出）值为空，或把非正的 `Max-Age` 变成最早的过期时刻，
 * 两种形态都被 [Cookie.persistent] 与 [Cookie.expiresAt] 排除。解析失败的头跳过，不向请求抛出异常。
 */
internal class IssuedCookieInterceptor(
    private val clock: Clock,
    private val sink: IssuedSecretSink,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response: Response = chain.proceed(chain.request())
        val cookies: List<Cookie> = parseCookies(response)
        val nowMillis: Long = clock.now().toEpochMilli()
        cookies.forEach { cookie ->
            if (isIssuedSessionCookie(cookie = cookie, nowMillis = nowMillis)) {
                sink.accept(Secret.of(cookie.value))
            }
        }
        return response
    }

    private fun parseCookies(response: Response): List<Cookie> =
        try {
            Cookie.parseAll(response.request.url, response.headers)
        } catch (_: IllegalArgumentException) {
            // 响应头不可信：解析失败的头跳过，请求照常返回。
            emptyList()
        }

    private fun isIssuedSessionCookie(
        cookie: Cookie,
        nowMillis: Long,
    ): Boolean =
        cookie.name == SESSION_COOKIE_NAME &&
            cookie.value.isNotEmpty() &&
            cookie.persistent &&
            cookie.expiresAt > nowMillis
}

private const val SESSION_COOKIE_NAME: String = "maibot_session"

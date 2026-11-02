package io.github.chinokou.maipanel.core.network.pipeline

import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.network.auth.AuthEvent
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 响应侧的鉴权事件识别（docs/ARCHITECTURE.md R7、§6.4 第 6 条）。
 *
 * 401 发出 [AuthEvent.Unauthorized]，429 发出 [AuthEvent.RateLimited] 并带上 `Retry-After` 给出的等待时长。
 * 每个响应只发一次；发出不阻塞请求线程。
 */
internal class AuthEventInterceptor(
    private val clock: Clock,
    private val authEvents: AuthEvents,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response: Response = chain.proceed(chain.request())
        when (response.code) {
            401 -> authEvents.emit(AuthEvent.Unauthorized)
            429 -> authEvents.emit(AuthEvent.RateLimited(parseRetryAfter(response.headers, clock.now())))
        }
        return response
    }
}

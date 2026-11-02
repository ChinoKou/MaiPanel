package io.github.chinokou.maipanel.core.network.auth

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.time.Duration

/**
 * 鉴权事件（docs/ARCHITECTURE.md R7、§6.4 第 6 条）。
 *
 * 只由响应拦截器在 401 与 429 时发出，调用点不得自行重试。消费方是 `core:session`。
 */
public sealed interface AuthEvent {
    /** 401：凭证无效或已过期。 */
    public data object Unauthorized : AuthEvent

    /** 429：被限流；[retryAfter] 为响应给出的等待时长，没有该头时为 null。 */
    public data class RateLimited(
        public val retryAfter: Duration?,
    ) : AuthEvent
}

/**
 * 会话之间的鉴权事件通道（docs/ARCHITECTURE.md §6.1 第 3 条、R7）。
 *
 * 由调用方创建并传给 [BackendSessionFactory][io.github.chinokou.maipanel.core.network.session.BackendSessionFactory]，
 * 任何时刻只有一个活动会话。发出使用 `tryEmit`，缓冲满时丢弃最旧的事件，不阻塞请求线程。
 * 本通道的生命周期不由会话管理。
 */
public class AuthEvents {
    private val mutableEvents: MutableSharedFlow<AuthEvent> =
        MutableSharedFlow(
            replay = 0,
            extraBufferCapacity = 8,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    /** 鉴权事件流；没有重放。 */
    public val events: SharedFlow<AuthEvent> = mutableEvents.asSharedFlow()

    internal fun emit(event: AuthEvent) {
        mutableEvents.tryEmit(event)
    }
}

package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.security.Secret

/**
 * 接收服务端在响应中签发的新凭证（docs/ARCHITECTURE.md §6.3）。
 *
 * `setup/reset` 带 `reset_password=true` 时新临时令牌只在 `Set-Cookie: maibot_session=...` 中下发，
 * 由请求管线的签发凭证接收环节交给本接口。值原样传递，不做百分号解码：ASCII 令牌可能含 `%`。
 */
public fun interface IssuedSecretSink {
    /** 接收一个由服务端签发的凭证原值。 */
    public fun accept(secret: Secret)
}

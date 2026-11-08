package io.github.chinokou.maipanel.core.network.session

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * 访问令牌放进会话 Cookie 的编码与可传输性判断（docs/ARCHITECTURE.md §6.3 第 3 条、§6.4 第 1 条）。
 *
 * 服务端只接受 ASCII 令牌原样写入，含非 ASCII 时按 `urllib.parse.quote(safe="")` 的规则编码。请求管线
 * 与实例连接共用这一处规则：管线按 [encoded] 写出 `Cookie` 头，界面在提交前用 [isTransportable] 判断
 * 令牌能否经 HTTP 传输，两处判断不各自实现一份。
 */
public object CookieToken {
    /** 会话 Cookie 的名字。 */
    public const val NAME: String = "maibot_session"

    /** 按服务端规则编码 [token]，供 `Cookie` 头使用。 */
    public fun encoded(token: String): String =
        if (isAscii(token)) {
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
     * [token] 是否可以放进 `Cookie` 头。
     *
     * 控制字符会把请求头拆成多行，无法传输；其余字符都由 [encoded] 或原值表达。
     */
    public fun isTransportable(token: String): Boolean = token.none { character -> character.isISOControl() }

    /** 校验 [token] 可以放进 `Cookie` 头；不满足时抛出 [IllegalArgumentException]。 */
    public fun requireTransportable(token: String) {
        require(isTransportable(token)) { "访问令牌含无法放进 Cookie 头的字符" }
    }

    private fun isAscii(token: String): Boolean = token.all { character -> character.code <= ASCII_MAX_CODE }

    private const val ASCII_MAX_CODE: Int = 0x7F
}

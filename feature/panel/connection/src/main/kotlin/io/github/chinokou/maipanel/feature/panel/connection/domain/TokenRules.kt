package io.github.chinokou.maipanel.feature.panel.connection.domain

import io.github.chinokou.maipanel.core.network.session.CookieToken

/** 访问令牌的本地预校验原因。 */
internal enum class TokenRejection {
    /** 长度不足 10 个字符。 */
    TooShort,

    /** 缺大写字母。 */
    MissingUppercase,

    /** 缺小写字母。 */
    MissingLowercase,

    /** 缺特殊符号。 */
    MissingSpecial,

    /** 含无法放进 `Cookie` 头的字符。 */
    NotTransportable,
}

/**
 * 访问令牌的本地校验规则（docs/ARCHITECTURE.md §6.3 第 3、5 条、§9.2）。
 *
 * 两种用途的规则不同：实例的连接令牌只要求能经 HTTP 传输，由 [validateConnectionToken] 判断；设置新
 * 服务器令牌还要满足服务端的强度规则，由 [validateServerToken] 判断。Cookie 的编码与安全字符判断在
 * `core:network` 的公共入口，这里不复制一份。
 *
 * 强度规则：长度不少于 10，含大写、小写与特殊符号；其余规则以服务端结果为准。
 */
internal object TokenRules {
    /** 连接令牌只校验可传输性。 */
    fun validateConnectionToken(text: String): TokenRejection? =
        if (CookieToken.isTransportable(text)) null else TokenRejection.NotTransportable

    /** 服务器令牌校验强度与可传输性。 */
    fun validateServerToken(text: String): TokenRejection? {
        if (!CookieToken.isTransportable(text)) {
            return TokenRejection.NotTransportable
        }
        if (text.length < MIN_LENGTH) {
            return TokenRejection.TooShort
        }
        if (text.none { character -> character in 'A'..'Z' }) {
            return TokenRejection.MissingUppercase
        }
        if (text.none { character -> character in 'a'..'z' }) {
            return TokenRejection.MissingLowercase
        }
        if (text.none { character -> character in SPECIAL_CHARACTERS }) {
            return TokenRejection.MissingSpecial
        }
        return null
    }

    private const val MIN_LENGTH: Int = 10

    /** 服务端校验的特殊符号集合（`security.py` 与 Dashboard 的 token-validator 相同）。 */
    private val SPECIAL_CHARACTERS: CharArray = "!@#$%^&*()_+-=[]{}|;:,.<>?/".toCharArray()
}

package io.github.chinokou.maipanel.feature.connection.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.session.SessionController
import kotlinx.coroutines.flow.StateFlow

/** 新访问令牌的本地预校验结果。 */
internal sealed interface TokenValidation {
    /** 可以提交。 */
    data object Valid : TokenValidation

    /** 不满足本地规则；[reason] 用于界面提示。 */
    data class Rejected(
        val reason: TokenRejection,
    ) : TokenValidation
}

/** 本地预校验不通过的原因。 */
internal enum class TokenRejection {
    /** 长度不足 10 个字符。 */
    TooShort,

    /** 缺大写字母。 */
    MissingUppercase,

    /** 缺小写字母。 */
    MissingLowercase,

    /** 缺特殊符号。 */
    MissingSpecial,

    /** 含无法放进 Cookie 头的字符。 */
    NotCookieSafe,
}

/**
 * 访问令牌管理的领域入口（docs/ARCHITECTURE.md §6.3 第 5 条、§9.2）。
 *
 * 提交前按服务端规则做本地预校验：长度不少于 10、含大写、小写与特殊符号，并且只含 RFC 6265 的
 * cookie-octet。服务端允许的特殊符号含 `;` 与 `,`，这类令牌能通过服务端校验却无法放进 Cookie 头，
 * 客户端在 `auth/update` 之前就拒绝并说明原因；其余规则以服务端结果为准。
 */
internal class TokenRepository(
    private val sessionController: SessionController,
) {
    /** 最近一次重新生成的令牌，供凭证展示页显示一次。 */
    val issuedCredential: StateFlow<Secret?> = sessionController.issuedCredential

    /** 本地预校验 [text]。 */
    fun validate(text: String): TokenValidation {
        if (text.length < MIN_LENGTH) {
            return TokenValidation.Rejected(TokenRejection.TooShort)
        }
        if (text.none { character -> character in 'A'..'Z' }) {
            return TokenValidation.Rejected(TokenRejection.MissingUppercase)
        }
        if (text.none { character -> character in 'a'..'z' }) {
            return TokenValidation.Rejected(TokenRejection.MissingLowercase)
        }
        if (text.none { character -> character in SPECIAL_CHARACTERS }) {
            return TokenValidation.Rejected(TokenRejection.MissingSpecial)
        }
        if (!text.all { character -> isCookieOctet(character) }) {
            return TokenValidation.Rejected(TokenRejection.NotCookieSafe)
        }
        return TokenValidation.Valid
    }

    /** 修改访问令牌。 */
    suspend fun changeToken(newToken: Secret): ApiResult<Unit> = sessionController.changeToken(newToken)

    /** 重新生成访问令牌。 */
    suspend fun regenerateToken(): ApiResult<Secret> = sessionController.regenerateToken()

    /** 重置首次配置；[resetToken] 为 true 时同时换新临时令牌。 */
    suspend fun resetSetup(resetToken: Boolean): ApiResult<Unit> = sessionController.resetSetup(resetToken)

    /** 清除凭证展示值；用户确认已保存或页面结束时调用。 */
    fun clearIssuedCredential() {
        sessionController.clearIssuedCredential()
    }

    private companion object {
        private const val MIN_LENGTH: Int = 10

        /** 服务端校验的特殊符号集合（`security.py` 与 Dashboard 的 token-validator 相同）。 */
        private val SPECIAL_CHARACTERS: CharArray = "!@#$%^&*()_+-=[]{}|;:,.<>?/".toCharArray()

        /**
         * RFC 6265 的 cookie-octet：`%x21`、`%x23-2B`、`%x2D-3A`、`%x3C-5B`、`%x5D-7E`。
         *
         * 排除空格、双引号、逗号、分号与反斜杠；非 ASCII 与控制字符同样不允许。
         */
        private fun isCookieOctet(character: Char): Boolean {
            val code: Int = character.code
            return code == 0x21 ||
                code in 0x23..0x2B ||
                code in 0x2D..0x3A ||
                code in 0x3C..0x5B ||
                code in 0x5D..0x7E
        }
    }
}

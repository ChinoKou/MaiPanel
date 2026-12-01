package io.github.chinokou.maipanel.feature.panel.connection.ui.model

import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.panel.connection.domain.TokenRejection

/** 显示名称的本地长度限制（docs/ARCHITECTURE.md §11.9 第 3 条之外的本地限制）。 */
internal const val MAX_DISPLAY_NAME_LENGTH: Int = 40

/** 显示名称的校验结果。 */
internal enum class DisplayNameError {
    /** 超过 40 个字符。 */
    TooLong,
}

/** 登录页令牌输入的本地错误。 */
internal enum class TokenInputError {
    /** 新建实例或没有保存凭证的实例必须填写令牌。 */
    Required,

    /** 令牌含无法放进 Cookie 头的字符。 */
    NotTransportable,

    /** 隧道桥接实例更换访问令牌需要联网核验换取会话凭证，不支持仅保存离线明文。 */
    BridgeRequiresOnlineLogin,
}

/** 校验显示名称；超过长度限制时返回原因。 */
internal fun validateDisplayName(text: String): DisplayNameError? =
    if (text.length > MAX_DISPLAY_NAME_LENGTH) DisplayNameError.TooLong else null

/** 地址字段错误对应的文案资源。 */
internal fun EndpointFieldError.textResource(): Int =
    when (this) {
        EndpointFieldError.Empty -> R.string.connection_editor_error_empty
        EndpointFieldError.InvalidFormat -> R.string.connection_editor_error_invalid
        EndpointFieldError.UnsupportedScheme -> R.string.connection_editor_error_scheme
        EndpointFieldError.HasQueryOrFragment -> R.string.connection_editor_error_query
        EndpointFieldError.HasUserInfo -> R.string.connection_editor_error_user_info
        EndpointFieldError.InvalidPort -> R.string.connection_editor_error_port
        EndpointFieldError.Ipv6Unsupported -> R.string.connection_editor_error_ipv6
    }

/** 令牌校验原因的文案资源。 */
internal fun TokenRejection.textResource(): Int =
    when (this) {
        TokenRejection.TooShort -> R.string.connection_token_error_too_short
        TokenRejection.MissingUppercase -> R.string.connection_token_error_missing_uppercase
        TokenRejection.MissingLowercase -> R.string.connection_token_error_missing_lowercase
        TokenRejection.MissingSpecial -> R.string.connection_token_error_missing_special
        TokenRejection.NotTransportable -> R.string.connection_token_error_not_transportable
    }

/** 登录页令牌输入错误的文案资源。 */
internal fun TokenInputError.textResource(): Int =
    when (this) {
        TokenInputError.Required -> R.string.connection_login_token_required_error
        TokenInputError.NotTransportable -> R.string.connection_token_error_not_transportable
        TokenInputError.BridgeRequiresOnlineLogin -> R.string.connection_bridge_token_requires_online_login
    }

/** 显示名称错误的文案资源。 */
internal fun DisplayNameError.textResource(): Int = R.string.connection_editor_error_name_too_long

/** 网络失败类别的说明文字；证书不受信任时提示查看指纹。 */
internal fun NetworkFailureUi.messageResource(): Int =
    when (this) {
        NetworkFailureUi.Timeout -> R.string.connection_gate_unreachable_timeout
        NetworkFailureUi.Dns -> R.string.connection_gate_unreachable_dns
        NetworkFailureUi.Unreachable -> R.string.connection_gate_unreachable_connection
        NetworkFailureUi.UntrustedCertificate -> R.string.connection_gate_unreachable_certificate
        NetworkFailureUi.TlsHandshake -> R.string.connection_gate_unreachable_tls
    }

package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.ValidEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 健康检查的响应。 */
@Serializable
public data class HealthDto(
    @SerialName("status") public val status: String? = null,
    @SerialName("service") public val service: String? = null,
)

/** 版本协商的响应。 */
@Serializable
public data class VersionCompatibilityDto(
    @SerialName("main_program_version") public val mainProgramVersion: String,
    @SerialName("status") public val status: String? = null,
    @SerialName("webui_version") public val webuiVersion: String? = null,
    @SerialName("required_webui_version") public val requiredWebuiVersion: String? = null,
)

/** 登录状态探测的响应。 */
@Serializable
public data class AuthCheckDto(
    @SerialName("authenticated") public val authenticated: Boolean,
    @SerialName("token_source") public val tokenSource: String? = null,
    @SerialName("requires_custom_token") public val requiresCustomToken: Boolean? = null,
)

/**
 * WebSocket 握手 token 的响应（`GET /api/webui/ws-token`）。
 *
 * 未登录或 Cookie 失效时 `success=false`、`token=null`、`expires_in=0`。token 一次性使用，
 * 只在建立连接前使用，不写入日志与持久化。
 */
@Serializable
public data class WsTokenDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("token") public val token: Secret? = null,
    @SerialName("expires_in") public val expiresInSeconds: Int = 0,
) : SuccessEnvelope

/** 登录请求体。 */
@Serializable
public data class VerifyRequestDto(
    @SerialName("token") public val token: Secret,
)

/** 登录结果。 */
@Serializable
public data class VerifyResponseDto(
    @SerialName("valid") override val valid: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("is_first_setup") public val isFirstSetup: Boolean = false,
    @SerialName("token_source") public val tokenSource: String? = null,
    @SerialName("requires_custom_token") public val requiresCustomToken: Boolean? = null,
) : ValidEnvelope

/** 首次配置状态。 */
@Serializable
public data class SetupStatusDto(
    @SerialName("is_first_setup") public val isFirstSetup: Boolean,
    @SerialName("token_source") public val tokenSource: String? = null,
    @SerialName("requires_custom_token") public val requiresCustomToken: Boolean? = null,
    @SerialName("message") public val message: String? = null,
)

/** 修改访问令牌的请求体；长度不足由服务端返回 422。 */
@Serializable
public data class UpdateTokenRequestDto(
    @SerialName("new_token") public val newToken: Secret,
)

/**
 * 重新生成访问令牌的结果。
 *
 * [token] 是新的 64 位十六进制令牌明文，只在这里出现一次，不进入日志与普通界面状态。
 */
@Serializable
public data class RegenerateTokenResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("token") public val token: Secret,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 重置首次配置的请求体。 */
@Serializable
public data class ResetSetupRequestDto(
    @SerialName("reset_password") public val resetPassword: Boolean,
)

package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.ValidEnvelope
import io.github.chinokou.maipanel.core.security.Secret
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

/** 登出结果。 */
@Serializable
public data class MessageResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 首次配置状态。 */
@Serializable
public data class SetupStatusDto(
    @SerialName("is_first_setup") public val isFirstSetup: Boolean,
    @SerialName("token_source") public val tokenSource: String? = null,
    @SerialName("requires_custom_token") public val requiresCustomToken: Boolean? = null,
    @SerialName("message") public val message: String? = null,
)

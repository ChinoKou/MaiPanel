package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.contract.compat.CoreVersion

/** token 的两种来源与无法识别的取值。 */
public enum class TokenSource {
    /** 服务端生成的临时 token。 */
    Temporary,

    /** 用户自定义 token。 */
    Configured,

    /** 服务端取值无法识别。 */
    Unknown,
}

private const val TOKEN_SOURCE_TEMPORARY: String = "temporary"
private const val TOKEN_SOURCE_CONFIGURED: String = "configured"
private const val MAIBOT_WEBUI_SERVICE: String = "MaiBot WebUI"

/** 把服务端取值归一为 [TokenSource]：忽略 ASCII 大小写，其余（含 null）为 [TokenSource.Unknown]。 */
public fun parseTokenSource(value: String?): TokenSource =
    when (value?.lowercase()) {
        TOKEN_SOURCE_TEMPORARY -> TokenSource.Temporary
        TOKEN_SOURCE_CONFIGURED -> TokenSource.Configured
        else -> TokenSource.Unknown
    }

/** [AuthCheckDto] 的 token 来源。 */
public fun AuthCheckDto.tokenSourceKind(): TokenSource = parseTokenSource(tokenSource)

/** 显式字段优先；缺省时由 token 来源推断。 */
public fun AuthCheckDto.isCustomTokenRequired(): Boolean = requiresCustomToken ?: (tokenSourceKind() == TokenSource.Temporary)

/** [VerifyResponseDto] 的 token 来源。 */
public fun VerifyResponseDto.tokenSourceKind(): TokenSource = parseTokenSource(tokenSource)

/** 显式字段优先；缺省时由 token 来源推断。 */
public fun VerifyResponseDto.isCustomTokenRequired(): Boolean = requiresCustomToken ?: (tokenSourceKind() == TokenSource.Temporary)

/** 首次配置与自定义 Token 任一成立即进入向导（登录结果与 setup/status 的响应）。 */
public fun VerifyResponseDto.isSetupRequired(): Boolean = isFirstSetup || isCustomTokenRequired()

/** [SetupStatusDto] 的 token 来源。 */
public fun SetupStatusDto.tokenSourceKind(): TokenSource = parseTokenSource(tokenSource)

/** 显式字段优先；缺省时由 token 来源推断。 */
public fun SetupStatusDto.isCustomTokenRequired(): Boolean = requiresCustomToken ?: (tokenSourceKind() == TokenSource.Temporary)

/** 首次配置与自定义 Token 任一成立即进入向导（登录结果与 setup/status 的响应）。 */
public fun SetupStatusDto.isSetupRequired(): Boolean = isFirstSetup || isCustomTokenRequired()

/** 服务身份逐字比较。 */
public fun HealthDto.isMaiBotWebUi(): Boolean = service == MAIBOT_WEBUI_SERVICE

/** 解析主程序版本。 */
public fun VersionCompatibilityDto.coreVersion(): CoreVersion? = CoreVersion.parse(mainProgramVersion)

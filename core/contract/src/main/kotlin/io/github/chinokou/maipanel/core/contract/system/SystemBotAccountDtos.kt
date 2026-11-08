package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 平台机器人账号列表（`GET /api/webui/bot-accounts`）。 */
@Serializable
public data class BotAccountsDto(
    @SerialName("success") override val success: Boolean = true,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: List<BotAccountDto> = emptyList(),
) : SuccessEnvelope

/**
 * 一个平台机器人账号档案（契约快照 `system.md` 的 BotPlatformAccountItem）。
 *
 * [id] 是后续停用、恢复与删除操作的 path 参数；[online] 只覆盖插件驱动注册的账号，本地平台恒为
 * false，不代表历史活跃度。
 */
@Serializable
public data class BotAccountDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("platform") public val platform: String = "",
    @SerialName("account_id") public val accountId: String = "",
    @SerialName("disabled") public val disabled: Boolean = false,
    @SerialName("first_seen_at") public val firstSeenAt: String = "",
    @SerialName("last_seen_at") public val lastSeenAt: String = "",
    @SerialName("disabled_at") public val disabledAt: String? = null,
    @SerialName("last_source") public val lastSource: String = "",
    @SerialName("last_adapter_id") public val lastAdapterId: String? = null,
    @SerialName("last_plugin_id") public val lastPluginId: String? = null,
    @SerialName("last_gateway_name") public val lastGatewayName: String? = null,
    @SerialName("online") public val online: Boolean = false,
)

/** 停用或恢复账号的结果（`POST /api/webui/bot-accounts/{account_id}/disable` 与 `.../restore`）。 */
@Serializable
public data class BotAccountMutationDto(
    @SerialName("success") override val success: Boolean = true,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: BotAccountDto? = null,
) : SuccessEnvelope

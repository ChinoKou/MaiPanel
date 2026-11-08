package io.github.chinokou.maipanel.core.contract.chat

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/*
 * 聊天域的 DTO（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `chat.md`）。
 *
 * 端点分五组：适配器策略、内置聊天室历史与元信息、配置目标解析、聊天流清单与详情、聊天流配置写入。
 * 字段全部有默认值，缺字段按默认值处理、未知字段忽略；可缺省字段保持 null 或空列表，由 Parser 归一。
 * 时间字段保留服务端原文形态：聊天流的 `created_at`、`last_active_at`、`latest_message_at` 与历史消息的
 * `timestamp` 是 epoch 秒（浮点）；发言频率的 `current_time` 是服务端本地 `HH:MM` 文本。
 * 枚举与策略取值保留服务端原文，归一函数在 `ChatParsers.kt`；未知取值不抛异常。
 * 各项语义见各 DTO 的 KDoc：`latest_message` 恒为空串，`total` 恒为本页条数，详情与写操作回显同形。
 * 消息内嵌的图片、表情与语音按快照放在段数据的 base64 data URL 里，不另建媒体 DTO。
 */

/** 一条真实聊天流（`ChatStream`）；列表项与目标解析结果共用。 */
@Serializable
public data class ChatStreamDto(
    /** `ChatSession` 自增主键，不是会话标识；路径标识是 [sessionId]。 */
    @SerialName("id") public val id: Long = 0,
    /** 真实聊天流 ID；`/sessions/{session_id}` 族用它。 */
    @SerialName("session_id") public val sessionId: String = "",
    /** 服务端拼好的显示名；群聊与私聊的回退顺序见快照。 */
    @SerialName("display_name") public val displayName: String = "",
    /** `group` 或 `private`，由 `chatTypeKind()` 归一。 */
    @SerialName("chat_type") public val chatType: String = "",
    /** 规则匹配目标，等于群号或用户 ID。 */
    @SerialName("target_id") public val targetId: String = "",
    /** 适配器平台；内置聊天室为 `internal`。 */
    @SerialName("platform") public val platform: String = "",
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("scope") public val scope: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("user_nickname") public val userNickname: String? = null,
    @SerialName("user_cardname") public val userCardname: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("group_name") public val groupName: String? = null,
    /** `Messages` 表的计数；目标解析路径不做统计，恒为 0。 */
    @SerialName("message_count") public val messageCount: Int = 0,
    /** `Expression` 表的计数；目标解析路径恒为 0。 */
    @SerialName("expression_count") public val expressionCount: Int = 0,
    /** 引用了本流的黑话条数；目标解析路径恒为 0。 */
    @SerialName("jargon_count") public val jargonCount: Int = 0,
    /** `ChatSession` 的创建时刻，epoch 秒。 */
    @SerialName("created_at") public val createdAt: Double? = null,
    /** 最后活跃时刻，epoch 秒；没有记录时为 null。 */
    @SerialName("last_active_at") public val lastActiveAt: Double? = null,
    /** 服务端固定返回的空串，最新消息文本不从这里读取。 */
    @SerialName("latest_message") public val latestMessage: String = "",
    /** 最新消息时刻，epoch 秒。 */
    @SerialName("latest_message_at") public val latestMessageAt: Double? = null,
)

/** 聊天流分页列表（`GET /api/chat/sessions`）；`total` 是本页条数，不是全库总数。 */
@Serializable
public data class ChatSessionListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("sessions") public val sessions: List<ChatStreamDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 内置聊天室的一条历史消息（`HistoryMessage`）；`type` 是 `bot` 或 `user`，`timestamp` 是 epoch 秒。
 *
 * 实时通道 `chat` 域的 `history` 事件有同形结构，由实时域的 DTO 承担；本 DTO 只服务 HTTP 历史端点。
 */
@Serializable
public data class ChatHistoryMessageDto(
    @SerialName("id") public val id: String = "",
    /** `bot` 或 `user`，由 `roleKind()` 归一。 */
    @SerialName("type") public val type: String = "",
    /** 纯文本正文。 */
    @SerialName("content") public val content: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
    @SerialName("sender_name") public val senderName: String = "",
    /** 机器人恒为 `bot`。 */
    @SerialName("sender_id") public val senderId: String = "",
    @SerialName("is_bot") public val isBot: Boolean = false,
    /** `text` 或 `rich`，由 `formatKind()` 归一。 */
    @SerialName("message_type") public val messageType: String = "",
    /** 富文本段；`message_type` 为 `text` 时为 null。 */
    @SerialName("segments") public val segments: List<ChatMessageSegmentDto>? = null,
)

/**
 * 富文本消息的一段（`MessageSegment`）。
 *
 * [data] 的形状由 [type] 决定：文本与内联媒体是字符串，文件、提及与引用回复是对象，合并转发是节点数组，
 * 未知段是字符串或对象。这里保留原始 JSON，按段类型取值的辅助函数在 `ChatParsers.kt`。
 */
@Serializable
public data class ChatMessageSegmentDto(
    /** `text`、`image`、`emoji`、`voice`、`file`、`at`、`reply`、`forward` 或 `unknown`，由 `segmentKind()` 归一。 */
    @SerialName("type") public val type: String = "",
    @SerialName("data") public val data: JsonElement = JsonNull,
    /** 仅 `unknown` 段出现，服务端无法映射的原类型。 */
    @SerialName("original_type") public val originalType: String? = null,
)

/** 内置聊天室历史（`GET /api/chat/history`）；`total` 是本页条数。 */
@Serializable
public data class ChatHistoryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("messages") public val messages: List<ChatHistoryMessageDto> = emptyList(),
    @SerialName("total") public val total: Int = 0,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 内置聊天室的元信息（`GET /api/chat/info`）；响应是裸字典，没有 `success` 包装。 */
@Serializable
public data class ChatInfoDto(
    @SerialName("bot_name") public val botName: String = "",
    /** 恒为 `internal`；虚拟群聊才是 `webui`。 */
    @SerialName("platform") public val platform: String = "",
    /** 当前在线的逻辑聊天会话数，不是历史会话数。 */
    @SerialName("active_sessions") public val activeSessions: Int = 0,
)

/** 机器人认识的一个人（`GET /api/chat/persons` 的 `persons[]`）。 */
@Serializable
public data class ChatPersonDto(
    @SerialName("person_id") public val personId: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("person_name") public val personName: String? = null,
    @SerialName("nickname") public val nickname: String = "",
    @SerialName("is_known") public val isKnown: Boolean = false,
    @SerialName("platform") public val platform: String = "",
    /** 服务端按称呼、昵称、用户 ID 依次回退算好的显示名。 */
    @SerialName("display_name") public val displayName: String = "",
)

/** 人物列表（`GET /api/chat/persons`）；查询异常时也是 200，`success` 为 false、说明在 `error`、`persons` 为空。 */
@Serializable
public data class ChatPersonListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("persons") public val persons: List<ChatPersonDto> = emptyList(),
    /** 本页条数，没有全库总数。 */
    @SerialName("total") public val total: Int = 0,
    /** 查询异常时的说明；成功响应没有这个字段。 */
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 人物库里的一个平台与人数（`GET /api/chat/platforms` 的 `platforms[]`）。 */
@Serializable
public data class ChatPlatformCountDto(
    @SerialName("platform") public val platform: String = "",
    @SerialName("count") public val count: Int = 0,
)

/** 人物库的平台聚合（`GET /api/chat/platforms`）；查询异常时 `success` 为 false、说明在 `error`、`platforms` 为空。 */
@Serializable
public data class ChatPlatformListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("platforms") public val platforms: List<ChatPlatformCountDto> = emptyList(),
    /** 查询异常时的说明；成功响应没有这个字段。 */
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 单条配置目标解析结果（`GET /api/chat/resolve-target`）。 */
@Serializable
public data class ChatResolveTargetResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("found") public val found: Boolean = false,
    /** 命中时非 null；不会出现 `found=true` 而这里是 null 的情况。 */
    @SerialName("session") public val session: ChatStreamDto? = null,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 批量解析的一项入参（`POST /api/chat/resolve-targets` 的 `targets[]`）。 */
@Serializable
public data class ChatTargetResolveItemDto(
    @SerialName("platform") public val platform: String = "",
    @SerialName("item_id") public val itemId: String = "",
    /** `group` 或 `private`；非 `private` 一律按群聊处理。 */
    @SerialName("rule_type") public val ruleType: String = "group",
)

/** 批量解析的请求体（`POST /api/chat/resolve-targets`）；服务端只取前 200 项。 */
@Serializable
public data class ChatResolveTargetsRequestDto(
    @SerialName("targets") public val targets: List<ChatTargetResolveItemDto> = emptyList(),
)

/** 批量解析的一项结果（`results[]`），顺序与入参一一对应。 */
@Serializable
public data class ChatResolveTargetsResultDto(
    @SerialName("found") public val found: Boolean = false,
    @SerialName("session") public val session: ChatStreamDto? = null,
)

/** 批量解析结果（`POST /api/chat/resolve-targets`）。 */
@Serializable
public data class ChatResolveTargetsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("results") public val results: List<ChatResolveTargetsResultDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 批量查适配器放行状态的请求体（`POST /api/chat/sessions/adapter-status`）。 */
@Serializable
public data class ChatAdapterStatusQueryRequestDto(
    @SerialName("session_ids") public val sessionIds: List<String> = emptyList(),
)

/** 一条聊天流的适配器放行状态；`reason` 为空串表示放行。 */
@Serializable
public data class ChatAdapterStatusDto(
    @SerialName("allowed") public val allowed: Boolean = false,
    /** 空串表示放行；`adapter_unavailable` 表示同平台没有运行中的适配器（此时仍放行）。 */
    @SerialName("reason") public val reason: String = "",
)

/**
 * 批量放行状态（`POST /api/chat/sessions/adapter-status`）。
 *
 * 数据库里不存在的 `session_id` 不会出现在 [statuses] 里，键是无状态的。
 */
@Serializable
public data class ChatAdapterStatusResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("statuses") public val statuses: Map<String, ChatAdapterStatusDto> = emptyMap(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 单个聊天流的全量配置（`ChatSessionDetail`）。
 *
 * 详情端点与 7 个写端点的成功响应共用这个形状，写完直接用回显刷新本地状态。
 */
@Serializable
public data class ChatSessionDetailDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("display_name") public val displayName: String = "",
    /** `group` 或 `private`，由 `chatTypeKind()` 归一。 */
    @SerialName("chat_type") public val chatType: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("target_id") public val targetId: String = "",
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("expression") public val expression: ChatLearningDetailDto = ChatLearningDetailDto(),
    @SerialName("jargon") public val jargon: ChatLearningDetailDto = ChatLearningDetailDto(),
    @SerialName("talk_frequency") public val talkFrequency: ChatTalkFrequencyDto = ChatTalkFrequencyDto(),
    /** 仅私聊有值，群聊为 null。 */
    @SerialName("private_reply") public val privateReply: ChatPrivateReplyDetailDto? = null,
    @SerialName("prompts") public val prompts: ChatPromptsDto = ChatPromptsDto(),
    /** 同平台运行中的适配器插件，正在承载本流的排前面。 */
    @SerialName("adapters") public val adapters: List<ChatAdapterDetailDto> = emptyList(),
)

/** 单个聊天流详情（`GET /api/chat/sessions/{session_id}` 与写操作回显）。 */
@Serializable
public data class ChatSessionDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("detail") public val detail: ChatSessionDetailDto = ChatSessionDetailDto(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 表达或黑话的学习配置。 */
@Serializable
public data class ChatLearningDetailDto(
    /** 是否使用已学到的内容。 */
    @SerialName("use") public val use: Boolean = false,
    /** 是否继续学习入库。 */
    @SerialName("learn") public val learn: Boolean = false,
    /** 实际命中的规则；null 表示没有命中项。 */
    @SerialName("matched_rule") public val matchedRule: ChatMatchedLearningRuleDto? = null,
)

/** 命中的学习规则规则项（`MatchedLearningRule`）。 */
@Serializable
public data class ChatMatchedLearningRuleDto(
    @SerialName("platform") public val platform: String = "",
    @SerialName("item_id") public val itemId: String = "",
    /** `group` 或 `private`，由 `typeKind()` 归一。 */
    @SerialName("type") public val type: String = "",
    @SerialName("use") public val use: Boolean = false,
    @SerialName("learn") public val learn: Boolean = false,
    /** 全局默认项（平台与目标都为空或 `*`）。 */
    @SerialName("is_default") public val isDefault: Boolean = false,
    /** 平台默认项（平台有值、目标为空）。 */
    @SerialName("is_platform_default") public val isPlatformDefault: Boolean = false,
    /** 平台或目标是 `*`。 */
    @SerialName("is_wildcard") public val isWildcard: Boolean = false,
)

/**
 * 发言频率配置（`talk_frequency`）。
 *
 * 私聊不再使用回复频率：`enabled` 与 `matched_rules` 为空或 false，`base_value` 用 0.0 / 1.0 表示暂停 / 正常，
 * 用户看的是 `private_reply`。
 */
@Serializable
public data class ChatTalkFrequencyDto(
    /** 等于全局 `enable_talk_value_rules`；私聊恒为 false。 */
    @SerialName("enabled") public val enabled: Boolean = false,
    /** 群聊是全局 `talk_value`，私聊是 0.0（暂停）或 1.0（正常）。 */
    @SerialName("base_value") public val baseValue: Double = 0.0,
    /** 形如 `0.20（20.0%）`；私聊是 `已暂停` 或 `正常回复`。 */
    @SerialName("base_value_label") public val baseValueLabel: String = "",
    @SerialName("effective_value") public val effectiveValue: Double = 0.0,
    @SerialName("effective_value_label") public val effectiveValueLabel: String = "",
    /** 服务端本地 `HH:MM`；是否生效看规则字段，不用客户端时间自己算。 */
    @SerialName("current_time") public val currentTime: String = "",
    /** 群聊是命中本流的规则，私聊恒为空列表。 */
    @SerialName("matched_rules") public val matchedRules: List<ChatTalkRuleDto> = emptyList(),
)

/** 一条发言频率规则（`TalkRule`），已按生效、目标优先级、时间优先级倒序。 */
@Serializable
public data class ChatTalkRuleDto(
    @SerialName("platform") public val platform: String = "",
    @SerialName("item_id") public val itemId: String = "",
    /** `group` 或 `private`，由 `typeKind()` 归一。 */
    @SerialName("type") public val type: String = "",
    /** `*`、空串或 `HH:MM-HH:MM`。 */
    @SerialName("time") public val time: String = "",
    @SerialName("value") public val value: Double = 0.0,
    @SerialName("value_label") public val valueLabel: String = "",
    /** 1=全局默认，3=仅平台或仅目标，4=含通配，5=平台加目标精确。 */
    @SerialName("target_priority") public val targetPriority: Int = 0,
    /** 1=时段留空，2=时段命中，3=时段 `*`，null=当前时段不生效。 */
    @SerialName("time_priority") public val timePriority: Int? = null,
    /** 等于 `time_priority != null`。 */
    @SerialName("time_active") public val timeActive: Boolean = false,
    /** 至多一条为 true。 */
    @SerialName("is_effective") public val isEffective: Boolean = false,
    /** 等于平台与目标都为空。 */
    @SerialName("is_default_target") public val isDefaultTarget: Boolean = false,
)

/** 私聊的暂停覆盖（`PrivateReplyDetail`）。 */
@Serializable
public data class ChatPrivateReplyDetailDto(
    /** 生效值：有覆盖用覆盖，否则跟随全局。 */
    @SerialName("paused") public val paused: Boolean = false,
    @SerialName("global_paused") public val globalPaused: Boolean = false,
    /** 本流是否有专属覆盖条目。 */
    @SerialName("has_override") public val hasOverride: Boolean = false,
)

/** 聊天流的基础提示词与专属提示词。 */
@Serializable
public data class ChatPromptsDto(
    /** `group` 或 `private`。 */
    @SerialName("base_prompt_type") public val basePromptType: String = "",
    /** `群聊提示词` 或 `私聊提示词`。 */
    @SerialName("base_prompt_title") public val basePromptTitle: String = "",
    @SerialName("base_prompt") public val basePrompt: String = "",
    /** 只含精确作用于本流的条目。 */
    @SerialName("chat_prompts") public val chatPrompts: List<ChatPromptRuleDto> = emptyList(),
)

/** 一条专属提示词（`ChatPromptRule`）。 */
@Serializable
public data class ChatPromptRuleDto(
    /** 全局 `chat_prompts` 数组下标，删改时原样回传。 */
    @SerialName("index") public val index: Int = 0,
    @SerialName("platform") public val platform: String = "",
    @SerialName("item_id") public val itemId: String = "",
    /** `group` 或 `private`，由 `ruleTypeKind()` 归一。 */
    @SerialName("rule_type") public val ruleType: String = "",
    @SerialName("prompt") public val prompt: String = "",
)

/** 同平台的一个适配器插件（`ChatSessionDetail.adapters[]`）。 */
@Serializable
public data class ChatAdapterDetailDto(
    /** 驱动实例 ID；写放行覆盖时用它。 */
    @SerialName("adapter_id") public val adapterId: String = "",
    @SerialName("plugin_id") public val pluginId: String = "",
    @SerialName("gateway_name") public val gatewayName: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("scope") public val scope: String? = null,
    /** 来自适配器插件 metadata，可为空串。 */
    @SerialName("protocol") public val protocol: String = "",
    /** 来自适配器插件 metadata，可为空串。 */
    @SerialName("route_type") public val routeType: String = "",
    @SerialName("send_bound") public val sendBound: Boolean = false,
    @SerialName("receive_bound") public val receiveBound: Boolean = false,
    /** 等于 `send_bound || receive_bound`。 */
    @SerialName("routed") public val routed: Boolean = false,
    @SerialName("policy") public val policy: ChatAdapterPolicyResultDto = ChatAdapterPolicyResultDto(),
)

/**
 * 适配器放行求值结果（`AdapterPolicyResult`）。
 *
 * `adapters[].policy`、`PUT /sessions/{session_id}/adapters/policy` 的 `policy` 与 adapter-status 的
 * `statuses` 共用同一口径；`source` 与 `list_type` 是固定取值，`reason` 的枚举不封闭。
 */
@Serializable
public data class ChatAdapterPolicyResultDto(
    @SerialName("allowed") public val allowed: Boolean = false,
    /** false 表示没命中任何配置（内置平台豁免或隐式默认）。 */
    @SerialName("configured") public val configured: Boolean = false,
    /** `group` 或 `private`，由 `chatTypeKind()` 归一。 */
    @SerialName("chat_type") public val chatType: String = "",
    @SerialName("target_id") public val targetId: String = "",
    /** 空串、`override`、`default`、`whitelist` 或 `blacklist`，由 `listTypeKind()` 归一。 */
    @SerialName("list_type") public val listType: String = "",
    /** 空串、`adapter`、`defaults`、`internal_platform` 或 `implicit_default`，由 `sourceKind()` 归一。 */
    @SerialName("source") public val source: String = "",
    /** 常见取值见快照；枚举不封闭，未知值按未知处理。 */
    @SerialName("reason") public val reason: String = "",
    /** 命中的 ID；通配命中时为 `*`。 */
    @SerialName("matched_ids") public val matchedIds: List<String> = emptyList(),
)

/** 适配器策略的一个分节（`PolicySection`），群聊与私聊各一份。 */
@Serializable
public data class ChatAdapterPolicySectionDto(
    /** `inherit`、`allow` 或 `block`；写入时传 [ChatPolicyAction.wireValue]。 */
    @SerialName("default_action") public val defaultAction: String = "inherit",
    /** 放行的群号或用户 ID，支持 `*`。 */
    @SerialName("allow_ids") public val allowIds: List<String> = emptyList(),
    @SerialName("deny_ids") public val denyIds: List<String> = emptyList(),
)

/** 一个策略分组（`PolicyGroup`）；同一适配器内 `id` 与 `name` 都不能重复。 */
@Serializable
public data class ChatAdapterPolicyGroupDto(
    @SerialName("id") public val id: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("group") public val group: ChatAdapterPolicySectionDto = ChatAdapterPolicySectionDto(),
    @SerialName("private") public val privateSection: ChatAdapterPolicySectionDto = ChatAdapterPolicySectionDto(),
)

/** 适配器主程序侧的一组规则（`AdapterHostPolicy`）。 */
@Serializable
public data class ChatAdapterHostPolicyDto(
    @SerialName("group") public val group: ChatAdapterPolicySectionDto = ChatAdapterPolicySectionDto(),
    @SerialName("private") public val privateSection: ChatAdapterPolicySectionDto = ChatAdapterPolicySectionDto(),
    /** 当前生效分组 ID；只在策略文件里配置了分组时出现。 */
    @SerialName("active_group") public val activeGroup: String? = null,
    @SerialName("policy_groups") public val policyGroups: List<ChatAdapterPolicyGroupDto> = emptyList(),
)

/** 运行中适配器的身份（`AdapterIdentity`）；适配器未运行时为 null。 */
@Serializable
public data class ChatAdapterIdentityDto(
    @SerialName("adapter_id") public val adapterId: String = "",
    @SerialName("plugin_id") public val pluginId: String = "",
    @SerialName("gateway_name") public val gatewayName: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("scope") public val scope: String? = null,
)

/** 某个插件名下一条身份条目的规则（`AdapterAccountEntry.rules`）；只含配置过的聊天类型。 */
@Serializable
public data class ChatAdapterEntryRulesDto(
    @SerialName("group") public val group: ChatAdapterPolicySectionDto? = null,
    @SerialName("private") public val privateSection: ChatAdapterPolicySectionDto? = null,
)

/** 该插件名下某个身份的条目摘要（`AdapterAccountEntry`）。 */
@Serializable
public data class ChatAdapterAccountEntryDto(
    @SerialName("adapter_id") public val adapterId: String = "",
    @SerialName("account_id") public val accountId: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("gateway_name") public val gatewayName: String = "",
    @SerialName("scope") public val scope: String = "",
    @SerialName("rules") public val rules: ChatAdapterEntryRulesDto = ChatAdapterEntryRulesDto(),
)

/** 适配器的全局默认动作（`global_defaults` / `defaults`）；取值 `allow` 或 `block`。 */
@Serializable
public data class ChatAdapterPolicyGlobalDefaultsDto(
    @SerialName("group") public val group: String = "allow",
    @SerialName("private") public val privateSection: String = "allow",
)

/** 适配器插件的放行规则读取与写入结果（`GET` / `PUT /api/chat/adapters/plugins/{plugin_id}/policy`）。 */
@Serializable
public data class ChatAdapterPluginPolicyResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("plugin_id") public val pluginId: String = "",
    @SerialName("global_defaults") public val globalDefaults: ChatAdapterPolicyGlobalDefaultsDto =
        ChatAdapterPolicyGlobalDefaultsDto(),
    /** 当前身份带来的规则；没命中条目时仍是补齐后的默认值（`default_action:"inherit"`、名单为空）。 */
    @SerialName("policy") public val policy: ChatAdapterHostPolicyDto = ChatAdapterHostPolicyDto(),
    /** 适配器未运行时为 null。 */
    @SerialName("active_identity") public val activeIdentity: ChatAdapterIdentityDto? = null,
    /** 当前身份是否已有自己的规则条目。 */
    @SerialName("has_entry") public val hasEntry: Boolean = false,
    /** 该插件名下全部身份条目，含换号前的旧账号。 */
    @SerialName("account_entries") public val accountEntries: List<ChatAdapterAccountEntryDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 适配器插件放行规则的写入请求体（`PUT /api/chat/adapters/plugins/{plugin_id}/policy`）。
 *
 * 三项规则字段缺省时按服务端语义处理：[group] 与 [privateSection] 缺省按 `inherit` 加空名单，
 * [policyGroups] 为 null 表示不改动已有分组，[activeGroup] 必须与 [policyGroups] 同传。
 * 带 [policyGroups] 保存时，激活组的群聊与私聊规则必须与本请求顶层的 [group] 与 [privateSection] 完全一致。
 */
@Serializable
public data class ChatAdapterPolicyUpdateRequestDto(
    @SerialName("group") public val group: ChatAdapterPolicySectionDto? = null,
    @SerialName("private") public val privateSection: ChatAdapterPolicySectionDto? = null,
    @SerialName("policy_groups") public val policyGroups: List<ChatAdapterPolicyGroupDto>? = null,
    @SerialName("active_group") public val activeGroup: String? = null,
)

/** 适配器全局默认动作（`GET` / `PUT /api/chat/adapters/policy/defaults`）。 */
@Serializable
public data class ChatAdapterPolicyDefaultsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("defaults") public val defaults: ChatAdapterPolicyGlobalDefaultsDto =
        ChatAdapterPolicyGlobalDefaultsDto(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 适配器全局默认动作的写入请求体（`PUT /api/chat/adapters/policy/defaults`）。
 *
 * 两个字段都会写：只改一边时另一边按默认值 [ChatPolicyAction.Allow] 覆盖，调用方要改单边就必须两边都带。
 */
@Serializable
public data class ChatAdapterPolicyDefaultsRequestDto(
    @SerialName("group") public val group: ChatPolicyAction = ChatPolicyAction.Allow,
    @SerialName("private") public val privateSection: ChatPolicyAction = ChatPolicyAction.Allow,
)

/** 黑话处理的计数（`DELETE /api/chat/sessions/{session_id}` 的 `jargons`）。 */
@Serializable
public data class ChatSessionDeleteJargonCountsDto(
    /** 整条删除的黑话数。 */
    @SerialName("deleted") public val deleted: Int = 0,
    /** 只解链、保留共享黑话的条数。 */
    @SerialName("unlinked") public val unlinked: Int = 0,
    /** 处理过的引用数。 */
    @SerialName("removed_refs") public val removedRefs: Int = 0,
)

/** 删除量的一个分项（`DELETE /api/chat/sessions/{session_id}` 的 `items[]`）。 */
@Serializable
public data class ChatSessionDeleteItemDto(
    @SerialName("key") public val key: String = "",
    @SerialName("label") public val label: String = "",
    /** 本项删除的行数。 */
    @SerialName("count") public val count: Int = 0,
    /** 仅 [key] 为 `jargons` 的项有值，其余项缺这个字段。 */
    @SerialName("unlinked") public val unlinked: Int? = null,
)

/** 聊天流删除结果（`DELETE /api/chat/sessions/{session_id}`）。 */
@Serializable
public data class ChatSessionDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("session_id") public val sessionId: String = "",
    /** 各表删除行数合计，含被删的聊天流行，不含黑话解链。 */
    @SerialName("deleted_total") public val deletedTotal: Int = 0,
    @SerialName("jargons") public val jargons: ChatSessionDeleteJargonCountsDto = ChatSessionDeleteJargonCountsDto(),
    /** 前两项（适配器覆盖与黑话）有条件出现，其余固定出现。 */
    @SerialName("items") public val items: List<ChatSessionDeleteItemDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 单条聊天流适配器覆盖的写入请求体（`PUT /api/chat/sessions/{session_id}/adapters/policy`）。
 *
 * [adapterId] 取驱动实例 ID，不是插件 ID；[action] 取 `allow`、`block` 或 `inherit`，`inherit` 会删除覆盖。
 */
@Serializable
public data class ChatSessionAdapterPolicyRequestDto(
    @SerialName("adapter_id") public val adapterId: String,
    @SerialName("action") public val action: ChatPolicyAction,
)

/** 学习规则写入请求体（`PUT /api/chat/sessions/{session_id}/learning/{kind}`）。 */
@Serializable
public data class ChatLearningUpdateRequestDto(
    /** 是否使用已学到的内容；缺省即 true，不沿用旧值。 */
    @SerialName("use") public val use: Boolean = true,
    /** 是否继续学习入库；缺省即 true，不沿用旧值。 */
    @SerialName("learn") public val learn: Boolean = true,
)

/**
 * 私聊暂停回复的设置（`PUT /api/chat/sessions/{session_id}/private-reply-pause` 的 `paused`）。
 *
 * 服务端要求 `paused` 字段必填且允许取 `null`；[ChatPrivateReplyPauseSetting] 用一个三态枚举表达它，
 * 序列化交给 [ChatPrivateReplyPauseSettingSerializer]。
 */
@Serializable(with = ChatPrivateReplyPauseSettingSerializer::class)
public enum class ChatPrivateReplyPauseSetting {
    /** 暂停本私聊的自动回复（`paused: true`）。 */
    Paused,

    /** 恢复本私聊的自动回复（`paused: false`）。 */
    Resumed,

    /** 删除本流覆盖，恢复跟随全局开关（`paused: null`）。 */
    FollowGlobal,
}

/**
 * [ChatPrivateReplyPauseSetting] 的三态序列化。
 *
 * `ContractJson` 配置为 `explicitNulls=false`，普通可空字段编码时值为 null 会被整个省略，
 * 服务端于是因缺字段返回 422。这里把三态直接映射成 JSON 的 `true`、`false` 与 `null`，
 * 保证请求体里始终写出 `paused` 字段。
 */
public object ChatPrivateReplyPauseSettingSerializer : KSerializer<ChatPrivateReplyPauseSetting> {
    private val elementSerializer: KSerializer<JsonElement> = JsonElement.serializer()

    override val descriptor: SerialDescriptor = elementSerializer.descriptor

    override fun serialize(
        encoder: Encoder,
        value: ChatPrivateReplyPauseSetting,
    ) {
        val element: JsonElement =
            when (value) {
                ChatPrivateReplyPauseSetting.Paused -> JsonPrimitive(true)
                ChatPrivateReplyPauseSetting.Resumed -> JsonPrimitive(false)
                ChatPrivateReplyPauseSetting.FollowGlobal -> JsonNull
            }
        elementSerializer.serialize(encoder, element)
    }

    override fun deserialize(decoder: Decoder): ChatPrivateReplyPauseSetting =
        when (val element: JsonElement = elementSerializer.deserialize(decoder)) {
            JsonNull -> {
                ChatPrivateReplyPauseSetting.FollowGlobal
            }

            is JsonPrimitive -> {
                when (element.booleanOrNull) {
                    true -> ChatPrivateReplyPauseSetting.Paused
                    false -> ChatPrivateReplyPauseSetting.Resumed
                    null -> throw SerializationException("paused 只能是 true、false 或 null：${element.content}")
                }
            }

            else -> {
                throw SerializationException("paused 只能是 true、false 或 null")
            }
        }
}

/** 私聊暂停回复的请求体。 */
@Serializable
public data class ChatPrivateReplyPauseRequestDto(
    @SerialName("paused") public val paused: ChatPrivateReplyPauseSetting,
)

/** 专属提示词写入请求体（`PUT /api/chat/sessions/{session_id}/prompts`）；服务端会去掉首尾空白。 */
@Serializable
public data class ChatPromptSaveRequestDto(
    @SerialName("prompt") public val prompt: String = "",
)

/**
 * 发言频率规则写入请求体（`PUT /api/chat/sessions/{session_id}/talk-frequency`）。
 *
 * [value] 必填，取值 0–1（含端点），越界由服务端返回 422；[time] 取 `*`、空串或 `HH:MM-HH:MM`；
 * [previousTime] 只在改时段时用来定位旧规则。
 */
@Serializable
public data class ChatTalkFrequencySaveRequestDto(
    @SerialName("previous_time") public val previousTime: String? = null,
    @SerialName("time") public val time: String = "*",
    @SerialName("value") public val value: Double,
)

/**
 * 策略动作（`default_action`、适配器全局默认与单流覆盖的 `action`）。
 *
 * 读响应时用 `ChatParsers.kt` 的 `parseChatPolicyAction` 归一；作为请求字段时写成
 * [ChatPolicyAction.Allow]、[ChatPolicyAction.Block] 或 [ChatPolicyAction.Inherit]。
 * [Unknown] 只用于读取未知取值，不能写进请求体。
 */
@Serializable
public enum class ChatPolicyAction(
    /** 服务端取值。 */
    public val wireValue: String,
) {
    /** 放行。 */
    @SerialName("allow")
    Allow("allow"),

    /** 阻止。 */
    @SerialName("block")
    Block("block"),

    /** 继承上层规则：写单流覆盖时表示删除覆盖。 */
    @SerialName("inherit")
    Inherit("inherit"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

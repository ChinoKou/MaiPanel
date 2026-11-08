package io.github.chinokou.maipanel.core.contract.chat

import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalTime
import java.time.format.DateTimeParseException

/*
 * 聊天域的形态归一（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `chat.md` 第 0 节）。
 *
 * 时间：聊天流与历史消息的时间字段是 epoch 秒（浮点），归一为 Instant；发言频率的 `current_time` 是
 * 服务端本地 `HH:MM` 文本，归一为 LocalTime。epoch 秒换算复用记忆域已公开的 parseEpochSeconds。
 * 枚举：DTO 保留服务端原文，解析函数忽略 ASCII 大小写，未知取值归为 Unknown 且不抛异常；
 * `reason` 的枚举不封闭，保持字符串。
 * 可空字段：显示名按服务端记录的回退顺序归一；段数据保留原始 JSON，只按段类型取文本或内联媒体串，
 * 不另建媒体 DTO。
 * 分页：`total` 恒为本页条数，空页与末尾页分别判断，不把两者当成同一件事。
 */

// ---------------------------------------------------------------- 枚举

/** 聊天类型；`chat_type`、学习规则与策略求值共用 `group` 与 `private` 两个取值。 */
public enum class ChatType {
    /** 群聊。 */
    Group,

    /** 私聊。 */
    Private,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val CHAT_TYPE_GROUP: String = "group"
private const val CHAT_TYPE_PRIVATE: String = "private"

/** 把服务端取值归一为 [ChatType]：忽略 ASCII 大小写，其余（含 null）为 [ChatType.Unknown]。 */
public fun parseChatType(value: String?): ChatType =
    when (value?.lowercase()) {
        CHAT_TYPE_GROUP -> ChatType.Group
        CHAT_TYPE_PRIVATE -> ChatType.Private
        else -> ChatType.Unknown
    }

/** [ChatStreamDto] 的聊天类型。 */
public fun ChatStreamDto.chatTypeKind(): ChatType = parseChatType(chatType)

/** [ChatSessionDetailDto] 的聊天类型。 */
public fun ChatSessionDetailDto.chatTypeKind(): ChatType = parseChatType(chatType)

/** [ChatMatchedLearningRuleDto] 的聊天类型。 */
public fun ChatMatchedLearningRuleDto.typeKind(): ChatType = parseChatType(type)

/** [ChatTalkRuleDto] 的聊天类型。 */
public fun ChatTalkRuleDto.typeKind(): ChatType = parseChatType(type)

/** [ChatPromptsDto] 的基础提示词类型。 */
public fun ChatPromptsDto.basePromptTypeKind(): ChatType = parseChatType(basePromptType)

/** [ChatPromptRuleDto] 的适用范围类型。 */
public fun ChatPromptRuleDto.ruleTypeKind(): ChatType = parseChatType(ruleType)

/** [ChatAdapterPolicyResultDto] 的聊天类型。 */
public fun ChatAdapterPolicyResultDto.chatTypeKind(): ChatType = parseChatType(chatType)

/** 历史消息的发送角色；服务端取值是 `bot` 与 `user`。 */
public enum class ChatMessageRole {
    /** 机器人。 */
    Bot,

    /** 用户。 */
    User,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val ROLE_BOT: String = "bot"
private const val ROLE_USER: String = "user"

/** 把服务端取值归一为 [ChatMessageRole]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseChatMessageRole(value: String?): ChatMessageRole =
    when (value?.lowercase()) {
        ROLE_BOT -> ChatMessageRole.Bot
        ROLE_USER -> ChatMessageRole.User
        else -> ChatMessageRole.Unknown
    }

/** [ChatHistoryMessageDto] 的发送角色。 */
public fun ChatHistoryMessageDto.roleKind(): ChatMessageRole = parseChatMessageRole(type)

/** 历史消息的正文形态；服务端取值是 `text` 与 `rich`。 */
public enum class ChatMessageFormat {
    /** 纯文本，`segments` 为 null。 */
    Text,

    /** 富文本，`segments` 非 null。 */
    Rich,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val FORMAT_TEXT: String = "text"
private const val FORMAT_RICH: String = "rich"

/** 把服务端取值归一为 [ChatMessageFormat]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseChatMessageFormat(value: String?): ChatMessageFormat =
    when (value?.lowercase()) {
        FORMAT_TEXT -> ChatMessageFormat.Text
        FORMAT_RICH -> ChatMessageFormat.Rich
        else -> ChatMessageFormat.Unknown
    }

/** [ChatHistoryMessageDto] 的正文形态。 */
public fun ChatHistoryMessageDto.formatKind(): ChatMessageFormat = parseChatMessageFormat(messageType)

/**
 * 学习类型（`PUT /api/chat/sessions/{session_id}/learning/{kind}` 的路径参数）。
 *
 * 路径参数经 Retrofit 原样写入 URL，Api 方法保持字符串；调用方用本函数校验与展示取值。
 */
public enum class ChatLearningKind {
    /** 表达方式学习。 */
    Expression,

    /** 黑话学习。 */
    Jargon,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val LEARNING_EXPRESSION: String = "expression"
private const val LEARNING_JARGON: String = "jargon"

/** 把服务端取值归一为 [ChatLearningKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseChatLearningKind(value: String?): ChatLearningKind =
    when (value?.lowercase()) {
        LEARNING_EXPRESSION -> ChatLearningKind.Expression
        LEARNING_JARGON -> ChatLearningKind.Jargon
        else -> ChatLearningKind.Unknown
    }

/** 富文本消息的段类型（`segments[].type`）。 */
public enum class ChatSegmentKind {
    /** 纯文本，数据是字符串。 */
    Text,

    /** 图片，数据是 data-URL 整串。 */
    Image,

    /** 表情，数据是 data-URL 整串。 */
    Emoji,

    /** 语音，数据是 data-URL 整串。 */
    Voice,

    /** 文件，数据是对象。 */
    File,

    /** 提及，数据是对象。 */
    At,

    /** 引用回复，数据是对象。 */
    Reply,

    /** 合并转发，数据是节点数组。 */
    Forward,

    /** 服务端无法映射的原类型，数据是字符串或对象。 */
    Unknown,
}

private const val SEGMENT_TEXT: String = "text"
private const val SEGMENT_IMAGE: String = "image"
private const val SEGMENT_EMOJI: String = "emoji"
private const val SEGMENT_VOICE: String = "voice"
private const val SEGMENT_FILE: String = "file"
private const val SEGMENT_AT: String = "at"
private const val SEGMENT_REPLY: String = "reply"
private const val SEGMENT_FORWARD: String = "forward"

/** 把服务端取值归一为 [ChatSegmentKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseChatSegmentKind(value: String?): ChatSegmentKind =
    when (value?.lowercase()) {
        SEGMENT_TEXT -> ChatSegmentKind.Text
        SEGMENT_IMAGE -> ChatSegmentKind.Image
        SEGMENT_EMOJI -> ChatSegmentKind.Emoji
        SEGMENT_VOICE -> ChatSegmentKind.Voice
        SEGMENT_FILE -> ChatSegmentKind.File
        SEGMENT_AT -> ChatSegmentKind.At
        SEGMENT_REPLY -> ChatSegmentKind.Reply
        SEGMENT_FORWARD -> ChatSegmentKind.Forward
        else -> ChatSegmentKind.Unknown
    }

/** [ChatMessageSegmentDto] 的段类型。 */
public fun ChatMessageSegmentDto.segmentKind(): ChatSegmentKind = parseChatSegmentKind(type)

/** 适配器策略的名单类型（`AdapterPolicyResult.list_type`）。 */
public enum class ChatPolicyListType {
    /** 空串：没有命中具体名单。 */
    None,

    /** 适配器身份条目。 */
    Override,

    /** 全局默认节。 */
    Default,

    /** 白名单。 */
    Whitelist,

    /** 黑名单。 */
    Blacklist,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val LIST_TYPE_OVERRIDE: String = "override"
private const val LIST_TYPE_DEFAULT: String = "default"
private const val LIST_TYPE_WHITELIST: String = "whitelist"
private const val LIST_TYPE_BLACKLIST: String = "blacklist"

/** 把服务端取值归一为 [ChatPolicyListType]：忽略 ASCII 大小写，空串与缺失为 None，其余未知值为 Unknown。 */
public fun parseChatPolicyListType(value: String?): ChatPolicyListType =
    when (value?.lowercase()) {
        null, "" -> ChatPolicyListType.None
        LIST_TYPE_OVERRIDE -> ChatPolicyListType.Override
        LIST_TYPE_DEFAULT -> ChatPolicyListType.Default
        LIST_TYPE_WHITELIST -> ChatPolicyListType.Whitelist
        LIST_TYPE_BLACKLIST -> ChatPolicyListType.Blacklist
        else -> ChatPolicyListType.Unknown
    }

/** [ChatAdapterPolicyResultDto] 的名单类型。 */
public fun ChatAdapterPolicyResultDto.listTypeKind(): ChatPolicyListType = parseChatPolicyListType(listType)

/** 适配器策略的来源（`AdapterPolicyResult.source`）。 */
public enum class ChatPolicySource {
    /** 空串：没有命中配置。 */
    None,

    /** 适配器身份条目。 */
    Adapter,

    /** 全局默认节。 */
    Defaults,

    /** 内置平台豁免。 */
    InternalPlatform,

    /** 未配置时的隐式默认。 */
    ImplicitDefault,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val SOURCE_ADAPTER: String = "adapter"
private const val SOURCE_DEFAULTS: String = "defaults"
private const val SOURCE_INTERNAL_PLATFORM: String = "internal_platform"
private const val SOURCE_IMPLICIT_DEFAULT: String = "implicit_default"

/** 把服务端取值归一为 [ChatPolicySource]：忽略 ASCII 大小写，空串与缺失为 None，其余未知值为 Unknown。 */
public fun parseChatPolicySource(value: String?): ChatPolicySource =
    when (value?.lowercase()) {
        null, "" -> ChatPolicySource.None
        SOURCE_ADAPTER -> ChatPolicySource.Adapter
        SOURCE_DEFAULTS -> ChatPolicySource.Defaults
        SOURCE_INTERNAL_PLATFORM -> ChatPolicySource.InternalPlatform
        SOURCE_IMPLICIT_DEFAULT -> ChatPolicySource.ImplicitDefault
        else -> ChatPolicySource.Unknown
    }

/** [ChatAdapterPolicyResultDto] 的来源。 */
public fun ChatAdapterPolicyResultDto.sourceKind(): ChatPolicySource = parseChatPolicySource(source)

/** 适配器全局默认动作；只有 `allow` 与 `block` 两个取值，没有 `inherit`。 */
public enum class ChatAdapterDefaultAction {
    /** 未命中任何配置时放行。 */
    Allow,

    /** 未命中任何配置时阻止。 */
    Block,

    /** 服务端取值缺失或无法识别。 */
    Unknown,
}

private const val DEFAULT_ACTION_ALLOW: String = "allow"
private const val DEFAULT_ACTION_BLOCK: String = "block"

/** 把服务端取值归一为 [ChatAdapterDefaultAction]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseChatAdapterDefaultAction(value: String?): ChatAdapterDefaultAction =
    when (value?.lowercase()) {
        DEFAULT_ACTION_ALLOW -> ChatAdapterDefaultAction.Allow
        DEFAULT_ACTION_BLOCK -> ChatAdapterDefaultAction.Block
        else -> ChatAdapterDefaultAction.Unknown
    }

/** 适配器全局默认动作里的群聊项。 */
public fun ChatAdapterPolicyGlobalDefaultsDto.groupAction(): ChatAdapterDefaultAction = parseChatAdapterDefaultAction(group)

/** 适配器全局默认动作里的私聊项。 */
public fun ChatAdapterPolicyGlobalDefaultsDto.privateAction(): ChatAdapterDefaultAction = parseChatAdapterDefaultAction(privateSection)

/** 把服务端取值归一为 [ChatPolicyAction]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseChatPolicyAction(value: String?): ChatPolicyAction =
    when (value?.lowercase()) {
        ChatPolicyAction.Allow.wireValue -> ChatPolicyAction.Allow
        ChatPolicyAction.Block.wireValue -> ChatPolicyAction.Block
        ChatPolicyAction.Inherit.wireValue -> ChatPolicyAction.Inherit
        else -> ChatPolicyAction.Unknown
    }

/** [ChatAdapterPolicySectionDto] 的默认动作。 */
public fun ChatAdapterPolicySectionDto.defaultActionKind(): ChatPolicyAction = parseChatPolicyAction(defaultAction)

// ---------------------------------------------------------------- 时间

/** 聊天流的创建时刻（epoch 秒）。 */
public fun ChatStreamDto.createdInstant(): Instant? = parseEpochSeconds(createdAt)

/** 聊天流的最后活跃时刻（epoch 秒）；没有记录时为 null。 */
public fun ChatStreamDto.lastActiveInstant(): Instant? = parseEpochSeconds(lastActiveAt)

/** 聊天流最新消息的时刻（epoch 秒）。 */
public fun ChatStreamDto.latestMessageInstant(): Instant? = parseEpochSeconds(latestMessageAt)

/** 历史消息的发送时刻（epoch 秒）。 */
public fun ChatHistoryMessageDto.sentInstant(): Instant? = parseEpochSeconds(timestamp)

/**
 * 解析服务端本地 `HH:MM` 时钟文本；空串、缺失与无法解析的文本返回 null，不抛异常。
 *
 * 发言频率的 `current_time` 没有日期与时区，只用于显示服务端此刻的时间。
 */
public fun parseServerClockTime(text: String?): LocalTime? {
    if (text.isNullOrBlank()) {
        return null
    }
    return try {
        LocalTime.parse(text)
    } catch (_: DateTimeParseException) {
        null
    }
}

/** 发言频率配置里的服务端当前时刻。 */
public fun ChatTalkFrequencyDto.currentLocalTime(): LocalTime? = parseServerClockTime(currentTime)

// ---------------------------------------------------------------- 可空字段与回退

/** 聊天流的显示名；服务端已拼好，回退只处理空串。 */
public fun ChatStreamDto.displayTitle(): String =
    displayName.takeUnless { it.isBlank() }
        ?: targetId.takeUnless { it.isBlank() }
        ?: sessionId

/** 人物显示名，按快照的回退顺序依次取服务端的显示名、称呼、昵称与用户 ID。 */
public fun ChatPersonDto.displayLabel(): String =
    displayName.takeUnless { it.isBlank() }
        ?: personName?.takeUnless { it.isBlank() }
        ?: nickname.takeUnless { it.isBlank() }
        ?: userId

/** 历史消息的发送者名称；缺失时退回发送者 ID。 */
public fun ChatHistoryMessageDto.senderLabel(): String = senderName.takeUnless { it.isBlank() } ?: senderId

/** 历史消息的段列表；文本消息的 `segments` 为 null，这里按空列表处理。 */
public fun ChatHistoryMessageDto.segmentsOrEmpty(): List<ChatMessageSegmentDto> = segments.orEmpty()

/** 文本段的正文；不是文本段或数据不是字符串时返回 null。 */
public fun ChatMessageSegmentDto.textOrNull(): String? {
    if (segmentKind() != ChatSegmentKind.Text) {
        return null
    }
    return (data as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
}

/** 图片、表情与语音段的内联媒体串（data URL）；其它段返回 null。 */
public fun ChatMessageSegmentDto.inlineMediaOrNull(): String? {
    val inlineKind: Boolean =
        when (segmentKind()) {
            ChatSegmentKind.Image, ChatSegmentKind.Emoji, ChatSegmentKind.Voice -> true
            else -> false
        }
    if (!inlineKind) {
        return null
    }
    return (data as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
}

/** 详情是否是群聊流。 */
public fun ChatSessionDetailDto.isGroup(): Boolean = chatTypeKind() == ChatType.Group

/** 详情是否是私聊流。 */
public fun ChatSessionDetailDto.isPrivate(): Boolean = chatTypeKind() == ChatType.Private

/** 按驱动实例 ID 取详情里的适配器；没有同 ID 的适配器时返回 null。 */
public fun ChatSessionDetailDto.adapterById(adapterId: String): ChatAdapterDetailDto? =
    adapters.firstOrNull { adapter -> adapter.adapterId == adapterId }

/** 详情里正在承载本流的适配器；服务端把它们排在最前面，这里按 `routed` 过滤。 */
public fun ChatSessionDetailDto.routedAdapters(): List<ChatAdapterDetailDto> = adapters.filter { adapter -> adapter.routed }

/** 发言频率里当前真正生效的那条规则；至多一条。 */
public fun ChatTalkFrequencyDto.effectiveRule(): ChatTalkRuleDto? = matchedRules.firstOrNull { rule -> rule.isEffective }

/** 私聊的暂停是否跟随全局开关；false 表示本流有专属覆盖。 */
public fun ChatPrivateReplyDetailDto.followsGlobal(): Boolean = !hasOverride

/** 当前生效的策略分组；没有配置分组或该 ID 不在快照里时返回 null。 */
public fun ChatAdapterHostPolicyDto.activePolicyGroup(): ChatAdapterPolicyGroupDto? {
    val activeGroupId: String = activeGroup ?: return null
    return policyGroups.firstOrNull { group -> group.id == activeGroupId }
}

/** 适配器放行状态是否被阻止；`reason` 为空串表示放行。 */
public fun ChatAdapterStatusDto.isBlocked(): Boolean = !allowed

// ---------------------------------------------------------------- 分页

/** 聊天流列表页是否为空页；空页说明当前偏移已越过末尾。 */
public fun ChatSessionListResponseDto.isEmptyPage(): Boolean = sessions.isEmpty()

/**
 * 聊天流列表页是否是最后一页。
 *
 * 服务端不返回全库总数，`total` 只是本页条数；翻页直到返回条数小于 [pageSize] 即到尾。
 */
public fun ChatSessionListResponseDto.isLastPage(pageSize: Int): Boolean = pageSize > 0 && sessions.size < pageSize

/** 历史消息页是否为空页；数据库读失败也会得到空页，响应仍是成功。 */
public fun ChatHistoryResponseDto.isEmptyPage(): Boolean = messages.isEmpty()

/** 历史消息页是否是最后一页（已取到末尾）；判断口径与聊天流列表相同。 */
public fun ChatHistoryResponseDto.isLastPage(limit: Int): Boolean = limit > 0 && messages.size < limit

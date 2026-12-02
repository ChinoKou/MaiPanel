package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.LenientStringSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * 实时域名称（契约快照 第 0 节、`docs/ARCHITECTURE.md` §7.2）。
 *
 * `chat` 与 `system` 不经过订阅：`system` 在连接建立时下发 `ready`，`chat` 由 `call` 与推送事件组成。
 */
public object RealtimeDomainNames {
    /** 连接建立即下发 `ready` 的系统域。 */
    public const val SYSTEM: String = "system"

    /** 本地聊天室实时收发；推送事件带客户端会话标识。 */
    public const val CHAT: String = "chat"

    /** 运行日志尾随。 */
    public const val LOGS: String = "logs"

    /** 插件安装与更新进度。 */
    public const val PLUGIN_PROGRESS: String = "plugin_progress"

    /** 插件装载状态变更信号。 */
    public const val PLUGIN_RUNTIME: String = "plugin_runtime"

    /** 推理监控；`planner.*` 事件经增量编码下发。 */
    public const val MAISAKA_MONITOR: String = "maisaka_monitor"

    /** 协议允许 `op=subscribe` 的域。 */
    public val subscriptionDomains: Set<String> =
        setOf(
            LOGS,
            PLUGIN_PROGRESS,
            PLUGIN_RUNTIME,
            MAISAKA_MONITOR,
        )

    /** 全部已知域。 */
    public val all: Set<String> = subscriptionDomains + setOf(SYSTEM, CHAT)
}

/** 订阅应答的 `data`（`{domain, topic}`）；`logs`、`plugin_progress`、`plugin_runtime` 三个域共用。 */
@Serializable
public data class RealtimeSubscriptionAckDto(
    @SerialName("domain") public val domain: String = "",
    @SerialName("topic") public val topic: String = "",
)

/** 域名称是否已知；未知域的事件由通道按 `Undecodable` 处理。 */
public fun isKnownRealtimeDomain(domain: String): Boolean = domain in RealtimeDomainNames.all

// ---------------------------------------------------------------------------------------------
// chat 域（契约快照 第 3 节）
// ---------------------------------------------------------------------------------------------

/** `session.open` 的 `data`；`platform`、`person_id` 成对出现时才进入虚拟身份模式。 */
@Serializable
public data class ChatSessionOpenRequestDto(
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("user_name") public val userName: String? = null,
    @SerialName("client") public val client: ChatClientDto? = null,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("person_id") public val personId: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("group_name") public val groupName: String? = null,
    @SerialName("restore") public val restore: Boolean = false,
)

/** 客户端形态声明；`type` 取 `webui`、`floating` 或 `launcher`，其余取值由服务端按 `webui` 处理。 */
@Serializable
public data class ChatClientDto(
    @SerialName("type") public val type: String = "webui",
    @SerialName("name") public val name: String = "MaiBot WebUI",
    @SerialName("version") public val version: String? = null,
)

/** `session.open` 的应答；`session_id` 是 `<connection_id>:<客户端 session>` 的临时键，不持久化。 */
@Serializable
public data class ChatSessionOpenResponseDto(
    @SerialName("session") public val session: String = "",
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("client_mode") public val clientMode: String = "webui",
    @SerialName("client") public val client: ChatClientDto = ChatClientDto(),
)

/** `message.send` 的 `data`；[content] 为空时至少要有一个附件数组非空。 */
@Serializable
public data class ChatMessageSendRequestDto(
    @SerialName("content") public val content: String? = null,
    @SerialName("user_name") public val userName: String? = null,
    @SerialName("images") public val images: List<ChatInlineMediaDto> = emptyList(),
    @SerialName("emojis") public val emojis: List<ChatInlineMediaDto> = emptyList(),
    @SerialName("files") public val files: List<ChatFileAttachmentDto> = emptyList(),
    @SerialName("voices") public val voices: List<ChatInlineMediaDto> = emptyList(),
)

/** 内联图片、表情或语音；服务端按 `mime_type` 前缀与 base64 合法性静默丢弃非法项。 */
@Serializable
public data class ChatInlineMediaDto(
    @SerialName("name") public val name: String = "",
    @SerialName("mime_type") public val mimeType: String = "",
    @SerialName("base64") public val base64: String = "",
)

/** 聊天附件；`file_ref` 形式先经文件上传取得引用，内联形式直接携带内容。 */
@Serializable
public data class ChatFileAttachmentDto(
    @SerialName("file_ref") public val fileRef: String? = null,
    @SerialName("name") public val name: String? = null,
    @SerialName("mime_type") public val mimeType: String? = null,
    @SerialName("base64") public val base64: String? = null,
    @SerialName("size") public val size: Long? = null,
)

/** `message.send` 的应答；只代表消息已进入服务端处理队列。 */
@Serializable
public data class ChatMessageSendResponseDto(
    @SerialName("accepted") public val accepted: Boolean = false,
    @SerialName("session") public val session: String = "",
)

/** `session.close` 的应答。 */
@Serializable
public data class ChatSessionCloseResponseDto(
    @SerialName("session") public val session: String = "",
)

/** `session.update_nickname` 的 `data`。 */
@Serializable
public data class ChatNicknameUpdateRequestDto(
    @SerialName("user_name") public val userName: String,
)

/** `session.update_nickname` 的应答；普通模式下 `user_name` 被服务端覆盖为内部档案名。 */
@Serializable
public data class ChatNicknameUpdateResponseDto(
    @SerialName("session") public val session: String = "",
    @SerialName("user_name") public val userName: String = "",
)

/** `chat` 域的推送事件载荷；事件名与实现类的对应关系见各实现类的 KDoc。 */
public sealed interface ChatEventDto

/** `session_info`：连接上的会话身份与客户端形态。 */
@Serializable
public data class ChatSessionInfoEventDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("user_name") public val userName: String = "",
    @SerialName("bot_name") public val botName: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("client_mode") public val clientMode: String = "",
    @SerialName("client") public val client: ChatClientDto = ChatClientDto(),
    @SerialName("capabilities") public val capabilities: ChatCapabilitiesDto = ChatCapabilitiesDto(),
    /** `bot.qq_account > 0` 时才有；形态随服务端版本变化，读取文本走 `botQqText()`。 */
    @SerialName("bot_qq") public val botQq: JsonElement? = null,
    @SerialName("virtual_mode") public val virtualMode: Boolean? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("virtual_identity") public val virtualIdentity: ChatVirtualIdentityDto? = null,
) : ChatEventDto

/** 会话能力声明；服务端当前恒为全部 true。 */
@Serializable
public data class ChatCapabilitiesDto(
    @SerialName("history") public val history: Boolean = true,
    @SerialName("rich_segments") public val richSegments: Boolean = true,
    @SerialName("typing") public val typing: Boolean = true,
    @SerialName("attachments") public val attachments: Boolean = true,
    @SerialName("nickname_update") public val nicknameUpdate: Boolean = true,
)

/** 虚拟身份模式下的人物身份。 */
@Serializable
public data class ChatVirtualIdentityDto(
    @SerialName("platform") public val platform: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("user_nickname") public val userNickname: String = "",
    @SerialName("group_name") public val groupName: String = "",
)

/** `history`：会话最近的历史消息，固定最近 50 条、无分页。 */
@Serializable
public data class ChatHistoryEventDto(
    @SerialName("messages") public val messages: List<ChatHistoryMessageDto> = emptyList(),
    @SerialName("group_id") public val groupId: String? = null,
) : ChatEventDto

/** 一条历史消息；`type` 是 `bot` 或 `user`，`timestamp` 是秒。 */
@Serializable
public data class ChatHistoryMessageDto(
    @SerialName("id") public val id: String = "",
    @SerialName("type") public val type: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
    @SerialName("sender_name") public val senderName: String = "",
    @SerialName("sender_id") public val senderId: String? = null,
    @SerialName("is_bot") public val isBot: Boolean = false,
    @SerialName("message_type") public val messageType: String = "",
    @SerialName("segments") public val segments: List<ChatMessageSegmentDto>? = null,
)

/** `system`：欢迎语。 */
@Serializable
public data class ChatSystemEventDto(
    @SerialName("content") public val content: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : ChatEventDto

/**
 * `user_message`：用户自己发出的消息在服务端的应答。
 *
 * `images`、`emojis`、`files`、`voices` 是服务端发出的附件描述，字段随协议演进，保持原始 JSON；
 * 发送方的本地内容已经存在，展示不依赖这些描述。
 */
@Serializable
public data class ChatUserMessageEventDto(
    @SerialName("content") public val content: String = "",
    @SerialName("raw_content") public val rawContent: String = "",
    @SerialName("images") public val images: List<JsonElement> = emptyList(),
    @SerialName("emojis") public val emojis: List<JsonElement> = emptyList(),
    @SerialName("files") public val files: List<JsonElement> = emptyList(),
    @SerialName("voices") public val voices: List<JsonElement> = emptyList(),
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("message_id") public val messageId: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
    @SerialName("sender") public val sender: ChatSenderDto = ChatSenderDto(),
    @SerialName("virtual_mode") public val virtualMode: Boolean? = null,
    /** 发送方的内部会话键，用于识别自己消息的回显。 */
    @SerialName("origin") public val origin: String? = null,
) : ChatEventDto

/** `bot_message`：一条完整的回复；没有 `message_id`，也不做流式增量。 */
@Serializable
public data class ChatBotMessageEventDto(
    @SerialName("content") public val content: String = "",
    @SerialName("message_type") public val messageType: String = "",
    @SerialName("segments") public val segments: List<ChatMessageSegmentDto>? = null,
    @SerialName("timestamp") public val timestamp: Double = 0.0,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("sender") public val sender: ChatSenderDto = ChatSenderDto(),
) : ChatEventDto

/** 消息发送方；`avatar` 只在部分事件出现。 */
@Serializable
public data class ChatSenderDto(
    @SerialName("name") public val name: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("avatar") public val avatar: String? = null,
    @SerialName("is_bot") public val isBot: Boolean = false,
)

/** 富文本消息的一段；与内置聊天室 HTTP 历史使用同一类型。 */
public typealias ChatMessageSegmentDto = io.github.chinokou.maipanel.core.contract.chat.ChatMessageSegmentDto

/** `MessageSegment` 的 `type` 取值（契约快照 第 3.2 节）。 */
public object ChatSegmentTypes {
    /** 纯文本，`data` 是字符串。 */
    public const val TEXT: String = "text"

    /** 图片，`data` 是 data-URL 整串。 */
    public const val IMAGE: String = "image"

    /** 表情，`data` 是 data-URL 整串。 */
    public const val EMOJI: String = "emoji"

    /** 语音，`data` 是 data-URL 整串。 */
    public const val VOICE: String = "voice"

    /** 文件，`data` 是对象。 */
    public const val FILE: String = "file"

    /** 提及，`data` 是对象。 */
    public const val AT: String = "at"

    /** 引用回复，`data` 是对象。 */
    public const val REPLY: String = "reply"

    /** 合并转发，`data` 是节点数组。 */
    public const val FORWARD: String = "forward"

    /** 服务端无法映射的原类型，`data` 是字符串。 */
    public const val UNKNOWN: String = "unknown"
}

/** `file` 段的 `data`。 */
@Serializable
public data class ChatSegmentFileDto(
    @SerialName("name") public val name: String = "",
    @SerialName("mime_type") public val mimeType: String = "",
    @SerialName("size") public val size: Long = 0,
    @SerialName("base64") public val base64: String = "",
)

/** `at` 段的 `data`。 */
@Serializable
public data class ChatSegmentAtDto(
    @SerialName("target_user_id") public val targetUserId: String = "",
    @SerialName("target_user_nickname") public val targetUserNickname: String = "",
    @SerialName("target_user_cardname") public val targetUserCardname: String = "",
)

/** `reply` 段的 `data`。 */
@Serializable
public data class ChatSegmentReplyDto(
    @SerialName("target_message_id") public val targetMessageId: String = "",
    @SerialName("target_message_content") public val targetMessageContent: String = "",
    @SerialName("target_message_sender_id") public val targetMessageSenderId: String = "",
    @SerialName("target_message_sender_nickname") public val targetMessageSenderNickname: String = "",
    @SerialName("target_message_sender_cardname") public val targetMessageSenderCardname: String = "",
)

/** `typing`：只覆盖"消息处理中"，通常闪现约一秒；没有 `timestamp`。 */
@Serializable
public data class ChatTypingEventDto(
    @SerialName("is_typing") public val isTyping: Boolean = false,
) : ChatEventDto

/** `error`：聊天处理失败的说明。 */
@Serializable
public data class ChatErrorEventDto(
    @SerialName("content") public val content: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : ChatEventDto

/** `nickname_updated`：显示昵称已更新。 */
@Serializable
public data class ChatNicknameUpdatedEventDto(
    @SerialName("user_name") public val userName: String = "",
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : ChatEventDto

/** `virtual_identity_set`：虚拟身份切换完成；随后紧跟 `history`（可能还有 `system`）。 */
@Serializable
public data class ChatVirtualIdentitySetEventDto(
    @SerialName("config") public val config: ChatVirtualIdentityConfigDto = ChatVirtualIdentityConfigDto(),
    @SerialName("timestamp") public val timestamp: Double = 0.0,
) : ChatEventDto

/** 一条虚拟身份配置；`group_id` 缺省时由服务端生成。 */
@Serializable
public data class ChatVirtualIdentityConfigDto(
    @SerialName("enabled") public val enabled: Boolean = false,
    @SerialName("platform") public val platform: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("user_nickname") public val userNickname: String = "",
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("group_name") public val groupName: String = "",
)

// ---------------------------------------------------------------------------------------------
// logs 域（契约快照 第 4 节）
// ---------------------------------------------------------------------------------------------

/** `logs` 域的订阅参数；[replay] 是回放条数，服务端夹取 0 到 500。 */
@Serializable
public data class LogsSubscribeRequestDto(
    @SerialName("replay") public val replay: Int = 100,
)

/** `logs` 域的推送事件载荷。 */
public sealed interface LogsEventDto

/** `snapshot`：订阅后立即下发的一次回放。 */
@Serializable
public data class LogsSnapshotEventDto(
    @SerialName("entries") public val entries: List<LogEntryDto> = emptyList(),
) : LogsEventDto

/** `entry`：实时尾随的一条日志。 */
@Serializable
public data class LogsEntryEventDto(
    @SerialName("entry") public val entry: LogEntryDto = LogEntryDto(),
) : LogsEventDto

/** 一条日志；`timestamp` 是本地日期时间字符串，`level` 恒为大写。 */
@Serializable
public data class LogEntryDto(
    @SerialName("id") public val id: String = "",
    @SerialName("timestamp") public val timestamp: String = "",
    @SerialName("level") public val level: String = "",
    @SerialName("module") public val module: String = "",
    @Serializable(with = LenientStringSerializer::class)
    @SerialName("message")
    public val message: String = "",
    @SerialName("moduleColor") public val moduleColor: String? = null,
    @SerialName("moduleBackgroundColor") public val moduleBackgroundColor: String? = null,
    @SerialName("moduleBold") public val moduleBold: Boolean? = null,
    @SerialName("moduleDisplayName") public val moduleDisplayName: String? = null,
)

/** 日志等级（契约快照 第 4 节）。 */
public enum class LogLevel(
    /** 服务端取值。 */
    public val wireValue: String,
) {
    /** 调试。 */
    Debug("DEBUG"),

    /** 一般信息。 */
    Info("INFO"),

    /** 警告。 */
    Warning("WARNING"),

    /** 错误。 */
    Error("ERROR"),

    /** 严重错误。 */
    Critical("CRITICAL"),
}

// ---------------------------------------------------------------------------------------------
// plugin_progress 域（契约快照 第 5 节）
// ---------------------------------------------------------------------------------------------

/** `plugin_progress` 域的推送事件载荷。 */
public sealed interface PluginProgressEventDto

/** `snapshot`：订阅后立即下发的当前进度；空闲时也是一个 `operation=idle` 的对象。 */
@Serializable
public data class PluginProgressSnapshotEventDto(
    @SerialName("progress") public val progress: PluginProgressDto = PluginProgressDto(),
) : PluginProgressEventDto

/** `update`：进度变化。 */
@Serializable
public data class PluginProgressUpdateEventDto(
    @SerialName("progress") public val progress: PluginProgressDto = PluginProgressDto(),
) : PluginProgressEventDto

/**
 * 插件安装或更新进度；进度是服务端进程内的单例，多客户端看到同一份。
 *
 * `timestamp` 是服务端事件循环时钟的读数，不是 Unix 时间，只用于比较先后。
 */
@Serializable
public data class PluginProgressDto(
    @SerialName("operation") public val operation: String = "",
    @SerialName("stage") public val stage: String = "",
    @SerialName("progress") public val progress: Int = 0,
    @SerialName("message") public val message: String = "",
    @SerialName("error") public val error: String? = null,
    @SerialName("plugin_id") public val pluginId: String? = null,
    @SerialName("total_plugins") public val totalPlugins: Int = 0,
    @SerialName("loaded_plugins") public val loadedPlugins: Int = 0,
    @SerialName("timestamp") public val timestamp: Double? = null,
    @SerialName("mirror_id") public val mirrorId: String? = null,
    @SerialName("mirror_name") public val mirrorName: String? = null,
    @SerialName("mirror_index") public val mirrorIndex: Int? = null,
    @SerialName("total_mirrors") public val totalMirrors: Int? = null,
    @SerialName("attempt") public val attempt: Int? = null,
    @SerialName("max_attempts") public val maxAttempts: Int? = null,
)

// ---------------------------------------------------------------------------------------------
// plugin_runtime 域（契约快照 第 6 节）
// ---------------------------------------------------------------------------------------------

/**
 * `changed`：插件启用、禁用或装载状态变化的通知信号，`data` 恒为 `{}`。
 *
 * 收到信号后重新拉取插件列表；信号本身不含状态内容。未知字段忽略，便于服务端以后附加诊断信息。
 */
@Serializable
public data class PluginRuntimeChangedEventDto(
    @SerialName("timestamp") public val timestamp: Double? = null,
)

// ---------------------------------------------------------------------------------------------
// maisaka_monitor 域（契约快照 第 7 节）
// ---------------------------------------------------------------------------------------------

/** 推理监控的订阅模式。 */
public object MonitorModes {
    /** 整段回放，缺省模式。 */
    public const val REPLAY: String = "replay"

    /** 只下发会话概要，历史按 `history.load` 分页加载。 */
    public const val PAGED: String = "paged"
}

/** `maisaka_monitor` 的订阅参数。 */
@Serializable
public data class MonitorSubscribeRequestDto(
    /** 订阅模式，取 [MonitorModes] 的取值；省略时服务端按 `replay` 处理。 */
    @SerialName("mode") public val mode: String? = null,
    /** 回放起点，省略时从最早的事件开始。 */
    @SerialName("since_event_id") public val sinceEventId: Long? = null,
    /** `replay` 模式最多回放的事件数，服务端夹取 1 到 10000。 */
    @SerialName("replay_limit") public val replayLimit: Int? = null,
)

/** `maisaka_monitor` 的订阅应答；回显生效后的订阅参数。 */
@Serializable
public data class MonitorSubscribeResponseDto(
    @SerialName("domain") public val domain: String = "",
    @SerialName("topic") public val topic: String = "",
    @SerialName("mode") public val mode: String = MonitorModes.REPLAY,
    @SerialName("since_event_id") public val sinceEventId: Long = 0,
    @SerialName("replay_limit") public val replayLimit: Int = 1000,
)

/** `history.load` 的参数；[sessionId] 必填，缺失时服务端返回 `missing_session`。 */
@Serializable
public data class MonitorHistoryLoadRequestDto(
    @SerialName("session_id") public val sessionId: String,
    /** 从该事件之前往旧翻；0 表示从最新往旧翻。 */
    @SerialName("before_event_id") public val beforeEventId: Long? = null,
    /** 本页事件数，省略时取服务端事件存储的默认页大小。 */
    @SerialName("limit") public val limit: Int? = null,
)

/** `history.load` 的应答；服务端在应答之前先推送 `subagent.history` 与本页事件。 */
@Serializable
public data class MonitorHistoryLoadResponseDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("count") public val count: Int = 0,
    @SerialName("oldest_event_id") public val oldestEventId: Long = 0,
    @SerialName("has_more") public val hasMore: Boolean = false,
)

/** `maisaka_monitor` 的推送事件载荷；`planner.*` 事件在通道内还原为完整状态后以 [MonitorPlannerSnapshotDto] 交付。 */
public sealed interface MonitorEventDto

/**
 * `sessions.snapshot`：`paged` 模式下的会话概要。
 *
 * 会话概要是服务端演进最快的结构，元素保持原始 JSON；界面按已知字段读取，未知字段忽略。
 */
@Serializable
public data class MonitorSessionsSnapshotEventDto(
    @SerialName("sessions") public val sessions: List<JsonObject> = emptyList(),
    @SerialName("timestamp") public val timestamp: Double? = null,
) : MonitorEventDto

/** `stage.snapshot`：阶段状态板；元素结构同样不保证稳定，保持原始 JSON。 */
@Serializable
public data class MonitorStageSnapshotEventDto(
    @SerialName("entries") public val entries: List<JsonObject> = emptyList(),
    @SerialName("timestamp") public val timestamp: Double? = null,
) : MonitorEventDto

/**
 * 还原后的推理规划状态：`planner.progress`、`planner.finalized` 与 `planner.delta` 依次叠加得到，
 * 订阅方只看到完整状态。[finalized] 为 true 表示该事件是 `planner.finalized`。
 */
public data class MonitorPlannerSnapshotDto(
    /** 完整状态树；结构与服务端增量编码前的对象一致。 */
    public val state: JsonObject,
    public val finalized: Boolean,
    /** 服务端分配的事件序号；从完整快照中提取，缺失时为 0。 */
    public val eventId: Long = 0L,
) : MonitorEventDto

/** `planner.reset`：重置增量基准，此前叠加的状态全部丢弃。 */
public data object MonitorPlannerResetDto : MonitorEventDto

/** `subagent.history`：历史加载时服务端可能先推送的分段历史；元素结构保持原始 JSON。 */
public data class MonitorSubagentHistoryDto(
    public val payload: JsonObject,
) : MonitorEventDto

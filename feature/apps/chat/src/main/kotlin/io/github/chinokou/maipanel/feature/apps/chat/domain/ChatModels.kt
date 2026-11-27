package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.chat.ChatMessageSegmentDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSegmentTypes
import io.github.chinokou.maipanel.core.contract.realtime.asAt
import io.github.chinokou.maipanel.core.contract.realtime.asFile
import io.github.chinokou.maipanel.core.contract.realtime.asMediaDataUrl
import io.github.chinokou.maipanel.core.contract.realtime.asReply
import io.github.chinokou.maipanel.core.contract.realtime.asText
import io.github.chinokou.maipanel.core.contract.realtime.forwardNodes
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatMediaCacheStore
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.util.Base64

/** 富文本消息段的领域模型。 */
public sealed interface ChatRichSegment {
    public data class Text(
        public val text: String,
    ) : ChatRichSegment

    public data class Image(
        public val mimeType: String,
        public val inlineBase64: String? = null,
        public val cacheKey: String? = null,
        public val fileName: String = "",
        public val sizeBytes: Long = 0L,
    ) : ChatRichSegment

    public data class Emoji(
        public val mimeType: String,
        public val inlineBase64: String? = null,
        public val cacheKey: String? = null,
        public val fileName: String = "",
        public val sizeBytes: Long = 0L,
    ) : ChatRichSegment

    public data class Voice(
        public val mimeType: String,
        public val inlineBase64: String? = null,
        public val cacheKey: String? = null,
        public val sizeBytes: Long = 0L,
    ) : ChatRichSegment

    public data class FileAttachment(
        public val name: String,
        public val mimeType: String,
        public val sizeBytes: Long,
        public val fileRef: String? = null,
        public val inlineBase64: String? = null,
        public val cacheKey: String? = null,
    ) : ChatRichSegment

    public data class At(
        public val targetUserId: String,
        public val displayName: String,
    ) : ChatRichSegment

    public data class Reply(
        public val targetMessageId: String,
        public val senderName: String,
        public val preview: String,
    ) : ChatRichSegment

    public data class Forward(
        public val nodes: List<ChatForwardNode>,
    ) : ChatRichSegment

    public data class Unknown(
        public val originalType: String,
        public val fallbackText: String,
    ) : ChatRichSegment
}

/** 合并转发内的单个节点摘要。 */
public data class ChatForwardNode(
    public val senderName: String,
    public val content: String,
)

/** 持久化在 `segments_json` 中的紧凑段描述（避免把超 32 KB 的 base64 写入 SQLite）。 */
@Serializable
internal data class PersistedSegmentDto(
    @SerialName("k") val kind: String,
    @SerialName("t") val text: String = "",
    @SerialName("m") val mimeType: String = "",
    @SerialName("b") val inlineBase64: String? = null,
    @SerialName("c") val cacheKey: String? = null,
    @SerialName("n") val name: String = "",
    @SerialName("s") val sizeBytes: Long = 0L,
    @SerialName("r") val ref: String? = null,
    @SerialName("u") val targetId: String = "",
    @SerialName("p") val preview: String = "",
    @SerialName("nodes") val nodes: List<PersistedForwardNodeDto> = emptyList(),
)

@Serializable
internal data class PersistedForwardNodeDto(
    @SerialName("sender") val sender: String = "",
    @SerialName("content") val content: String = "",
)

/** 本地自定义表情领域模型。 */
public data class UserEmojiItem(
    public val id: String,
    public val contentType: String,
    public val contentUrl: String,
    public val createdAtEpochMillis: Long,
)

/** 人物候选领域模型（用于创建虚拟身份模拟群聊）。 */
public data class VirtualPersonCandidate(
    public val personId: String,
    public val userId: String,
    public val displayName: String,
    public val nickname: String,
    public val platform: String,
    public val isKnown: Boolean,
)

/** 人物库平台聚合项。 */
public data class VirtualPlatformOption(
    public val platform: String,
    public val count: Int,
)

/** 观察中的外部真实聊天流摘要。 */
public data class ObservedChatStream(
    public val sessionId: String,
    public val displayName: String,
    public val isGroupChat: Boolean,
    public val platform: String,
    public val targetId: String,
    public val userId: String?,
    public val groupId: String?,
    public val messageCount: Int,
    public val expressionCount: Int,
    public val jargonCount: Int,
    public val lastActiveEpochMillis: Long?,
    public val adapterAllowed: Boolean?,
    public val adapterReason: String,
)

/** 本地待发附件条目（图片或已上传文件）。 */
public data class PendingChatImage(
    public val id: String,
    public val fileName: String,
    public val mimeType: String,
    public val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingChatImage) return false
        return id == other.id && fileName == other.fileName && mimeType == other.mimeType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = id.hashCode()
}

/** 已上传待附带发送的文件引用。 */
public data class PendingChatFile(
    public val id: String,
    public val fileRef: String?,
    public val fileName: String,
    public val mimeType: String,
    public val sizeBytes: Long,
    public val uploading: Boolean = false,
    public val errorMessage: String? = null,
)

/** 聊天元信息。 */
public data class ChatServiceInfo(
    public val botName: String,
    public val platform: String,
    public val activeSessions: Int,
)

/** 聊天消息段解析、媒体外置落盘与持久化编解码工具。 */
internal object ChatSegmentCodec {
    private val LIST_SERIALIZER = ListSerializer(PersistedSegmentDto.serializer())

    /** 把服务端富文本段 DTO 转为领域模型，大体积内联媒体自动分流到 [mediaCacheStore]。 */
    fun fromContractSegments(
        profileId: ProfileId,
        segments: List<ChatMessageSegmentDto>?,
        mediaCacheStore: ChatMediaCacheStore,
    ): List<ChatRichSegment> {
        if (segments.isNullOrEmpty()) return emptyList()
        return segments.map { dto ->
            when (dto.type) {
                ChatSegmentTypes.TEXT -> {
                    ChatRichSegment.Text(dto.asText().orEmpty())
                }

                ChatSegmentTypes.IMAGE -> {
                    val parsed: ParsedDataUrl = parseDataUrl(dto.asMediaDataUrl().orEmpty(), defaultMime = "image/png")
                    offloadMedia(
                        profileId = profileId,
                        mimeType = parsed.mimeType,
                        base64 = parsed.base64,
                        mediaCacheStore = mediaCacheStore,
                    ).let { (inlineB64, cacheKey, sizeBytes) ->
                        ChatRichSegment.Image(
                            mimeType = parsed.mimeType,
                            inlineBase64 = inlineB64,
                            cacheKey = cacheKey,
                            sizeBytes = sizeBytes,
                        )
                    }
                }

                ChatSegmentTypes.EMOJI -> {
                    val parsed: ParsedDataUrl = parseDataUrl(dto.asMediaDataUrl().orEmpty(), defaultMime = "image/png")
                    offloadMedia(
                        profileId = profileId,
                        mimeType = parsed.mimeType,
                        base64 = parsed.base64,
                        mediaCacheStore = mediaCacheStore,
                    ).let { (inlineB64, cacheKey, sizeBytes) ->
                        ChatRichSegment.Emoji(
                            mimeType = parsed.mimeType,
                            inlineBase64 = inlineB64,
                            cacheKey = cacheKey,
                            sizeBytes = sizeBytes,
                        )
                    }
                }

                ChatSegmentTypes.VOICE -> {
                    val parsed: ParsedDataUrl = parseDataUrl(dto.asMediaDataUrl().orEmpty(), defaultMime = "audio/mpeg")
                    offloadMedia(
                        profileId = profileId,
                        mimeType = parsed.mimeType,
                        base64 = parsed.base64,
                        mediaCacheStore = mediaCacheStore,
                    ).let { (inlineB64, cacheKey, sizeBytes) ->
                        ChatRichSegment.Voice(
                            mimeType = parsed.mimeType,
                            inlineBase64 = inlineB64,
                            cacheKey = cacheKey,
                            sizeBytes = sizeBytes,
                        )
                    }
                }

                ChatSegmentTypes.FILE -> {
                    val file = dto.asFile()
                    if (file == null) {
                        ChatRichSegment.Unknown(originalType = dto.type, fallbackText = "[文件]")
                    } else {
                        val (inlineB64, cacheKey, computedSize) =
                            if (file.base64.isNotBlank()) {
                                offloadMedia(
                                    profileId = profileId,
                                    mimeType = file.mimeType.ifBlank { "application/octet-stream" },
                                    base64 = file.base64,
                                    mediaCacheStore = mediaCacheStore,
                                )
                            } else {
                                Triple(null, null, file.size)
                            }
                        ChatRichSegment.FileAttachment(
                            name = file.name.ifBlank { "file" },
                            mimeType = file.mimeType.ifBlank { "application/octet-stream" },
                            sizeBytes = if (file.size > 0L) file.size else computedSize,
                            inlineBase64 = inlineB64,
                            cacheKey = cacheKey,
                        )
                    }
                }

                ChatSegmentTypes.AT -> {
                    val at = dto.asAt()
                    val display: String =
                        at?.targetUserCardname?.takeIf(String::isNotBlank)
                            ?: at?.targetUserNickname?.takeIf(String::isNotBlank)
                            ?: at?.targetUserId.orEmpty()
                    ChatRichSegment.At(
                        targetUserId = at?.targetUserId.orEmpty(),
                        displayName = display,
                    )
                }

                ChatSegmentTypes.REPLY -> {
                    val reply = dto.asReply()
                    val sender: String =
                        reply?.targetMessageSenderCardname?.takeIf(String::isNotBlank)
                            ?: reply?.targetMessageSenderNickname?.takeIf(String::isNotBlank)
                            ?: reply?.targetMessageSenderId.orEmpty()
                    ChatRichSegment.Reply(
                        targetMessageId = reply?.targetMessageId.orEmpty(),
                        senderName = sender,
                        preview = reply?.targetMessageContent.orEmpty(),
                    )
                }

                ChatSegmentTypes.FORWARD -> {
                    val nodes: List<ChatForwardNode> =
                        dto.forwardNodes().map { node ->
                            val sender: String =
                                (node["sender_name"] as? JsonPrimitive)?.contentOrNull
                                    ?: (node["name"] as? JsonPrimitive)?.contentOrNull
                                    ?: (node["nickname"] as? JsonPrimitive)?.contentOrNull
                                    ?: ""
                            val text: String =
                                (node["content"] as? JsonPrimitive)?.contentOrNull
                                    ?: (node["text"] as? JsonPrimitive)?.contentOrNull
                                    ?: ""
                            ChatForwardNode(senderName = sender, content = text)
                        }
                    ChatRichSegment.Forward(nodes = nodes)
                }

                else -> {
                    val text: String =
                        (dto.data as? JsonPrimitive)?.contentOrNull
                            ?: dto.originalType?.let { "[$it]" }
                            ?: "[${dto.type.ifBlank { "unknown" }}]"
                    ChatRichSegment.Unknown(
                        originalType = dto.originalType ?: dto.type,
                        fallbackText = text,
                    )
                }
            }
        }
    }

    /** 编码为存入 `app_chat_messages.segments_json` 的字符串。 */
    fun encodeToJson(segments: List<ChatRichSegment>): String? {
        if (segments.isEmpty()) return null
        val dtoList: List<PersistedSegmentDto> =
            segments.map { seg ->
                when (seg) {
                    is ChatRichSegment.Text -> {
                        PersistedSegmentDto(kind = ChatSegmentTypes.TEXT, text = seg.text)
                    }

                    is ChatRichSegment.Image -> {
                        PersistedSegmentDto(
                            kind = ChatSegmentTypes.IMAGE,
                            mimeType = seg.mimeType,
                            inlineBase64 = seg.inlineBase64,
                            cacheKey = seg.cacheKey,
                            name = seg.fileName,
                            sizeBytes = seg.sizeBytes,
                        )
                    }

                    is ChatRichSegment.Emoji -> {
                        PersistedSegmentDto(
                            kind = ChatSegmentTypes.EMOJI,
                            mimeType = seg.mimeType,
                            inlineBase64 = seg.inlineBase64,
                            cacheKey = seg.cacheKey,
                            name = seg.fileName,
                            sizeBytes = seg.sizeBytes,
                        )
                    }

                    is ChatRichSegment.Voice -> {
                        PersistedSegmentDto(
                            kind = ChatSegmentTypes.VOICE,
                            mimeType = seg.mimeType,
                            inlineBase64 = seg.inlineBase64,
                            cacheKey = seg.cacheKey,
                            sizeBytes = seg.sizeBytes,
                        )
                    }

                    is ChatRichSegment.FileAttachment -> {
                        PersistedSegmentDto(
                            kind = ChatSegmentTypes.FILE,
                            name = seg.name,
                            mimeType = seg.mimeType,
                            sizeBytes = seg.sizeBytes,
                            ref = seg.fileRef,
                            inlineBase64 = seg.inlineBase64,
                            cacheKey = seg.cacheKey,
                        )
                    }

                    is ChatRichSegment.At -> {
                        PersistedSegmentDto(kind = ChatSegmentTypes.AT, targetId = seg.targetUserId, name = seg.displayName)
                    }

                    is ChatRichSegment.Reply -> {
                        PersistedSegmentDto(
                            kind = ChatSegmentTypes.REPLY,
                            targetId = seg.targetMessageId,
                            name = seg.senderName,
                            preview = seg.preview,
                        )
                    }

                    is ChatRichSegment.Forward -> {
                        PersistedSegmentDto(
                            kind = ChatSegmentTypes.FORWARD,
                            nodes = seg.nodes.map { PersistedForwardNodeDto(sender = it.senderName, content = it.content) },
                        )
                    }

                    is ChatRichSegment.Unknown -> {
                        PersistedSegmentDto(kind = ChatSegmentTypes.UNKNOWN, name = seg.originalType, text = seg.fallbackText)
                    }
                }
            }
        return ContractJson.encodeToString(LIST_SERIALIZER, dtoList)
    }

    /** 从 `segments_json` 还原富文本段列表。 */
    fun decodeFromJson(rawJson: String?): List<ChatRichSegment> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val list: List<PersistedSegmentDto> =
            try {
                ContractJson.decodeFromString(LIST_SERIALIZER, rawJson)
            } catch (_: SerializationException) {
                return emptyList()
            }
        return list.map { dto ->
            when (dto.kind) {
                ChatSegmentTypes.TEXT -> {
                    ChatRichSegment.Text(dto.text)
                }

                ChatSegmentTypes.IMAGE -> {
                    ChatRichSegment.Image(dto.mimeType, dto.inlineBase64, dto.cacheKey, dto.name, dto.sizeBytes)
                }

                ChatSegmentTypes.EMOJI -> {
                    ChatRichSegment.Emoji(dto.mimeType, dto.inlineBase64, dto.cacheKey, dto.name, dto.sizeBytes)
                }

                ChatSegmentTypes.VOICE -> {
                    ChatRichSegment.Voice(dto.mimeType, dto.inlineBase64, dto.cacheKey, dto.sizeBytes)
                }

                ChatSegmentTypes.FILE -> {
                    ChatRichSegment.FileAttachment(dto.name, dto.mimeType, dto.sizeBytes, dto.ref, dto.inlineBase64, dto.cacheKey)
                }

                ChatSegmentTypes.AT -> {
                    ChatRichSegment.At(dto.targetId, dto.name)
                }

                ChatSegmentTypes.REPLY -> {
                    ChatRichSegment.Reply(dto.targetId, dto.name, dto.preview)
                }

                ChatSegmentTypes.FORWARD -> {
                    ChatRichSegment.Forward(dto.nodes.map { ChatForwardNode(it.sender, it.content) })
                }

                else -> {
                    ChatRichSegment.Unknown(dto.name, dto.text)
                }
            }
        }
    }

    /** 读取段对应的原始字节（优先从内联 base64 解码，否则按 cacheKey 从实例私有缓存回读）。 */
    fun resolveBytes(
        profileId: ProfileId,
        inlineBase64: String?,
        cacheKey: String?,
        mediaCacheStore: ChatMediaCacheStore,
    ): ByteArray? {
        if (!inlineBase64.isNullOrBlank()) {
            return decodeBase64Safe(inlineBase64)
        }
        if (!cacheKey.isNullOrBlank()) {
            return mediaCacheStore.get(profileId, cacheKey)
        }
        return null
    }

    /** 根据本地发送字节构造段信息（大体积自动外置缓存）。 */
    fun storeOutgoingBytes(
        profileId: ProfileId,
        bytes: ByteArray,
        mediaCacheStore: ChatMediaCacheStore,
    ): Pair<String?, String?> {
        if (bytes.size > ChatConstants.INLINE_MEDIA_OFFLOAD_THRESHOLD_BYTES) {
            val cacheKey: String? = mediaCacheStore.put(profileId, bytes)
            if (cacheKey != null) {
                return null to cacheKey
            }
        }
        return Base64.getEncoder().encodeToString(bytes) to null
    }

    fun buildSummaryContent(
        rawContent: String,
        segments: List<ChatRichSegment>,
    ): String {
        if (rawContent.isNotBlank()) return rawContent
        if (segments.isEmpty()) return ""
        return segments
            .joinToString(" ") { seg ->
                when (seg) {
                    is ChatRichSegment.Text -> seg.text
                    is ChatRichSegment.Image -> "[图片]"
                    is ChatRichSegment.Emoji -> "[表情]"
                    is ChatRichSegment.Voice -> "[语音]"
                    is ChatRichSegment.FileAttachment -> "[文件: ${seg.name}]"
                    is ChatRichSegment.At -> "@${seg.displayName}"
                    is ChatRichSegment.Reply -> ""
                    is ChatRichSegment.Forward -> "[合并转发 ${seg.nodes.size} 条]"
                    is ChatRichSegment.Unknown -> seg.fallbackText
                }
            }.trim()
    }

    fun isBotRole(role: String): Boolean = role.equals(AppChatMessageRoles.BOT, ignoreCase = true)

    fun isUserRole(role: String): Boolean = role.equals(AppChatMessageRoles.USER, ignoreCase = true)

    fun extractEntryTimestampMillis(
        seconds: Double,
        fallbackMillis: Long,
    ): Long = if (seconds > 0.0) (seconds * 1_000.0).toLong() else fallbackMillis

    private fun offloadMedia(
        profileId: ProfileId,
        mimeType: String,
        base64: String,
        mediaCacheStore: ChatMediaCacheStore,
    ): Triple<String?, String?, Long> {
        if (base64.isBlank()) return Triple(null, null, 0L)
        val decoded: ByteArray = decodeBase64Safe(base64) ?: return Triple(null, null, 0L)
        val sizeBytes: Long = decoded.size.toLong()
        if (decoded.size > ChatConstants.INLINE_MEDIA_OFFLOAD_THRESHOLD_BYTES) {
            val cacheKey: String? = mediaCacheStore.put(profileId, decoded)
            if (cacheKey != null) {
                return Triple(null, cacheKey, sizeBytes)
            }
        }
        return Triple(base64, null, sizeBytes)
    }

    private data class ParsedDataUrl(
        val mimeType: String,
        val base64: String,
    )

    private fun parseDataUrl(
        raw: String,
        defaultMime: String,
    ): ParsedDataUrl {
        val trimmed: String = raw.trim()
        if (!trimmed.startsWith("data:")) {
            return ParsedDataUrl(mimeType = defaultMime, base64 = trimmed)
        }
        val commaIdx: Int = trimmed.indexOf(',')
        if (commaIdx < 0) return ParsedDataUrl(mimeType = defaultMime, base64 = "")
        val header: String = trimmed.substring(5, commaIdx)
        val mime: String = header.substringBefore(';').ifBlank { defaultMime }
        val payload: String = trimmed.substring(commaIdx + 1)
        return ParsedDataUrl(mimeType = mime, base64 = payload)
    }

    private fun decodeBase64Safe(raw: String): ByteArray? =
        try {
            Base64.getDecoder().decode(raw.replace("\n", "").replace("\r", "").trim())
        } catch (_: IllegalArgumentException) {
            null
        }
}

/** 构造存储入口摘要以便 UI 快速使用。 */
internal fun AppChatMessageEntry.parsedSegments(): List<ChatRichSegment> = ChatSegmentCodec.decodeFromJson(segmentsJson)

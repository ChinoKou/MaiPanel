package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.realtime.ChatBotMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatClientDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatErrorEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatFileAttachmentDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatHistoryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatInlineMediaDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatMessageSendRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatMessageSendResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatNicknameUpdateRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatNicknameUpdateResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatNicknameUpdatedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionCloseResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionInfoEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionOpenRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionOpenResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSystemEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatTypingEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatUserMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatVirtualIdentitySetEventDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import io.github.chinokou.maipanel.core.contract.realtime.botQqText
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfig
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTab
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.network.realtime.ContractRealtimeDomains
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeEvent
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.RealtimeBackgroundPolicy
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatMediaCacheStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import java.io.IOException
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/** 麦麦聊天消息系统通知文案格式化契约（脱离 Android 资源以支持纯 JVM 单元测试）。 */
public interface ChatAlertFormatter {
    public fun formatTitle(
        senderName: String,
        instanceName: String,
    ): String

    public fun formatBody(
        preview: String,
        hiddenPreview: Boolean,
        extraCount: Int,
    ): String
}

internal object DefaultChatAlertFormatter : ChatAlertFormatter {
    override fun formatTitle(
        senderName: String,
        instanceName: String,
    ): String = "$senderName · $instanceName"

    override fun formatBody(
        preview: String,
        hiddenPreview: Boolean,
        extraCount: Int,
    ): String =
        if (hiddenPreview) {
            if (extraCount > 0) "收到 ${extraCount + 1} 条新消息" else "收到一条新消息"
        } else if (extraCount > 0) {
            "$preview（另有 $extraCount 条新消息）"
        } else {
            preview
        }
}

/** 单个逻辑聊天标签页的在线运行态。 */
public data class ChatTabRuntimeState(
    public val tabId: String,
    public val serverSessionId: String = "",
    public val userId: String = "owner",
    public val userName: String = "",
    public val botName: String = "麦麦",
    public val botQq: String? = null,
    public val platform: String = "internal",
    public val virtualMode: Boolean = false,
    public val groupId: String? = null,
    public val isTyping: Boolean = false,
    public val opened: Boolean = false,
)

/**
 * 随已就绪实例运行的麦麦聊天后台采集器（docs/ARCHITECTURE.md §6.5、§8）。
 *
 * 参照 `LogsCollector`：
 * - 前台运行或后台满足三层保活门控（`app_chat` 订阅开启）时维持 `chat` 域接收与逻辑会话打开状态；
 * - 收发消息经去重落盘至 `AppChatMessageStore`（存储域关闭时回退内存缓冲）；
 * - 收到 `bot_message` 且当前界面不在该会话页时，按 `tabId` 做 3 秒聚合窗口经 `RealtimeAlertNotifier` 提醒。
 */
@Singleton
public class ChatCollector
    @Inject
    constructor(
        private val chatMessageStore: AppChatMessageStore,
        private val chatConfigStore: AppChatConfigStore,
        private val preferencesStore: PreferencesStore,
        private val mediaCacheStore: ChatMediaCacheStore,
        private val alertNotifier: RealtimeAlertNotifier,
        private val logger: Logger,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
        private val alertFormatter: ChatAlertFormatter = DefaultChatAlertFormatter,
    ) : SessionBackgroundCollector {
        override val id: String = ChatConstants.APP_ID

        private val mutableReceivingActive: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val mutableBackgroundGapOccurred: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val mutableTabRuntimes: MutableStateFlow<Map<String, ChatTabRuntimeState>> = MutableStateFlow(emptyMap())
        private val transientMessages: MutableStateFlow<Pair<ProfileId, List<AppChatMessageEntry>>?> = MutableStateFlow(null)

        private val activeBinding: AtomicReference<ActiveChatBinding?> = AtomicReference(null)
        private val pausedInBackground: AtomicBoolean = AtomicBoolean(false)
        private val visibleTabRef: AtomicReference<Pair<ProfileId, String>?> = AtomicReference(null)

        private val alertLock: Any = Any()
        private val pendingAlertsByTab: ConcurrentHashMap<String, PendingTabAlert> = ConcurrentHashMap()

        public val receivingActive: StateFlow<Boolean> = mutableReceivingActive.asStateFlow()

        public val backgroundGapOccurred: StateFlow<Boolean> = mutableBackgroundGapOccurred.asStateFlow()

        public val tabRuntimes: StateFlow<Map<String, ChatTabRuntimeState>> = mutableTabRuntimes.asStateFlow()

        internal fun observeTransient(profileId: ProfileId): Flow<List<AppChatMessageEntry>> =
            transientMessages.map { current ->
                current?.takeIf { it.first == profileId }?.second.orEmpty()
            }

        /** 界面进入或离开某个聊天标签页时调用，用于在用户正在浏览该会话时抑制重复通知。 */
        public fun setVisibleTab(
            profileId: ProfileId?,
            tabId: String?,
        ) {
            visibleTabRef.set(if (profileId != null && tabId != null) profileId to tabId else null)
        }

        public fun dismissBackgroundGap() {
            mutableBackgroundGapOccurred.value = false
        }

        /** 打开指定逻辑标签页（用于新建虚拟身份会话或恢复连接后重开）。 */
        public suspend fun openTab(
            tabId: String,
            virtualTab: AppChatVirtualTab?,
            restore: Boolean = false,
        ): ApiResult<ChatSessionOpenResponseDto> {
            val binding: ActiveChatBinding = activeBinding.get() ?: return disconnectedFailure("session.open")
            val config: AppChatConfig = chatConfigStore.config.first()
            val request =
                if (virtualTab != null) {
                    ChatSessionOpenRequestDto(
                        userId = virtualTab.userId.takeIf(String::isNotBlank),
                        userName = virtualTab.userName.takeIf(String::isNotBlank),
                        client = ChatClientDto(type = "webui", name = "MaiPanel"),
                        platform = virtualTab.platform,
                        personId = virtualTab.personId,
                        groupId = virtualTab.groupId,
                        groupName = virtualTab.groupName.takeIf(String::isNotBlank),
                        restore = restore,
                    )
                } else {
                    ChatSessionOpenRequestDto(
                        userName = config.userName.takeIf(String::isNotBlank),
                        client = ChatClientDto(type = "webui", name = "MaiPanel"),
                        restore = restore,
                    )
                }
            val payload: String = ContractJson.encodeToString(ChatSessionOpenRequestDto.serializer(), request)
            val result: ApiResult<ChatSessionOpenResponseDto> =
                binding.channel.call(
                    domain = RealtimeDomainNames.CHAT,
                    method = "session.open",
                    payload = payload,
                    session = tabId,
                    decode = { raw -> ContractJson.decodeFromString(raw) },
                )
            if (result is ApiResult.Success) {
                mutableTabRuntimes.update { current ->
                    val existing: ChatTabRuntimeState = current[tabId] ?: ChatTabRuntimeState(tabId = tabId)
                    current + (
                        tabId to
                            existing.copy(
                                serverSessionId = result.value.sessionId,
                                opened = true,
                                virtualMode = virtualTab != null,
                                platform = virtualTab?.platform ?: existing.platform,
                                groupId = virtualTab?.groupId ?: existing.groupId,
                            )
                    )
                }
            }
            return result
        }

        /** 关闭指定逻辑标签页。 */
        public suspend fun closeTab(tabId: String): ApiResult<ChatSessionCloseResponseDto> {
            val binding: ActiveChatBinding = activeBinding.get() ?: return disconnectedFailure("session.close")
            val result: ApiResult<ChatSessionCloseResponseDto> =
                binding.channel.call(
                    domain = RealtimeDomainNames.CHAT,
                    method = "session.close",
                    payload = "{}",
                    session = tabId,
                    decode = { raw -> ContractJson.decodeFromString(raw) },
                )
            mutableTabRuntimes.update { current -> current - tabId }
            return result
        }

        /** 发送一条聊天消息（支持文本、图片、用户表情与已上传文件引用）。 */
        public suspend fun sendMessage(
            tabId: String,
            content: String,
            images: List<PendingChatImage> = emptyList(),
            emojis: List<PendingChatImage> = emptyList(),
            files: List<PendingChatFile> = emptyList(),
            userName: String? = null,
        ): ApiResult<ChatMessageSendResponseDto> {
            val binding: ActiveChatBinding = activeBinding.get() ?: return disconnectedFailure("message.send")
            val trimmedContent: String = content.trim()
            val imageDtos: List<ChatInlineMediaDto> =
                images.map { img ->
                    ChatInlineMediaDto(
                        name = img.fileName,
                        mimeType = img.mimeType,
                        base64 = Base64.getEncoder().encodeToString(img.bytes),
                    )
                }
            val emojiDtos: List<ChatInlineMediaDto> =
                emojis.map { emoji ->
                    ChatInlineMediaDto(
                        name = emoji.fileName,
                        mimeType = emoji.mimeType,
                        base64 = Base64.getEncoder().encodeToString(emoji.bytes),
                    )
                }
            val fileDtos: List<ChatFileAttachmentDto> =
                files
                    .filter { !it.fileRef.isNullOrBlank() }
                    .map { file ->
                        ChatFileAttachmentDto(
                            fileRef = file.fileRef,
                            name = file.fileName,
                            mimeType = file.mimeType,
                            size = file.sizeBytes,
                        )
                    }
            val request =
                ChatMessageSendRequestDto(
                    content = trimmedContent.takeIf(String::isNotEmpty),
                    userName = userName?.takeIf(String::isNotBlank),
                    images = imageDtos,
                    emojis = emojiDtos,
                    files = fileDtos,
                )
            val payload: String = ContractJson.encodeToString(ChatMessageSendRequestDto.serializer(), request)
            val result: ApiResult<ChatMessageSendResponseDto> =
                binding.channel.call(
                    domain = RealtimeDomainNames.CHAT,
                    method = "message.send",
                    payload = payload,
                    session = tabId,
                    decode = { raw -> ContractJson.decodeFromString(raw) },
                )
            if (result is ApiResult.Success) {
                val nowMillis: Long = clock.now().toEpochMilli()
                val segments: MutableList<ChatRichSegment> = ArrayList()
                if (trimmedContent.isNotEmpty()) {
                    segments += ChatRichSegment.Text(trimmedContent)
                }
                images.forEach { img ->
                    val (inlineB64, cacheKey) = ChatSegmentCodec.storeOutgoingBytes(binding.profile.id, img.bytes, mediaCacheStore)
                    segments +=
                        ChatRichSegment.Image(
                            mimeType = img.mimeType,
                            inlineBase64 = inlineB64,
                            cacheKey = cacheKey,
                            fileName = img.fileName,
                            sizeBytes = img.bytes.size.toLong(),
                        )
                }
                emojis.forEach { emoji ->
                    val (inlineB64, cacheKey) = ChatSegmentCodec.storeOutgoingBytes(binding.profile.id, emoji.bytes, mediaCacheStore)
                    segments +=
                        ChatRichSegment.Emoji(
                            mimeType = emoji.mimeType,
                            inlineBase64 = inlineB64,
                            cacheKey = cacheKey,
                            fileName = emoji.fileName,
                            sizeBytes = emoji.bytes.size.toLong(),
                        )
                }
                files.forEach { file ->
                    segments +=
                        ChatRichSegment.FileAttachment(
                            name = file.fileName,
                            mimeType = file.mimeType,
                            sizeBytes = file.sizeBytes,
                            fileRef = file.fileRef,
                        )
                }
                val runtime: ChatTabRuntimeState? = mutableTabRuntimes.value[tabId]
                val senderName: String =
                    userName?.takeIf(String::isNotBlank)
                        ?: runtime?.userName?.takeIf(String::isNotBlank)
                        ?: "我"
                val localEntry =
                    AppChatMessageEntry(
                        tabId = tabId,
                        role = AppChatMessageRoles.USER,
                        senderName = senderName,
                        senderId = runtime?.userId.orEmpty(),
                        content = ChatSegmentCodec.buildSummaryContent(trimmedContent, segments),
                        messageType =
                            if (segments.size > 1 || images.isNotEmpty() || emojis.isNotEmpty() ||
                                files.isNotEmpty()
                            ) {
                                "rich"
                            } else {
                                "text"
                            },
                        segmentsJson = ChatSegmentCodec.encodeToJson(segments),
                        eventTimeEpochMillis = nowMillis,
                        recordedAtEpochMillis = nowMillis,
                    )
                persistOrBuffer(binding = binding, entry = localEntry)
            }
            return result
        }

        /** 修改当前会话的显示昵称。 */
        public suspend fun updateNickname(
            tabId: String,
            newNickname: String,
        ): ApiResult<ChatNicknameUpdateResponseDto> {
            val binding: ActiveChatBinding = activeBinding.get() ?: return disconnectedFailure("session.update_nickname")
            val payload: String =
                ContractJson.encodeToString(
                    ChatNicknameUpdateRequestDto.serializer(),
                    ChatNicknameUpdateRequestDto(userName = newNickname.trim()),
                )
            val result: ApiResult<ChatNicknameUpdateResponseDto> =
                binding.channel.call(
                    domain = RealtimeDomainNames.CHAT,
                    method = "session.update_nickname",
                    payload = payload,
                    session = tabId,
                    decode = { raw -> ContractJson.decodeFromString(raw) },
                )
            if (result is ApiResult.Success && tabId == ChatConstants.DEFAULT_TAB_ID) {
                chatConfigStore.updateConfig { it.copy(userName = result.value.userName.ifBlank { newNickname.trim() }) }
            }
            return result
        }

        /** 触发全部活跃逻辑会话执行一次 `session.open(restore = true)` 补齐缺口。 */
        public suspend fun restoreAllSessions() {
            val binding: ActiveChatBinding = activeBinding.get() ?: return
            openAllProfileTabs(binding = binding, restore = true)
        }

        override suspend fun run(
            profile: BackendProfile,
            session: BackendSession,
            channel: RealtimeChannel,
            backgroundPolicy: RealtimeBackgroundPolicy,
        ) {
            val initialSettings: CollectorSettings =
                settingsOf(preferencesStore.preferences.first(), chatConfigStore.config.first())
            val settingsState = MutableStateFlow(initialSettings)
            val binding = ActiveChatBinding(profile = profile, channel = channel, settings = settingsState)
            activeBinding.set(binding)
            transientMessages.value = null
            mutableTabRuntimes.value = emptyMap()
            pausedInBackground.set(false)
            mutableBackgroundGapOccurred.value = false
            cancelAllPendingAlerts()

            try {
                coroutineScope {
                    var appliedPolicy: DomainStoragePolicy = initialSettings.policy
                    chatMessageStore.applyPolicy(profile.id, appliedPolicy)

                    launch(dispatchers.default) {
                        combine(preferencesStore.preferences, chatConfigStore.config) { prefs, cfg ->
                            settingsOf(prefs, cfg)
                        }.collect { next ->
                            val previous: CollectorSettings = settingsState.value
                            if (next.policy.enabled != previous.policy.enabled) {
                                transientMessages.value = null
                            }
                            settingsState.value = next
                            if (next.policy != appliedPolicy) {
                                appliedPolicy = next.policy
                                chatMessageStore.applyPolicy(profile.id, next.policy)
                            }
                        }
                    }

                    backgroundPolicy
                        .observeSubscriptionActive(
                            subscriptionId = ChatConstants.BACKGROUND_SUBSCRIPTION_ID,
                            defaultEnabled = false,
                        ).distinctUntilChanged()
                        .collectLatest { active ->
                            if (!active) {
                                mutableReceivingActive.value = false
                                if (!backgroundPolicy.isForeground.value) {
                                    pausedInBackground.set(true)
                                }
                                return@collectLatest
                            }
                            val recoveredFromBackground: Boolean =
                                backgroundPolicy.isForeground.value && pausedInBackground.compareAndSet(true, false)
                            if (recoveredFromBackground) {
                                mutableBackgroundGapOccurred.value = true
                            }
                            mutableReceivingActive.value = true
                            val openerJob: Job =
                                launch(dispatchers.io) {
                                    openAllProfileTabs(binding = binding, restore = true)
                                }
                            try {
                                channel
                                    .subscribe(domain = ContractRealtimeDomains.chat(), topic = null)
                                    .collect { event ->
                                        when (event) {
                                            is RealtimeEvent.Domain -> {
                                                val tabId: String =
                                                    event.session?.takeIf(String::isNotBlank) ?: ChatConstants.DEFAULT_TAB_ID
                                                handleDomainEvent(
                                                    binding = binding,
                                                    tabId = tabId,
                                                    payload = event.payload,
                                                    isForeground = backgroundPolicy.isForeground.value,
                                                    alertScope = this,
                                                )
                                            }

                                            RealtimeEvent.Reconnected -> {
                                                logger.info("麦麦聊天实时通道已重连，恢复逻辑会话")
                                                launch(dispatchers.io) {
                                                    openAllProfileTabs(binding = binding, restore = true)
                                                }
                                            }

                                            is RealtimeEvent.Undecodable -> {
                                                logger.warn("麦麦聊天收到无法解析的实时帧")
                                            }
                                        }
                                    }
                            } finally {
                                openerJob.cancel()
                                mutableReceivingActive.value = false
                            }
                        }
                }
            } catch (error: IOException) {
                logger.error("麦麦聊天本地持久化异常，采集暂停", error)
            } finally {
                activeBinding.compareAndSet(binding, null)
                mutableReceivingActive.value = false
                mutableTabRuntimes.value = emptyMap()
                pausedInBackground.set(false)
                cancelAllPendingAlerts()
            }
        }

        private suspend fun openAllProfileTabs(
            binding: ActiveChatBinding,
            restore: Boolean,
        ) {
            openTab(tabId = ChatConstants.DEFAULT_TAB_ID, virtualTab = null, restore = restore)
            val virtualTabs: List<AppChatVirtualTab> = chatConfigStore.currentVirtualTabs(binding.profile.id)
            virtualTabs.forEach { tab ->
                openTab(tabId = tab.id, virtualTab = tab, restore = restore)
            }
        }

        private suspend fun handleDomainEvent(
            binding: ActiveChatBinding,
            tabId: String,
            payload: ChatEventDto,
            isForeground: Boolean,
            alertScope: CoroutineScope,
        ) {
            val nowMillis: Long = clock.now().toEpochMilli()
            when (payload) {
                is ChatSessionInfoEventDto -> {
                    mutableTabRuntimes.update { current ->
                        val prev: ChatTabRuntimeState = current[tabId] ?: ChatTabRuntimeState(tabId = tabId)
                        current + (
                            tabId to
                                prev.copy(
                                    serverSessionId = payload.sessionId.ifBlank { prev.serverSessionId },
                                    userId = payload.userId.ifBlank { prev.userId },
                                    userName = payload.userName.ifBlank { prev.userName },
                                    botName = payload.botName.ifBlank { prev.botName },
                                    botQq = payload.botQqText() ?: prev.botQq,
                                    platform = payload.platform.ifBlank { prev.platform },
                                    virtualMode = payload.virtualMode ?: prev.virtualMode,
                                    groupId = payload.groupId ?: prev.groupId,
                                    opened = true,
                                )
                        )
                    }
                }

                is ChatHistoryEventDto -> {
                    val entries: List<AppChatMessageEntry> =
                        payload.messages.map { item ->
                            val segments: List<ChatRichSegment> =
                                ChatSegmentCodec.fromContractSegments(
                                    profileId = binding.profile.id,
                                    segments = item.segments,
                                    mediaCacheStore = mediaCacheStore,
                                )
                            val role: String =
                                if (item.isBot || item.type.equals("bot", ignoreCase = true)) {
                                    AppChatMessageRoles.BOT
                                } else {
                                    AppChatMessageRoles.USER
                                }
                            val ts: Long = ChatSegmentCodec.extractEntryTimestampMillis(item.timestamp, nowMillis)
                            AppChatMessageEntry(
                                tabId = tabId,
                                serverMessageId = item.id,
                                role = role,
                                senderName = item.senderName,
                                senderId = item.senderId.orEmpty(),
                                content = ChatSegmentCodec.buildSummaryContent(item.content, segments),
                                messageType = item.messageType.ifBlank { if (segments.isNotEmpty()) "rich" else "text" },
                                segmentsJson = ChatSegmentCodec.encodeToJson(segments),
                                eventTimeEpochMillis = ts,
                                recordedAtEpochMillis = ts,
                                fromHistory = true,
                            )
                        }
                    mergeHistoryOrBuffer(binding = binding, tabId = tabId, entries = entries)
                }

                is ChatUserMessageEventDto -> {
                    val ts: Long = ChatSegmentCodec.extractEntryTimestampMillis(payload.timestamp, nowMillis)
                    val entry =
                        AppChatMessageEntry(
                            tabId = tabId,
                            serverMessageId = payload.messageId,
                            role = AppChatMessageRoles.USER,
                            senderName = payload.sender.name,
                            senderId = payload.sender.userId,
                            content = payload.content.ifBlank { payload.rawContent },
                            messageType = "text",
                            eventTimeEpochMillis = ts,
                            recordedAtEpochMillis = nowMillis,
                        )
                    persistOrBuffer(binding = binding, entry = entry)
                }

                is ChatBotMessageEventDto -> {
                    mutableTabRuntimes.update { current ->
                        val prev: ChatTabRuntimeState = current[tabId] ?: ChatTabRuntimeState(tabId = tabId)
                        current + (tabId to prev.copy(isTyping = false))
                    }
                    val segments: List<ChatRichSegment> =
                        ChatSegmentCodec.fromContractSegments(
                            profileId = binding.profile.id,
                            segments = payload.segments,
                            mediaCacheStore = mediaCacheStore,
                        )
                    val ts: Long = ChatSegmentCodec.extractEntryTimestampMillis(payload.timestamp, nowMillis)
                    val summary: String = ChatSegmentCodec.buildSummaryContent(payload.content, segments)
                    val senderName: String =
                        payload.sender.name.ifBlank {
                            mutableTabRuntimes.value[tabId]?.botName ?: "麦麦"
                        }
                    val entry =
                        AppChatMessageEntry(
                            tabId = tabId,
                            role = AppChatMessageRoles.BOT,
                            senderName = senderName,
                            senderId = payload.sender.userId.ifBlank { "bot" },
                            content = summary,
                            messageType = payload.messageType.ifBlank { if (segments.isNotEmpty()) "rich" else "text" },
                            segmentsJson = ChatSegmentCodec.encodeToJson(segments),
                            eventTimeEpochMillis = ts,
                            recordedAtEpochMillis = nowMillis,
                        )
                    val stored: Boolean = persistOrBuffer(binding = binding, entry = entry)
                    if (stored) {
                        maybeNotifyBotMessage(
                            binding = binding,
                            tabId = tabId,
                            senderName = senderName,
                            summary = summary.ifBlank { "[消息]" },
                            isForeground = isForeground,
                            alertScope = alertScope,
                        )
                    }
                }

                is ChatSystemEventDto -> {
                    // 连接欢迎语与临时系统状态不落盘，避免每次重连在历史记录里堆积并覆盖会话摘要。
                    val trimmed: String = payload.content.trim()
                    if (trimmed.isNotBlank() && !isConnectionWelcomeNotice(trimmed)) {
                        val ts: Long = ChatSegmentCodec.extractEntryTimestampMillis(payload.timestamp, nowMillis)
                        bufferTransientOnly(
                            profileId = binding.profile.id,
                            entry =
                                AppChatMessageEntry(
                                    tabId = tabId,
                                    role = AppChatMessageRoles.SYSTEM,
                                    senderName = "系统",
                                    content = trimmed,
                                    eventTimeEpochMillis = ts,
                                    recordedAtEpochMillis = nowMillis,
                                ),
                        )
                    }
                }

                is ChatErrorEventDto -> {
                    val ts: Long = ChatSegmentCodec.extractEntryTimestampMillis(payload.timestamp, nowMillis)
                    persistOrBuffer(
                        binding = binding,
                        entry =
                            AppChatMessageEntry(
                                tabId = tabId,
                                role = AppChatMessageRoles.ERROR,
                                senderName = "错误",
                                content = payload.content,
                                eventTimeEpochMillis = ts,
                                recordedAtEpochMillis = nowMillis,
                            ),
                    )
                }

                is ChatTypingEventDto -> {
                    mutableTabRuntimes.update { current ->
                        val prev: ChatTabRuntimeState = current[tabId] ?: ChatTabRuntimeState(tabId = tabId)
                        current + (tabId to prev.copy(isTyping = payload.isTyping))
                    }
                }

                is ChatNicknameUpdatedEventDto -> {
                    mutableTabRuntimes.update { current ->
                        val prev: ChatTabRuntimeState = current[tabId] ?: ChatTabRuntimeState(tabId = tabId)
                        current + (tabId to prev.copy(userName = payload.userName))
                    }
                }

                is ChatVirtualIdentitySetEventDto -> {
                    mutableTabRuntimes.update { current ->
                        val prev: ChatTabRuntimeState = current[tabId] ?: ChatTabRuntimeState(tabId = tabId)
                        current + (
                            tabId to
                                prev.copy(
                                    virtualMode = payload.config.enabled,
                                    platform = payload.config.platform.ifBlank { prev.platform },
                                    userId = payload.config.userId.ifBlank { prev.userId },
                                    userName = payload.config.userNickname.ifBlank { prev.userName },
                                    groupId = payload.config.groupId ?: prev.groupId,
                                )
                        )
                    }
                }
            }
        }

        private fun bufferTransientOnly(
            profileId: ProfileId,
            entry: AppChatMessageEntry,
        ) {
            transientMessages.update { current ->
                val list: List<AppChatMessageEntry> =
                    if (current?.first == profileId) current.second else emptyList()
                val key: String = entry.effectiveDedupKey()
                if (list.any { it.tabId == entry.tabId && it.effectiveDedupKey() == key }) {
                    current ?: (profileId to list)
                } else {
                    profileId to (list + entry).takeLast(ChatConstants.MAX_TRANSIENT_MESSAGES)
                }
            }
        }

        private suspend fun persistOrBuffer(
            binding: ActiveChatBinding,
            entry: AppChatMessageEntry,
        ): Boolean {
            val settings: CollectorSettings = binding.settings.value
            if (settings.policy.enabled) {
                return chatMessageStore.appendLive(binding.profile.id, entry, settings.policy)
            }
            var inserted = false
            transientMessages.update { current ->
                val list: List<AppChatMessageEntry> =
                    if (current?.first == binding.profile.id) current.second else emptyList()
                val key: String = entry.effectiveDedupKey()
                if (list.any { it.tabId == entry.tabId && it.effectiveDedupKey() == key }) {
                    current ?: (binding.profile.id to list)
                } else {
                    inserted = true
                    binding.profile.id to (list + entry).takeLast(ChatConstants.MAX_TRANSIENT_MESSAGES)
                }
            }
            return inserted
        }

        private suspend fun mergeHistoryOrBuffer(
            binding: ActiveChatBinding,
            tabId: String,
            entries: List<AppChatMessageEntry>,
        ) {
            if (entries.isEmpty()) return
            val settings: CollectorSettings = binding.settings.value
            if (settings.policy.enabled) {
                chatMessageStore.mergeHistory(binding.profile.id, tabId, entries, settings.policy)
            } else {
                transientMessages.update { current ->
                    val list: List<AppChatMessageEntry> =
                        if (current?.first == binding.profile.id) current.second else emptyList()
                    val existing: MutableSet<String> =
                        list.filter { it.tabId == tabId }.map { it.effectiveDedupKey() }.toMutableSet()
                    val fresh: List<AppChatMessageEntry> = entries.filter { existing.add(it.effectiveDedupKey()) }
                    val merged: List<AppChatMessageEntry> =
                        (list + fresh)
                            .sortedBy { it.eventTimeEpochMillis }
                            .takeLast(ChatConstants.MAX_TRANSIENT_MESSAGES)
                    binding.profile.id to merged
                }
            }
        }

        private fun maybeNotifyBotMessage(
            binding: ActiveChatBinding,
            tabId: String,
            senderName: String,
            summary: String,
            isForeground: Boolean,
            alertScope: CoroutineScope,
        ) {
            val settings: CollectorSettings = binding.settings.value
            if (!settings.notificationsEnabled) return
            val visible: Pair<ProfileId, String>? = visibleTabRef.get()
            if (isForeground && visible != null && visible.first == binding.profile.id && visible.second == tabId) {
                return
            }
            synchronized(alertLock) {
                val existing: PendingTabAlert? = pendingAlertsByTab[tabId]
                if (existing == null) {
                    val flushJob: Job =
                        alertScope.launch(dispatchers.default) {
                            delay(ChatConstants.NOTIFICATION_AGGREGATION_WINDOW_MILLIS)
                            flushTabAlert(tabId = tabId, profile = binding.profile)
                        }
                    pendingAlertsByTab[tabId] =
                        PendingTabAlert(
                            senderName = senderName,
                            latestPreview = summary,
                            count = 1,
                            hidePreview = settings.config.hideNotificationPreview,
                            flushJob = flushJob,
                        )
                } else {
                    pendingAlertsByTab[tabId] =
                        existing.copy(
                            senderName = senderName,
                            latestPreview = summary,
                            count = existing.count + 1,
                            hidePreview = settings.config.hideNotificationPreview,
                        )
                }
            }
        }

        private fun flushTabAlert(
            tabId: String,
            profile: BackendProfile,
        ) {
            val pending: PendingTabAlert =
                synchronized(alertLock) {
                    pendingAlertsByTab.remove(tabId)
                } ?: return
            val nowMillis: Long = clock.now().toEpochMilli()
            alertNotifier.notify(
                RealtimeAlert(
                    id = "chat:${profile.id.value}:$tabId",
                    channelId = ChatConstants.ALERT_CHANNEL_ID,
                    title = alertFormatter.formatTitle(pending.senderName, profile.displayName),
                    body =
                        alertFormatter.formatBody(
                            preview = pending.latestPreview,
                            hiddenPreview = pending.hidePreview,
                            extraCount = (pending.count - 1).coerceAtLeast(0),
                        ),
                    timestampEpochMillis = nowMillis,
                    sourceModuleId = ChatConstants.APP_ID,
                    profileId = profile.id.value,
                    importance = AlertImportance.High,
                    target =
                        ApplicationNotificationTarget(
                            appId = ChatConstants.APP_ID,
                            profileId = profile.id.value,
                            args = mapOf(AppLaunchKeys.TAB_ID to tabId),
                        ),
                ),
            )
        }

        private fun cancelAllPendingAlerts() {
            synchronized(alertLock) {
                pendingAlertsByTab.values.forEach { it.flushJob.cancel() }
                pendingAlertsByTab.clear()
            }
        }

        private fun settingsOf(
            prefs: AppPreferences,
            config: AppChatConfig,
        ): CollectorSettings =
            CollectorSettings(
                policy = prefs.policyFor(ChatConstants.STORAGE_DOMAIN_ID, ChatConstants.defaultStoragePolicy),
                notificationsEnabled = prefs.isNotificationChannelEnabled(ChatConstants.ALERT_CHANNEL_ID, defaultEnabled = true),
                config = config,
            )

        private fun disconnectedFailure(method: String): ApiResult.Failure =
            ApiResult.Failure(
                ApiError.Business(
                    RequestSummary("WEBSOCKET", "/api/webui/ws#$method"),
                    "当前实时通道尚未就绪",
                ),
            )

        private data class CollectorSettings(
            val policy: DomainStoragePolicy,
            val notificationsEnabled: Boolean,
            val config: AppChatConfig,
        )

        private data class ActiveChatBinding(
            val profile: BackendProfile,
            val channel: RealtimeChannel,
            val settings: MutableStateFlow<CollectorSettings>,
        )

        private data class PendingTabAlert(
            val senderName: String,
            val latestPreview: String,
            val count: Int,
            val hidePreview: Boolean,
            val flushJob: Job,
        )

        public companion object {
            /** 识别后端每次建立聊天室连接时下发的瞬态欢迎提示语。 */
            internal fun isConnectionWelcomeNotice(content: String): Boolean {
                val trimmed: String = content.trim()
                if (trimmed.isEmpty()) return false
                return trimmed.contains("已连接到本地聊天室") ||
                    trimmed.contains("的身份连接到「") ||
                    trimmed.contains("Connected to local chat", ignoreCase = true)
            }
        }
    }

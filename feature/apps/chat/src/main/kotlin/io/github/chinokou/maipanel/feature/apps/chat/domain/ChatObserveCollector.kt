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
import io.github.chinokou.maipanel.core.contract.parseStructuredJsonDocument
import io.github.chinokou.maipanel.core.contract.realtime.MonitorEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorFlowStepEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorHistoryLoadRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorHistoryLoadResponseDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorLlmErrorEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorLlmRetryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageIngestedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageMediaDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageSentEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageUpdatedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorModes
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerPayloadDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerRequestEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResetDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResponseEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerSnapshotDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorReplierRequestEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorReplierResponseEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionStartEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageRemovedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageStatusEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentFinishedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentHistoryDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentRoundEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentStartedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentToolResultEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubscribeRequestDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorTimingGateResultEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorToolExecutionEventDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import io.github.chinokou.maipanel.core.contract.realtime.parsedEntries
import io.github.chinokou.maipanel.core.contract.realtime.parsedHistory
import io.github.chinokou.maipanel.core.contract.realtime.parsedPayload
import io.github.chinokou.maipanel.core.contract.realtime.parsedSessions
import io.github.chinokou.maipanel.core.contract.reasoning.PromptHtmlUriParser
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfig
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventBadges
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventStore
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.network.realtime.ContractRealtimeDomains
import io.github.chinokou.maipanel.core.network.realtime.REALTIME_MAIN_TOPIC
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeEvent
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.RealtimeBackgroundPolicy
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/** 聊天流实时观察系统通知文案格式化契约（纯 JVM 可测）。 */
public interface ChatObserveAlertFormatter {
    public fun formatLlmErrorTitle(instanceName: String): String

    public fun formatLlmErrorBody(
        sessionName: String,
        modelName: String,
        message: String,
    ): String

    public fun formatSubagentTitle(instanceName: String): String

    public fun formatSubagentBody(
        description: String,
        status: String,
        summary: String,
    ): String
}

internal object DefaultChatObserveAlertFormatter : ChatObserveAlertFormatter {
    override fun formatLlmErrorTitle(instanceName: String): String = "推理模型调用异常 · $instanceName"

    override fun formatLlmErrorBody(
        sessionName: String,
        modelName: String,
        message: String,
    ): String = listOf(sessionName, modelName, message).filter(String::isNotBlank).joinToString(" · ")

    override fun formatSubagentTitle(instanceName: String): String = "子代理任务完成 · $instanceName"

    override fun formatSubagentBody(
        description: String,
        status: String,
        summary: String,
    ): String =
        buildString {
            append(description.ifBlank { "子代理任务" })
            append(" [").append(status).append(']')
            if (summary.isNotBlank()) append("：").append(summary.take(120))
        }
}

/** 聊天流实时观察内存聚合快照（同时驱动外部聊天流完整观察与互动聊天室内联反应）。 */
public data class ChatObserveLiveSnapshot(
    public val profileId: ProfileId? = null,
    public val sessions: Map<String, ChatObserveSessionInfo> = emptyMap(),
    public val stageStatuses: Map<String, ChatObserveStageStatus> = emptyMap(),
    public val latestMessagesBySession: Map<String, ChatObserveLatestPreview> = emptyMap(),
    public val timelinesBySession: Map<String, List<ChatObserveTimelineItem>> = emptyMap(),
    public val subagentTasksBySession: Map<String, List<ChatSubagentTaskInfo>> = emptyMap(),
    public val clearedThroughEventId: Long = 0L,
)

/**
 * 随已就绪实例运行的聊天流实时观察后台采集器（docs/ARCHITECTURE.md §6.5、§8）。
 *
 * 完整承接 `maisaka_monitor` 域全部 24 种实时事件，负责：
 * - 分页历史加载（`history.load`）、Planner 原地合并与防回滚、孤儿 `message.updated` 暂存回填；
 * - 子代理任务乱序事件日志重建与进程重启遗留任务终止；
 * - 统一输出实时阶段、最新消息预览与时间线快照供互动聊天室与外部聊天流观察使用；
 * - 按 `app_chat_observe` 存储策略剥离内联 base64 后落盘至 [AppChatObserveEventStore]；
 * - 经 [RealtimeAlertNotifier] 对 `llm.error` 与 `subagent.finished` 发出受限流通知。
 */
@Singleton
public class ChatObserveCollector
    @Inject
    constructor(
        private val eventStore: AppChatObserveEventStore,
        private val configStore: AppChatConfigStore,
        private val preferencesStore: PreferencesStore,
        private val alertNotifier: RealtimeAlertNotifier,
        private val logger: Logger,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
        private val alertFormatter: ChatObserveAlertFormatter = DefaultChatObserveAlertFormatter,
    ) : SessionBackgroundCollector {
        override val id: String = ChatConstants.OBSERVE_BACKGROUND_SUBSCRIPTION_ID

        private val stateLock: Any = Any()
        private val seqGenerator: AtomicLong = AtomicLong(0L)
        private val activeBinding: AtomicReference<ActiveObserveBinding?> = AtomicReference(null)
        private val pausedInBackground: AtomicBoolean = AtomicBoolean(false)
        private val activeObservedSessionId: AtomicReference<String?> = AtomicReference(null)

        private val mutableReceivingActive: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val mutableBackgroundGapOccurred: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val mutableLiveSnapshot: MutableStateFlow<ChatObserveLiveSnapshot> = MutableStateFlow(ChatObserveLiveSnapshot())

        private var sessionsMap: MutableMap<String, ChatObserveSessionInfo> = LinkedHashMap()
        private var stageMap: MutableMap<String, ChatObserveStageStatus> = LinkedHashMap()
        private var latestPreviewsMap: MutableMap<String, ChatObserveLatestPreview> = LinkedHashMap()
        private var timelinesMap: MutableMap<String, MutableList<ChatObserveTimelineItem>> = LinkedHashMap()
        private var orphanUpdates: LinkedHashMap<Pair<String, String>, MonitorMessageUpdatedEventDto> = LinkedHashMap()
        private var subagentLogs: MutableMap<String, MutableList<SubagentLogEntry>> = LinkedHashMap()
        private var subagentTasksMap: MutableMap<String, List<ChatSubagentTaskInfo>> = LinkedHashMap()
        private var maxObservedEventId: Long = 0L
        private var clearedThroughEventId: Long = 0L
        private val llmErrorCooldownBySession: ConcurrentHashMap<String, Long> = ConcurrentHashMap()
        private val notifiedSubagentTaskIds: MutableSet<String> = ConcurrentHashMap.newKeySet()

        public val receivingActive: StateFlow<Boolean> = mutableReceivingActive.asStateFlow()

        public val backgroundGapOccurred: StateFlow<Boolean> = mutableBackgroundGapOccurred.asStateFlow()

        public val liveSnapshot: StateFlow<ChatObserveLiveSnapshot> = mutableLiveSnapshot.asStateFlow()

        public fun dismissBackgroundGap() {
            mutableBackgroundGapOccurred.value = false
        }

        /** 记录当前正在观察的会话，以便切回前台自动静默补拉该会话最新页。 */
        public fun setActiveObservedSession(sessionId: String?) {
            activeObservedSessionId.set(sessionId?.trim()?.takeIf(String::isNotEmpty))
        }

        /** 仅清空当前屏幕上已展示的实时观察事件，不删除磁盘与服务端历史。 */
        public fun clearScreen() {
            val binding: ActiveObserveBinding? = activeBinding.get()
            synchronized(stateLock) {
                clearedThroughEventId = maxObservedEventId
                timelinesMap.clear()
                publishLocked(binding?.profile?.id)
            }
        }

        /** 恢复清屏前的历史可见性并允许重新加载最新页。 */
        public fun resetClearedBoundary() {
            val binding: ActiveObserveBinding? = activeBinding.get()
            synchronized(stateLock) {
                clearedThroughEventId = 0L
                sessionsMap.keys.toList().forEach { sid ->
                    sessionsMap[sid]?.let { sessionsMap[sid] = it.copy(hasMoreHistory = true) }
                }
                publishLocked(binding?.profile?.id)
            }
        }

        /** 按会话向服务端调用 `history.load` 拉取最新一页或更早一页历史。 */
        public suspend fun loadSessionHistory(
            sessionId: String,
            loadOlder: Boolean,
            limit: Int = 100,
        ): ApiResult<MonitorHistoryLoadResponseDto> {
            val binding: ActiveObserveBinding = activeBinding.get() ?: return disconnectedFailure()
            val beforeEventId: Long =
                synchronized(stateLock) {
                    val existing = sessionsMap[sessionId]
                    if (existing != null) {
                        sessionsMap[sessionId] = existing.copy(loadingHistory = true)
                        publishLocked(binding.profile.id)
                    }
                    if (!loadOlder) {
                        0L
                    } else {
                        timelinesMap[sessionId]
                            .orEmpty()
                            .mapNotNull { it.serverEventId }
                            .minOrNull()
                            ?: 0L
                    }
                }
            val request =
                MonitorHistoryLoadRequestDto(
                    sessionId = sessionId,
                    beforeEventId = beforeEventId,
                    limit = limit.coerceIn(10, 200),
                )
            val payload: String = ContractJson.encodeToString(MonitorHistoryLoadRequestDto.serializer(), request)
            val result: ApiResult<MonitorHistoryLoadResponseDto> =
                binding.channel.call(
                    domain = RealtimeDomainNames.MAISAKA_MONITOR,
                    method = "history.load",
                    payload = payload,
                    decode = { raw -> ContractJson.decodeFromString(raw) },
                )
            synchronized(stateLock) {
                val cur = sessionsMap[sessionId]
                if (cur != null) {
                    val hasMore: Boolean =
                        when (result) {
                            is ApiResult.Success -> result.value.hasMore && result.value.oldestEventId > clearedThroughEventId
                            is ApiResult.Failure -> cur.hasMoreHistory
                        }
                    sessionsMap[sessionId] = cur.copy(loadingHistory = false, hasMoreHistory = hasMore)
                    publishLocked(binding.profile.id)
                }
            }
            return result
        }

        override suspend fun run(
            profile: BackendProfile,
            session: BackendSession,
            channel: RealtimeChannel,
            backgroundPolicy: RealtimeBackgroundPolicy,
        ) {
            val initialSettings = settingsOf(preferencesStore.preferences.first(), configStore.config.first())
            val settingsState = MutableStateFlow(initialSettings)
            val binding = ActiveObserveBinding(profile = profile, channel = channel, settings = settingsState)
            activeBinding.set(binding)
            resetInMemoryState(profile.id)
            pausedInBackground.set(false)
            mutableBackgroundGapOccurred.value = false
            llmErrorCooldownBySession.clear()
            notifiedSubagentTaskIds.clear()

            try {
                coroutineScope {
                    var appliedPolicy: DomainStoragePolicy = initialSettings.policy
                    eventStore.applyPolicy(profile.id, appliedPolicy)

                    launch(dispatchers.default) {
                        combine(preferencesStore.preferences, configStore.config) { prefs, cfg ->
                            settingsOf(prefs, cfg)
                        }.collect { next ->
                            settingsState.value = next
                            if (next.policy != appliedPolicy) {
                                appliedPolicy = next.policy
                                eventStore.applyPolicy(profile.id, next.policy)
                            }
                        }
                    }

                    backgroundPolicy
                        .observeSubscriptionActive(
                            subscriptionId = ChatConstants.OBSERVE_BACKGROUND_SUBSCRIPTION_ID,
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
                            val autoResyncJob =
                                if (recoveredFromBackground) {
                                    val sid: String? = activeObservedSessionId.get()
                                    if (sid != null) {
                                        launch(dispatchers.io) {
                                            loadSessionHistory(
                                                sessionId = sid,
                                                loadOlder = false,
                                                limit = binding.settings.value.config.observeHistoryPageSize,
                                            )
                                        }
                                    } else {
                                        null
                                    }
                                } else {
                                    null
                                }
                            val subParams: String =
                                ContractJson.encodeToString(
                                    MonitorSubscribeRequestDto.serializer(),
                                    MonitorSubscribeRequestDto(mode = MonitorModes.PAGED),
                                )
                            try {
                                channel
                                    .subscribe(
                                        domain = ContractRealtimeDomains.monitor(),
                                        topic = REALTIME_MAIN_TOPIC,
                                        data = subParams,
                                    ).collect { event ->
                                        when (event) {
                                            is RealtimeEvent.Domain -> {
                                                handleMonitorEvent(binding = binding, payload = event.payload)
                                            }

                                            RealtimeEvent.Reconnected -> {
                                                logger.info("聊天流实时观察通道已重连")
                                                val sid: String? = activeObservedSessionId.get()
                                                if (sid != null) {
                                                    launch(dispatchers.io) {
                                                        loadSessionHistory(
                                                            sessionId = sid,
                                                            loadOlder = false,
                                                            limit = binding.settings.value.config.observeHistoryPageSize,
                                                        )
                                                    }
                                                }
                                            }

                                            is RealtimeEvent.Undecodable -> {
                                                logger.warn("聊天流实时观察收到无法解析的实时帧")
                                            }
                                        }
                                    }
                            } finally {
                                autoResyncJob?.cancel()
                                mutableReceivingActive.value = false
                            }
                        }
                }
            } catch (error: IOException) {
                logger.error("聊天流观察本地持久化异常，采集暂停", error)
            } finally {
                activeBinding.compareAndSet(binding, null)
                mutableReceivingActive.value = false
                pausedInBackground.set(false)
            }
        }

        private suspend fun handleMonitorEvent(
            binding: ActiveObserveBinding,
            payload: MonitorEventDto,
        ) {
            val nowMillis: Long = clock.now().toEpochMilli()
            var persistEntry: AppChatObserveEventEntry? = null

            when (payload) {
                MonitorPlannerResetDto -> {
                    return
                }

                is MonitorSessionsSnapshotEventDto -> {
                    val parsed = payload.parsedSessions()
                    synchronized(stateLock) {
                        parsed.forEach { summary ->
                            if (summary.sessionId.isBlank()) return@forEach
                            if (summary.lastEventId > maxObservedEventId) maxObservedEventId = summary.lastEventId
                            val start = summary.sessionStart
                            val displayName: String =
                                resolveSessionName(
                                    fallback = start?.sessionName,
                                    isGroupChat = start?.isGroupChat,
                                    groupId = start?.groupId,
                                    userId = start?.userId,
                                    sessionId = summary.sessionId,
                                )
                            val existing = sessionsMap[summary.sessionId]
                            sessionsMap[summary.sessionId] =
                                ChatObserveSessionInfo(
                                    sessionId = summary.sessionId,
                                    sessionName = displayName,
                                    isGroupChat = start?.isGroupChat ?: existing?.isGroupChat ?: false,
                                    groupId = start?.groupId ?: existing?.groupId,
                                    userId = start?.userId ?: existing?.userId,
                                    platform = start?.platform?.ifBlank { existing?.platform.orEmpty() } ?: existing?.platform.orEmpty(),
                                    lastActivityMillis =
                                        maxOf(
                                            existing?.lastActivityMillis ?: 0L,
                                            toMillis(summary.lastActivity, nowMillis),
                                        ),
                                    eventCount = maxOf(existing?.eventCount ?: 0, summary.eventCount),
                                    hasMoreHistory = existing?.hasMoreHistory ?: true,
                                    loadingHistory = existing?.loadingHistory ?: false,
                                )
                            summary.latestMessage?.let { latest ->
                                val content: String = (latest.data["content"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                                val speaker: String = (latest.data["speaker_name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                                val ts: Double = (latest.data["timestamp"] as? JsonPrimitive)?.doubleOrNull ?: summary.lastActivity
                                if (content.isNotBlank() || speaker.isNotBlank()) {
                                    updateLatestPreviewLocked(
                                        ChatObserveLatestPreview(
                                            sessionId = summary.sessionId,
                                            speakerName = speaker,
                                            content = content,
                                            isBot = latest.event == "message.sent",
                                            timestampEpochMillis = toMillis(ts, nowMillis),
                                        ),
                                    )
                                }
                            }
                        }
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorStageSnapshotEventDto -> {
                    val entries = payload.parsedEntries()
                    synchronized(stateLock) {
                        stageMap.clear()
                        entries.forEach { dto ->
                            if (dto.sessionId.isBlank()) return@forEach
                            val status = dto.toStageStatus(nowMillis)
                            val existing = stageMap[dto.sessionId]
                            if (existing == null || status.updatedAtMillis >= existing.updatedAtMillis) {
                                stageMap[dto.sessionId] = status
                            }
                        }
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorStageStatusEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    val status = payload.toStageStatus(nowMillis)
                    synchronized(stateLock) {
                        val existing = stageMap[payload.sessionId]
                        if (existing == null || status.updatedAtMillis >= existing.updatedAtMillis) {
                            stageMap[payload.sessionId] = status
                        }
                        touchSessionLocked(
                            sessionId = payload.sessionId,
                            sessionName = payload.sessionName,
                            platform = payload.platform,
                            groupId = payload.groupId,
                            userId = payload.userId,
                            isGroupChat = null,
                            timestampMillis = toMillis(payload.timestamp, nowMillis),
                            eventId = payload.eventId,
                        )
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorStageRemovedEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    synchronized(stateLock) {
                        stageMap.remove(payload.sessionId)
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorSessionStartEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    synchronized(stateLock) {
                        touchSessionLocked(
                            sessionId = payload.sessionId,
                            sessionName = payload.sessionName,
                            platform = payload.platform,
                            groupId = payload.groupId,
                            userId = payload.userId,
                            isGroupChat = payload.isGroupChat,
                            timestampMillis = tsMillis,
                            eventId = payload.eventId,
                        )
                        recordSubagentLogLocked(
                            sessionId = payload.sessionId,
                            entry = SubagentLogEntry.SessionRestart(eventId = payload.eventId, timestampMillis = tsMillis),
                        )
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorMessageIngestedEventDto -> {
                    if (payload.sessionId.isBlank() || isFilteredOut(payload.eventId)) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    val item =
                        ChatObserveTimelineItem.Message(
                            stableId = makeStableId("msg", payload.eventId),
                            sessionId = payload.sessionId,
                            serverEventId = payload.eventId.takeIf { it > 0L },
                            timestampMillis = tsMillis,
                            isBot = false,
                            messageId = payload.messageId,
                            speakerName = payload.speakerName,
                            content = payload.content,
                            replyTo =
                                payload.replyTo?.let {
                                    ChatObserveReplyQuote(it.messageId, it.senderName, it.content)
                                },
                            media = payload.media.map { it.toDomain() },
                            platform = payload.platform,
                            userId = payload.userId,
                        )
                    val resolvedItem: ChatObserveTimelineItem.Message =
                        synchronized(stateLock) {
                            touchSessionLocked(
                                sessionId = payload.sessionId,
                                sessionName = null,
                                platform = payload.platform,
                                groupId = payload.groupId,
                                userId = payload.userId,
                                isGroupChat = payload.groupId != null,
                                timestampMillis = tsMillis,
                                eventId = payload.eventId,
                            )
                            val applied = applyOrphanUpdateIfPresentLocked(item)
                            upsertMessageItemLocked(applied)
                            updateLatestPreviewLocked(
                                ChatObserveLatestPreview(
                                    sessionId = applied.sessionId,
                                    speakerName = applied.speakerName,
                                    content = applied.content,
                                    isBot = false,
                                    timestampEpochMillis = applied.timestampMillis,
                                ),
                            )
                            publishLocked(binding.profile.id)
                            applied
                        }
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = resolvedItem.sessionId,
                            sessionName = sessionsMap[resolvedItem.sessionId]?.sessionName.orEmpty(),
                            serverEventId = payload.eventId,
                            eventType = "message.ingested",
                            badge = AppChatObserveEventBadges.MESSAGE,
                            summary = "${resolvedItem.speakerName}: ${resolvedItem.content}".trim(),
                            payloadJson = stripDataUrlsFromMedia(payload.media, resolvedItem.content),
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorMessageSentEventDto -> {
                    if (payload.sessionId.isBlank() || isFilteredOut(payload.eventId)) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    val item =
                        ChatObserveTimelineItem.Message(
                            stableId = makeStableId("msg", payload.eventId),
                            sessionId = payload.sessionId,
                            serverEventId = payload.eventId.takeIf { it > 0L },
                            timestampMillis = tsMillis,
                            isBot = true,
                            messageId = payload.messageId,
                            speakerName = payload.speakerName.ifBlank { "麦麦" },
                            content = payload.content,
                            replyTo =
                                payload.replyTo?.let {
                                    ChatObserveReplyQuote(it.messageId, it.senderName, it.content)
                                },
                            media = payload.media.map { it.toDomain() },
                            platform = payload.platform,
                            userId = payload.userId,
                        )
                    val resolvedItem: ChatObserveTimelineItem.Message =
                        synchronized(stateLock) {
                            touchSessionLocked(
                                sessionId = payload.sessionId,
                                sessionName = null,
                                platform = payload.platform,
                                groupId = payload.groupId,
                                userId = payload.userId,
                                isGroupChat = payload.groupId != null,
                                timestampMillis = tsMillis,
                                eventId = payload.eventId,
                            )
                            val applied = applyOrphanUpdateIfPresentLocked(item)
                            upsertMessageItemLocked(applied)
                            updateLatestPreviewLocked(
                                ChatObserveLatestPreview(
                                    sessionId = applied.sessionId,
                                    speakerName = applied.speakerName,
                                    content = applied.content,
                                    isBot = true,
                                    timestampEpochMillis = applied.timestampMillis,
                                ),
                            )
                            publishLocked(binding.profile.id)
                            applied
                        }
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = resolvedItem.sessionId,
                            sessionName = sessionsMap[resolvedItem.sessionId]?.sessionName.orEmpty(),
                            serverEventId = payload.eventId,
                            eventType = "message.sent",
                            badge = AppChatObserveEventBadges.MESSAGE,
                            summary = "${resolvedItem.speakerName}: ${resolvedItem.content}".trim(),
                            payloadJson = stripDataUrlsFromMedia(payload.media, resolvedItem.content),
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorMessageUpdatedEventDto -> {
                    if (payload.sessionId.isBlank() || payload.messageId.isBlank()) return
                    synchronized(stateLock) {
                        val list = timelinesMap[payload.sessionId]
                        val idx: Int =
                            list?.indexOfFirst { it is ChatObserveTimelineItem.Message && it.messageId == payload.messageId } ?: -1
                        if (idx >= 0 && list != null) {
                            val existing = list[idx] as ChatObserveTimelineItem.Message
                            list[idx] =
                                existing.copy(
                                    content = payload.content.ifBlank { existing.content },
                                    replyTo =
                                        payload.replyTo?.let { ChatObserveReplyQuote(it.messageId, it.senderName, it.content) }
                                            ?: existing.replyTo,
                                    media = if (payload.media.isNotEmpty()) payload.media.map { it.toDomain() } else existing.media,
                                    sourceKind = payload.sourceKind?.takeIf(String::isNotBlank) ?: existing.sourceKind,
                                )
                            publishLocked(binding.profile.id)
                        } else {
                            val key = payload.sessionId to payload.messageId
                            val existingOrphan = orphanUpdates[key]
                            if (existingOrphan == null || payload.eventId >= existingOrphan.eventId) {
                                orphanUpdates.remove(key)
                                orphanUpdates[key] = payload
                                while (orphanUpdates.size > ChatConstants.MAX_ORPHAN_MESSAGE_UPDATES) {
                                    val eldest = orphanUpdates.entries.firstOrNull()?.key ?: break
                                    orphanUpdates.remove(eldest)
                                }
                            }
                        }
                    }
                    return
                }

                is MonitorPlannerSnapshotDto -> {
                    val parsed: MonitorPlannerPayloadDto = payload.parsedPayload() ?: return
                    val eventId: Long = parsed.eventId.takeIf { it > 0L } ?: payload.eventId
                    if (parsed.sessionId.isBlank() || isFilteredOut(eventId)) return
                    val tsMillis: Long = toMillis(parsed.timestamp, nowMillis)
                    val cycleItem: ChatObserveTimelineItem.PlannerCycle =
                        parsed.toDomainCycle(
                            eventId = eventId,
                            finalized = payload.finalized,
                            fallbackMillis = nowMillis,
                        )
                    synchronized(stateLock) {
                        touchSessionLocked(
                            sessionId = parsed.sessionId,
                            sessionName = null,
                            platform = null,
                            groupId = null,
                            userId = null,
                            isGroupChat = null,
                            timestampMillis = tsMillis,
                            eventId = eventId,
                        )
                        upsertPlannerCycleLocked(cycleItem)
                        publishLocked(binding.profile.id)
                    }
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = parsed.sessionId,
                            sessionName = sessionsMap[parsed.sessionId]?.sessionName.orEmpty(),
                            serverEventId = eventId,
                            eventType = if (payload.finalized) "planner.finalized" else "planner.progress",
                            runId = parsed.runId,
                            cycleId = parsed.cycleId,
                            badge = AppChatObserveEventBadges.PLANNER,
                            summary =
                                buildString {
                                    append("第 #").append(parsed.cycleId).append(" 轮")
                                    parsed.planner
                                        ?.modelName
                                        ?.takeIf(String::isNotBlank)
                                        ?.let { append(" · ").append(it) }
                                    if (parsed.tools.isNotEmpty()) append(" · 工具 ").append(parsed.tools.size).append(" 项")
                                },
                            payloadJson = ContractJson.encodeToString(JsonObject.serializer(), payload.state),
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorFlowStepEventDto -> {
                    if (payload.sessionId.isBlank() || isFilteredOut(payload.eventId)) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    val item =
                        ChatObserveTimelineItem.FlowTrimStep(
                            stableId = makeStableId("flow", payload.eventId),
                            sessionId = payload.sessionId,
                            serverEventId = payload.eventId.takeIf { it > 0L },
                            timestampMillis = tsMillis,
                            runId = payload.runId,
                            cycleId = payload.cycleId,
                            step = payload.step,
                            title = payload.title.ifBlank { payload.step },
                            detail = payload.detail,
                            removedCount = payload.trim?.removedCount ?: 0,
                            remainingCount = payload.trim?.remainingCount ?: 0,
                            learningStatus =
                                payload.trim
                                    ?.learning
                                    ?.status
                                    .orEmpty(),
                            learners =
                                payload.trim
                                    ?.learning
                                    ?.learners
                                    .orEmpty()
                                    .map { ChatObserveLearnerResult(it.name, it.status, it.detail, it.contents) },
                        )
                    synchronized(stateLock) {
                        touchSessionLocked(payload.sessionId, null, null, null, null, null, tsMillis, payload.eventId)
                        upsertFlowStepLocked(item)
                        publishLocked(binding.profile.id)
                    }
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = payload.sessionId,
                            sessionName = sessionsMap[payload.sessionId]?.sessionName.orEmpty(),
                            serverEventId = payload.eventId,
                            eventType = "flow.step",
                            runId = payload.runId,
                            cycleId = payload.cycleId,
                            badge = AppChatObserveEventBadges.FLOW,
                            summary = item.title,
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorLlmRetryEventDto -> {
                    if (payload.sessionId.isBlank() || isFilteredOut(payload.eventId)) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    val item =
                        ChatObserveTimelineItem.LlmRetry(
                            stableId = makeStableId("retry", payload.eventId),
                            sessionId = payload.sessionId,
                            serverEventId = payload.eventId.takeIf { it > 0L },
                            timestampMillis = tsMillis,
                            taskName = payload.taskName,
                            modelName = payload.modelName,
                            attempt = payload.attempt,
                            maxAttempts = payload.maxAttempts,
                            retryIntervalSec = payload.retryInterval,
                            reason = payload.reason,
                        )
                    synchronized(stateLock) {
                        touchSessionLocked(
                            payload.sessionId,
                            null,
                            payload.platform,
                            payload.groupId,
                            payload.userId,
                            null,
                            tsMillis,
                            payload.eventId,
                        )
                        insertSortedItemLocked(item)
                        publishLocked(binding.profile.id)
                    }
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = payload.sessionId,
                            sessionName = sessionsMap[payload.sessionId]?.sessionName.orEmpty(),
                            serverEventId = payload.eventId,
                            eventType = "llm.retry",
                            badge = AppChatObserveEventBadges.RETRY,
                            summary = "${payload.modelName} 重试 ${payload.attempt}/${payload.maxAttempts}：${payload.reason}",
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorLlmErrorEventDto -> {
                    if (payload.sessionId.isBlank() || isFilteredOut(payload.eventId)) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    val item =
                        ChatObserveTimelineItem.LlmError(
                            stableId = makeStableId("err", payload.eventId),
                            sessionId = payload.sessionId,
                            serverEventId = payload.eventId.takeIf { it > 0L },
                            timestampMillis = tsMillis,
                            taskName = payload.taskName,
                            modelName = payload.modelName,
                            message = payload.message,
                        )
                    val sessionName: String =
                        synchronized(stateLock) {
                            touchSessionLocked(
                                payload.sessionId,
                                null,
                                payload.platform,
                                payload.groupId,
                                payload.userId,
                                null,
                                tsMillis,
                                payload.eventId,
                            )
                            insertSortedItemLocked(item)
                            publishLocked(binding.profile.id)
                            sessionsMap[payload.sessionId]?.sessionName ?: payload.sessionId
                        }
                    maybeNotifyLlmError(binding, payload.sessionId, sessionName, payload.modelName, payload.message, nowMillis)
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = payload.sessionId,
                            sessionName = sessionName,
                            serverEventId = payload.eventId,
                            eventType = "llm.error",
                            badge = AppChatObserveEventBadges.ERROR,
                            summary = "${payload.modelName}: ${payload.message}",
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorSubagentStartedEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    synchronized(stateLock) {
                        touchSessionLocked(payload.sessionId, null, null, null, null, null, tsMillis, payload.eventId)
                        recordSubagentLogLocked(payload.sessionId, SubagentLogEntry.Started(payload, tsMillis))
                        publishLocked(binding.profile.id)
                    }
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = payload.sessionId,
                            sessionName = sessionsMap[payload.sessionId]?.sessionName.orEmpty(),
                            serverEventId = payload.eventId,
                            eventType = "subagent.started",
                            badge = AppChatObserveEventBadges.SUBAGENT,
                            summary = "启动子代理：${payload.description}",
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorSubagentRoundEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    synchronized(stateLock) {
                        recordSubagentLogLocked(payload.sessionId, SubagentLogEntry.Round(payload, tsMillis))
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorSubagentToolResultEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    synchronized(stateLock) {
                        recordSubagentLogLocked(payload.sessionId, SubagentLogEntry.ToolResult(payload, tsMillis))
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorSubagentFinishedEventDto -> {
                    if (payload.sessionId.isBlank()) return
                    val tsMillis: Long = toMillis(payload.timestamp, nowMillis)
                    val matchedDescription: String =
                        synchronized(stateLock) {
                            touchSessionLocked(payload.sessionId, null, null, null, null, null, tsMillis, payload.eventId)
                            recordSubagentLogLocked(payload.sessionId, SubagentLogEntry.Finished(payload, tsMillis))
                            publishLocked(binding.profile.id)
                            subagentTasksMap[payload.sessionId]
                                .orEmpty()
                                .lastOrNull { it.taskId == payload.taskId }
                                ?.description
                                .orEmpty()
                        }
                    maybeNotifySubagentFinished(binding, payload, matchedDescription, nowMillis)
                    persistEntry =
                        AppChatObserveEventEntry(
                            sessionId = payload.sessionId,
                            sessionName = sessionsMap[payload.sessionId]?.sessionName.orEmpty(),
                            serverEventId = payload.eventId,
                            eventType = "subagent.finished",
                            badge = AppChatObserveEventBadges.SUBAGENT,
                            summary = "子代理完成 [${payload.status}]：${payload.conclusion.ifBlank { payload.errorMessage }}",
                            eventTimeEpochMillis = tsMillis,
                            recordedAtEpochMillis = nowMillis,
                        )
                }

                is MonitorSubagentHistoryDto -> {
                    val history = payload.parsedHistory() ?: return
                    if (history.sessionId.isBlank()) return
                    synchronized(stateLock) {
                        history.events.forEach { item ->
                            val entry: SubagentLogEntry? = decodeSubagentHistoryItem(item.event, item.data, nowMillis)
                            if (entry != null) {
                                recordSubagentLogLocked(history.sessionId, entry)
                            }
                        }
                        publishLocked(binding.profile.id)
                    }
                    return
                }

                is MonitorTimingGateResultEventDto,
                is MonitorPlannerRequestEventDto,
                is MonitorPlannerResponseEventDto,
                is MonitorToolExecutionEventDto,
                is MonitorReplierRequestEventDto,
                is MonitorReplierResponseEventDto,
                -> {
                    return
                }
            }

            val entry: AppChatObserveEventEntry = persistEntry
            val policy: DomainStoragePolicy = binding.settings.value.policy
            if (policy.enabled) {
                eventStore.appendOrUpdateLive(binding.profile.id, entry, policy)
            }
        }

        private fun updateLatestPreviewLocked(preview: ChatObserveLatestPreview) {
            val prev = latestPreviewsMap[preview.sessionId]
            if (prev == null || preview.timestampEpochMillis >= prev.timestampEpochMillis) {
                latestPreviewsMap[preview.sessionId] = preview
            }
        }

        private fun isFilteredOut(eventId: Long): Boolean {
            if (eventId > 0L && eventId <= clearedThroughEventId) return true
            if (eventId > maxObservedEventId) maxObservedEventId = eventId
            return false
        }

        private fun touchSessionLocked(
            sessionId: String,
            sessionName: String?,
            platform: String?,
            groupId: String?,
            userId: String?,
            isGroupChat: Boolean?,
            timestampMillis: Long,
            eventId: Long,
        ) {
            if (eventId > maxObservedEventId) maxObservedEventId = eventId
            val existing = sessionsMap[sessionId]
            val resolvedGroup: Boolean = isGroupChat ?: existing?.isGroupChat ?: (groupId != null)
            val resolvedGroupId: String? = groupId ?: existing?.groupId
            val resolvedUserId: String? = userId ?: existing?.userId
            val resolvedName: String =
                resolveSessionName(
                    fallback = sessionName ?: existing?.sessionName,
                    isGroupChat = resolvedGroup,
                    groupId = resolvedGroupId,
                    userId = resolvedUserId,
                    sessionId = sessionId,
                )
            sessionsMap[sessionId] =
                ChatObserveSessionInfo(
                    sessionId = sessionId,
                    sessionName = resolvedName,
                    isGroupChat = resolvedGroup,
                    groupId = resolvedGroupId,
                    userId = resolvedUserId,
                    platform = platform?.takeIf(String::isNotBlank) ?: existing?.platform.orEmpty(),
                    lastActivityMillis = maxOf(existing?.lastActivityMillis ?: 0L, timestampMillis),
                    eventCount = (existing?.eventCount ?: 0) + 1,
                    hasMoreHistory = existing?.hasMoreHistory ?: true,
                    loadingHistory = existing?.loadingHistory ?: false,
                )
        }

        private fun applyOrphanUpdateIfPresentLocked(item: ChatObserveTimelineItem.Message): ChatObserveTimelineItem.Message {
            if (item.messageId.isBlank()) return item
            val orphan: MonitorMessageUpdatedEventDto = orphanUpdates.remove(item.sessionId to item.messageId) ?: return item
            return item.copy(
                content = orphan.content.ifBlank { item.content },
                replyTo = orphan.replyTo?.let { ChatObserveReplyQuote(it.messageId, it.senderName, it.content) } ?: item.replyTo,
                media = if (orphan.media.isNotEmpty()) orphan.media.map { it.toDomain() } else item.media,
            )
        }

        private fun upsertMessageItemLocked(item: ChatObserveTimelineItem.Message) {
            val list = timelinesMap.getOrPut(item.sessionId) { ArrayList() }
            val existingIdx: Int =
                if (item.messageId.isNotBlank()) {
                    list.indexOfFirst { it is ChatObserveTimelineItem.Message && it.messageId == item.messageId }
                } else {
                    -1
                }
            if (existingIdx >= 0) {
                list[existingIdx] = item
            } else {
                insertSortedItemLocked(item)
            }
        }

        private fun upsertPlannerCycleLocked(item: ChatObserveTimelineItem.PlannerCycle) {
            val list = timelinesMap.getOrPut(item.sessionId) { ArrayList() }
            val idx: Int =
                list.indexOfFirst {
                    it is ChatObserveTimelineItem.PlannerCycle &&
                        it.runId.isNotBlank() &&
                        it.runId == item.runId &&
                        it.cycleId == item.cycleId
                }
            if (idx >= 0) {
                val existing = list[idx] as ChatObserveTimelineItem.PlannerCycle
                if (existing.finalized && !item.finalized) return
                val prevId: Long = existing.serverEventId ?: 0L
                val nextId: Long = item.serverEventId ?: 0L
                if (prevId > 0L && nextId > 0L && nextId < prevId) return
                list[idx] = item.copy(stableId = existing.stableId)
            } else {
                insertSortedItemLocked(item)
            }
        }

        private fun upsertFlowStepLocked(item: ChatObserveTimelineItem.FlowTrimStep) {
            val list = timelinesMap.getOrPut(item.sessionId) { ArrayList() }
            val idx: Int =
                if (item.step == "context.trimmed" && item.runId.isNotBlank()) {
                    list.indexOfFirst {
                        it is ChatObserveTimelineItem.FlowTrimStep &&
                            it.step == "context.trimmed" &&
                            it.runId == item.runId &&
                            it.cycleId == item.cycleId
                    }
                } else {
                    -1
                }
            if (idx >= 0) {
                val existing = list[idx]
                list[idx] = item.copy(stableId = existing.stableId)
            } else {
                insertSortedItemLocked(item)
            }
        }

        private fun insertSortedItemLocked(item: ChatObserveTimelineItem) {
            val list = timelinesMap.getOrPut(item.sessionId) { ArrayList() }
            if (item.serverEventId != null && list.any { it.serverEventId == item.serverEventId }) {
                return
            }
            val insertPos: Int = list.indexOfFirst { compareItems(it, item) > 0 }
            if (insertPos < 0) {
                list.add(item)
            } else {
                list.add(insertPos, item)
            }
            while (list.size > ChatConstants.MAX_OBSERVE_TIMELINE_ENTRIES) {
                list.removeAt(0)
                sessionsMap[item.sessionId]?.let { sessionsMap[item.sessionId] = it.copy(hasMoreHistory = true) }
            }
        }

        private fun recordSubagentLogLocked(
            sessionId: String,
            entry: SubagentLogEntry,
        ) {
            val log = subagentLogs.getOrPut(sessionId) { ArrayList() }
            if (entry.eventId > 0L && log.any { it.eventId == entry.eventId }) return
            val insertAt: Int =
                if (entry.eventId <= 0L) {
                    log.size
                } else {
                    log.indexOfFirst { it.eventId > entry.eventId }.let { if (it < 0) log.size else it }
                }
            log.add(insertAt, entry)
            while (log.size > ChatConstants.MAX_SUBAGENT_LOG_EVENTS) {
                log.removeAt(0)
            }
            subagentTasksMap[sessionId] = rebuildSubagentTasks(sessionId, log)
        }

        private fun rebuildSubagentTasks(
            sessionId: String,
            log: List<SubagentLogEntry>,
        ): List<ChatSubagentTaskInfo> {
            val tasks: MutableList<ChatSubagentTaskInfo> = ArrayList()
            log.forEach { event ->
                when (event) {
                    is SubagentLogEntry.SessionRestart -> {
                        for (i in tasks.indices) {
                            if (tasks[i].status == "running") {
                                tasks[i] = tasks[i].copy(status = "stopped", finishedAtMillis = event.timestampMillis)
                            }
                        }
                    }

                    is SubagentLogEntry.Started -> {
                        val d = event.dto
                        tasks +=
                            ChatSubagentTaskInfo(
                                key = "${d.taskId}@${event.timestampMillis}",
                                taskId = d.taskId,
                                sessionId = sessionId,
                                callId = d.callId,
                                description = d.description,
                                grantedTools = d.grantedTools,
                                background = d.background,
                                maxRounds = d.maxRounds,
                                status = "running",
                                startedAtMillis = event.timestampMillis,
                            )
                        while (tasks.size > ChatConstants.MAX_SUBAGENT_TASKS_PER_SESSION) {
                            tasks.removeAt(0)
                        }
                    }

                    is SubagentLogEntry.Round -> {
                        val d = event.dto
                        val idx = tasks.indexOfLast { it.taskId == d.taskId }
                        if (idx >= 0) {
                            val round =
                                ChatSubagentRoundInfo(
                                    roundIndex = d.roundIndex,
                                    content = d.content,
                                    timestampMillis = event.timestampMillis,
                                    toolCalls =
                                        d.toolCalls.map { tc ->
                                            val args: String =
                                                tc.arguments?.let { ContractJson.encodeToString(JsonObject.serializer(), it) }
                                                    ?: tc.argumentsRaw.orEmpty()
                                            ChatSubagentToolCallInfo(
                                                callId = tc.id,
                                                toolName = tc.name,
                                                argsPreview = args,
                                            )
                                        },
                                )
                            tasks[idx] = tasks[idx].copy(rounds = tasks[idx].rounds + round)
                        }
                    }

                    is SubagentLogEntry.ToolResult -> {
                        val d = event.dto
                        val idx = tasks.indexOfLast { it.taskId == d.taskId }
                        if (idx >= 0) {
                            val current = tasks[idx]
                            val nextUsage = current.toolUsage + (d.toolName to ((current.toolUsage[d.toolName] ?: 0) + 1))
                            val nextRounds =
                                current.rounds.map { round ->
                                    if (round.roundIndex != d.roundIndex) {
                                        round
                                    } else {
                                        round.copy(
                                            toolCalls =
                                                round.toolCalls.map { tc ->
                                                    if (tc.callId != d.callId) {
                                                        tc
                                                    } else {
                                                        tc.copy(
                                                            success = d.success,
                                                            summary = d.summary,
                                                            durationMs = d.durationMs,
                                                        )
                                                    }
                                                },
                                        )
                                    }
                                }
                            tasks[idx] = current.copy(toolUsage = nextUsage, rounds = nextRounds)
                        }
                    }

                    is SubagentLogEntry.Finished -> {
                        val d = event.dto
                        val idx = tasks.indexOfLast { it.taskId == d.taskId }
                        if (idx >= 0) {
                            val cur = tasks[idx]
                            tasks[idx] =
                                cur.copy(
                                    status = d.status.ifBlank { "completed" },
                                    finishedAtMillis = event.timestampMillis,
                                    durationMs = d.durationMs,
                                    toolUsage = if (d.toolUsage.isNotEmpty()) d.toolUsage else cur.toolUsage,
                                    conclusion = d.conclusion,
                                    errorMessage = d.errorMessage,
                                )
                        }
                    }
                }
            }
            return tasks
        }

        private fun decodeSubagentHistoryItem(
            eventName: String,
            data: JsonObject,
            fallbackMillis: Long,
        ): SubagentLogEntry? =
            try {
                when (eventName) {
                    "subagent.started" -> {
                        val dto = ContractJson.decodeFromJsonElement<MonitorSubagentStartedEventDto>(data)
                        SubagentLogEntry.Started(dto, toMillis(dto.timestamp, fallbackMillis))
                    }

                    "subagent.round" -> {
                        val dto = ContractJson.decodeFromJsonElement<MonitorSubagentRoundEventDto>(data)
                        SubagentLogEntry.Round(dto, toMillis(dto.timestamp, fallbackMillis))
                    }

                    "subagent.tool_result" -> {
                        val dto = ContractJson.decodeFromJsonElement<MonitorSubagentToolResultEventDto>(data)
                        SubagentLogEntry.ToolResult(dto, toMillis(dto.timestamp, fallbackMillis))
                    }

                    "subagent.finished" -> {
                        val dto = ContractJson.decodeFromJsonElement<MonitorSubagentFinishedEventDto>(data)
                        SubagentLogEntry.Finished(dto, toMillis(dto.timestamp, fallbackMillis))
                    }

                    "session.start" -> {
                        val dto = ContractJson.decodeFromJsonElement<MonitorSessionStartEventDto>(data)
                        SubagentLogEntry.SessionRestart(dto.eventId, toMillis(dto.timestamp, fallbackMillis))
                    }

                    else -> {
                        null
                    }
                }
            } catch (_: SerializationException) {
                null
            }

        private fun maybeNotifyLlmError(
            binding: ActiveObserveBinding,
            sessionId: String,
            sessionName: String,
            modelName: String,
            message: String,
            nowMillis: Long,
        ) {
            if (!binding.settings.value.llmErrorAlertEnabled) return
            val key = "${binding.profile.id.value}:$sessionId"
            val lastNotified: Long = llmErrorCooldownBySession[key] ?: 0L
            if (nowMillis - lastNotified < ChatConstants.LLM_ERROR_ALERT_COOLDOWN_MILLIS) return
            llmErrorCooldownBySession[key] = nowMillis
            alertNotifier.notify(
                RealtimeAlert(
                    id = "chat_observe:llm_error:$key",
                    channelId = ChatConstants.ALERT_CHANNEL_LLM_ERROR,
                    title = alertFormatter.formatLlmErrorTitle(binding.profile.displayName),
                    body = alertFormatter.formatLlmErrorBody(sessionName, modelName, message),
                    timestampEpochMillis = nowMillis,
                    sourceModuleId = ChatConstants.APP_ID,
                    profileId = binding.profile.id.value,
                    importance = AlertImportance.High,
                    target =
                        ApplicationNotificationTarget(
                            appId = ChatConstants.APP_ID,
                            profileId = binding.profile.id.value,
                            args = mapOf(AppLaunchKeys.SESSION_ID to sessionId),
                        ),
                ),
            )
        }

        private fun maybeNotifySubagentFinished(
            binding: ActiveObserveBinding,
            dto: MonitorSubagentFinishedEventDto,
            description: String,
            nowMillis: Long,
        ) {
            if (!binding.settings.value.subagentAlertEnabled) return
            if (dto.taskId.isBlank() || !notifiedSubagentTaskIds.add("${binding.profile.id.value}:${dto.taskId}")) return
            val summary: String = dto.conclusion.ifBlank { dto.errorMessage }
            alertNotifier.notify(
                RealtimeAlert(
                    id = "chat_observe:subagent:${binding.profile.id.value}:${dto.taskId}",
                    channelId = ChatConstants.ALERT_CHANNEL_SUBAGENT,
                    title = alertFormatter.formatSubagentTitle(binding.profile.displayName),
                    body = alertFormatter.formatSubagentBody(description, dto.status, summary),
                    timestampEpochMillis = nowMillis,
                    sourceModuleId = ChatConstants.APP_ID,
                    profileId = binding.profile.id.value,
                    importance = AlertImportance.Default,
                    target =
                        ApplicationNotificationTarget(
                            appId = ChatConstants.APP_ID,
                            profileId = binding.profile.id.value,
                            args =
                                mapOf(
                                    AppLaunchKeys.SESSION_ID to dto.sessionId,
                                    AppLaunchKeys.PANEL to "subagents",
                                ),
                        ),
                ),
            )
        }

        private fun resetInMemoryState(profileId: ProfileId) {
            synchronized(stateLock) {
                sessionsMap = LinkedHashMap()
                stageMap = LinkedHashMap()
                latestPreviewsMap = LinkedHashMap()
                timelinesMap = LinkedHashMap()
                orphanUpdates = LinkedHashMap()
                subagentLogs = LinkedHashMap()
                subagentTasksMap = LinkedHashMap()
                maxObservedEventId = 0L
                clearedThroughEventId = 0L
                publishLocked(profileId)
            }
        }

        private fun publishLocked(profileId: ProfileId?) {
            mutableLiveSnapshot.value =
                ChatObserveLiveSnapshot(
                    profileId = profileId,
                    sessions = sessionsMap.toMap(),
                    stageStatuses = stageMap.toMap(),
                    latestMessagesBySession = latestPreviewsMap.toMap(),
                    timelinesBySession = timelinesMap.mapValues { (_, list) -> list.toList() },
                    subagentTasksBySession = subagentTasksMap.toMap(),
                    clearedThroughEventId = clearedThroughEventId,
                )
        }

        private fun makeStableId(
            prefix: String,
            eventId: Long,
        ): String = if (eventId > 0L) "${prefix}_ev_$eventId" else "${prefix}_seq_${seqGenerator.incrementAndGet()}"

        private fun compareItems(
            a: ChatObserveTimelineItem,
            b: ChatObserveTimelineItem,
        ): Int {
            val aId: Long? = a.serverEventId
            val bId: Long? = b.serverEventId
            if (aId != null && bId != null && aId != bId) return aId.compareTo(bId)
            if (aId != null && bId == null) return -1
            if (aId == null && bId != null) return 1
            return a.timestampMillis.compareTo(b.timestampMillis)
        }

        private fun MonitorStageStatusEventDto.toStageStatus(nowMillis: Long): ChatObserveStageStatus =
            ChatObserveStageStatus(
                sessionId = sessionId,
                sessionName = sessionName.orEmpty(),
                stage = stage,
                detail = detail,
                roundText = roundText,
                agentState = agentState,
                waitUntilEpochMillis = waitUntil?.takeIf { it > 0.0 }?.let { (it * 1_000.0).toLong() },
                stageStartedAtMillis = toMillis(stageStartedAt, nowMillis),
                updatedAtMillis = toMillis(updatedAt, nowMillis),
            )

        private fun MonitorMessageMediaDto.toDomain(): ChatObserveMediaItem =
            ChatObserveMediaItem(
                kind = kind.ifBlank { "image" },
                hash = hash,
                text = text,
                url = url,
                defaultOriginal = defaultOriginal,
            )

        private fun MonitorPlannerPayloadDto.toDomainCycle(
            eventId: Long,
            finalized: Boolean,
            fallbackMillis: Long,
        ): ChatObserveTimelineItem.PlannerCycle {
            val resultsById = tools.associateBy { it.toolCallId }
            val mergedTools: MutableList<ChatObserveToolStep> = ArrayList()
            val seenCallIds: MutableSet<String> = LinkedHashSet()
            planner?.toolCalls.orEmpty().forEach { tc ->
                seenCallIds += tc.id
                val done = resultsById[tc.id]
                val argsPreview: String =
                    tc.arguments?.let { ContractJson.encodeToString(JsonObject.serializer(), it) }
                        ?: tc.argumentsRaw.orEmpty()
                val rawSummary: String = done?.summary.orEmpty()
                val (leadText, summaryDoc) = extractObserveToolSummary(rawSummary)
                mergedTools +=
                    ChatObserveToolStep(
                        toolCallId = tc.id,
                        toolName = tc.name,
                        argsPreview = argsPreview,
                        source = tc.source.orEmpty(),
                        sourceLabel = tc.sourceLabel.orEmpty(),
                        success = done?.success ?: false,
                        running = done == null && !finalized,
                        durationMs = done?.durationMs ?: 0.0,
                        summary = rawSummary,
                        errorMessage = done?.errorMessage,
                        promptHtmlUri = done?.promptHtmlUri,
                        imagePaths = done?.images.orEmpty().mapNotNull { it.thumbnailUrl.takeIf(String::isNotBlank) },
                        matchedTools = done?.matchedToolNames.orEmpty(),
                        newlyDiscoveredTools = done?.newlyDiscoveredToolNames.orEmpty(),
                        argsJsonDoc = argsPreview.takeIf { it.isNotBlank() && it != "{}" }?.let(::parseStructuredJsonDocument),
                        promptTargetStage = PromptHtmlUriParser.parse(done?.promptHtmlUri)?.stage,
                        summaryLeadText = leadText,
                        summaryJsonDoc = summaryDoc,
                    )
            }
            tools.forEach { done ->
                if (done.toolCallId !in seenCallIds) {
                    val doneArgsJson: String = ContractJson.encodeToString(JsonObject.serializer(), done.toolArgs)
                    val (leadText, summaryDoc) = extractObserveToolSummary(done.summary)
                    mergedTools +=
                        ChatObserveToolStep(
                            toolCallId = done.toolCallId,
                            toolName = done.toolName,
                            argsPreview = doneArgsJson,
                            source = done.toolCallSource.orEmpty(),
                            sourceLabel = done.toolCallSourceLabel.orEmpty(),
                            success = done.success,
                            running = false,
                            durationMs = done.durationMs,
                            summary = done.summary,
                            errorMessage = done.errorMessage,
                            promptHtmlUri = done.promptHtmlUri,
                            imagePaths = done.images.mapNotNull { it.thumbnailUrl.takeIf(String::isNotBlank) },
                            matchedTools = done.matchedToolNames,
                            newlyDiscoveredTools = done.newlyDiscoveredToolNames,
                            argsJsonDoc = doneArgsJson.takeIf { it.isNotBlank() && it != "{}" }?.let(::parseStructuredJsonDocument),
                            promptTargetStage = PromptHtmlUriParser.parse(done.promptHtmlUri)?.stage,
                            summaryLeadText = leadText,
                            summaryJsonDoc = summaryDoc,
                        )
                }
            }
            return ChatObserveTimelineItem.PlannerCycle(
                stableId = makeStableId("planner", eventId),
                sessionId = sessionId,
                serverEventId = eventId.takeIf { it > 0L },
                timestampMillis = toMillis(timestamp, fallbackMillis),
                runId = runId,
                cycleId = cycleId,
                finalized = finalized,
                interrupted = interrupted,
                startedAtMillis = plannerStartedAt?.takeIf { it > 0.0 }?.let { (it * 1_000.0).toLong() },
                endedAtMillis = plannerEndedAt?.takeIf { it > 0.0 }?.let { (it * 1_000.0).toLong() },
                modelName = planner?.modelName.orEmpty(),
                reasoning = planner?.reasoning.orEmpty(),
                content = planner?.content.orEmpty(),
                promptTokens = planner?.promptTokens ?: 0,
                completionTokens = planner?.completionTokens ?: 0,
                totalTokens = planner?.totalTokens ?: 0,
                cacheHitTokens = planner?.promptCacheHitTokens,
                cacheMissTokens = planner?.promptCacheMissTokens,
                durationMs = planner?.durationMs ?: 0.0,
                selectedHistoryCount = request?.selectedHistoryCount ?: 0,
                toolCount = request?.toolCount ?: 0,
                promptHtmlUri = planner?.promptHtmlUri,
                activeToolCallId = activeToolCallId,
                endReason = finalState.endReason,
                endDetail = finalState.endDetail,
                tools = mergedTools,
                contextSections =
                    request?.contextSections.orEmpty().map {
                        ChatObserveContextSectionStat(key = it.key, chars = it.chars, count = it.count)
                    },
            )
        }

        private fun stripDataUrlsFromMedia(
            media: List<MonitorMessageMediaDto>,
            content: String,
        ): String {
            val clean =
                JsonObject(
                    mapOf(
                        "content" to JsonPrimitive(content),
                        "media_count" to JsonPrimitive(media.size),
                    ),
                )
            return ContractJson.encodeToString(JsonObject.serializer(), clean)
        }

        private fun toMillis(
            seconds: Double,
            fallbackMillis: Long,
        ): Long = if (seconds > 0.0) (seconds * 1_000.0).toLong() else fallbackMillis

        private fun resolveSessionName(
            fallback: String?,
            isGroupChat: Boolean?,
            groupId: String?,
            userId: String?,
            sessionId: String,
        ): String {
            val targetId: String? = if (isGroupChat == true) groupId else userId
            val normalized: String = fallback?.trim().orEmpty()
            if (!targetId.isNullOrBlank() && normalized.endsWith("($targetId)")) return normalized
            if (normalized.isNotBlank() && !targetId.isNullOrBlank() && normalized != targetId && normalized != sessionId) {
                return "$normalized($targetId)"
            }
            if (isGroupChat == true && !groupId.isNullOrBlank()) return groupId
            if (isGroupChat == false && !userId.isNullOrBlank()) return userId
            return normalized.ifBlank { sessionId.take(10) }
        }

        private fun settingsOf(
            prefs: AppPreferences,
            config: AppChatConfig,
        ): CollectorSettings =
            CollectorSettings(
                policy = prefs.policyFor(ChatConstants.OBSERVE_STORAGE_DOMAIN_ID, ChatConstants.defaultObserveStoragePolicy),
                llmErrorAlertEnabled = prefs.isNotificationChannelEnabled(ChatConstants.ALERT_CHANNEL_LLM_ERROR, defaultEnabled = false),
                subagentAlertEnabled = prefs.isNotificationChannelEnabled(ChatConstants.ALERT_CHANNEL_SUBAGENT, defaultEnabled = false),
                config = config,
            )

        private fun disconnectedFailure(): ApiResult.Failure =
            ApiResult.Failure(
                ApiError.Business(
                    RequestSummary("WEBSOCKET", "/api/webui/ws#history.load"),
                    "当前实时观察通道尚未就绪",
                ),
            )

        private data class CollectorSettings(
            val policy: DomainStoragePolicy,
            val llmErrorAlertEnabled: Boolean,
            val subagentAlertEnabled: Boolean,
            val config: AppChatConfig,
        )

        private data class ActiveObserveBinding(
            val profile: BackendProfile,
            val channel: RealtimeChannel,
            val settings: MutableStateFlow<CollectorSettings>,
        )

        private sealed interface SubagentLogEntry {
            val eventId: Long
            val timestampMillis: Long

            data class SessionRestart(
                override val eventId: Long,
                override val timestampMillis: Long,
            ) : SubagentLogEntry

            data class Started(
                val dto: MonitorSubagentStartedEventDto,
                override val timestampMillis: Long,
            ) : SubagentLogEntry {
                override val eventId: Long get() = dto.eventId
            }

            data class Round(
                val dto: MonitorSubagentRoundEventDto,
                override val timestampMillis: Long,
            ) : SubagentLogEntry {
                override val eventId: Long get() = dto.eventId
            }

            data class ToolResult(
                val dto: MonitorSubagentToolResultEventDto,
                override val timestampMillis: Long,
            ) : SubagentLogEntry {
                override val eventId: Long get() = dto.eventId
            }

            data class Finished(
                val dto: MonitorSubagentFinishedEventDto,
                override val timestampMillis: Long,
            ) : SubagentLogEntry {
                override val eventId: Long get() = dto.eventId
            }
        }

        public companion object {
            /** 计算单个会话时间线的上下文构成与 Token 命中率统计。 */
            public fun computeSessionStats(items: List<ChatObserveTimelineItem>): ChatObserveSessionStats {
                var msgCount = 0
                var cycleCount = 0
                var toolCount = 0
                var promptTokens = 0L
                var completionTokens = 0L
                var hitTokens = 0L
                var missTokens = 0L
                var latestSections: List<ChatObserveContextSectionStat> = emptyList()
                items.forEach { item ->
                    when (item) {
                        is ChatObserveTimelineItem.Message -> {
                            msgCount++
                        }

                        is ChatObserveTimelineItem.PlannerCycle -> {
                            cycleCount++
                            toolCount += item.tools.size
                            promptTokens += item.promptTokens
                            completionTokens += item.completionTokens
                            item.cacheHitTokens?.let { hitTokens += it }
                            item.cacheMissTokens?.let { missTokens += it }
                            if (item.contextSections.isNotEmpty()) {
                                latestSections = item.contextSections
                            }
                        }

                        else -> {}
                    }
                }
                val cacheDenom: Long = hitTokens + missTokens
                val ratio: Double? = if (cacheDenom > 0L) (hitTokens.toDouble() / cacheDenom.toDouble()) * 100.0 else null
                return ChatObserveSessionStats(
                    messageCount = msgCount,
                    cycleCount = cycleCount,
                    toolCallCount = toolCount,
                    totalPromptTokens = promptTokens,
                    totalCompletionTokens = completionTokens,
                    cacheHitRatioPercent = ratio,
                    contextSections = latestSections,
                )
            }
        }
    }

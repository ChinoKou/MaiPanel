package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.realtime.LogEntryDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEntryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSubscribeRequestDto
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogStore
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfigStore
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.network.realtime.ContractRealtimeDomains
import io.github.chinokou.maipanel.core.network.realtime.REALTIME_MAIN_TOPIC
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeEvent
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.RealtimeBackgroundPolicy
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConfig
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConstants
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults
import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/** 错误日志系统通知的文案格式化契约，便于纯 JVM 单元测试脱离 Android 资源构造。 */
public interface LogsAlertFormatter {
    /** 构造通知标题。 */
    public fun formatTitle(instanceName: String): String

    /** 构造单条错误或含附加累计数量的正文摘要。 */
    public fun formatSummary(
        level: String,
        moduleDisplayName: String,
        message: String,
        extraErrorCount: Int,
    ): String
}

/** 纯 Kotlin 默认格式化实现。 */
internal object DefaultLogsAlertFormatter : LogsAlertFormatter {
    override fun formatTitle(instanceName: String): String = "麦麦运行错误：$instanceName"

    override fun formatSummary(
        level: String,
        moduleDisplayName: String,
        message: String,
        extraErrorCount: Int,
    ): String =
        if (extraErrorCount > 0) {
            "[$level] $moduleDisplayName：$message（另有 $extraErrorCount 条错误）"
        } else {
            "[$level] $moduleDisplayName：$message"
        }
}

/**
 * 随已就绪实例运行的实时日志采集器（docs/ARCHITECTURE.md §6.5、§8）。
 *
 * 应用处于前台时默认跨页面持续维持 `logs` 域订阅；退入后台时由 [RealtimeBackgroundPolicy] 统一判定
 * 系统就绪态、底层通道保活与 `app_logs` 后台订阅开关，将实时条目与补拉快照去重后写入实例隔离的
 * [AppLogStore]，并在开启严重错误通知时按冷却窗口限流提醒。
 */
@Singleton
public class LogsCollector
    @Inject
    constructor(
        private val logHistoryStore: AppLogStore,
        private val logsConfigStore: AppLogsConfigStore,
        private val preferencesStore: PreferencesStore,
        private val alertNotifier: RealtimeAlertNotifier,
        private val logger: Logger,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
        private val alertFormatter: LogsAlertFormatter = DefaultLogsAlertFormatter,
    ) : SessionBackgroundCollector {
        override val id: String = LogsConstants.APP_ID

        private val mutableReceivingActive: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val mutableBackgroundSubscriptionGapOccurred: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val pausedInBackground: AtomicBoolean = AtomicBoolean(false)
        private val activeSession: AtomicReference<ActiveCollectorSession?> = AtomicReference(null)
        private val nextPullId: AtomicLong = AtomicLong(0L)
        private val transientEntries: MutableStateFlow<Pair<ProfileId, List<StoredLogEntry>>?> = MutableStateFlow(null)

        internal fun observeTransient(profileId: ProfileId): Flow<List<StoredLogEntry>> =
            transientEntries.map { current ->
                current?.takeIf { it.first == profileId }?.second.orEmpty()
            }

        private val alertLock: Any = Any()
        private var lastAlertAtMillis: Long = Long.MIN_VALUE
        private var pendingExtraErrors: Int = 0
        private var pendingLatestEntry: StoredLogEntry? = null
        private var pendingFlushJob: Job? = null

        /** 当前是否正激活 `logs` 域实时订阅。 */
        public val receivingActive: StateFlow<Boolean> = mutableReceivingActive.asStateFlow()

        /** 本次会话是否曾因退后台未启用日志后台订阅而暂停过采集。 */
        public val backgroundSubscriptionGapOccurred: StateFlow<Boolean> =
            mutableBackgroundSubscriptionGapOccurred.asStateFlow()

        /** 清除本次会话内的模块级后台接收缺口提示。 */
        public fun dismissBackgroundSubscriptionGap() {
            mutableBackgroundSubscriptionGapOccurred.value = false
        }

        /**
         * 触发一次高容量回放拉取（默认拉取服务端上限 500 条）并等待最新快照落盘。
         *
         * @return 新增入库的条目数量；通道未连接或超时时返回 null。
         */
        public suspend fun pullLatestReplay(limit: Int = LogsPreferenceDefaults.MAX_REPLAY_COUNT): Int? {
            val clampedLimit: Int =
                limit.coerceIn(LogsPreferenceDefaults.MIN_REPLAY_COUNT, LogsPreferenceDefaults.MAX_REPLAY_COUNT)
            val current: ActiveCollectorSession = activeSession.get() ?: return null
            if (current.channel.connectionState.value.status != RealtimeConnectionStatus.Connected) {
                return null
            }
            val request = PullReplayRequest(id = nextPullId.incrementAndGet(), replayCount = clampedLimit)
            current.pullRequests.value = request
            return try {
                withTimeoutOrNull(PULL_REPLAY_TIMEOUT_MILLIS) { request.result.await() }
            } finally {
                current.pullRequests.compareAndSet(request, null)
            }
        }

        override suspend fun run(
            profile: BackendProfile,
            session: BackendSession,
            channel: RealtimeChannel,
            backgroundPolicy: RealtimeBackgroundPolicy,
        ) {
            val pullRequests = MutableStateFlow<PullReplayRequest?>(null)
            val initialSettings: CollectorSettings =
                settingsOf(
                    prefs = preferencesStore.preferences.first(),
                    config = logsConfigStore.config.first(),
                )
            val settingsState = MutableStateFlow(initialSettings)
            val sessionBinding =
                ActiveCollectorSession(
                    profile = profile,
                    channel = channel,
                    pullRequests = pullRequests,
                )
            activeSession.set(sessionBinding)
            transientEntries.value = null
            pausedInBackground.set(false)
            mutableBackgroundSubscriptionGapOccurred.value = false
            resetAlertState()

            try {
                coroutineScope {
                    var appliedPolicy: DomainStoragePolicy = initialSettings.policy
                    logHistoryStore.applyPolicy(profile.id, appliedPolicy)

                    launch(dispatchers.default) {
                        combine(
                            preferencesStore.preferences,
                            logsConfigStore.config,
                        ) { prefs, config ->
                            settingsOf(prefs = prefs, config = config)
                        }.collect { next ->
                            val previous: CollectorSettings = settingsState.value
                            if (next.policy.enabled != previous.policy.enabled) {
                                transientEntries.value = null
                            }
                            settingsState.value = next
                            if (previous.notificationsEnabled && !next.notificationsEnabled) {
                                resetAlertState()
                            }
                            if (next.policy != appliedPolicy) {
                                appliedPolicy = next.policy
                                logHistoryStore.applyPolicy(profile.id, next.policy)
                            }
                        }
                    }

                    combine(
                        backgroundPolicy.observeSubscriptionActive(
                            subscriptionId = LogsConstants.BACKGROUND_SUBSCRIPTION_ID,
                            defaultEnabled = false,
                        ),
                        pullRequests,
                    ) { subscriptionActive, pull ->
                        SubscriptionDirective(
                            shouldSubscribe = subscriptionActive || pull != null,
                            subscriptionActive = subscriptionActive,
                            pullRequest = pull,
                        )
                    }.distinctUntilChanged { left, right ->
                        left.shouldSubscribe == right.shouldSubscribe &&
                            left.subscriptionActive == right.subscriptionActive &&
                            left.pullRequest?.id == right.pullRequest?.id
                    }.collectLatest { directive ->
                        if (!directive.shouldSubscribe) {
                            mutableReceivingActive.value = false
                            if (!backgroundPolicy.isForeground.value) {
                                pausedInBackground.set(true)
                            }
                            return@collectLatest
                        }
                        if (directive.subscriptionActive &&
                            backgroundPolicy.isForeground.value &&
                            pausedInBackground.compareAndSet(true, false)
                        ) {
                            mutableBackgroundSubscriptionGapOccurred.value = true
                        }
                        val currentSettings: CollectorSettings = settingsState.value
                        val pull: PullReplayRequest? = directive.pullRequest
                        val effectiveReplay: Int =
                            if (pull != null && !pull.result.isCompleted) {
                                pull.replayCount
                            } else {
                                currentSettings.config.replayCount
                            }.coerceIn(LogsPreferenceDefaults.MIN_REPLAY_COUNT, LogsPreferenceDefaults.MAX_REPLAY_COUNT)
                        val subscribeData: String =
                            ContractJson.encodeToString(
                                LogsSubscribeRequestDto.serializer(),
                                LogsSubscribeRequestDto(replay = effectiveReplay),
                            )
                        mutableReceivingActive.value = true
                        var pullHandled = false
                        try {
                            channel
                                .subscribe(
                                    domain = ContractRealtimeDomains.logs(),
                                    topic = REALTIME_MAIN_TOPIC,
                                    data = subscribeData,
                                ).collect { event ->
                                    val latest: CollectorSettings = settingsState.value
                                    when (event) {
                                        is RealtimeEvent.Domain -> {
                                            handleDomainEvent(
                                                profile = profile,
                                                payload = event.payload,
                                                policy = latest.policy,
                                                notificationsEnabled = latest.notificationsEnabled,
                                                persist = latest.policy.enabled,
                                                alertScope = this,
                                                onSnapshotMerged = { addedCount ->
                                                    if (pull != null && !pullHandled) {
                                                        pullHandled = true
                                                        pull.result.complete(addedCount)
                                                        if (!directive.subscriptionActive) {
                                                            pullRequests.compareAndSet(pull, null)
                                                        }
                                                    }
                                                },
                                            )
                                        }

                                        RealtimeEvent.Reconnected -> {
                                            logger.info("实时日志订阅已随通道恢复")
                                        }

                                        is RealtimeEvent.Undecodable -> {
                                            logger.warn("实时日志收到无法解析的帧")
                                        }
                                    }
                                }
                        } finally {
                            mutableReceivingActive.value = false
                            if (pull != null && !pullHandled) {
                                pull.result.complete(null)
                            }
                        }
                    }
                }
            } catch (error: IOException) {
                logger.error("无法读写本机日志，采集已暂停", error)
            } finally {
                activeSession.compareAndSet(sessionBinding, null)
                mutableReceivingActive.value = false
                pausedInBackground.set(false)
                resetAlertState()
            }
        }

        private suspend fun handleDomainEvent(
            profile: BackendProfile,
            payload: LogsEventDto,
            policy: DomainStoragePolicy,
            notificationsEnabled: Boolean,
            persist: Boolean,
            alertScope: CoroutineScope,
            onSnapshotMerged: (Int) -> Unit,
        ) {
            val nowMillis: Long = clock.now().toEpochMilli()
            when (payload) {
                is LogsSnapshotEventDto -> {
                    val entries: List<StoredLogEntry> =
                        payload.entries.map { dto ->
                            dto.toStoredLogEntry(fromSnapshot = true, recordedAtEpochMillis = nowMillis)
                        }
                    val addedCount =
                        if (persist) {
                            logHistoryStore.mergeSnapshot(profile.id, entries, policy)
                        } else {
                            val previous =
                                transientEntries.value
                                    ?.takeIf { it.first == profile.id }
                                    ?.second
                                    .orEmpty()
                            val counts = previous.groupingBy(StoredLogEntry::snapshotIdentity).eachCount().toMutableMap()
                            val added =
                                entries.filter { item ->
                                    val key = item.snapshotIdentity()
                                    val existing = counts[key] ?: 0
                                    if (existing > 0) counts[key] = existing - 1
                                    existing == 0
                                }
                            val ordered = (previous + added).sortedBy { it.eventMillis() }
                            transientEntries.value = profile.id to ordered.takeLast(policy.maxCount)
                            added.size
                        }
                    onSnapshotMerged(addedCount)
                }

                is LogsEntryEventDto -> {
                    val entry: StoredLogEntry =
                        payload.entry.toStoredLogEntry(fromSnapshot = false, recordedAtEpochMillis = nowMillis)
                    val inserted =
                        if (persist) {
                            logHistoryStore.appendLive(profile.id, entry, policy)
                        } else {
                            val previous =
                                transientEntries.value
                                    ?.takeIf { it.first == profile.id }
                                    ?.second
                                    .orEmpty()
                            val duplicate = entry.id.isNotBlank() && previous.any { !it.fromSnapshot && it.id == entry.id }
                            if (!duplicate) transientEntries.value = profile.id to (previous + entry).takeLast(policy.maxCount)
                            !duplicate
                        }
                    if (inserted && notificationsEnabled && LogsFilterEngine.isSevereLevel(entry.level)) {
                        maybeNotifyError(profile = profile, entry = entry, alertScope = alertScope)
                    }
                }
            }
        }

        private fun maybeNotifyError(
            profile: BackendProfile,
            entry: StoredLogEntry,
            alertScope: CoroutineScope,
        ) {
            val immediateAlert: RealtimeAlert?
            synchronized(alertLock) {
                val nowMillis: Long = clock.now().toEpochMilli()
                val elapsed: Long =
                    if (lastAlertAtMillis == Long.MIN_VALUE) {
                        ERROR_NOTIFY_THROTTLE_MILLIS
                    } else {
                        nowMillis - lastAlertAtMillis
                    }
                if (elapsed >= ERROR_NOTIFY_THROTTLE_MILLIS) {
                    lastAlertAtMillis = nowMillis
                    val extraCount: Int = pendingExtraErrors
                    pendingExtraErrors = 0
                    pendingLatestEntry = null
                    pendingFlushJob?.cancel()
                    pendingFlushJob = null
                    immediateAlert =
                        buildAlert(
                            profile = profile,
                            entry = entry,
                            extraErrorCount = extraCount,
                            timestampEpochMillis = nowMillis,
                        )
                } else {
                    immediateAlert = null
                    pendingExtraErrors += 1
                    pendingLatestEntry = entry
                    if (pendingFlushJob == null) {
                        val remainingMs: Long = (ERROR_NOTIFY_THROTTLE_MILLIS - elapsed).coerceAtLeast(1L)
                        pendingFlushJob =
                            alertScope.launch(dispatchers.default) {
                                delay(remainingMs)
                                flushPendingAlert(profile)
                            }
                    }
                }
            }
            if (immediateAlert != null) {
                alertNotifier.notify(immediateAlert)
            }
        }

        private fun flushPendingAlert(profile: BackendProfile) {
            val alert: RealtimeAlert? =
                synchronized(alertLock) {
                    val latest: StoredLogEntry =
                        pendingLatestEntry ?: run {
                            pendingFlushJob = null
                            return@synchronized null
                        }
                    val nowMillis: Long = clock.now().toEpochMilli()
                    val extraCount: Int = (pendingExtraErrors - 1).coerceAtLeast(0)
                    lastAlertAtMillis = nowMillis
                    pendingExtraErrors = 0
                    pendingLatestEntry = null
                    pendingFlushJob = null
                    buildAlert(
                        profile = profile,
                        entry = latest,
                        extraErrorCount = extraCount,
                        timestampEpochMillis = nowMillis,
                    )
                }
            if (alert != null) {
                alertNotifier.notify(alert)
            }
        }

        private fun buildAlert(
            profile: BackendProfile,
            entry: StoredLogEntry,
            extraErrorCount: Int,
            timestampEpochMillis: Long,
        ): RealtimeAlert {
            val moduleName: String =
                LogsModuleAliases.resolveDisplayName(
                    module = entry.module,
                    backendDisplayName = entry.moduleDisplayName,
                )
            val truncatedMessage: String =
                entry.message.trim().replace('\n', ' ').let { singleLine ->
                    if (singleLine.length > ALERT_MESSAGE_MAX_CHARS) {
                        singleLine.take(ALERT_MESSAGE_MAX_CHARS - 1) + "…"
                    } else {
                        singleLine
                    }
                }
            return RealtimeAlert(
                id = "logs-error-${profile.id.value}",
                channelId = LogsConstants.ALERT_CHANNEL_ID,
                title = alertFormatter.formatTitle(profile.displayName),
                body =
                    alertFormatter.formatSummary(
                        level = entry.level.trim().uppercase(),
                        moduleDisplayName = moduleName,
                        message = truncatedMessage,
                        extraErrorCount = extraErrorCount,
                    ),
                timestampEpochMillis = timestampEpochMillis,
                sourceModuleId = LogsConstants.APP_ID,
                profileId = profile.id.value,
                importance = AlertImportance.High,
                target = ApplicationNotificationTarget(LogsConstants.APP_ID, profile.id.value),
                details = "[${entry.level.trim().uppercase()}] ${entry.timestamp} $moduleName (${entry.module})\n${entry.message}",
            )
        }

        private fun resetAlertState() {
            synchronized(alertLock) {
                lastAlertAtMillis = Long.MIN_VALUE
                pendingExtraErrors = 0
                pendingLatestEntry = null
                pendingFlushJob?.cancel()
                pendingFlushJob = null
            }
        }

        private fun settingsOf(
            prefs: AppPreferences,
            config: LogsConfig,
        ): CollectorSettings =
            CollectorSettings(
                config = config.normalized(),
                policy =
                    prefs.policyFor(
                        domainId = LogsConstants.STORAGE_DOMAIN_ID,
                        defaults = LogsPreferenceDefaults.defaultStoragePolicy,
                    ),
                notificationsEnabled =
                    prefs.isNotificationChannelEnabled(
                        channelId = LogsConstants.ALERT_CHANNEL_ID,
                        defaultEnabled = false,
                    ),
            )

        private fun LogEntryDto.toStoredLogEntry(
            fromSnapshot: Boolean,
            recordedAtEpochMillis: Long,
        ): StoredLogEntry =
            StoredLogEntry(
                id = id,
                timestamp = timestamp,
                level = level.trim().uppercase(),
                module = module,
                message = message,
                moduleColor = moduleColor,
                moduleBackgroundColor = moduleBackgroundColor,
                moduleBold = moduleBold,
                moduleDisplayName = moduleDisplayName,
                fromSnapshot = fromSnapshot,
                recordedAtEpochMillis = recordedAtEpochMillis,
            )

        private data class CollectorSettings(
            val config: LogsConfig,
            val policy: DomainStoragePolicy,
            val notificationsEnabled: Boolean,
        )

        private data class ActiveCollectorSession(
            val profile: BackendProfile,
            val channel: RealtimeChannel,
            val pullRequests: MutableStateFlow<PullReplayRequest?>,
        )

        private data class PullReplayRequest(
            val id: Long,
            val replayCount: Int,
            val result: CompletableDeferred<Int?> = CompletableDeferred(),
        )

        private data class SubscriptionDirective(
            val shouldSubscribe: Boolean,
            val subscriptionActive: Boolean,
            val pullRequest: PullReplayRequest?,
        )

        private companion object {
            const val ERROR_NOTIFY_THROTTLE_MILLIS: Long = 10_000L
            const val PULL_REPLAY_TIMEOUT_MILLIS: Long = 10_000L
            const val ALERT_MESSAGE_MAX_CHARS: Int = 140
        }
    }

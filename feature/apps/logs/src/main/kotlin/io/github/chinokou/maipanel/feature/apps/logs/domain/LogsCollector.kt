package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertChannel
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.realtime.LogEntryDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEntryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSubscribeRequestDto
import io.github.chinokou.maipanel.core.data.history.LogHistoryStore
import io.github.chinokou.maipanel.core.data.history.LogRetentionPolicy
import io.github.chinokou.maipanel.core.data.history.StoredLogEntry
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.network.realtime.ContractRealtimeDomains
import io.github.chinokou.maipanel.core.network.realtime.REALTIME_MAIN_TOPIC
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionStatus
import io.github.chinokou.maipanel.core.network.realtime.RealtimeEvent
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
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
 * 按用户策略决定在离开日志页面后是否继续维持 `logs` 域订阅；将实时条目与重连/手动补拉的
 * `snapshot` 去重并写入实例隔离的 [LogHistoryStore]，并在开启严重错误通知时按冷却窗口限流提醒。
 */
@Singleton
public class LogsCollector
    @Inject
    constructor(
        private val logHistoryStore: LogHistoryStore,
        private val preferencesStore: PreferencesStore,
        private val alertNotifier: RealtimeAlertNotifier,
        private val logger: Logger,
        private val clock: Clock,
        private val dispatchers: AppDispatchers,
        private val alertFormatter: LogsAlertFormatter = DefaultLogsAlertFormatter,
    ) : SessionBackgroundCollector {
        override val id: String = "logs"

        private val pageSubscribers: AtomicInteger = AtomicInteger(0)
        private val pageSubscriberCount: MutableStateFlow<Int> = MutableStateFlow(0)
        private val mutableReceivingActive: MutableStateFlow<Boolean> = MutableStateFlow(false)
        private val activeSession: AtomicReference<ActiveCollectorSession?> = AtomicReference(null)
        private val nextPullId: AtomicLong = AtomicLong(0L)

        private val alertLock: Any = Any()
        private var lastAlertAtMillis: Long = Long.MIN_VALUE
        private var pendingExtraErrors: Int = 0
        private var pendingLatestEntry: StoredLogEntry? = null
        private var pendingFlushJob: Job? = null

        /** 当前是否正激活 `logs` 域实时订阅。 */
        public val receivingActive: StateFlow<Boolean> = mutableReceivingActive.asStateFlow()

        /** 登记日志页打开状态；离开日志页即使关闭后台持续接收时也能及时触发或回收订阅。 */
        public fun acquirePageSession() {
            pageSubscriberCount.value = pageSubscribers.incrementAndGet()
        }

        /** 注销日志页打开状态。 */
        public fun releasePageSession() {
            val next: Int = pageSubscribers.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
            pageSubscriberCount.value = next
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
            val result: Int? = withTimeoutOrNull(PULL_REPLAY_TIMEOUT_MILLIS) { request.result.await() }
            if (result == null) {
                request.result.complete(null)
            }
            return result
        }

        override suspend fun run(
            profile: BackendProfile,
            session: BackendSession,
            channel: RealtimeChannel,
        ) {
            val pullRequests = MutableStateFlow<PullReplayRequest?>(null)
            val initialPrefs: AppPreferences = preferencesStore.preferences.first()
            val prefsState = MutableStateFlow(initialPrefs)
            val sessionBinding =
                ActiveCollectorSession(
                    profile = profile,
                    channel = channel,
                    pullRequests = pullRequests,
                )
            activeSession.set(sessionBinding)
            resetAlertState()

            try {
                coroutineScope {
                    var appliedPolicy = retentionPolicyOf(initialPrefs)
                    logHistoryStore.applyPolicy(profile.id, appliedPolicy)

                    launch(dispatchers.default) {
                        preferencesStore.preferences.collect { nextPrefs ->
                            val previousNotifyEnabled: Boolean = prefsState.value.logsErrorNotificationEnabled
                            prefsState.value = nextPrefs
                            if (previousNotifyEnabled && !nextPrefs.logsErrorNotificationEnabled) {
                                resetAlertState()
                            }
                            val nextPolicy = retentionPolicyOf(nextPrefs)
                            if (nextPolicy != appliedPolicy) {
                                appliedPolicy = nextPolicy
                                logHistoryStore.applyPolicy(profile.id, nextPolicy)
                            }
                        }
                    }

                    combine(
                        prefsState,
                        pageSubscriberCount,
                        pullRequests,
                    ) { prefs, pageCount, pull ->
                        SubscriptionDirective(
                            shouldSubscribe = prefs.logsKeepReceivingOutsidePage || pageCount > 0 || pull != null,
                            pullRequest = pull,
                        )
                    }.distinctUntilChanged { left, right ->
                        left.shouldSubscribe == right.shouldSubscribe &&
                            left.pullRequest?.id == right.pullRequest?.id
                    }.collectLatest { directive ->
                        if (!directive.shouldSubscribe) {
                            mutableReceivingActive.value = false
                            return@collectLatest
                        }
                        val currentPrefs: AppPreferences = prefsState.value
                        val pull: PullReplayRequest? = directive.pullRequest
                        val effectiveReplay: Int =
                            if (pull != null && !pull.result.isCompleted) {
                                pull.replayCount
                            } else {
                                currentPrefs.logsReplayCount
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
                                    val latestPrefs: AppPreferences = prefsState.value
                                    val latestPolicy: LogRetentionPolicy = retentionPolicyOf(latestPrefs)
                                    when (event) {
                                        is RealtimeEvent.Domain -> {
                                            handleDomainEvent(
                                                profile = profile,
                                                payload = event.payload,
                                                policy = latestPolicy,
                                                notificationsEnabled = latestPrefs.logsErrorNotificationEnabled,
                                                alertScope = this,
                                                onSnapshotMerged = { addedCount ->
                                                    if (pull != null && !pullHandled) {
                                                        pullHandled = true
                                                        pull.result.complete(addedCount)
                                                        if (!latestPrefs.logsKeepReceivingOutsidePage &&
                                                            pageSubscriberCount.value <= 0
                                                        ) {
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
            } finally {
                activeSession.compareAndSet(sessionBinding, null)
                mutableReceivingActive.value = false
                resetAlertState()
            }
        }

        private suspend fun handleDomainEvent(
            profile: BackendProfile,
            payload: LogsEventDto,
            policy: LogRetentionPolicy,
            notificationsEnabled: Boolean,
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
                    val addedCount: Int = logHistoryStore.mergeSnapshot(profile.id, entries, policy)
                    onSnapshotMerged(addedCount)
                }

                is LogsEntryEventDto -> {
                    val entry: StoredLogEntry =
                        payload.entry.toStoredLogEntry(fromSnapshot = false, recordedAtEpochMillis = nowMillis)
                    val inserted: Boolean = logHistoryStore.appendLive(profile.id, entry, policy)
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
                    val latest: StoredLogEntry? = pendingLatestEntry
                    if (latest == null) {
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
                channel = RealtimeAlertChannel.LogsError,
                title = alertFormatter.formatTitle(profile.displayName),
                body =
                    alertFormatter.formatSummary(
                        level = entry.level.trim().uppercase(),
                        moduleDisplayName = moduleName,
                        message = truncatedMessage,
                        extraErrorCount = extraErrorCount,
                    ),
                timestampEpochMillis = timestampEpochMillis,
                profileId = profile.id.value,
                destinationTag = "logs",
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

        private fun retentionPolicyOf(prefs: AppPreferences): LogRetentionPolicy =
            LogRetentionPolicy(
                retentionDays = prefs.logsRetentionDays,
                maxCount = prefs.logsRetentionMaxCount,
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
            val pullRequest: PullReplayRequest?,
        )

        private companion object {
            const val ERROR_NOTIFY_THROTTLE_MILLIS: Long = 10_000L
            const val PULL_REPLAY_TIMEOUT_MILLIS: Long = 10_000L
            const val ALERT_MESSAGE_MAX_CHARS: Int = 140
        }
    }

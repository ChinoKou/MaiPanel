package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.platform.BackgroundReadinessStatus
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogStore
import io.github.chinokou.maipanel.core.data.apps.logs.AppLogsConfigStore
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileStore
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionState
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.feature.apps.logs.data.LogWrapMode
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConfig
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConstants
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults
import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 实时日志页面的数据与操作仓库（docs/ARCHITECTURE.md §6.5、§8）。
 */
@Singleton
public class LogsRepository
    @Inject
    constructor(
        private val profileStore: ProfileStore,
        private val preferencesStore: PreferencesStore,
        private val logHistoryStore: AppLogStore,
        private val logsConfigStore: AppLogsConfigStore,
        private val realtimeCoordinator: RealtimeCoordinator,
        private val logsCollector: LogsCollector,
    ) {
        /** 当前选中的实例档案；未选中或已删除时为 null。 */
        public val currentProfile: Flow<BackendProfile?> =
            combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                currentId?.let { id -> profiles.firstOrNull { profile -> profile.id == id } }
            }.distinctUntilChanged()

        /** 日志模块扩展配置。 */
        public val config: Flow<LogsConfig> =
            logsConfigStore.config
                .map { cfg -> cfg.normalized() }
                .distinctUntilChanged()

        /** 核心后台保活开关。 */
        public val backgroundKeepAlive: Flow<Boolean> =
            preferencesStore.preferences
                .map { prefs -> prefs.realtimeBackgroundKeepAlive }
                .distinctUntilChanged()

        /** 麦麦日志在后台持续订阅的开关状态。 */
        public val backgroundSubscriptionEnabled: Flow<Boolean> =
            preferencesStore.preferences
                .map { prefs ->
                    prefs.isBackgroundSubscriptionEnabled(
                        subscriptionId = LogsConstants.BACKGROUND_SUBSCRIPTION_ID,
                        defaultEnabled = false,
                    )
                }.distinctUntilChanged()

        /** 系统后台保活就绪状态。 */
        public val backgroundReadiness: StateFlow<BackgroundReadinessStatus> = realtimeCoordinator.backgroundReadiness

        /** 是否持久化收到的本地日志。 */
        public val saveLocalLogs: Flow<Boolean> =
            preferencesStore.preferences
                .map { prefs ->
                    prefs
                        .policyFor(
                            domainId = LogsConstants.STORAGE_DOMAIN_ID,
                            defaults = LogsPreferenceDefaults.defaultStoragePolicy,
                        ).enabled
                }.distinctUntilChanged()

        /** 当前统一 WebSocket 连接状态。 */
        public val connectionState: StateFlow<RealtimeConnectionState> = realtimeCoordinator.connectionState

        /** 本次启动期间是否因退后台暂停通道或日志订阅而错过部分实时数据。 */
        public val backgroundGapOccurred: Flow<Boolean> =
            combine(
                realtimeCoordinator.backgroundGapOccurred,
                logsCollector.backgroundSubscriptionGapOccurred,
            ) { channelGap, subscriptionGap ->
                channelGap || subscriptionGap
            }.distinctUntilChanged()

        /** `logs` 域采集订阅是否处于活动状态。 */
        public val receivingActive: StateFlow<Boolean> = logsCollector.receivingActive

        /** 按实例观察已持久化的有序日志记录。 */
        @OptIn(ExperimentalCoroutinesApi::class)
        public fun observeEntries(profileId: ProfileId): Flow<List<StoredLogEntry>> =
            saveLocalLogs.flatMapLatest { persist ->
                if (persist) logHistoryStore.observeEntries(profileId) else logsCollector.observeTransient(profileId)
            }

        /** 手动按最大回放条数向服务端补拉并合并入本地仓库。 */
        public suspend fun pullLatestReplay(limit: Int = LogsPreferenceDefaults.MAX_REPLAY_COUNT): Int? =
            logsCollector.pullLatestReplay(limit)

        /** 手动重连统一 WebSocket 通道。 */
        public fun reconnectRealtime() {
            realtimeCoordinator.reconnectNow()
        }

        /** 本次应用会话内忽略后台数据缺口提示。 */
        public fun dismissBackgroundGapForSession() {
            realtimeCoordinator.dismissBackgroundGap()
            logsCollector.dismissBackgroundSubscriptionGap()
        }

        /** 永久忽略后台数据缺口提示。 */
        public suspend fun dismissBackgroundGapForever() {
            realtimeCoordinator.dismissBackgroundGap()
            logsCollector.dismissBackgroundSubscriptionGap()
            updateConfig { current -> current.copy(backgroundGapHintDismissed = true) }
        }

        /** 更新最低日志显示级别偏好。 */
        public suspend fun updateMinLevel(level: String) {
            val normalized: String = LogsPreferenceDefaults.normalizeLevel(level) ?: return
            updateConfig { current -> current.copy(minLevel = normalized) }
        }

        /** 更新持久化时间筛选范围；`Custom` 固定区间仅限当前页面会话生效，不写入配置表。 */
        public suspend fun updateTimeRange(timeRange: TimeRangeFilter) {
            if (timeRange is TimeRangeFilter.Custom) {
                return
            }
            updateConfig { current -> current.copy(timeRange = timeRange) }
        }

        /** 更新屏蔽模块集合偏好。 */
        public suspend fun updateHiddenModules(hiddenModules: Set<String>) {
            val sanitized: Set<String> = hiddenModules.map { item -> item.trim() }.filter { it.isNotEmpty() }.toSet()
            updateConfig { current -> current.copy(hiddenModules = sanitized) }
        }

        /** 更新示波屏字号。 */
        public suspend fun updateFontSizeSp(fontSizeSp: Int) {
            val clamped: Int =
                fontSizeSp.coerceIn(LogsPreferenceDefaults.MIN_FONT_SIZE_SP, LogsPreferenceDefaults.MAX_FONT_SIZE_SP)
            updateConfig { current -> current.copy(fontSizeSp = clamped) }
        }

        /** 更新示波屏行间距。 */
        public suspend fun updateLineSpacingDp(lineSpacingDp: Int) {
            val clamped: Int =
                lineSpacingDp.coerceIn(
                    LogsPreferenceDefaults.MIN_LINE_SPACING_DP,
                    LogsPreferenceDefaults.MAX_LINE_SPACING_DP,
                )
            updateConfig { current -> current.copy(lineSpacingDp = clamped) }
        }

        /** 更新正文排版与折行方式。 */
        public suspend fun updateWrapMode(wrapMode: LogWrapMode) {
            updateConfig { current -> current.copy(wrapMode = wrapMode) }
        }

        public suspend fun updateReplayCount(count: Int) {
            require(count in LogsPreferenceDefaults.replayChoices)
            updateConfig { current -> current.copy(replayCount = count) }
        }

        private suspend fun updateConfig(transform: (LogsConfig) -> LogsConfig) {
            logsConfigStore.update(transform)
        }
    }

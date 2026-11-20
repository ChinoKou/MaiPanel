package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.data.history.LogHistoryStore
import io.github.chinokou.maipanel.core.data.history.StoredLogEntry
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.LogWrapMode
import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.data.profile.ProfileStore
import io.github.chinokou.maipanel.core.network.realtime.RealtimeConnectionState
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
        private val logHistoryStore: LogHistoryStore,
        private val realtimeCoordinator: RealtimeCoordinator,
        private val logsCollector: LogsCollector,
    ) {
        /** 当前选中的实例档案；未选中或已删除时为 null。 */
        public val currentProfile: Flow<BackendProfile?> =
            combine(profileStore.profiles, profileStore.currentProfileId) { profiles, currentId ->
                currentId?.let { id -> profiles.firstOrNull { profile -> profile.id == id } }
            }.distinctUntilChanged()

        /** 应用偏好流。 */
        public val preferences: Flow<AppPreferences> = preferencesStore.preferences

        /** 当前统一 WebSocket 连接状态。 */
        public val connectionState: StateFlow<RealtimeConnectionState> = realtimeCoordinator.connectionState

        /** 本次启动期间是否因退后台暂停而错过部分实时数据。 */
        public val backgroundGapOccurred: StateFlow<Boolean> = realtimeCoordinator.backgroundGapOccurred

        /** `logs` 域采集订阅是否处于活动状态。 */
        public val receivingActive: StateFlow<Boolean> = logsCollector.receivingActive

        /** 按实例观察已持久化的有序日志记录。 */
        public fun observeEntries(profileId: ProfileId): Flow<List<StoredLogEntry>> = logHistoryStore.observeEntries(profileId)

        /** 登记进入日志页面。 */
        public fun acquirePageSession() {
            logsCollector.acquirePageSession()
        }

        /** 注销离开日志页面。 */
        public fun releasePageSession() {
            logsCollector.releasePageSession()
        }

        /** 手动按最大回放条数向服务端补拉并合并入本地仓库。 */
        public suspend fun pullLatestReplay(limit: Int = LogsPreferenceDefaults.MAX_REPLAY_COUNT): Int? =
            logsCollector.pullLatestReplay(limit)

        /** 彻底清空指定实例的本地持久化历史日志。 */
        public suspend fun clearProfileHistory(profileId: ProfileId) {
            logHistoryStore.clearProfileLogs(profileId)
        }

        /** 手动重连统一 WebSocket 通道。 */
        public fun reconnectRealtime() {
            realtimeCoordinator.reconnectNow()
        }

        /** 本次应用会话内忽略后台数据缺口提示。 */
        public fun dismissBackgroundGapForSession() {
            realtimeCoordinator.dismissBackgroundGap()
        }

        /** 永久忽略后台数据缺口提示。 */
        public suspend fun dismissBackgroundGapForever() {
            realtimeCoordinator.dismissBackgroundGap()
            preferencesStore.update { current -> current.copy(logsBackgroundGapHintDismissed = true) }
        }

        /** 更新最低日志显示级别偏好。 */
        public suspend fun updateMinLevel(level: String) {
            val normalized: String = LogsPreferenceDefaults.normalizeLevel(level) ?: return
            preferencesStore.update { current -> current.copy(logsMinLevel = normalized) }
        }

        /** 更新屏蔽模块集合偏好。 */
        public suspend fun updateHiddenModules(hiddenModules: Set<String>) {
            val sanitized: Set<String> = hiddenModules.map { item -> item.trim() }.filter { it.isNotEmpty() }.toSet()
            preferencesStore.update { current -> current.copy(logsHiddenModules = sanitized) }
        }

        /** 更新示波屏字号。 */
        public suspend fun updateFontSizeSp(fontSizeSp: Int) {
            val clamped: Int =
                fontSizeSp.coerceIn(LogsPreferenceDefaults.MIN_FONT_SIZE_SP, LogsPreferenceDefaults.MAX_FONT_SIZE_SP)
            preferencesStore.update { current -> current.copy(logsFontSizeSp = clamped) }
        }

        /** 更新示波屏行间距。 */
        public suspend fun updateLineSpacingDp(lineSpacingDp: Int) {
            val clamped: Int =
                lineSpacingDp.coerceIn(
                    LogsPreferenceDefaults.MIN_LINE_SPACING_DP,
                    LogsPreferenceDefaults.MAX_LINE_SPACING_DP,
                )
            preferencesStore.update { current -> current.copy(logsLineSpacingDp = clamped) }
        }

        /** 更新正文排版与折行方式。 */
        public suspend fun updateWrapMode(wrapMode: LogWrapMode) {
            preferencesStore.update { current -> current.copy(logsWrapMode = wrapMode) }
        }

        /** 切换离开日志页后继续后台接收。 */
        public suspend fun updateKeepReceivingOutsidePage(enabled: Boolean) {
            preferencesStore.update { current -> current.copy(logsKeepReceivingOutsidePage = enabled) }
        }

        /** 切换后台保活服务开关。 */
        public suspend fun updateBackgroundKeepAlive(enabled: Boolean) {
            preferencesStore.update { current -> current.copy(realtimeBackgroundKeepAlive = enabled) }
        }

        /** 切换严重错误系统通知开关。 */
        public suspend fun updateErrorNotification(enabled: Boolean) {
            preferencesStore.update { current -> current.copy(logsErrorNotificationEnabled = enabled) }
        }
    }

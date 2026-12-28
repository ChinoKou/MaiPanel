package io.github.chinokou.maipanel.platform.background

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBannerEvent
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBus
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.data.panel.home.NotificationInboxStore
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.PreferencesStore
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** 应用内轻提示事件总线实现，背压采用非阻塞缓存以保证任意业务调用安全发出。 */
@Singleton
internal class InAppAlertBusImpl
    @Inject
    constructor() : InAppAlertBus {
        private val mutableEvents: MutableSharedFlow<InAppAlertBannerEvent> =
            MutableSharedFlow(extraBufferCapacity = 32)

        override val events: Flow<InAppAlertBannerEvent> = mutableEvents.asSharedFlow()

        fun emit(event: InAppAlertBannerEvent) {
            mutableEvents.tryEmit(event)
        }

        override fun emitTransient(event: InAppAlertBannerEvent) {
            mutableEvents.tryEmit(event)
        }
    }

/**
 * 统一提醒路由器（docs/ARCHITECTURE.md §12）。
 *
 * 所有功能模块与系统维护通知均经此处统一路由：
 * 1. 按渠道开关判定是否接纳；
 * 2. 一律落盘进入 [NotificationInboxStore]，即时驱动首页通知中心与铃铛角标；
 * 3. 应用位于前台时，按设置发送非阻塞顶部轻提示横幅，不再在系统状态栏重复打扰；
 * 4. 应用位于后台时，经 [AndroidRealtimeAlertNotifier] 发送 Android 系统状态栏通知。
 */
@Singleton
internal class UnifiedAlertRouter
    @Inject
    constructor(
        preferencesStore: PreferencesStore,
        private val inboxStore: NotificationInboxStore,
        private val systemDispatcher: SystemAlertDispatcher,
        private val foregroundTracker: AppForegroundTracker,
        private val inAppAlertBus: InAppAlertBusImpl,
        private val channelSpecs: Set<@JvmSuppressWildcards NotificationChannelUiSpec>,
        private val logger: Logger,
        dispatchers: AppDispatchers,
    ) : RealtimeAlertNotifier {
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)
        private val defaultEnabledByChannel: Map<String, Boolean> by lazy {
            channelSpecs.associate { spec -> spec.channelId to spec.defaultEnabled }
        }

        private val latestPreferences: StateFlow<AppPreferences> =
            preferencesStore.preferences
                .catch { error ->
                    logger.warn("统一提醒路由器读取设置失败，暂时回退默认开关", error)
                    emit(AppPreferences())
                }.stateIn(
                    scope = scope,
                    started = SharingStarted.Eagerly,
                    initialValue = AppPreferences(),
                )

        override fun notify(alert: RealtimeAlert) {
            val prefs: AppPreferences = latestPreferences.value
            val bypassChannelGate: Boolean = alert.channelId == CoreAlertChannels.DEV_TEST
            if (!bypassChannelGate) {
                val defaultEnabled: Boolean =
                    defaultEnabledByChannel[alert.channelId] ?: (alert.channelId == CoreAlertChannels.SYSTEM_CRASH)
                if (!prefs.isNotificationChannelEnabled(alert.channelId, defaultEnabled)) {
                    return
                }
            }

            scope.launch {
                val entry =
                    StoredNotificationEntry(
                        id = alert.id,
                        channelId = alert.channelId,
                        sourceModuleId = alert.sourceModuleId,
                        profileId = alert.profileId,
                        title = alert.title,
                        body = alert.body,
                        details = alert.details,
                        severity = alert.importance.name,
                        timestampEpochMillis = alert.timestampEpochMillis,
                        read = false,
                        targetAppId = alert.target?.appId,
                        targetProfileId = alert.target?.profileId,
                        targetRouteKey = alert.systemRoute,
                        targetArgs = alert.target?.args.orEmpty(),
                    )
                try {
                    inboxStore.record(entry)
                } catch (error: java.io.IOException) {
                    logger.warn("写入本地通知收件箱失败", error)
                }

                if (foregroundTracker.isForeground.value) {
                    if (prefs.inAppNotificationBannerEnabled) {
                        inAppAlertBus.emit(
                            InAppAlertBannerEvent(
                                id = alert.id,
                                channelId = alert.channelId,
                                title = alert.title,
                                body = alert.body,
                                timestampEpochMillis = alert.timestampEpochMillis,
                                importance = alert.importance,
                                target = alert.target,
                                systemRoute = alert.systemRoute,
                            ),
                        )
                    }
                } else {
                    systemDispatcher.notifySystem(alert)
                }
            }
        }

        /** 仅写入收件箱且不触发轻提示条与状态栏推送（供冷启动全屏崩溃框同步归档使用）。 */
        fun archiveSilentlyIfEnabled(alert: RealtimeAlert) {
            val prefs: AppPreferences = latestPreferences.value
            val defaultEnabled: Boolean =
                defaultEnabledByChannel[alert.channelId] ?: (alert.channelId == CoreAlertChannels.SYSTEM_CRASH)
            if (!prefs.isNotificationChannelEnabled(alert.channelId, defaultEnabled)) {
                return
            }
            scope.launch {
                val entry =
                    StoredNotificationEntry(
                        id = alert.id,
                        channelId = alert.channelId,
                        sourceModuleId = alert.sourceModuleId,
                        profileId = alert.profileId,
                        title = alert.title,
                        body = alert.body,
                        details = alert.details,
                        severity = alert.importance.name,
                        timestampEpochMillis = alert.timestampEpochMillis,
                        read = false,
                        targetAppId = alert.target?.appId,
                        targetProfileId = alert.target?.profileId,
                        targetRouteKey = alert.systemRoute,
                        targetArgs = alert.target?.args.orEmpty(),
                    )
                try {
                    inboxStore.record(entry)
                } catch (error: java.io.IOException) {
                    logger.warn("归档系统通知到收件箱失败", error)
                }
            }
        }

        override fun clearChannel(channelId: String) {
            systemDispatcher.clearSystemChannel(channelId)
        }
    }

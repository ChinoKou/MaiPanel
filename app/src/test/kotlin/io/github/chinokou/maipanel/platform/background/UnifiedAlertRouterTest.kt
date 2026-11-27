package io.github.chinokou.maipanel.platform.background

import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBannerEvent
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.InMemoryNotificationInboxStore
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 统一提醒路由器的前后台分流、开关尊重与本地收件箱归档测试（docs/ARCHITECTURE.md §12）。 */
@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedAlertRouterTest {
    private class FakeSystemAlertDispatcher : SystemAlertDispatcher {
        val posted: MutableList<RealtimeAlert> = mutableListOf()
        val clearedChannels: MutableList<String> = mutableListOf()

        override fun notifySystem(alert: RealtimeAlert) {
            posted += alert
        }

        override fun clearSystemChannel(channelId: String) {
            clearedChannels += channelId
        }
    }

    private fun testChannelSpec(defaultEnabled: Boolean = false): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = "logs_error",
            titleRes = 1,
            descriptionRes = 2,
            icon = MaiIcons.Domain.logs,
            importance = AlertImportance.Default,
            defaultEnabled = defaultEnabled,
        )

    private fun sampleAlert(id: String = "err-1"): RealtimeAlert =
        RealtimeAlert(
            id = id,
            channelId = "logs_error",
            title = "ERROR · core",
            body = "connection dropped",
            timestampEpochMillis = 123_456L,
            sourceModuleId = "logs",
            profileId = "p1",
            target = ApplicationNotificationTarget("logs", "p1", mapOf("sessionId" to "s-1")),
        )

    @Test
    fun foregroundAlertsGoToInboxAndInAppBannerWithoutSystemBar() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher)
            val preferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences().withNotificationChannel("logs_error", true),
                )
            val inboxStore = InMemoryNotificationInboxStore()
            val foregroundTracker = AppForegroundTracker().apply { setForeground(true) }
            val systemDispatcher = FakeSystemAlertDispatcher()
            val bus = InAppAlertBusImpl()
            val bannerEvents = mutableListOf<InAppAlertBannerEvent>()
            val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.collect { bannerEvents += it } }

            val router =
                UnifiedAlertRouter(
                    preferencesStore = preferencesStore,
                    inboxStore = inboxStore,
                    systemDispatcher = systemDispatcher,
                    foregroundTracker = foregroundTracker,
                    inAppAlertBus = bus,
                    channelSpecs = setOf(testChannelSpec()),
                    logger = RecordingLogger(),
                    dispatchers = dispatchers,
                )
            advanceUntilIdle()

            router.notify(sampleAlert("alert-fg"))
            advanceUntilIdle()

            assertEquals(1, inboxStore.observeUnreadCount().first())
            assertEquals(
                mapOf("sessionId" to "s-1"),
                inboxStore
                    .observeAll()
                    .first()
                    .single()
                    .targetArgs,
            )
            assertTrue(systemDispatcher.posted.isEmpty(), "处于前台时不应再弹出系统状态栏通知")
            assertEquals(1, bannerEvents.size, "前台通知应同步触发顶部轻提示横幅")
            assertEquals("alert-fg", bannerEvents.single().id)

            collectorJob.cancel()
        }

    @Test
    fun disablingInAppBannerStillRecordsInInboxWithoutShowingBanner() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher)
            val preferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences(inAppNotificationBannerEnabled = false)
                        .withNotificationChannel("logs_error", true),
                )
            val inboxStore = InMemoryNotificationInboxStore()
            val foregroundTracker = AppForegroundTracker().apply { setForeground(true) }
            val systemDispatcher = FakeSystemAlertDispatcher()
            val bus = InAppAlertBusImpl()
            val bannerEvents = mutableListOf<InAppAlertBannerEvent>()
            val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.collect { bannerEvents += it } }

            val router =
                UnifiedAlertRouter(
                    preferencesStore = preferencesStore,
                    inboxStore = inboxStore,
                    systemDispatcher = systemDispatcher,
                    foregroundTracker = foregroundTracker,
                    inAppAlertBus = bus,
                    channelSpecs = setOf(testChannelSpec()),
                    logger = RecordingLogger(),
                    dispatchers = dispatchers,
                )
            advanceUntilIdle()

            router.notify(sampleAlert("alert-quiet"))
            advanceUntilIdle()

            assertEquals(1, inboxStore.observeUnreadCount().first())
            assertTrue(bannerEvents.isEmpty(), "关闭应用内轻提示开关后不再弹出顶部横幅")
            assertTrue(systemDispatcher.posted.isEmpty())

            collectorJob.cancel()
        }

    @Test
    fun backgroundAlertsRecordInInboxAndPostSystemNotification() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher)
            val preferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences().withNotificationChannel("logs_error", true),
                )
            val inboxStore = InMemoryNotificationInboxStore()
            val foregroundTracker = AppForegroundTracker().apply { setForeground(false) }
            val systemDispatcher = FakeSystemAlertDispatcher()
            val bus = InAppAlertBusImpl()
            val bannerEvents = mutableListOf<InAppAlertBannerEvent>()
            val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.collect { bannerEvents += it } }

            val router =
                UnifiedAlertRouter(
                    preferencesStore = preferencesStore,
                    inboxStore = inboxStore,
                    systemDispatcher = systemDispatcher,
                    foregroundTracker = foregroundTracker,
                    inAppAlertBus = bus,
                    channelSpecs = setOf(testChannelSpec()),
                    logger = RecordingLogger(),
                    dispatchers = dispatchers,
                )
            advanceUntilIdle()

            router.notify(sampleAlert("alert-bg"))
            advanceUntilIdle()

            assertEquals(1, inboxStore.observeUnreadCount().first())
            assertEquals(1, systemDispatcher.posted.size)
            assertTrue(bannerEvents.isEmpty(), "处于后台时不触发前台顶部横幅")

            collectorJob.cancel()
        }

    @Test
    fun disabledChannelDropsAlertCompletely() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher)
            val preferencesStore = InMemoryPreferencesStore(AppPreferences())
            val inboxStore = InMemoryNotificationInboxStore()
            val foregroundTracker = AppForegroundTracker().apply { setForeground(false) }
            val systemDispatcher = FakeSystemAlertDispatcher()
            val bus = InAppAlertBusImpl()

            val router =
                UnifiedAlertRouter(
                    preferencesStore = preferencesStore,
                    inboxStore = inboxStore,
                    systemDispatcher = systemDispatcher,
                    foregroundTracker = foregroundTracker,
                    inAppAlertBus = bus,
                    channelSpecs = setOf(testChannelSpec(defaultEnabled = false)),
                    logger = RecordingLogger(),
                    dispatchers = dispatchers,
                )
            advanceUntilIdle()

            router.notify(sampleAlert("ignored"))
            advanceUntilIdle()

            assertEquals(0, inboxStore.observeUnreadCount().first())
            assertTrue(systemDispatcher.posted.isEmpty())
        }

    @Test
    fun developerTestChannelBypassesChannelGatesAndReachesInbox() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher)
            val preferencesStore = InMemoryPreferencesStore(AppPreferences())
            val inboxStore = InMemoryNotificationInboxStore()
            val foregroundTracker = AppForegroundTracker().apply { setForeground(true) }
            val systemDispatcher = FakeSystemAlertDispatcher()
            val bus = InAppAlertBusImpl()
            val bannerEvents = mutableListOf<InAppAlertBannerEvent>()
            val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.collect { bannerEvents += it } }

            val router =
                UnifiedAlertRouter(
                    preferencesStore = preferencesStore,
                    inboxStore = inboxStore,
                    systemDispatcher = systemDispatcher,
                    foregroundTracker = foregroundTracker,
                    inAppAlertBus = bus,
                    channelSpecs = emptySet(),
                    logger = RecordingLogger(),
                    dispatchers = dispatchers,
                )
            advanceUntilIdle()

            router.notify(
                RealtimeAlert(
                    id = "dev-test-1",
                    channelId = CoreAlertChannels.DEV_TEST,
                    title = "开发者测试通知",
                    body = "验证收件箱与顶部横幅",
                    timestampEpochMillis = 999_999L,
                    importance = AlertImportance.High,
                ),
            )
            advanceUntilIdle()

            assertEquals(1, inboxStore.observeUnreadCount().first())
            assertEquals(1, bannerEvents.size)
            assertEquals("dev-test-1", bannerEvents.single().id)

            collectorJob.cancel()
        }
}

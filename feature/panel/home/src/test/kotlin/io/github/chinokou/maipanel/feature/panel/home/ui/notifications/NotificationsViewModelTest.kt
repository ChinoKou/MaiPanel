package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import io.github.chinokou.maipanel.core.navigation.settings.PanelLogs
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.UpdateNoticeRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 通知中心收件箱联动、未读状态与目标解析测试（docs/ARCHITECTURE.md §12）。 */
class NotificationsViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private var env: TestSessionEnvironment? = null

    @After
    fun tearDown() {
        env?.close()
    }

    @Test
    fun tracksInboxUnreadClearsOnOpenAndResolvesAppAndSystemTargets() =
        runBlocking {
            val environment = TestSessionEnvironment().also { env = it }
            environment.routeHandshake()
            val profile = environment.seedProfile(id = "p1")
            environment.controller.connect()
            environment.routeNews()
            environment.routeUpdateNotice()

            environment.notificationInboxStore.record(
                StoredNotificationEntry(
                    id = "n-log",
                    channelId = CoreAlertChannels.LOGS_ERROR,
                    title = "ERROR · core",
                    body = "ws closed",
                    timestampEpochMillis = 2_000L,
                    targetAppId = "logs",
                    targetProfileId = profile.id.value,
                ),
            )
            environment.notificationInboxStore.record(
                StoredNotificationEntry(
                    id = "n-crash",
                    channelId = CoreAlertChannels.SYSTEM_CRASH,
                    title = "Crash report",
                    body = "IllegalStateException",
                    severity = "High",
                    timestampEpochMillis = 3_000L,
                    targetRouteKey = SystemNotificationRoutes.PANEL_LOGS,
                ),
            )

            val logsModule =
                ModuleDescriptor(
                    id = "logs",
                    group = AreaGroup.Run,
                    title = 1,
                    shortTitle = 2,
                    icon = MaiIcons.Domain.logs,
                    keywords = 0,
                    entry = AppDestination("logs"),
                    storageDomainId = "logs",
                )

            val homeRepo = HomeRepository(sessionController = environment.controller)
            val viewModel =
                NotificationsViewModel(
                    repository = homeRepo,
                    noticeRepository = UpdateNoticeRepository(homeRepo, DefaultAppDispatchers),
                    inboxStore = environment.notificationInboxStore,
                    profileStore = environment.profileStore,
                    moduleDescriptors = setOf(logsModule),
                )

            await("收件箱两条通知同步完成") {
                viewModel.state.value.takeIf { it.unreadInboxCount == 2 && it.inboxEntries.size == 2 }
            }
            assertEquals(
                listOf("n-crash", "n-log"),
                viewModel.state.value.inboxEntries
                    .map { it.id },
            )

            // 点开系统崩溃条目时标记已读并跳转面板日志页
            assertEquals(PanelLogs, viewModel.resolveInboxDestination("n-crash"))
            await("崩溃通知标记已读") {
                viewModel.state.value.takeIf { it.unreadInboxCount == 1 }
            }

            // 同实例点开日志告警直达日志应用
            assertEquals(AppDestination("logs"), viewModel.resolveInboxDestination("n-log"))

            // 切换到另一台实例再点开旧实例告警时跳转到统一存储管理的对应域
            val p2 = environment.seedProfile(id = "p2", current = true)
            assertEquals(p2.id, environment.profileStore.currentProfile()?.id)
            assertEquals(
                LocalStorage(profileId = "p1", domainId = "logs"),
                viewModel.resolveInboxDestination("n-log"),
            )

            viewModel.clearReadInbox()
            await("清除已读条目完成") {
                viewModel.state.value.takeIf { it.inboxEntries.isEmpty() }
            }
            assertTrue(
                viewModel.state.value.inboxEntries
                    .isEmpty(),
            )
        }
}

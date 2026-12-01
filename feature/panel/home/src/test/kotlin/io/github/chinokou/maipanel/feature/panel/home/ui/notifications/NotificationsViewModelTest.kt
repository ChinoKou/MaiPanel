package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.home.StoredNotificationEntry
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

/** 通知中心收件箱联动、未读状态与目标动作解析测试（docs/ARCHITECTURE.md §12）。 */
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
                    id = "n-chat",
                    channelId = "chat_observe_subagent",
                    title = "子代理完成",
                    body = "检索已完成",
                    timestampEpochMillis = 2_000L,
                    targetAppId = "chat",
                    targetProfileId = profile.id.value,
                    targetArgs = mapOf("sessionId" to "s-1", "panel" to "subagent"),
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

            val homeRepo = HomeRepository(sessionController = environment.controller)
            val viewModel =
                NotificationsViewModel(
                    repository = homeRepo,
                    noticeRepository = UpdateNoticeRepository(homeRepo, DefaultAppDispatchers),
                    inboxStore = environment.notificationInboxStore,
                )

            await("收件箱两条通知同步完成") {
                viewModel.state.value.takeIf { it.unreadInboxCount == 2 && it.inboxEntries.size == 2 }
            }
            assertEquals(
                listOf("n-crash", "n-chat"),
                viewModel.state.value.inboxEntries
                    .map { it.id },
            )

            // 点开系统崩溃条目时标记已读并跳转面板日志页
            assertEquals(
                InboxNotificationAction.DirectDestination(PanelLogs),
                viewModel.resolveInboxAction("n-crash"),
            )
            await("崩溃通知标记已读") {
                viewModel.state.value.takeIf { it.unreadInboxCount == 1 }
            }

            // 点开应用通知完整保留来源实例与启动参数，交由外壳统一处理同实例直达或跨实例弹窗切换
            assertEquals(
                InboxNotificationAction.AppTarget(
                    ApplicationNotificationTarget(
                        appId = "chat",
                        profileId = "p1",
                        args = mapOf("sessionId" to "s-1", "panel" to "subagent"),
                    ),
                ),
                viewModel.resolveInboxAction("n-chat"),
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

    @Test
    fun signedOutModeLoadsLocalInboxSafelyWithoutActiveSession() =
        runBlocking {
            val environment = TestSessionEnvironment().also { env = it }
            environment.notificationInboxStore.record(
                StoredNotificationEntry(
                    id = "n-local-crash",
                    channelId = CoreAlertChannels.SYSTEM_CRASH,
                    title = "Crash report",
                    body = "Runtime crash",
                    severity = "High",
                    timestampEpochMillis = 4_000L,
                    targetRouteKey = SystemNotificationRoutes.PANEL_LOGS,
                ),
            )

            val homeRepo = HomeRepository(sessionController = environment.controller)
            val viewModel =
                NotificationsViewModel(
                    repository = homeRepo,
                    noticeRepository = UpdateNoticeRepository(homeRepo, DefaultAppDispatchers),
                    inboxStore = environment.notificationInboxStore,
                )

            await("未登录时本地收件箱仍正常加载且不崩溃") {
                viewModel.state.value.takeIf { it.unreadInboxCount == 1 && !it.isSignedIn }
            }
            assertEquals(
                "n-local-crash",
                viewModel.state.value.inboxEntries
                    .single()
                    .id,
            )
            viewModel.refresh()
            assertEquals(false, viewModel.state.value.isSignedIn)
        }
}

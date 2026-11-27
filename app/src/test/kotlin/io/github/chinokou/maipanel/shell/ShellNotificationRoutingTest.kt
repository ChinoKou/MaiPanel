package io.github.chinokou.maipanel.shell

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination
import io.github.chinokou.maipanel.core.navigation.apps.AppLaunchKeys
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeMaiBotServer
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 外壳跨实例通知弹窗、切换自动登录与就绪后直达目标页面的路由测试。 */
class ShellNotificationRoutingTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private val maintenanceScope: CoroutineScope = CoroutineScope(SupervisorJob() + DefaultAppDispatchers.default)
    private var env: TestSessionEnvironment? = null
    private var extraServer: FakeMaiBotServer? = null

    @After
    fun tearDown() {
        extraServer?.close()
        maintenanceScope.cancel()
        env?.close()
    }

    @Test
    fun sameProfileNotificationNavigatesImmediatelyWithArgs() =
        runBlocking {
            val environment = TestSessionEnvironment().also { env = it }
            environment.routeHandshake()
            val p1 = environment.seedProfile(id = "p1", current = true, accessToken = Secret.of("tok"))
            environment.controller.connect()
            val shell = createShellViewModel(environment)
            await("当前实例就绪") { shell.signedInProfile.value?.takeIf { it.id == p1.id } }

            val target =
                ApplicationNotificationTarget(
                    appId = "chat",
                    profileId = p1.id.value,
                    args = mapOf(AppLaunchKeys.SESSION_ID to "s-1"),
                )
            shell.handleNotificationTarget(target)

            val nav = await("同实例即时跳转") { shell.immediateAppNavigation.value }
            assertEquals(AppDestination("chat", mapOf(AppLaunchKeys.SESSION_ID to "s-1")), nav)
            assertNull(shell.notificationSwitchPrompt.value)
        }

    @Test
    fun crossProfileNotificationPromptsAndAutoLogsInThenConsumesTarget() =
        runBlocking {
            val environment = TestSessionEnvironment().also { env = it }
            environment.routeHandshake()
            val p1 = environment.seedProfile(id = "p1", current = true, accessToken = Secret.of("tok"))
            val p2 = environment.seedProfile(id = "p2", current = false, accessToken = Secret.of("tok"))
            environment.controller.connect()
            val shell = createShellViewModel(environment)
            await("实例 p1 已登录") { shell.signedInProfile.value?.takeIf { it.id == p1.id } }

            val target =
                ApplicationNotificationTarget(
                    appId = "chat",
                    profileId = p2.id.value,
                    args = mapOf(AppLaunchKeys.SESSION_ID to "group-99", AppLaunchKeys.PANEL to "subagent"),
                )
            shell.handleNotificationTarget(target)

            val prompt = await("弹出跨实例确认对话框") { shell.notificationSwitchPrompt.value }
            assertFalse(prompt.profileMissing)
            assertEquals("实例 p2", prompt.targetProfileName)
            assertEquals("实例 p1", prompt.currentProfileName)
            assertNull(shell.immediateAppNavigation.value)

            // 用户确认「切换并打开」
            shell.confirmSwitchToNotificationTarget(prompt.target)
            assertNull(shell.notificationSwitchPrompt.value)
            assertEquals(target, shell.pendingPostSwitchTarget.value)

            await("自动切换并登录实例 p2 完成") {
                shell.signedInProfile.value?.takeIf { it.id == p2.id }
            }
            val consumed = shell.consumePendingPostSwitchTarget(p2.id.value)
            assertEquals(
                AppDestination(
                    appId = "chat",
                    args = mapOf(AppLaunchKeys.SESSION_ID to "group-99", AppLaunchKeys.PANEL to "subagent"),
                ),
                consumed,
            )
            assertNull(shell.pendingPostSwitchTarget.value)
        }

    @Test
    fun crossProfileWithoutSavedTokenStaysPendingUntilManualLoginAndClearsOnOtherSwitch() =
        runBlocking {
            val environment = TestSessionEnvironment().also { env = it }
            environment.routeHandshake()
            val server2 = FakeMaiBotServer().apply { start() }.also { extraServer = it }
            environment.routeHealth(server2)
            environment.routeVersion(server2)
            environment.routeAuthCheck(server2, Fixtures.read("auth", "auth-check-anonymous"))
            environment.routeSetupStatus(server2)

            val p1 = environment.seedProfile(id = "p1", current = true, accessToken = Secret.of("tok"))
            val p2 = environment.seedProfile(id = "p2", target = server2, current = false, accessToken = null)
            val p3 = environment.seedProfile(id = "p3", current = false, accessToken = Secret.of("tok"))
            environment.controller.connect()
            val shell = createShellViewModel(environment)
            await("实例 p1 已登录") { shell.signedInProfile.value?.takeIf { it.id == p1.id } }

            val target = ApplicationNotificationTarget(appId = "chat", profileId = p2.id.value)
            shell.handleNotificationTarget(target)
            val prompt = await("弹出跨实例确认对话框") { shell.notificationSwitchPrompt.value }

            shell.confirmSwitchToNotificationTarget(prompt.target)
            await("未存令牌进入 NeedsLogin") {
                if (shell.sessionState.value is SessionState.NeedsLogin && shell.currentProfile.value?.id == p2.id) Unit else null
            }
            assertEquals(target, shell.pendingPostSwitchTarget.value)
            assertEquals("实例 p2", await("显示待跳转实例名") { shell.pendingSwitchTargetProfileName.value })

            // 若用户中途主动切到第三台实例，待跳转目标被自动清理
            shell.selectProfile(ProfileId(p3.id.value))
            await("已切到第三台实例或开始清理待跳转目标") {
                if (shell.pendingPostSwitchTarget.value == null) Unit else null
            }
        }

    @Test
    fun missingProfileShowsRemovedPrompt() =
        runBlocking {
            val environment = TestSessionEnvironment().also { env = it }
            environment.routeHandshake()
            environment.seedProfile(id = "p1", current = true, accessToken = Secret.of("tok"))
            environment.controller.connect()
            val shell = createShellViewModel(environment)
            await("实例 p1 已登录") { shell.signedInProfile.value }

            shell.handleNotificationTarget(ApplicationNotificationTarget(appId = "chat", profileId = "deleted-id"))
            val prompt = await("弹出实例已移除提示") { shell.notificationSwitchPrompt.value }
            assertNotNull(prompt)
            assertTrue(prompt.profileMissing)
            shell.dismissNotificationPrompt()
            assertNull(shell.notificationSwitchPrompt.value)
        }

    private fun createShellViewModel(environment: TestSessionEnvironment): ShellViewModel {
        val chatModule =
            ModuleDescriptor(
                id = "chat",
                group = AreaGroup.Interact,
                title = 1,
                shortTitle = 1,
                icon = MaiIconRef("chat"),
                keywords = 0,
                entry = AppDestination("chat"),
                defaultOrder = 2,
                defaultNavPinned = true,
                storageDomainId = "app_chat",
            )
        return ShellViewModel(
            sessionController = environment.controller,
            profileStore = environment.profileStore,
            preferencesStore = environment.preferencesStore,
            installers = emptySet(),
            moduleDescriptors = setOf(chatModule),
            logger = RecordingLogger(),
            dispatchers = DefaultAppDispatchers,
            connectionMaintenance =
                ConnectionMaintenanceController(
                    sessionController = environment.controller,
                    profileStore = environment.profileStore,
                    scope = maintenanceScope,
                    logger = RecordingLogger(),
                ),
        )
    }
}

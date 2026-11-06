package io.github.chinokou.maipanel.shell

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 导航状态的保存与实例切换（docs/ARCHITECTURE.md §10.3 第 5 条、§3.7 第 1 条）。
 *
 * `SaveableStateHolder` 在 `Ready`、`NeedsLogin` 与锁定之间保持不变：进入连接流程再回到 `Ready`
 * 时恢复原位置；同一实例在进程重建后恢复；切换实例时回到起始顶层。
 */
@RunWith(AndroidJUnit4::class)
class NavigationRestoreTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val appViewModel: AppViewModel = AppViewModel()

    private val installer = probeInstaller()

    private var page: ShellContent by mutableStateOf(ShellContent.MainShell)

    private var profileId: String by mutableStateOf("profile-1")

    private var sessionId: String by mutableStateOf("session-1")

    @Test
    fun returningFromConnectionGateRestoresPosition() {
        composeRule.setContent { Harness() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("home-page").assertExists()

        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertExists()

        composeRule.runOnIdle { page = ShellContent.ConnectionGate }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("gate-page").assertExists()

        composeRule.runOnIdle { page = ShellContent.MainShell }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertExists()
    }

    @Test
    fun processRecreationKeepsPositionWhenSessionChanges() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { Harness() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertExists()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.runOnIdle { sessionId = "session-2" }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("child-page").assertExists()
    }

    @Test
    fun switchingProfileReturnsToStartTopLevel() {
        composeRule.setContent { Harness() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertExists()

        composeRule.runOnIdle { profileId = "profile-2" }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("home-page").assertExists()
        composeRule.onNodeWithText("child-page").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun processRecreationKeepsTheAllAppsPage() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { Harness() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("全部应用").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("catalog-page").assertExists()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("catalog-page").assertExists()
    }

    @Test
    fun processRecreationKeepsTheWidgetPanelOverlay() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { Harness() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("编辑小组件").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("cards-page").assertExists()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("cards-page").assertExists()
    }

    @Composable
    private fun Harness() {
        CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
            MaiTheme(dynamicColor = false) {
                ShellLayout(
                    overlay = ShellOverlay.None,
                    availability = LockAvailability.Available,
                    startupFailed = false,
                    onRetryStartup = {},
                    onDisableLock = {},
                ) {
                    ShellContentHost(
                        page = page,
                        profile = if (page == ShellContent.MainShell) testProfile(profileId) else null,
                        mainContent = { profile ->
                            MainShell(
                                profile = profile,
                                sessionId = sessionId,
                                installers = setOf(installer),
                                modules = testModules,
                                navModules = testNavModules,
                                unverified = false,
                                appViewModel = appViewModel,
                                dispatchers = DefaultAppDispatchers,
                            )
                        },
                        connectionContent = { Text(text = "gate-page") },
                    )
                }
            }
        }
    }
}

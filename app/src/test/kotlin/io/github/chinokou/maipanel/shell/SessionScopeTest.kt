package io.github.chinokou.maipanel.shell

import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.FakeUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.lifecycle.viewmodel.ViewModelStoreOwner as viewModelStoreOwnerOf

/**
 * 会话作用域与 Activity 重建（docs/ARCHITECTURE.md §10.3 第 5 条）。
 *
 * 条目级 ViewModel 的存储由 Activity 级的 [AppViewModel] 按会话 id 持有：同一会话在 Activity
 * 重建后取回同一个 ViewModel；会话 id 改变时旧存储被清除；锁定只改变可见性与语义，不改变组合树，
 * 因此不清除 ViewModel。
 */
@RunWith(AndroidJUnit4::class)
class SessionScopeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val observed: MutableList<ProbeViewModel> = mutableListOf()

    private val installer = probeInstaller(observed = observed)

    private var sessionId: String by mutableStateOf("session-1")

    private var overlay: ShellOverlay by mutableStateOf(ShellOverlay.None)

    private val appViewModel: AppViewModel = AppViewModel()

    @Test
    fun storeForKeepsSameKeyAndClearsPreviousOnChange() {
        val viewModel: AppViewModel = AppViewModel()
        val firstStore = viewModel.storeFor("session-1")
        // 显式工厂：测试里的 ViewModelStore 没有 SavedStateRegistryOwner 的创建附加参数。
        val probe: ProbeViewModel =
            ViewModelProvider(
                viewModelStoreOwnerOf(firstStore),
                ViewModelProvider.NewInstanceFactory(),
            )[ProbeViewModel::class.java]
        assertSame(firstStore, viewModel.storeFor("session-1"))

        val secondStore = viewModel.storeFor("session-2")
        assertNotSame(firstStore, secondStore)
        assertTrue("会话改变后旧存储的 ViewModel 应被清除", probe.cleared)
    }

    @Test
    fun sameSessionKeepsSameViewModelAcrossActivityRecreation() {
        val restorationTester = StateRestorationTester(composeRule)
        val lifecycleOwner = TestLifecycleOwner(initialState = Lifecycle.State.RESUMED)
        restorationTester.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) { ShellHost() }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("home-page").assertExists()

        // Activity 重建：旧组合在 DESTROYED 生命周期下离场，条目 ViewModel 的清理被跳过。
        composeRule.runOnUiThread { lifecycleOwner.currentState = Lifecycle.State.DESTROYED }
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        assertEquals(1, observed.distinct().size)
        assertFalse("Activity 重建不应清除条目级 ViewModel", observed.first().cleared)
    }

    @Test
    fun sessionChangeClearsEntryViewModels() {
        composeRule.setContent { ShellHost() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("home-page").assertExists()

        composeRule.runOnIdle { sessionId = "session-2" }
        composeRule.waitForIdle()

        assertEquals(2, observed.distinct().size)
        assertTrue("会话改变后旧会话的 ViewModel 应被清除", observed.first().cleared)
    }

    @Test
    fun lockingKeepsEntryViewModels() {
        composeRule.setContent { ShellHost() }
        composeRule.waitForIdle()

        composeRule.runOnIdle { overlay = ShellOverlay.Locked }
        composeRule.waitForIdle()

        assertEquals(1, observed.distinct().size)
        assertFalse("锁定期间不应清除条目级 ViewModel", observed.first().cleared)
    }

    @Test
    fun navigationForwardKeepsViewModel() {
        composeRule.setContent { ShellHost() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("前进").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("child-page").assertExists()

        assertEquals(1, observed.distinct().size)
    }

    @Composable
    private fun ShellHost() {
        CompositionLocalProvider(LocalUnlockGate provides FakeUnlockGate(result = true)) {
            MaiTheme(dynamicColor = false) {
                ShellLayout(
                    overlay = overlay,
                    availability = LockAvailability.Available,
                    startupFailed = false,
                    onRetryStartup = {},
                    onDisableLock = {},
                ) {
                    ShellContentHost(
                        page = ShellContent.MainShell,
                        profile = testProfile(),
                        mainContent = { profile ->
                            MainShell(
                                profile = profile,
                                sessionId = sessionId,
                                installers = setOf(installer),
                                modules = emptyList(),
                                navModules = emptyList(),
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

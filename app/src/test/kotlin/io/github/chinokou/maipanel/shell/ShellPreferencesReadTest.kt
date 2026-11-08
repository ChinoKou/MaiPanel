package io.github.chinokou.maipanel.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.common.lock.LockState
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.theme.MaiStartupTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.testing.FakeLockAvailabilityProbe
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * 设置读取的冷启动状态（docs/ARCHITECTURE.md §10.1、§11.4 第 8 条）。
 *
 * 读取完成前只有 `Loading`，外壳显示 `MaiStartupTheme` 的中性启动外观；读取成功后进入 `Ready` 并携带
 * 保存的风格，第一帧业务内容使用对应主题；读取失败进入 `Failed`，重试成功后回到 `Ready`，应用锁
 * 门禁的状态不因读取失败而被解除。
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher 与 TestScope 是协程库的实验 API。
@RunWith(AndroidJUnit4::class)
class ShellPreferencesReadTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun preferencesStayLoadingUntilTheStoreResponds() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val store = InMemoryPreferencesStore(initial = AppPreferences(themeStyle = ThemeStyle.Original), holdRead = true)
                val viewModel = newViewModel(environment, store)

                assertEquals("读取完成前只有中性启动状态", PreferencesReadState.Loading, viewModel.preferencesState.value)

                store.allowRead()

                val ready: PreferencesReadState.Ready = awaitReady(viewModel)
                assertEquals("读取完成后携带保存的风格", ThemeStyle.Original, ready.preferences.themeStyle)
            } finally {
                environment.close()
            }
        }

    @Test
    fun failedReadKeepsStartupAndRetryRecovers() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val store = InMemoryPreferencesStore(initial = AppPreferences(), holdRead = true)
                store.setReadFailure(IOException("设置文件无法读取"))
                val viewModel = newViewModel(environment, store)
                store.allowRead()

                withTimeout(5_000L) {
                    viewModel.preferencesState.first { state -> state is PreferencesReadState.Failed }
                }
                assertNotEquals("读取失败不解除应用锁门禁", LockState.Unlocked, viewModel.lockState.value)

                store.setReadFailure(null)
                viewModel.retryPreferences()

                val ready: PreferencesReadState.Ready = awaitReady(viewModel)
                assertEquals("重试成功后按缺省风格进入主界面", ThemeStyle.Millennium, ready.preferences.themeStyle)
            } finally {
                environment.close()
            }
        }

    @Test
    fun bothStylesAreReadyOnTheFirstRead() =
        runTest {
            val environment = TestSessionEnvironment(this)
            try {
                val original = InMemoryPreferencesStore(initial = AppPreferences(themeStyle = ThemeStyle.Original))
                val originalViewModel = newViewModel(environment, original)
                assertEquals(ThemeStyle.Original, awaitReady(originalViewModel).preferences.themeStyle)

                val millennium = InMemoryPreferencesStore(initial = AppPreferences(themeStyle = ThemeStyle.Millennium))
                val millenniumViewModel = newViewModel(environment, millennium)
                assertEquals(ThemeStyle.Millennium, awaitReady(millenniumViewModel).preferences.themeStyle)
            } finally {
                environment.close()
            }
        }

    @Test
    fun startupAppearanceIsNeutralAndBusinessContentUsesTheStoredStyle() {
        var startupBackground: Color = Color.Unspecified
        var originalBackground: Color = Color.Unspecified
        var millenniumBackground: Color = Color.Unspecified
        composeRule.setContent {
            Column {
                CapturedStartupColor { color -> startupBackground = color }
                CapturedStyleColor(style = MaiThemeStyle.Original) { color -> originalBackground = color }
                CapturedStyleColor(style = MaiThemeStyle.Millennium) { color -> millenniumBackground = color }
            }
        }
        composeRule.waitForIdle()

        assertEquals("启动外观是中性灰", Color(0xFFF2F2F2), startupBackground)
        assertNotEquals("原版第一帧不使用启动外观的颜色", startupBackground, originalBackground)
        assertNotEquals("千禧第一帧不使用启动外观的颜色", startupBackground, millenniumBackground)
        assertNotEquals("两套风格的第一帧颜色不同", originalBackground, millenniumBackground)
        assertTrue(originalBackground != Color.Unspecified)
    }

    @Composable
    private fun CapturedStartupColor(onColor: (Color) -> Unit) {
        MaiStartupTheme(darkTheme = false) {
            onColor(LocalMaiThemeTokens.current.color.background)
        }
    }

    @Composable
    private fun CapturedStyleColor(
        style: MaiThemeStyle,
        onColor: (Color) -> Unit,
    ) {
        MaiTheme(style = style, darkTheme = false, dynamicColor = false) {
            onColor(LocalMaiThemeTokens.current.color.background)
        }
    }

    private fun awaitReady(viewModel: ShellViewModel): PreferencesReadState.Ready =
        runBlocking {
            withTimeout(5_000L) {
                viewModel.preferencesState.first { state -> state is PreferencesReadState.Ready }
            } as PreferencesReadState.Ready
        }

    private fun TestScope.newViewModel(
        environment: TestSessionEnvironment,
        store: InMemoryPreferencesStore,
    ): ShellViewModel {
        val lockState = AppLockState(clock = FakeMonotonicClock())
        val probe = FakeLockAvailabilityProbe(initial = LockAvailability.Available)
        val observer =
            AppLockObserver(
                preferencesStore = store,
                appLockState = lockState,
                lockAvailabilityProbe = probe,
                logger = RecordingLogger(),
            )
        return ShellViewModel(
            sessionController = environment.controller,
            profileStore = environment.profileStore,
            preferencesStore = store,
            appLockState = lockState,
            appLockObserver = observer,
            lockAvailabilityProbe = probe,
            installers = emptySet(),
            moduleDescriptors = emptySet(),
            logger = RecordingLogger(),
            dispatchers = DefaultAppDispatchers,
            connectionMaintenance =
                ConnectionMaintenanceController(
                    sessionController = environment.controller,
                    profileStore = environment.profileStore,
                    scope = this,
                    logger = environment.logger,
                ),
        )
    }
}

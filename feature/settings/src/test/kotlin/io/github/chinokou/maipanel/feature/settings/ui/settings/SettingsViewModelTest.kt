package io.github.chinokou.maipanel.feature.settings.ui.settings

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.testing.FakeLocaleController
import io.github.chinokou.maipanel.core.testing.FakeLockAvailabilityProbe
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.fixedAppVersion
import io.github.chinokou.maipanel.feature.settings.SettingsTestData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 设置与关于的 ViewModel（docs/ARCHITECTURE.md §11.1）。 */
@OptIn(ExperimentalCoroutinesApi::class) // runTest 是协程库的实验 API。
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun readsPreferencesAndEnvironment() =
        runTest {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(
                    initial =
                        AppPreferences(
                            themeMode = ThemeMode.Dark,
                            themeStyle = ThemeStyle.Millennium,
                            dynamicColor = false,
                            appLockEnabled = true,
                            appLockTimeout = AppLockTimeouts.thirtySeconds,
                        ),
                )
            val viewModel: SettingsViewModel =
                newViewModel(
                    store = store,
                    localeController = FakeLocaleController(initial = listOf("zh-CN")),
                    probe = FakeLockAvailabilityProbe(LockAvailability.DeviceCredentialOnly),
                )

            val state: SettingsUiState = viewModel.state.value
            assertEquals(ThemeMode.Dark, state.themeMode)
            assertEquals(ThemeStyle.Millennium, state.themeStyle)
            assertEquals(false, state.dynamicColor)
            assertEquals(true, state.appLockEnabled)
            assertEquals(AppLockTimeouts.thirtySeconds, state.appLockTimeout)
            assertEquals(LockAvailability.DeviceCredentialOnly, state.lockAvailability)
            assertEquals(listOf("zh-CN"), state.localeTags)
            assertEquals("sample（0）", state.versionText)
            assertEquals(coreRangeText(), state.coreRangeText)
        }

    @Test
    fun themeModeIsWrittenToStore() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setThemeMode(ThemeMode.Dark)

            assertEquals(ThemeMode.Dark, viewModel.state.value.themeMode)
            assertEquals(ThemeMode.Dark, store.preferences.first().themeMode)
        }

    @Test
    fun themeStyleIsWrittenToStore() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setThemeStyle(ThemeStyle.Millennium)

            assertEquals(ThemeStyle.Millennium, viewModel.state.value.themeStyle)
            assertEquals(ThemeStyle.Millennium, store.preferences.first().themeStyle)
        }

    @Test
    fun dynamicColorIsWrittenToStore() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setDynamicColor(enabled = false)

            assertEquals(false, viewModel.state.value.dynamicColor)
            assertEquals(false, store.preferences.first().dynamicColor)
        }

    @Test
    fun appLockTimeoutIsWrittenToStore() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setAppLockTimeout(AppLockTimeouts.fiveMinutes)

            assertEquals(AppLockTimeouts.fiveMinutes, viewModel.state.value.appLockTimeout)
            assertEquals(AppLockTimeouts.fiveMinutes, store.preferences.first().appLockTimeout)
        }

    @Test
    fun unknownAppLockTimeoutIsRejected() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            assertFailsWith<IllegalArgumentException> {
                viewModel.setAppLockTimeout(Duration.ofSeconds(7))
            }
            assertEquals(AppLockTimeouts.default, store.preferences.first().appLockTimeout)
        }

    @Test
    fun enableAndDisableLockWriteStore() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.enableLock()
            assertEquals(true, viewModel.state.value.appLockEnabled)
            assertEquals(true, store.preferences.first().appLockEnabled)

            viewModel.disableLock()
            assertEquals(false, viewModel.state.value.appLockEnabled)
            assertEquals(false, store.preferences.first().appLockEnabled)
        }

    @Test
    fun noCredentialKeepsLockDisabled() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel =
                newViewModel(
                    store = store,
                    probe = FakeLockAvailabilityProbe(LockAvailability.NoCredential),
                )
            assertEquals(LockAvailability.NoCredential, viewModel.state.value.lockAvailability)

            viewModel.enableLock()

            assertEquals(false, viewModel.state.value.appLockEnabled, "没有可用凭据时开关不改变")
            assertEquals(false, store.preferences.first().appLockEnabled)
        }

    @Test
    fun unknownAvailabilityCanEnableLock() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel =
                newViewModel(
                    store = store,
                    probe = FakeLockAvailabilityProbe(LockAvailability.Unknown),
                )

            viewModel.enableLock()

            assertEquals(true, viewModel.state.value.appLockEnabled, "Unknown 时开关可用")
            assertEquals(true, store.preferences.first().appLockEnabled)
        }

    @Test
    fun languageIsAppliedWithoutStoreWrite() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val localeController: FakeLocaleController = FakeLocaleController()
            val viewModel: SettingsViewModel =
                newViewModel(store = store, localeController = localeController)

            viewModel.setLanguage(tags = listOf("en-US"))

            assertEquals(listOf(listOf("en-US")), localeController.applied)
            assertEquals(listOf("en-US"), viewModel.state.value.localeTags)
            assertEquals(listOf("en-US"), localeController.current())
            assertEquals(
                AppPreferences(),
                store.preferences.first(),
                "界面语言由系统保存，不写入应用设置",
            )
        }

    @Test
    fun versionTextCombinesNameAndCode() =
        runTest {
            val viewModel: SettingsViewModel = newViewModel(version = fixedAppVersion(name = "x", code = 3L))

            assertEquals("x（3）", viewModel.state.value.versionText)
        }

    @Test
    fun coreRangeTextReadsCompatibilityConstantsWithLiteralSeparator() =
        runTest {
            val viewModel: SettingsViewModel = newViewModel()

            // R9 不允许写实际的 Core 版本号；期望值用常量文本加字面分隔符，分隔符或顺序改错时断言失败。
            assertEquals(
                CoreCompatibility.MIN_SUPPORTED.toString() + " - " + CoreCompatibility.MAX_SUPPORTED.toString(),
                viewModel.state.value.coreRangeText,
            )
        }

    @Test
    fun lockAvailabilityRefreshesFromProbe() =
        runTest {
            val probe: FakeLockAvailabilityProbe = FakeLockAvailabilityProbe(LockAvailability.Available)
            val viewModel: SettingsViewModel = newViewModel(probe = probe)
            assertEquals(LockAvailability.Available, viewModel.state.value.lockAvailability)

            probe.current = LockAvailability.NoCredential
            viewModel.refreshLockAvailability()
            assertEquals(LockAvailability.NoCredential, viewModel.state.value.lockAvailability, "回到前台后重新探测")

            viewModel.enableLock()
            assertEquals(false, viewModel.state.value.appLockEnabled, "刷新后的可用性参与开关守卫")
        }

    @Test
    fun realtimeAndLogsSettingsArePersistedAndValidated() =
        runTest {
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setRealtimeBackgroundKeepAlive(true)
            viewModel.setLogsKeepReceivingOutsidePage(false)
            viewModel.setLogsErrorNotificationEnabled(true)
            viewModel.setLogsRetentionDays(14)
            viewModel.setLogsRetentionMaxCount(10_000)
            viewModel.setLogsReplayCount(500)

            val state: SettingsUiState = viewModel.state.value
            assertTrue(state.realtimeBackgroundKeepAlive)
            assertEquals(false, state.logsKeepReceivingOutsidePage)
            assertTrue(state.logsErrorNotificationEnabled)
            assertEquals(14, state.logsRetentionDays)
            assertEquals(10_000, state.logsRetentionMaxCount)
            assertEquals(500, state.logsReplayCount)

            val saved: AppPreferences = store.preferences.first()
            assertTrue(saved.realtimeBackgroundKeepAlive)
            assertEquals(false, saved.logsKeepReceivingOutsidePage)
            assertTrue(saved.logsErrorNotificationEnabled)
            assertEquals(14, saved.logsRetentionDays)
            assertEquals(10_000, saved.logsRetentionMaxCount)
            assertEquals(500, saved.logsReplayCount)

            assertFailsWith<IllegalArgumentException> { viewModel.setLogsReplayCount(0) }
            assertFailsWith<IllegalArgumentException> { viewModel.setLogsRetentionDays(99) }
            assertFailsWith<IllegalArgumentException> { viewModel.setLogsRetentionMaxCount(99) }
        }

    private fun newViewModel(
        store: InMemoryPreferencesStore = InMemoryPreferencesStore(),
        localeController: FakeLocaleController = FakeLocaleController(),
        probe: FakeLockAvailabilityProbe = FakeLockAvailabilityProbe(),
        version: AppVersion = SettingsTestData.version,
    ): SettingsViewModel =
        SettingsViewModel(
            preferencesStore = store,
            localeController = localeController,
            lockAvailabilityProbe = probe,
            appVersion = version,
        )
}

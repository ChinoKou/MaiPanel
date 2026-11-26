package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeLocaleController
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.InMemoryStorageDomainHandler
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.fixedAppVersion
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import io.github.chinokou.maipanel.core.ui.platform.BackgroundSubscriptionUiSpec
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.SettingsTestData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 设置、通知展示控制与存储摘要的 ViewModel 测试（docs/ARCHITECTURE.md §11.1）。 */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun readsPreferencesAndEnvironment() =
        runTest {
            val store =
                InMemoryPreferencesStore(
                    initial =
                        AppPreferences(
                            themeMode = ThemeMode.Dark,
                            themeStyle = ThemeStyle.Millennium,
                            dynamicColor = false,
                        ),
                )
            val viewModel: SettingsViewModel =
                newViewModel(
                    store = store,
                    localeController = FakeLocaleController(initial = listOf("zh-CN")),
                )

            val state: SettingsUiState = viewModel.state.value
            assertEquals(ThemeMode.Dark, state.themeMode)
            assertEquals(ThemeStyle.Millennium, state.themeStyle)
            assertEquals(false, state.dynamicColor)
            assertEquals(listOf("zh-CN"), state.localeTags)
            assertEquals("sample（0）", state.versionText)
            assertEquals(coreRangeText(), state.coreRangeText)
        }

    @Test
    fun themeModeIsWrittenToStore() =
        runTest {
            val store = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setThemeMode(ThemeMode.Dark)

            assertEquals(ThemeMode.Dark, viewModel.state.value.themeMode)
            assertEquals(ThemeMode.Dark, store.preferences.first().themeMode)
        }

    @Test
    fun themeStyleIsWrittenToStore() =
        runTest {
            val store = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setThemeStyle(ThemeStyle.Millennium)

            assertEquals(ThemeStyle.Millennium, viewModel.state.value.themeStyle)
            assertEquals(ThemeStyle.Millennium, store.preferences.first().themeStyle)
        }

    @Test
    fun dynamicColorIsWrittenToStore() =
        runTest {
            val store = InMemoryPreferencesStore()
            val viewModel: SettingsViewModel = newViewModel(store = store)

            viewModel.setDynamicColor(enabled = false)

            assertEquals(false, viewModel.state.value.dynamicColor)
            assertEquals(false, store.preferences.first().dynamicColor)
        }

    @Test
    fun languageIsAppliedWithoutStoreWrite() =
        runTest {
            val store = InMemoryPreferencesStore()
            val localeController = FakeLocaleController()
            val viewModel: SettingsViewModel = newViewModel(store = store, localeController = localeController)

            viewModel.setLanguage(tags = listOf("en-US"))

            assertEquals(listOf(listOf("en-US")), localeController.applied)
            assertEquals(listOf("en-US"), viewModel.state.value.localeTags)
            assertEquals(listOf("en-US"), localeController.current())
            assertEquals(AppPreferences(), store.preferences.first(), "界面语言由系统保存，不写入应用设置")
        }

    @Test
    fun versionAndCoreRangeTextFormatCleanly() =
        runTest {
            val viewModel: SettingsViewModel = newViewModel(version = fixedAppVersion(name = "x", code = 3L))

            assertEquals("x（3）", viewModel.state.value.versionText)
            assertEquals(
                CoreCompatibility.MIN_SUPPORTED.toString() + " - " + CoreCompatibility.MAX_SUPPORTED.toString(),
                viewModel.state.value.coreRangeText,
            )
        }

    @Test
    fun notificationPresentationAndDynamicChannelsArePersisted() =
        runTest {
            val store = InMemoryPreferencesStore()
            val specs =
                setOf(
                    NotificationChannelUiSpec(
                        channelId = "system_crash",
                        titleRes = R.string.panel_logs_title,
                        descriptionRes = R.string.panel_logs_summary,
                        icon = MaiIcons.BotSettings.debug,
                        defaultEnabled = true,
                        order = 10,
                    ),
                    NotificationChannelUiSpec(
                        channelId = "custom_module",
                        titleRes = R.string.notifications_title,
                        descriptionRes = R.string.system_notifications,
                        icon = MaiIcons.Action.notifications,
                        defaultEnabled = false,
                        order = 20,
                    ),
                    NotificationChannelUiSpec(
                        channelId = "hidden_internal",
                        titleRes = R.string.storage_title,
                        descriptionRes = R.string.storage_summary,
                        icon = MaiIcons.BotSettings.files,
                        showInSettings = false,
                    ),
                )
            val viewModel: SettingsViewModel = newViewModel(store = store, channelSpecs = specs)

            val initial = viewModel.state.value
            assertTrue(initial.inAppNotificationBannerEnabled)
            assertEquals(listOf("system_crash", "custom_module"), initial.notificationChannels.map { it.channelId })
            assertTrue(initial.notificationChannels.first { it.channelId == "system_crash" }.enabled)
            assertFalse(initial.notificationChannels.first { it.channelId == "custom_module" }.enabled)

            viewModel.setRealtimeBackgroundKeepAlive(true)
            viewModel.setInAppNotificationBannerEnabled(false)
            viewModel.setNotificationChannelEnabled("custom_module", true)

            val updated = viewModel.state.value
            assertTrue(updated.realtimeBackgroundKeepAlive)
            assertFalse(updated.inAppNotificationBannerEnabled)
            assertTrue(updated.notificationChannels.first { it.channelId == "custom_module" }.enabled)

            val saved = store.preferences.first()
            assertTrue(saved.realtimeBackgroundKeepAlive)
            assertFalse(saved.inAppNotificationBannerEnabled)
            assertTrue(saved.isNotificationChannelEnabled("custom_module", defaultEnabled = false))
        }

    @Test
    fun dynamicBackgroundSubscriptionsAreSortedPersistedAndSafeWhenEmpty() =
        runTest {
            val store = InMemoryPreferencesStore()
            val emptyViewModel: SettingsViewModel = newViewModel(store = store, subscriptionSpecs = emptySet())
            assertTrue(
                emptyViewModel.state.value.backgroundSubscriptions
                    .isEmpty(),
            )

            val specs =
                setOf(
                    BackgroundSubscriptionUiSpec(
                        subscriptionId = "z_chat",
                        titleRes = R.string.notifications_title,
                        descriptionRes = R.string.system_notifications,
                        icon = MaiIcons.Action.notifications,
                        defaultEnabled = false,
                        order = 20,
                    ),
                    BackgroundSubscriptionUiSpec(
                        subscriptionId = "app_logs",
                        titleRes = R.string.panel_logs_title,
                        descriptionRes = R.string.panel_logs_summary,
                        icon = MaiIcons.Domain.logs,
                        defaultEnabled = false,
                        order = 10,
                    ),
                )
            val viewModel: SettingsViewModel = newViewModel(store = store, subscriptionSpecs = specs)
            assertEquals(
                listOf("app_logs", "z_chat"),
                viewModel.state.value.backgroundSubscriptions
                    .map { it.subscriptionId },
            )
            assertEquals(0, viewModel.state.value.enabledBackgroundSubscriptionCount)

            viewModel.setBackgroundSubscriptionEnabled("app_logs", true)
            assertEquals(1, viewModel.state.value.enabledBackgroundSubscriptionCount)
            assertTrue(
                viewModel.state.value.backgroundSubscriptions
                    .first { it.subscriptionId == "app_logs" }
                    .enabled,
            )
            assertTrue(store.preferences.first().isBackgroundSubscriptionEnabled("app_logs"))
        }

    @Test
    fun storageSummaryCountsRegisteredDomainsAndReportsDatabaseSize() =
        runTest {
            val profileStore = InMemoryProfileStore()
            profileStore.upsert(
                BackendProfile(
                    id = ProfileId("bot-1"),
                    displayName = "MaiBot-1",
                    endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = true,
                ),
            )
            val handler = InMemoryStorageDomainHandler(domainId = "sample", scope = StorageScopeKind.Device)
            handler.seed(profileId = null, summary = "hello")

            val viewModel =
                newViewModel(
                    profileStore = profileStore,
                    storageHandlers = setOf(handler),
                    databaseSizeBytes = 12_288L,
                )

            assertEquals(1, viewModel.state.value.storageDomainCount)
            assertEquals(12_288L, viewModel.state.value.storageTotalBytes)
        }

    private fun newViewModel(
        store: InMemoryPreferencesStore = InMemoryPreferencesStore(),
        localeController: FakeLocaleController = FakeLocaleController(),
        version: AppVersion = SettingsTestData.version,
        channelSpecs: Set<NotificationChannelUiSpec> = emptySet(),
        subscriptionSpecs: Set<BackgroundSubscriptionUiSpec> = emptySet(),
        profileStore: InMemoryProfileStore = InMemoryProfileStore(),
        storageHandlers: Set<InMemoryStorageDomainHandler> = emptySet(),
        databaseSizeBytes: Long = 0L,
    ): SettingsViewModel =
        SettingsViewModel(
            preferencesStore = store,
            localeController = localeController,
            appVersion = version,
            notificationChannelSpecs = channelSpecs,
            backgroundSubscriptionSpecs = subscriptionSpecs,
            storageDomainRegistry =
                StorageDomainRegistry(
                    databaseSizeProvider = { databaseSizeBytes },
                    vacuumAction = {},
                    handlers = storageHandlers,
                ),
            profileStore = profileStore,
            dispatchers =
                FakeAppDispatchers(
                    io = mainDispatcherRule.testDispatcher,
                    default = mainDispatcherRule.testDispatcher,
                ),
        )
}

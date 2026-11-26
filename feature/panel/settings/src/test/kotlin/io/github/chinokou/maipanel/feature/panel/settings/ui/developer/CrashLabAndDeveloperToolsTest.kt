package io.github.chinokou.maipanel.feature.panel.settings.ui.developer

import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.storage.StorageDomainRegistry
import io.github.chinokou.maipanel.core.data.storage.StorageScopeKind
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeLocaleController
import io.github.chinokou.maipanel.core.testing.InMemoryPanelLogStore
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.InMemoryProfileStore
import io.github.chinokou.maipanel.core.testing.InMemoryStorageDomainHandler
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.fixedAppVersion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/** 开发者工具页与崩溃触发执行器的纯 JVM 单元测试。 */
@OptIn(ExperimentalCoroutinesApi::class)
class CrashLabAndDeveloperToolsTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun mainThreadCrashScenariosThrowExpectedRealExceptions() {
        assertFailsWith<NullPointerException> {
            CrashLabExecutor.execute(CrashScenario.MainThreadNullPointer)
        }
        assertFailsWith<IllegalStateException> {
            CrashLabExecutor.execute(CrashScenario.MainThreadIllegalState)
        }
        assertFailsWith<UnsupportedOperationException> {
            CrashLabExecutor.execute(CrashScenario.MainThreadUnsupportedOperation)
        }
        assertFailsWith<IllegalStateException> {
            CrashLabExecutor.execute(CrashScenario.ComposeCompositionCrash)
        }
        val chained: RuntimeException =
            assertFailsWith<RuntimeException> {
                CrashLabExecutor.execute(CrashScenario.NestedCauseChain)
            }
        val mid = assertIs<IllegalStateException>(chained.cause)
        assertIs<IOException>(mid.cause)
    }

    @Test
    fun developerToolsViewModelTracksEnvironmentAndDispatchesDiagnostics() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val dispatchers = FakeAppDispatchers(io = dispatcher, default = dispatcher)
            val logStore =
                InMemoryPanelLogStore(
                    initialEntries =
                        listOf(
                            PanelLogEntry(
                                id = "l-1",
                                level = "INFO",
                                timestampEpochMillis = 1_000L,
                                message = "normal",
                                isCrash = false,
                            ),
                            PanelLogEntry(
                                id = "c-1",
                                level = "CRITICAL",
                                timestampEpochMillis = 2_000L,
                                message = "boom",
                                isCrash = true,
                            ),
                        ),
                )
            val profileStore = InMemoryProfileStore()
            val profile =
                BackendProfile(
                    id = ProfileId("bot-1"),
                    displayName = "客厅 MaiBot",
                    endpoint = ServerEndpoint(Scheme.Http, "192.168.100.101", 8001, ""),
                    trustPolicy = TrustPolicy.System,
                    cleartextAcknowledged = true,
                )
            profileStore.upsert(profile)
            profileStore.setCurrent(profile.id)
            val storageHandler = InMemoryStorageDomainHandler(domainId = "panel_logs", scope = StorageScopeKind.Device)
            storageHandler.seed(profileId = null, summary = "row-1")
            storageHandler.seed(profileId = null, summary = "row-2")
            val storageRegistry =
                StorageDomainRegistry(
                    databaseSizeProvider = { 65_536L },
                    vacuumAction = {},
                    handlers = setOf(storageHandler),
                )
            val logger = RecordingLogger()
            val alertNotifier = RecordingRealtimeAlertNotifier()

            val viewModel =
                DeveloperToolsViewModel(
                    panelLogStore = logStore,
                    storageDomainRegistry = storageRegistry,
                    profileStore = profileStore,
                    preferencesStore = InMemoryPreferencesStore(),
                    localeController = FakeLocaleController(initial = listOf("zh-CN")),
                    appVersion = fixedAppVersion(name = "2.1.0", code = 21),
                    logger = logger,
                    alertNotifier = alertNotifier,
                    dispatchers = dispatchers,
                )
            advanceUntilIdle()

            assertEquals(2, viewModel.state.value.totalLogCount)
            assertEquals(1, viewModel.state.value.crashLogCount)
            assertEquals("2.1.0（21）", viewModel.state.value.versionText)
            assertEquals("客厅 MaiBot", viewModel.state.value.activeInstanceName)
            assertEquals(65_536L, viewModel.state.value.databaseSizeBytes)
            assertEquals(2, viewModel.state.value.totalStoredRecords)

            viewModel.sendTestNotification(title = "Test", body = "Body", details = "Details")
            assertEquals(1, alertNotifier.alerts.size)
            assertEquals(CoreAlertChannels.DEV_TEST, alertNotifier.alerts.single().channelId)
            assertEquals(SystemNotificationRoutes.PANEL_LOGS, alertNotifier.alerts.single().systemRoute)

            viewModel.recordHandledErrorLog("handled failure")
            assertEquals(1, logger.entries.size)
            assertIs<IllegalStateException>(logger.entries.single().error)
        }
}

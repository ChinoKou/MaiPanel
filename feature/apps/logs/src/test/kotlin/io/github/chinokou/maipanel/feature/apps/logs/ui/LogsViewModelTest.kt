package io.github.chinokou.maipanel.feature.apps.logs.ui

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.history.LogRetentionPolicy
import io.github.chinokou.maipanel.core.data.history.StoredLogEntry
import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.core.testing.RecordingRealtimeAlertNotifier
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsCollector
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsRepository
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsTimeRangeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LogsViewModelTest {
    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var environment: TestSessionEnvironment
    private lateinit var coordinator: RealtimeCoordinator
    private lateinit var viewModel: LogsViewModel
    private lateinit var profile: BackendProfile

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        environment = TestSessionEnvironment()
        val notifier = RecordingRealtimeAlertNotifier()
        val collector =
            LogsCollector(
                logHistoryStore = environment.logHistoryStore,
                preferencesStore = environment.preferencesStore,
                alertNotifier = notifier,
                logger = environment.logger,
                clock = environment.clock,
                dispatchers = DefaultAppDispatchers,
            )
        coordinator =
            RealtimeCoordinator(
                sessionController = environment.controller,
                preferencesStore = environment.preferencesStore,
                backgroundKeepAliveController = environment.backgroundKeepAliveController,
                profileStore = environment.profileStore,
                dispatchers = DefaultAppDispatchers,
                logger = environment.logger,
                collectors = setOf(collector),
                realtimeTiming =
                    RealtimeTiming(
                        pingInterval = Duration.ofSeconds(30),
                        readTimeout = Duration.ofSeconds(90),
                        gracePeriod = Duration.ofMillis(50),
                        backoffBase = Duration.ofMillis(50),
                        backoffMax = Duration.ofMillis(200),
                    ),
            )
        val repository =
            LogsRepository(
                profileStore = environment.profileStore,
                preferencesStore = environment.preferencesStore,
                logHistoryStore = environment.logHistoryStore,
                realtimeCoordinator = coordinator,
                logsCollector = collector,
            )
        profile = runBlocking { environment.seedProfile() }
        val nowMillis = environment.clock.now().toEpochMilli()
        runBlocking {
            val policy = LogRetentionPolicy()
            environment.logHistoryStore.appendLive(
                profileId = profile.id,
                entry = entry("1", nowMillis - 30_000L, "DEBUG", "chat", "debug ping"),
                policy = policy,
            )
            environment.logHistoryStore.appendLive(
                profileId = profile.id,
                entry = entry("2", nowMillis - 20_000L, "INFO", "chat", "user message"),
                policy = policy,
            )
            environment.logHistoryStore.appendLive(
                profileId = profile.id,
                entry = entry("3", nowMillis - 10_000L, "ERROR", "plugin_system", "plugin crashed"),
                policy = policy,
            )
        }
        viewModel =
            LogsViewModel(
                repository = repository,
                clock = environment.clock,
                dispatchers = DefaultAppDispatchers,
            )
    }

    @After
    fun tearDown() {
        coordinator.close()
        environment.close()
        Dispatchers.resetMain()
    }

    @Test
    fun filtersByLevelSearchModuleVisibilityTimeRangeAndScreenClear() {
        awaitUntil { viewModel.state.value.visibleScreenCount == 2 }
        assertTrue(
            viewModel.state.value.moduleOptions
                .all { it.visible },
        )

        viewModel.setMinLevel("ALL")
        awaitUntil { viewModel.state.value.visibleScreenCount == 3 }

        viewModel.setMinLevel("ERROR")
        awaitUntil { viewModel.state.value.visibleScreenCount == 1 }
        assertEquals(
            "plugin crashed",
            viewModel.state.value.renderItems
                .single()
                .message,
        )

        viewModel.setMinLevel("ALL")
        viewModel.updateSearchQuery("user")
        awaitUntil {
            viewModel.state.value.visibleScreenCount == 1 &&
                viewModel.state.value.renderItems
                    .single()
                    .message == "user message"
        }

        viewModel.updateSearchQuery("")
        awaitUntil { viewModel.state.value.visibleScreenCount == 3 }

        viewModel.toggleModuleVisible("plugin_system")
        awaitUntil { viewModel.state.value.visibleScreenCount == 2 }
        assertFalse(
            viewModel.state.value.moduleOptions
                .first { it.rawId == "plugin_system" }
                .visible,
        )

        viewModel.selectOnlyModule("plugin_system")
        awaitUntil {
            viewModel.state.value.visibleScreenCount == 1 &&
                viewModel.state.value.renderItems
                    .single()
                    .moduleRaw == "plugin_system"
        }

        val nowMillis = environment.clock.now().toEpochMilli()
        viewModel.setTimeRange(
            LogsTimeRangeFilter.Custom(
                startEpochMillis = nowMillis - 15_000L,
                endEpochMillis = nowMillis,
            ),
        )
        awaitUntil { viewModel.state.value.visibleScreenCount == 1 }

        viewModel.resetAllFilters()
        awaitUntil {
            viewModel.state.value.visibleScreenCount == 2 &&
                viewModel.state.value.timeRange == LogsTimeRangeFilter.All
        }

        viewModel.clearScreenOnly()
        awaitUntil {
            viewModel.state.value.visibleScreenCount == 0 &&
                viewModel.state.value.hiddenScreenCount == 3
        }

        viewModel.restoreScreenCleared()
        awaitUntil {
            viewModel.state.value.visibleScreenCount == 2 &&
                viewModel.state.value.hiddenScreenCount == 0
        }
    }

    @Test
    fun selectsDetailHidesModuleUpdatesPassiveAutoScrollAndWrapMode() {
        awaitUntil { viewModel.state.value.visibleScreenCount == 2 }

        val firstItem =
            viewModel.state.value.renderItems
                .first()
        viewModel.selectRenderItem(firstItem)
        awaitUntil { viewModel.state.value.selectedDetail != null }
        assertEquals(
            "chat",
            viewModel.state.value.selectedDetail
                ?.moduleRaw,
        )

        viewModel.hideModuleAndCloseDetail("chat")
        awaitUntil {
            viewModel.state.value.selectedDetail == null &&
                viewModel.state.value.visibleScreenCount == 1
        }
        assertEquals(
            "plugin_system",
            viewModel.state.value.renderItems
                .single()
                .moduleRaw,
        )

        viewModel.setAutoScroll(false)
        awaitUntil { !viewModel.state.value.autoScroll }

        viewModel.jumpToBottom()
        awaitUntil { viewModel.state.value.autoScroll }

        viewModel.updateWrapMode(LogTextWrapMode.SingleLineScroll)
        awaitUntil { viewModel.state.value.typography.wrapMode == LogTextWrapMode.SingleLineScroll }

        val initialToken = viewModel.state.value.latestArrivalToken
        runBlocking {
            environment.logHistoryStore.appendLive(
                profileId = profile.id,
                entry =
                    entry(
                        id = "4",
                        recordedAt = environment.clock.now().toEpochMilli(),
                        level = "ERROR",
                        module = "plugin_system",
                        message = "new error pushed",
                    ),
                policy = LogRetentionPolicy(),
            )
        }
        awaitUntil { viewModel.state.value.latestArrivalToken > initialToken }
    }

    private fun entry(
        id: String,
        recordedAt: Long,
        level: String,
        module: String,
        message: String,
    ): StoredLogEntry =
        StoredLogEntry(
            id = id,
            timestamp = "",
            level = level,
            module = module,
            message = message,
            recordedAtEpochMillis = recordedAt,
        )

    private fun awaitUntil(
        description: String = "状态满足预期",
        timeoutMillis: Long = 5_000,
        condition: () -> Boolean,
    ) {
        await(description = description, timeoutMillis = timeoutMillis) {
            if (condition()) Unit else null
        }
    }
}

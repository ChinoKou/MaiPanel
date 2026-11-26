package io.github.chinokou.maipanel.feature.panel.settings.ui.logs

import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsLayoutLimits
import io.github.chinokou.maipanel.core.testing.InMemoryPanelLogStore
import io.github.chinokou.maipanel.core.testing.InMemoryPanelLogsConfigStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.ui.log.LogLevelDisplay
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 面板日志 ViewModel 分页加载、自动增量更新、筛选排版持久化与详情测试。 */
@OptIn(ExperimentalCoroutinesApi::class)
class PanelLogsViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsLogsAndSupportsStandardLevelAndKeywordFilters() =
        runTest {
            val crashEntry =
                PanelLogEntry(
                    id = "crash-1",
                    level = "CRITICAL",
                    timestampEpochMillis = 20_000L,
                    message = "java.lang.IllegalStateException (thread-9)",
                    appVersion = "1.0-test",
                    stackTrace = "java.lang.IllegalStateException\n    at Demo.crash(Demo.kt:12)",
                    isCrash = true,
                )
            val logStore =
                InMemoryPanelLogStore(
                    initialEntries =
                        listOf(
                            PanelLogEntry("log-1", "DEBUG", 11_000L, "ws tick debug"),
                            PanelLogEntry("log-2", "INFO", 12_000L, "session connected"),
                            PanelLogEntry("log-3", "WARN", 13_000L, "slow config endpoint"),
                            PanelLogEntry("log-4", "ERROR", 14_000L, "token expired"),
                            crashEntry,
                        ),
                )

            val configStore = InMemoryPanelLogsConfigStore()
            val viewModel = PanelLogsViewModel(logStore = logStore, configStore = configStore)
            advanceUntilIdle()

            val initial = viewModel.state.value
            assertFalse(initial.loading)
            assertFalse(initial.loadingOlder)
            assertFalse(initial.hasMoreOlder)
            assertEquals(5, initial.totalStoredCount)
            assertEquals(5, initial.renderItems.size)

            viewModel.setMinLevel(PanelLogsLevel.Warning)
            assertTrue(viewModel.state.value.hasLevelFilter)
            assertEquals(3, viewModel.state.value.renderItems.size)
            assertTrue(
                viewModel.state.value.renderItems.all { item ->
                    item.level in setOf(LogLevelDisplay.Warning, LogLevelDisplay.Error, LogLevelDisplay.Critical)
                },
            )

            viewModel.setMinLevel(PanelLogsLevel.Critical)
            assertEquals(1, viewModel.state.value.renderItems.size)
            assertEquals(
                LogLevelDisplay.Critical,
                viewModel.state.value.renderItems
                    .single()
                    .level,
            )

            viewModel.resetAllFilters()
            assertFalse(viewModel.state.value.hasLevelFilter)
            assertEquals(5, viewModel.state.value.renderItems.size)

            viewModel.setTimeRange(TimeRangeFilter.Custom(startEpochMillis = 12_500L, endEpochMillis = 15_000L))
            assertTrue(viewModel.state.value.hasSheetFilter)
            assertEquals(2, viewModel.state.value.renderItems.size)

            viewModel.resetAllFilters()
            assertFalse(viewModel.state.value.hasSheetFilter)
            assertEquals(5, viewModel.state.value.renderItems.size)

            viewModel.setSearchQuery("IllegalStateException")
            assertEquals(1, viewModel.state.value.renderItems.size)

            viewModel.selectItemByKey(
                viewModel.state.value.renderItems
                    .single()
                    .key,
            )
            val detail = viewModel.state.value.selectedDetail
            assertNotNull(detail)
            assertEquals(LogLevelDisplay.Critical, detail.level)
            assertTrue(detail.stackTrace.contains("IllegalStateException"))
            viewModel.clearSelectedDetail()
            assertNull(viewModel.state.value.selectedDetail)
        }

    @Test
    fun paginatesOlderEntriesAndAutoSyncsWritesAndExternalClear() =
        runTest {
            val initial =
                (1..7).map { index ->
                    PanelLogEntry(
                        id = "log-$index",
                        level = "INFO",
                        timestampEpochMillis = index * 1_000L,
                        message = "msg-$index",
                    )
                }
            val logStore = InMemoryPanelLogStore(initialEntries = initial)
            val viewModel =
                PanelLogsViewModel(
                    logStore = logStore,
                    configStore = InMemoryPanelLogsConfigStore(),
                    pageSize = 3,
                )
            advanceUntilIdle()

            assertEquals(7, viewModel.state.value.totalStoredCount)
            assertEquals(3, viewModel.state.value.loadedCount)
            assertTrue(viewModel.state.value.hasMoreOlder)
            assertEquals(
                listOf("msg-5", "msg-6", "msg-7"),
                viewModel.state.value.renderItems
                    .map { it.message },
            )

            viewModel.loadOlderEntries()
            advanceUntilIdle()
            assertEquals(6, viewModel.state.value.loadedCount)
            assertTrue(viewModel.state.value.hasMoreOlder)
            assertFalse(viewModel.state.value.loadingOlder)
            assertEquals(
                3,
                viewModel.state.value.olderPrependedNotice
                    ?.addedVisibleCount,
            )
            assertEquals(
                listOf("msg-2", "msg-3", "msg-4", "msg-5", "msg-6", "msg-7"),
                viewModel.state.value.renderItems
                    .map { it.message },
            )

            viewModel.loadOlderEntries()
            advanceUntilIdle()
            assertEquals(7, viewModel.state.value.loadedCount)
            assertFalse(viewModel.state.value.hasMoreOlder)
            assertEquals(
                1,
                viewModel.state.value.olderPrependedNotice
                    ?.addedVisibleCount,
            )
            assertEquals(
                "msg-1",
                viewModel.state.value.renderItems
                    .first()
                    .message,
            )

            val previousSeq =
                viewModel.state.value.olderPrependedNotice
                    ?.sequence
            viewModel.loadOlderEntries()
            advanceUntilIdle()
            assertEquals(
                previousSeq,
                viewModel.state.value.olderPrependedNotice
                    ?.sequence,
            )

            logStore.appendEntry(PanelLogEntry("log-8", "INFO", 8_000L, "msg-8"))
            advanceUntilIdle()
            assertEquals(8, viewModel.state.value.totalStoredCount)
            assertEquals(
                "msg-8",
                viewModel.state.value.renderItems
                    .last()
                    .message,
            )
            assertEquals(0, viewModel.state.value.pendingNewCount)

            viewModel.setAutoScroll(false)
            logStore.appendEntry(PanelLogEntry("log-9", "WARN", 9_000L, "msg-9"))
            advanceUntilIdle()
            assertEquals(9, viewModel.state.value.renderItems.size)
            assertEquals(1, viewModel.state.value.pendingNewCount)

            viewModel.jumpToBottom()
            assertTrue(viewModel.state.value.autoScroll)
            assertEquals(0, viewModel.state.value.pendingNewCount)

            logStore.clear()
            advanceUntilIdle()
            assertEquals(0, viewModel.state.value.totalStoredCount)
            assertTrue(
                viewModel.state.value.renderItems
                    .isEmpty(),
            )
        }

    @Test
    fun persistsFilterAndTypographyConfigAcrossViewModelRecreation() =
        runTest {
            val logStore =
                InMemoryPanelLogStore(
                    initialEntries = listOf(PanelLogEntry("log-1", "INFO", 1_000L, "ready")),
                )
            val configStore = InMemoryPanelLogsConfigStore()

            val first = PanelLogsViewModel(logStore = logStore, configStore = configStore)
            advanceUntilIdle()

            first.setMinLevel(PanelLogsLevel.Error)
            first.updateWrapMode(LogTextWrapMode.SingleLineScroll)
            first.updateFontSizeSp(40)
            first.updateLineSpacingDp(-3)
            advanceUntilIdle()

            val typography = first.state.value.typography
            assertEquals(LogTextWrapMode.SingleLineScroll, typography.wrapMode)
            assertEquals(PanelLogsLayoutLimits.MAX_FONT_SIZE_SP, typography.fontSizeSp)
            assertEquals(PanelLogsLayoutLimits.MIN_LINE_SPACING_DP, typography.lineSpacingDp)

            val savedConfig = configStore.config.first()
            assertEquals(PanelLogsLevel.Error.name, savedConfig.minLevel)
            assertEquals(LogTextWrapMode.SingleLineScroll.name, savedConfig.wrapMode)
            assertEquals(PanelLogsLayoutLimits.MAX_FONT_SIZE_SP, savedConfig.fontSizeSp)
            assertEquals(PanelLogsLayoutLimits.MIN_LINE_SPACING_DP, savedConfig.lineSpacingDp)

            val restored = PanelLogsViewModel(logStore = logStore, configStore = configStore)
            advanceUntilIdle()
            assertEquals(PanelLogsLevel.Error, restored.state.value.minLevel)
            assertEquals(LogTextWrapMode.SingleLineScroll, restored.state.value.typography.wrapMode)
            assertEquals(PanelLogsLayoutLimits.MAX_FONT_SIZE_SP, restored.state.value.typography.fontSizeSp)

            restored.resetTypography()
            advanceUntilIdle()
            assertEquals(LogTextWrapMode.Wrap, restored.state.value.typography.wrapMode)
        }
}

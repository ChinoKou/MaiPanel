package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapabilities
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkDistribution
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkProgress
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenarioComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkState
import io.github.chinokou.maipanel.core.common.diagnostics.summary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import io.github.chinokou.maipanel.core.testing.diagnostics.FakeBenchmarkController
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class BenchmarkScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val recording = RecordingCallbacks()

    @Test
    fun startsTheRunFromTheFixedPrimaryAction() {
        setScreen(sampleState())

        composeRule.onNodeWithTag(BenchmarkTestTags.START).assertIsEnabled().performClick()

        assertEquals(1, recording.starts)
    }

    @Test
    fun unavailableScopeExplainsWhyTheRunCannotStart() {
        setScreen(
            sampleState(
                config = BenchmarkConfigState(scope = BenchmarkScope.LiveSession),
                runner = sampleRunner(liveSessionAvailable = false),
            ),
        )

        composeRule.onNodeWithTag(BenchmarkTestTags.START).assertIsNotEnabled()
        composeRule.onNodeWithText("连接实例并完成登录后可运行当前实例诊断。").assertExists()
    }

    @Test
    fun scenarioSwitchReportsTheNewState() {
        setScreen(sampleState())

        scrollTo(hasTestTag(BenchmarkTestTags.scenario("settings")))
        composeRule.onNodeWithTag(BenchmarkTestTags.scenario("settings")).performClick()

        assertEquals(listOf("settings" to false), recording.scenarioToggles)
    }

    @Test
    fun runningStateShowsThePhaseAndKeepsStopAvailable() {
        setScreen(
            sampleState(
                runner =
                    sampleRunner().copy(
                        progress = BenchmarkProgress("run", BenchmarkPhase.Measuring, "settings", 2, 5),
                    ),
            ),
        )

        composeRule.onNodeWithTag(BenchmarkTestTags.PROGRESS).assertExists()
        composeRule.onNodeWithText("正式测量").assertExists()
        composeRule.onNodeWithText("第 2 / 5 轮").assertExists()
        composeRule.onNodeWithTag(BenchmarkTestTags.START).assertDoesNotExist()
        composeRule.onNodeWithTag(BenchmarkTestTags.STOP).assertIsEnabled().performClick()

        assertEquals(1, recording.stops)
    }

    @Test
    fun reportPageShowsTheSummaryAndCopiesTheReport() {
        val report = sampleReport()
        setScreen(sampleState(page = BenchmarkPage.Report, reportId = report.id, report = report))

        composeRule.onNodeWithTag(BenchmarkTestTags.REPORT_STATUS).assertExists()
        composeRule.onNodeWithText("报告操作").assertExists()
        composeRule.onAllNodesWithText("中位数")[0].assertExists()

        scrollTo(hasTestTag(BenchmarkTestTags.COPY_READABLE))
        composeRule.onNodeWithTag(BenchmarkTestTags.COPY_READABLE).performClick()
        composeRule.onNodeWithTag(BenchmarkTestTags.COPY_JSON).performClick()
        composeRule.onNodeWithTag(BenchmarkTestTags.SHARE).performClick()

        assertEquals(1, recording.copiedReadable)
        assertEquals(1, recording.copiedJson)
        assertEquals(1, recording.shares)
    }

    @Test
    fun reportDetailsShowTheStageTableAndRoundRecords() {
        val report = sampleReport()
        setScreen(sampleState(page = BenchmarkPage.Report, reportId = report.id, report = report))

        scrollTo(hasTestTag(BenchmarkTestTags.details("settings")))
        composeRule.onNodeWithTag(BenchmarkTestTags.details("settings")).performClick()
        scrollTo(hasTestTag(BenchmarkTestTags.details("settings")))

        composeRule.onNodeWithText("帧阶段耗时（中位数）").assertExists()
        composeRule.onNodeWithText("布局与测量").assertExists()
        composeRule.onNodeWithText("第 1 轮 · 正式测量").assertExists()
    }

    @Test
    fun reportPageShowsTheComparisonAsValuesAndReasons() {
        val baseline = sampleReport(id = "baseline")
        val report = sampleReport(id = "later")
        val comparison =
            BenchmarkComparison(
                beforeId = baseline.id,
                afterId = report.id,
                environmentChanges = listOf("device", "theme"),
                scenarios =
                    listOf(
                        BenchmarkScenarioComparison(
                            scenarioId = "settings",
                            comparable = true,
                            differences = emptyList(),
                            before = distribution(14_000_000L),
                            after = distribution(16_000_000L),
                            medianChangeNanos = 2_000_000L,
                        ),
                        BenchmarkScenarioComparison(
                            scenarioId = "settings-scroll",
                            comparable = false,
                            differences = listOf("content", "no-samples"),
                            before = distribution(null),
                            after = distribution(null),
                            medianChangeNanos = null,
                        ),
                    ),
            )
        setScreen(
            sampleState(
                page = BenchmarkPage.Report,
                reportId = report.id,
                report = report,
                comparison = BenchmarkComparisonState(baseline, comparison),
            ),
        )

        scrollTo(hasTestTag(BenchmarkTestTags.COMPARISON))
        composeRule.onNodeWithText("与更早的运行比较").assertExists()
        composeRule.onNodeWithText("环境变化：设备 · 主题").assertExists()
        composeRule.onNodeWithText("无法直接比较：内容不同 · 缺少可用样本").assertExists()
    }

    @Test
    fun historyPageOpensTheChosenReport() {
        val report = sampleReport()
        setScreen(
            sampleState(
                page = BenchmarkPage.History,
                runner = sampleRunner().copy(history = listOf(report.summary())),
            ),
        )

        composeRule.onNodeWithTag(BenchmarkTestTags.historyRow(report.id)).performClick()

        assertEquals(listOf(report.id), recording.openedReports)
    }

    @Test
    fun comparisonPickerLeavesOutTheDisplayedReport() {
        val current = sampleReport().copy(id = "current")
        val earlier = sampleReport().copy(id = "earlier")
        setScreen(
            sampleState(
                page = BenchmarkPage.ComparisonPicker,
                reportId = current.id,
                report = current,
                runner = sampleRunner().copy(history = listOf(earlier.summary(), current.summary())),
            ),
        )

        composeRule.onNodeWithTag(BenchmarkTestTags.historyRow(current.id)).assertDoesNotExist()
        composeRule.onNodeWithTag(BenchmarkTestTags.historyRow(earlier.id)).performClick()

        assertEquals(listOf(earlier.id), recording.compared)
    }

    @Test
    fun reportMessageIsAnnounced() {
        val report = sampleReport()
        setScreen(
            sampleState(
                page = BenchmarkPage.Report,
                reportId = report.id,
                report = report,
                message = BenchmarkUiMessage.Copied,
            ),
        )

        composeRule.onNodeWithTag(BenchmarkTestTags.MESSAGE).assertExists()
        composeRule.onNodeWithText("报告已复制。").assertExists()
    }

    @Test
    fun routeReturnsFromTheReportToTheConfiguration() {
        val controller = FakeBenchmarkController()
        val report = sampleReport()
        controller.reports[report.id] = report
        controller.mutableState.value = sampleRunner().copy(history = listOf(report.summary()))
        val viewModel = BenchmarkViewModel(controller)
        composeRule.setContent {
            MaiTheme(dynamicColor = false) { BenchmarkRoute(onBack = {}, viewModel = viewModel) }
        }

        viewModel.openHistory()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BenchmarkTestTags.historyRow(report.id)).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag(BenchmarkTestTags.REPORT_STATUS).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(BenchmarkTestTags.REPORT_STATUS).assertExists()

        composeRule.onNodeWithContentDescription("返回").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(BenchmarkTestTags.START).assertExists()
        composeRule.onNodeWithTag(BenchmarkTestTags.REPORT_STATUS).assertDoesNotExist()
    }

    @Test
    fun reportKeepsTheConfigurationAndClosingItReturnsToTheSelection() {
        val controller = FakeBenchmarkController()
        val report = sampleReport()
        controller.reports[report.id] = report
        controller.mutableState.value = sampleRunner().copy(history = listOf(report.summary()))
        val viewModel = BenchmarkViewModel(controller)
        composeRule.setContent {
            MaiTheme(dynamicColor = false) { BenchmarkRoute(onBack = {}, viewModel = viewModel) }
        }

        viewModel.setScenarioEnabled("settings", false)
        viewModel.openReport(report.id)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BenchmarkTestTags.REPORT_STATUS).assertExists()

        viewModel.closeReport()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(BenchmarkTestTags.START).assertExists()
        assertEquals(setOf("settings"), viewModel.state.value.config.deselectedScenarioIds)
    }

    private fun setScreen(state: BenchmarkUiState) {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                BenchmarkScreen(state = state, callbacks = recording.callbacks())
            }
        }
    }

    private fun sampleState(
        page: BenchmarkPage = BenchmarkPage.Overview,
        config: BenchmarkConfigState = BenchmarkConfigState(),
        runner: BenchmarkState = sampleRunner(),
        reportId: String? = null,
        report: BenchmarkReport? = null,
        comparison: BenchmarkComparisonState? = null,
        busy: Boolean = false,
        message: BenchmarkUiMessage? = null,
    ): BenchmarkUiState =
        BenchmarkUiState(
            runner = runner,
            config = config,
            page = page,
            reportId = reportId,
            report = report,
            comparison = comparison,
            busy = busy,
            message = message,
        )

    private fun scrollTo(matcher: SemanticsMatcher) {
        composeRule.onAllNodes(hasScrollAction())[0].performScrollToNode(matcher)
    }

    private fun sampleRunner(liveSessionAvailable: Boolean = false): BenchmarkState =
        BenchmarkState(
            capabilities =
                BenchmarkCapabilities(
                    buildDescription = "diagnostic",
                    fixedWorkloadAvailable = true,
                    liveSessionAvailable = liveSessionAvailable,
                ),
            scenarios = listOf(scenario("settings"), scenario("settings-scroll")),
        )

    private fun scenario(id: String): BenchmarkScenario = BenchmarkTestData.scenario(id = id).copy(title = "场景 $id")

    private fun sampleReport(id: String = "report"): BenchmarkReport =
        BenchmarkTestData.reportWithRounds(
            id = id,
            scenarios = listOf(scenario("settings"), scenario("settings-scroll")),
        )

    private fun distribution(medianNanos: Long?): BenchmarkDistribution =
        BenchmarkDistribution(
            sampleCount = if (medianNanos == null) 0 else SAMPLE_FRAMES,
            medianNanos = medianNanos,
            p90Nanos = medianNanos,
            p95Nanos = medianNanos,
            p99Nanos = medianNanos,
            maximumNanos = medianNanos,
            unstable = false,
        )

    private companion object {
        private const val SAMPLE_FRAMES: Int = 120
    }
}

/** 记录页面回调的输入。 */
private class RecordingCallbacks {
    var starts: Int = 0
        private set
    var stops: Int = 0
        private set
    var copiedReadable: Int = 0
        private set
    var copiedJson: Int = 0
        private set
    var shares: Int = 0
        private set
    val scenarioToggles: MutableList<Pair<String, Boolean>> = mutableListOf()
    val openedReports: MutableList<String> = mutableListOf()
    val compared: MutableList<String> = mutableListOf()

    fun callbacks(): BenchmarkCallbacks =
        BenchmarkCallbacks(
            onStart = { starts += 1 },
            onStop = { stops += 1 },
            onSetScenarioEnabled = { id, enabled -> scenarioToggles += id to enabled },
            onOpenReport = { id -> openedReports += id },
            onCompare = { id -> compared += id },
            onCopyReadable = { copiedReadable += 1 },
            onCopyJson = { copiedJson += 1 },
            onShare = { shares += 1 },
        )
}

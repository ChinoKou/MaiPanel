package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.summary
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import io.github.chinokou.maipanel.core.testing.diagnostics.FakeBenchmarkController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class) // runTest 用于验证界面操作的协程完成状态。
class BenchmarkViewModelTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    @Test
    fun startsWithTheSelectedConfiguration() =
        runTest {
            val controller = FakeBenchmarkController()
            controller.mutableState.value =
                controller.mutableState.value.copy(
                    scenarios = listOf(BenchmarkTestData.scenario("first"), BenchmarkTestData.scenario("second")),
                )
            val viewModel = BenchmarkViewModel(controller)

            viewModel.selectRounds(3)
            viewModel.selectTheme("Millennium")
            viewModel.selectDarkTheme(true)
            viewModel.setScenarioEnabled("second", false)
            viewModel.start()

            assertEquals(
                listOf(
                    BenchmarkConfig(
                        rounds = 3,
                        scenarioIds = setOf("first"),
                        themeName = "Millennium",
                        darkTheme = true,
                    ),
                ),
                controller.started,
            )
        }

    @Test
    fun fullSelectionSendsTheDefaultConfiguration() =
        runTest {
            val controller = FakeBenchmarkController()
            val viewModel = BenchmarkViewModel(controller)

            viewModel.start()

            assertEquals(listOf(BenchmarkConfig()), controller.started)
        }

    @Test
    fun liveScenariosFollowTheConnectedSession() =
        runTest {
            val controller = FakeBenchmarkController()
            controller.mutableState.value =
                controller.mutableState.value.copy(
                    scenarios =
                        listOf(
                            BenchmarkTestData.scenario("fixed"),
                            BenchmarkTestData.scenario("live").copy(scope = BenchmarkScope.LiveSession),
                        ),
                )
            val viewModel = BenchmarkViewModel(controller)

            viewModel.selectScope(BenchmarkScope.LiveSession)
            assertEquals(
                listOf("live"),
                viewModel.state.value.selectedScenarios
                    .map { scenario -> scenario.id },
            )
            assertFalse(viewModel.state.value.canStart)

            controller.mutableState.value =
                controller.mutableState.value.copy(
                    capabilities =
                        controller.mutableState.value.capabilities
                            .copy(liveSessionAvailable = true),
                )
            viewModel.start()

            assertEquals(BenchmarkScope.LiveSession, controller.started.single().scope)
            assertEquals(emptySet<String>(), controller.started.single().scenarioIds)
        }

    @Test
    fun refreshesHistoryOnceOnCreation() =
        runTest {
            val controller = FakeBenchmarkController()

            BenchmarkViewModel(controller)

            assertEquals(1, controller.refreshes)
        }

    @Test
    fun opensReportAndComparesWithAnEarlierRun() =
        runTest {
            val controller = FakeBenchmarkController()
            controller.reports["before"] = BenchmarkTestData.report("before")
            controller.reports["after"] = BenchmarkTestData.report("after")
            val viewModel = BenchmarkViewModel(controller)

            viewModel.openReport("after")
            viewModel.compare("before")

            assertEquals(BenchmarkPage.Report, viewModel.state.value.page)
            assertEquals(
                "after",
                viewModel.state.value.report
                    ?.id,
            )
            assertEquals(
                "before",
                viewModel.state.value.comparison
                    ?.baseline
                    ?.id,
            )
        }

    @Test
    fun copiesAndSharesTheDisplayedResultIdentity() =
        runTest {
            val controller = FakeBenchmarkController()
            controller.reports["report-a"] = BenchmarkTestData.report("report-a")
            val viewModel = BenchmarkViewModel(controller)

            viewModel.openReport("report-a")
            viewModel.copy(BenchmarkReportFormat.Readable)
            viewModel.copy(BenchmarkReportFormat.Json)
            viewModel.share()

            assertEquals(
                listOf("report-a" to BenchmarkReportFormat.Readable, "report-a" to BenchmarkReportFormat.Json),
                controller.copies,
            )
            assertEquals(listOf("report-a"), controller.sharedIds)
            assertEquals(BenchmarkUiMessage.ShareOpened, viewModel.state.value.message)
        }

    @Test
    fun storageFailureIsVisibleAndClearsTheBusyState() =
        runTest {
            val controller = FakeBenchmarkController()
            controller.reports["report-a"] = BenchmarkTestData.report("report-a")
            val viewModel = BenchmarkViewModel(controller)
            viewModel.openReport("report-a")

            controller.storageFailure = IOException("storage unavailable")
            viewModel.copy(BenchmarkReportFormat.Json)

            assertEquals(BenchmarkUiMessage.StorageError, viewModel.state.value.message)
            assertFalse(viewModel.state.value.busy)
        }

    @Test
    fun navigationKeepsTheConfigurationAndClearsPageState() =
        runTest {
            val controller = FakeBenchmarkController()
            val report = BenchmarkTestData.report("report-a")
            controller.reports[report.id] = report
            controller.mutableState.value =
                controller.mutableState.value.copy(history = listOf(report.summary()))
            val viewModel = BenchmarkViewModel(controller)
            viewModel.selectRounds(10)

            viewModel.openHistory()
            assertEquals(BenchmarkPage.History, viewModel.state.value.page)

            viewModel.openReport(report.id)
            assertEquals(BenchmarkPage.Report, viewModel.state.value.page)

            viewModel.openComparisonPicker()
            assertEquals(BenchmarkPage.ComparisonPicker, viewModel.state.value.page)

            viewModel.closeComparisonPicker()
            assertEquals(BenchmarkPage.Report, viewModel.state.value.page)

            viewModel.closeReport()
            assertEquals(BenchmarkPage.Overview, viewModel.state.value.page)
            assertNull(viewModel.state.value.reportId)
            assertEquals(10, viewModel.state.value.config.rounds)
        }

    @Test
    fun missingReportIsReported() =
        runTest {
            val controller = FakeBenchmarkController()
            val viewModel = BenchmarkViewModel(controller)

            viewModel.openReport("missing")

            assertEquals(BenchmarkUiMessage.ReportMissing, viewModel.state.value.message)
            assertNull(viewModel.state.value.report)
        }
}

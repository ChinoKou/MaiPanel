package io.github.chinokou.maipanel.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapture
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCompletion
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import io.github.chinokou.maipanel.core.testing.diagnostics.FakeBenchmarkNavigationBinding
import io.github.chinokou.maipanel.core.testing.diagnostics.FakeBenchmarkPlatform
import io.github.chinokou.maipanel.core.testing.diagnostics.FakeBenchmarkReportExporter
import io.github.chinokou.maipanel.core.testing.diagnostics.FakeBenchmarkWorkloadSource
import io.github.chinokou.maipanel.core.testing.diagnostics.FixedBenchmarkScenarioProvider
import io.github.chinokou.maipanel.core.testing.diagnostics.InMemoryBenchmarkReportStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BenchmarkRunnerTest {
    @After
    fun resetDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun completedRunSeparatesFirstWarmupAndMeasuredRoundsAndReleasesEverything() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store)
            val navigation = FakeBenchmarkNavigationBinding()
            runner.bindNavigation(navigation) { mapOf("itemCount" to "8") }
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.actions.register("nav.home") { _, invocation ->
                invocation.accept()
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
            runner.actions.register("test.action") { _, invocation ->
                invocation.accept()
                platform.capture = BenchmarkCapture(frames = listOf(BenchmarkTestData.frame(timeNanos = System.nanoTime())))
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 2, warmupRounds = 1))
            advanceUntilIdle()

            val report: BenchmarkReport = store.reports.values.single()
            assertEquals(BenchmarkStatus.Completed, report.status)
            assertEquals(
                listOf(BenchmarkPhase.FirstRun, BenchmarkPhase.Warmup, BenchmarkPhase.Measuring, BenchmarkPhase.Measuring),
                report.rounds.map { round ->
                    round.phase
                },
            )
            assertEquals(4, platform.captureStarts.size)
            assertEquals(4, platform.captureEnds)
            assertFalse(platform.captureActive)
            assertFalse(platform.keepScreenOnEnabled)
            assertEquals(1, navigation.restores)
            assertEquals(null, runner.state.value.progress)
            assertEquals("8", report.rounds.first().contentMetadata["itemCount"])
        }

    @Test
    fun cancellationRetainsPartialActionAndFramesAndRestoresNavigation() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store)
            val navigation = FakeBenchmarkNavigationBinding()
            runner.bindNavigation(navigation) { emptyMap() }
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.actions.register("nav.home") { _, invocation -> invocation.accept() }
            runner.actions.register("test.action") { _, invocation ->
                invocation.accept()
                runner.cancel("应用进入后台")
                awaitCancellation()
            }
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 1, warmupRounds = 0))
            advanceUntilIdle()

            val report: BenchmarkReport = store.reports.values.single()
            assertEquals(BenchmarkStatus.Cancelled, report.status)
            assertEquals("应用进入后台", report.reason)
            assertEquals(
                BenchmarkStatus.Cancelled,
                report.rounds
                    .single()
                    .steps
                    .single()
                    .status,
            )
            assertEquals(1, platform.captureEnds)
            assertFalse(platform.keepScreenOnEnabled)
            assertEquals(1, navigation.restores)
        }

    @Test
    fun unavailableActionIsReportedWithoutInventedSamples() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store)
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.actions.register("nav.home") { _, invocation -> invocation.accept() }
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 1, warmupRounds = 0))
            advanceUntilIdle()

            val report: BenchmarkReport = store.reports.values.single()
            assertEquals(BenchmarkStatus.Unavailable, report.status)
            assertTrue(
                report.rounds.all { round ->
                    round.capture.frames.isEmpty()
                },
            )
            assertFalse(platform.captureActive)
        }

    @Test
    fun unfinishedEditingBlocksStartBeforeAnyCaptureOrReport() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store)
            runner.bindNavigation(FakeBenchmarkNavigationBinding(editInProgress = true)) { emptyMap() }
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession))
            advanceUntilIdle()

            assertTrue(store.reports.isEmpty())
            assertTrue(platform.captureStarts.isEmpty())
            assertTrue(
                runner.state.value.notice
                    .orEmpty()
                    .contains("编辑"),
            )
        }

    private fun runner(
        platform: FakeBenchmarkPlatform,
        store: InMemoryBenchmarkReportStore,
        preconditions: List<String> = emptyList(),
        scope: BenchmarkScope = BenchmarkScope.LiveSession,
    ): BenchmarkRunner {
        val step = BenchmarkStep("step", "test.action", BenchmarkActionParameter.Click("target"), BenchmarkCompletion("target"))
        val scenario =
            BenchmarkScenario(
                id = "test",
                version = 1,
                workloadId = "test-workload",
                scope = scope,
                measureSteps = listOf(step),
                preconditions = preconditions,
            )
        return BenchmarkRunner(
            platform,
            store,
            FakeBenchmarkReportExporter(),
            FakeBenchmarkWorkloadSource(),
            RecordingLogger(),
            setOf(FixedBenchmarkScenarioProvider(listOf(scenario))),
        )
    }

    @Test
    fun productionActionsCannotSatisfyFixedHostRunIdentityOrReadiness() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store, scope = BenchmarkScope.UiWorkload)
            runner.actions.register("nav.home") { _, _ -> error("固定负载不能调用生产动作") }
            runner.actions.register("test.action") { _, _ -> error("固定负载不能调用生产动作") }
            runner.start(BenchmarkConfig(BenchmarkScope.UiWorkload, rounds = 1, warmupRounds = 0))
            runCurrent()

            assertTrue(platform.captureStarts.isEmpty())
            val runId = requireNotNull(runner.presentation.value).runId
            val fixedActions = runner.fixedActions(runId)
            runner.bindNavigation(FakeBenchmarkNavigationBinding(), runId) { emptyMap() }
            runCurrent()
            assertTrue(platform.captureStarts.isEmpty())

            fixedActions.register("nav.home") { _, invocation -> invocation.accept() }
            fixedActions.register("test.action") { _, invocation ->
                invocation.accept()
                platform.capture = BenchmarkCapture(frames = listOf(BenchmarkTestData.frame(timeNanos = System.nanoTime())))
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
            advanceUntilIdle()

            assertEquals(
                BenchmarkStatus.Completed,
                store.reports.values
                    .single()
                    .status,
            )
            assertEquals(2, platform.captureStarts.size)
            assertEquals(null, runner.presentation.value)
        }

    @Test
    fun missingTopLevelPreconditionSkipsActionsAndPreservesUnavailableReason() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store, listOf("top-level:home,chat,journal"))
            val navigation = FakeBenchmarkNavigationBinding()
            navigation.unavailablePreconditions = mapOf("top-level:home,chat,journal" to "聊天没有挂载到主导航")
            runner.bindNavigation(navigation) { emptyMap() }
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.actions.register("nav.home") { _, invocation -> invocation.accept() }
            runner.actions.register("test.action") { _, _ -> error("不可用场景不能执行动作") }

            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 1, warmupRounds = 0))
            advanceUntilIdle()

            val report = store.reports.values.single()
            assertEquals(BenchmarkStatus.Unavailable, report.status)
            assertTrue(report.rounds.all { round -> round.reason == "聊天没有挂载到主导航" })
            assertTrue(platform.captureStarts.isEmpty())
            assertEquals(1, navigation.restores)
        }

    @Test
    fun interruptedRecoveryStorageFailureIsVisibleAndDoesNotEscapeInitialization() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val store = InMemoryBenchmarkReportStore()
            store.recoveryFailure = IOException("测试读取失败")
            val runner = runner(FakeBenchmarkPlatform(), store)
            advanceUntilIdle()

            assertEquals(BenchmarkStatus.Failed, runner.state.value.lastRunStatus)
            assertTrue(
                runner.state.value.notice
                    .orEmpty()
                    .contains("中断报告"),
            )
            assertEquals(null, runner.state.value.progress)
        }

    @Test
    fun finalSaveFailureKeepsFailedResultAndAllowsAnotherRunAfterStorageRecovers() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store)
            val navigation = FakeBenchmarkNavigationBinding()
            runner.bindNavigation(navigation) { emptyMap() }
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.actions.register("nav.home") { _, invocation -> invocation.accept() }
            runner.actions.register("test.action") { _, invocation ->
                invocation.accept()
                platform.capture = BenchmarkCapture(frames = listOf(BenchmarkTestData.frame(timeNanos = System.nanoTime())))
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
            store.saveFailureFromCall = 5
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 1, warmupRounds = 0))
            advanceUntilIdle()

            val firstId = requireNotNull(runner.state.value.latestReportId)
            assertEquals(BenchmarkStatus.Failed, runner.state.value.lastRunStatus)
            assertEquals(BenchmarkStatus.Failed, runner.report(firstId)?.status)
            assertTrue(
                runner.state.value.notice
                    .orEmpty()
                    .contains("内存"),
            )
            assertEquals(null, runner.state.value.progress)
            assertFalse(platform.keepScreenOnEnabled)
            assertFalse(platform.captureActive)
            assertEquals(1, navigation.restores)

            store.saveFailureFromCall = null
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 1, warmupRounds = 0))
            advanceUntilIdle()
            assertEquals(BenchmarkStatus.Completed, runner.state.value.lastRunStatus)
            assertEquals(2, navigation.restores)
        }

    @Test
    fun historyFailureDuringFinalReportingMarksFailureAndAlwaysClearsProgress() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val platform = FakeBenchmarkPlatform()
            val store = InMemoryBenchmarkReportStore()
            val runner = runner(platform, store)
            runner.updateEnvironment("Original", "zh-CN", true)
            runner.actions.register("nav.home") { _, invocation -> invocation.accept() }
            runner.actions.register("test.action") { _, invocation ->
                invocation.accept()
                store.historyFailure = IOException("测试历史读取失败")
                platform.capture = BenchmarkCapture(frames = listOf(BenchmarkTestData.frame(timeNanos = System.nanoTime())))
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
            runner.start(BenchmarkConfig(BenchmarkScope.LiveSession, rounds = 1, warmupRounds = 0))
            advanceUntilIdle()

            assertEquals(
                BenchmarkStatus.Failed,
                store.reports.values
                    .single()
                    .status,
            )
            assertEquals(BenchmarkStatus.Failed, runner.state.value.lastRunStatus)
            assertEquals(null, runner.state.value.progress)
            assertTrue(
                runner.state.value.notice
                    .orEmpty()
                    .contains("历史"),
            )
            assertFalse(platform.keepScreenOnEnabled)
        }
}

package io.github.chinokou.maipanel.core.common.diagnostics

import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BenchmarkStatisticsTest {
    @Test
    fun nearestRankUsesOrderedSampleAndRequiresEnoughSamples() {
        val result = benchmarkDistribution((100L downTo 1L).toList())

        assertEquals(50L, result.medianNanos)
        assertEquals(90L, result.p90Nanos)
        assertEquals(95L, result.p95Nanos)
        assertEquals(99L, result.p99Nanos)
        assertEquals(100L, result.maximumNanos)
        assertFalse(result.unstable)
        assertNull(benchmarkDistribution(listOf(10L)).p90Nanos)
        assertNull(benchmarkDistribution(List(99) { 10L }).p99Nanos)
        assertNull(benchmarkDistribution(emptyList()).medianNanos)
    }

    @Test
    fun firstDrawAndInvalidDurationAreExcludedButRecorded() {
        val normal = BenchmarkTestData.frame(totalNanos = 5L, firstDraw = false).copy(deadlineNanos = 4L)
        val result =
            benchmarkFrameStatistics(listOf(normal, BenchmarkTestData.frame(firstDraw = true), BenchmarkTestData.frame(totalNanos = -1L)))

        assertEquals(1, result.total.sampleCount)
        assertEquals(1, result.firstDrawFrames)
        assertEquals(1, result.invalidFrames)
        assertEquals(1, result.deadlineSamples)
        assertEquals(1, result.deadlineExceeded)
        assertEquals(0, result.phases.getValue("gpu").sampleCount)
    }

    @Test
    fun emptySamplesHaveNoDeadlineOrPercentileClaims() {
        val result = benchmarkFrameStatistics(emptyList())

        assertEquals(0, result.total.sampleCount)
        assertNull(result.total.medianNanos)
        assertNull(result.deadlineExceeded)
        assertTrue(result.total.unstable)
    }

    @Test
    fun comparisonReportsInputChangesWithoutNumericalConclusion() {
        val first = measuredReport("before", 10L)
        val second =
            measuredReport("after", 20L).copy(
                scenarios = listOf(BenchmarkTestData.scenario(workloadId = "changed-input")),
                environment = BenchmarkTestData.environment(codeId = "new-code", theme = "Millennium"),
            )
        val comparison = compareBenchmarks(first, second)

        assertEquals(listOf("codeId", "theme"), comparison.environmentChanges)
        val scenario = comparison.scenarios.single()
        assertFalse(scenario.comparable)
        assertTrue("workload" in scenario.differences)
        assertNull(scenario.medianChangeNanos)
    }

    @Test
    fun comparisonPreservesRoundSamplesAndIgnoresWarmup() {
        val before = measuredReport("before", 10L)
        val after =
            measuredReport("after", 20L).let { report ->
                report.copy(
                    rounds =
                        report.rounds +
                            report.rounds.single().copy(
                                phase = BenchmarkPhase.Warmup,
                                capture = BenchmarkCapture(frames = listOf(BenchmarkTestData.frame(1_000L))),
                            ),
                )
            }

        val comparison = compareBenchmarks(before, after).scenarios.single()

        assertTrue(comparison.comparable)
        assertEquals(10L, comparison.medianChangeNanos)
        assertEquals(1, comparison.after.sampleCount)
    }

    @Test
    fun preparationAndRestorationFramesNeverEnterMeasurementStatistics() {
        val round =
            BenchmarkRoundResult(
                scenarioId = "settings",
                scenarioVersion = 1,
                workloadId = "settings-v1",
                phase = BenchmarkPhase.Measuring,
                round = 1,
                status = BenchmarkStatus.Completed,
                steps =
                    listOf(
                        BenchmarkTestData.stepResult("prepare", 0L, 100L, BenchmarkStepPhase.Preparation),
                        BenchmarkTestData.stepResult("measure", 100L, 200L, BenchmarkStepPhase.Measurement),
                        BenchmarkTestData.stepResult("restore", 200L, 300L, BenchmarkStepPhase.Restoration),
                    ),
                capture =
                    BenchmarkCapture(
                        frames =
                            listOf(
                                BenchmarkTestData.frame(900_000_000L, 50L),
                                BenchmarkTestData.frame(2_000_000L, 100L, firstDraw = true),
                                BenchmarkTestData.frame(1_000_000L, 150L),
                                BenchmarkTestData.frame(800_000_000L, 200L),
                            ),
                    ),
            )

        val statistics = benchmarkRoundStatistics(round)
        assertEquals(1, statistics.total.sampleCount)
        assertEquals(1_000_000L, statistics.total.medianNanos)
        assertEquals(1, statistics.firstDrawFrames)
        assertEquals(4, round.capture.frames.size)
        val report = BenchmarkTestData.report().copy(rounds = listOf(round))
        val comparison = compareBenchmarks(report, report.copy(id = "after")).scenarios.single()
        assertEquals(1, comparison.before.sampleCount)
        assertEquals(1_000_000L, comparison.before.medianNanos)
        assertEquals(0L, comparison.medianChangeNanos)
        assertTrue(BenchmarkReportText.render(report).contains("medianNs=1000000;"))
    }

    private fun measuredReport(
        id: String,
        duration: Long,
    ): BenchmarkReport =
        BenchmarkTestData.report(id).copy(
            rounds =
                listOf(
                    BenchmarkRoundResult(
                        scenarioId = "settings",
                        scenarioVersion = 1,
                        workloadId = "settings-v1",
                        phase = BenchmarkPhase.Measuring,
                        round = 1,
                        status = BenchmarkStatus.Completed,
                        steps = listOf(BenchmarkTestData.stepResult()),
                        capture = BenchmarkCapture(frames = listOf(BenchmarkTestData.frame(duration))),
                    ),
                ),
        )
}

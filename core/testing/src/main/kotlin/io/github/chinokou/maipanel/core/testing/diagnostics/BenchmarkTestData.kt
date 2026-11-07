package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapture
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCompletion
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEnvironment
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkFrameSample
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkMemorySample
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRoundResult
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepResult

/** 诊断各层测试共用的无凭证输入。 */
public object BenchmarkTestData {
    public fun environment(
        codeId: String = "test-code",
        theme: String = "Original",
    ): BenchmarkEnvironment =
        BenchmarkEnvironment(
            manufacturer = "test-manufacturer",
            model = "test-device",
            apiLevel = 0,
            appVersion = "test-build",
            codeId = codeId,
            buildType = "debug",
            debuggable = true,
            r8Enabled = false,
            theme = theme,
            language = "zh-CN",
        )

    public fun scenario(
        id: String = "settings",
        workloadId: String = "settings-v1",
    ): BenchmarkScenario =
        BenchmarkScenario(
            id = id,
            version = 1,
            workloadId = workloadId,
            scope = BenchmarkScope.UiWorkload,
            measureSteps =
                listOf(
                    BenchmarkStep(
                        id = "open-settings",
                        actionId = "settings.open",
                        parameter = BenchmarkActionParameter.Navigate("settings"),
                        completion = BenchmarkCompletion("settings"),
                    ),
                ),
        )

    public fun frame(
        totalNanos: Long = 10_000_000L,
        timeNanos: Long = 1_000L,
        firstDraw: Boolean = false,
    ): BenchmarkFrameSample =
        BenchmarkFrameSample(
            windowId = "main",
            intendedVsyncNanos = timeNanos,
            firstDraw = firstDraw,
            inputNanos = 0L,
            animationNanos = 1_000_000L,
            layoutMeasureNanos = 2_000_000L,
            drawNanos = 3_000_000L,
            syncNanos = 500_000L,
            commandNanos = 500_000L,
            totalNanos = totalNanos,
        )

    public fun memory(timeNanos: Long = 0L): BenchmarkMemorySample =
        BenchmarkMemorySample(timeNanos, javaUsedBytes = 1024L, nativeHeapBytes = 2048L, pssBytes = 4096L)

    public fun stepResult(
        id: String = "open-settings",
        startNanos: Long = 0L,
        endNanos: Long = 2_000L,
        phase: BenchmarkStepPhase = BenchmarkStepPhase.Measurement,
    ): BenchmarkStepResult =
        BenchmarkStepResult(
            stepId = id,
            actionId = "settings.open",
            targetId = "settings",
            generation = 1L,
            status = BenchmarkStatus.Completed,
            startNanos = startNanos,
            endNanos = endNanos,
            phase = phase,
        )

    public fun report(
        id: String = "test-report",
        status: BenchmarkStatus = BenchmarkStatus.Completed,
    ): BenchmarkReport =
        BenchmarkReport(
            id = id,
            createdAtEpochMillis = 1_000L,
            config = BenchmarkConfig(),
            status = status,
            environment = environment(),
            scenarios = listOf(scenario()),
        )

    /** 一轮已完成的正式测量；帧的单调时间落在测量步骤区间之内。 */
    public fun measuredRound(
        scenario: BenchmarkScenario,
        round: Int = 1,
        frameCount: Int = 120,
        baseNanos: Long = 8_000_000L,
        stepNanos: Long = 10_000L,
    ): BenchmarkRoundResult =
        BenchmarkRoundResult(
            scenarioId = scenario.id,
            scenarioVersion = scenario.version,
            workloadId = scenario.workloadId,
            phase = BenchmarkPhase.Measuring,
            round = round,
            status = BenchmarkStatus.Completed,
            steps = listOf(stepResult()),
            capture =
                BenchmarkCapture(
                    frames =
                        List(frameCount) { index ->
                            frame(totalNanos = baseNanos + index * stepNanos, timeNanos = FRAME_TIME_NANOS)
                        },
                ),
        )

    /** 每个场景都带正式测量轮次的报告。 */
    public fun reportWithRounds(
        id: String = "test-report",
        scenarios: List<BenchmarkScenario> = listOf(scenario()),
        rounds: Int = 3,
    ): BenchmarkReport =
        report(id).copy(
            scenarios = scenarios,
            rounds =
                scenarios.flatMap { scenario ->
                    (1..rounds).map { round -> measuredRound(scenario, round) }
                },
        )

    private const val FRAME_TIME_NANOS: Long = 1_000L
}

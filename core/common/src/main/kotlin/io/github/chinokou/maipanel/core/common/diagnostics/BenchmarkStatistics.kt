package io.github.chinokou.maipanel.core.common.diagnostics

import kotlinx.serialization.Serializable
import kotlin.math.ceil

/** nearest-rank 分位数使用 ceil(p × n) 的一基序号，结果单位保持为纳秒。 */
@Serializable
public data class BenchmarkDistribution(
    public val sampleCount: Int,
    public val medianNanos: Long?,
    public val p90Nanos: Long?,
    public val p95Nanos: Long?,
    public val p99Nanos: Long?,
    public val maximumNanos: Long?,
    public val unstable: Boolean,
    public val method: String = "nearest-rank:ceil(p*n),nanoseconds",
)

public fun benchmarkDistribution(values: List<Long>): BenchmarkDistribution {
    require(values.all { value -> value >= 0L })
    val sorted: List<Long> = values.sorted()

    fun percentile(
        fraction: Double,
        minimum: Int,
    ): Long? = if (sorted.size < minimum) null else sorted[(ceil(fraction * sorted.size).toInt() - 1).coerceAtLeast(0)]
    return BenchmarkDistribution(
        sampleCount = sorted.size,
        medianNanos = percentile(0.5, 1),
        p90Nanos = percentile(0.9, 10),
        p95Nanos = percentile(0.95, 20),
        p99Nanos = percentile(0.99, 100),
        maximumNanos = sorted.lastOrNull(),
        unstable = sorted.size < 100,
    )
}

@Serializable
public data class BenchmarkFrameStatistics(
    public val total: BenchmarkDistribution,
    public val phases: Map<String, BenchmarkDistribution>,
    public val firstDrawFrames: Int,
    public val invalidFrames: Int,
    public val deadlineSamples: Int,
    public val deadlineExceeded: Int?,
    public val slowestFrames: List<BenchmarkFrameSample>,
)

/** 首次绘制单独报告；负耗时无效帧有独立计数，空闲时间不构造帧。 */
public fun benchmarkFrameStatistics(frames: List<BenchmarkFrameSample>): BenchmarkFrameStatistics {
    val valid: List<BenchmarkFrameSample> = frames.filter { frame -> !frame.firstDraw && frame.totalNanos >= 0L }
    val deadlines: List<BenchmarkFrameSample> = valid.filter { frame -> (frame.deadlineNanos ?: -1L) > 0L }

    fun phase(select: (BenchmarkFrameSample) -> Long?): BenchmarkDistribution =
        benchmarkDistribution(valid.mapNotNull(select).filter { value -> value >= 0L })
    return BenchmarkFrameStatistics(
        total = benchmarkDistribution(valid.map { frame -> frame.totalNanos }),
        phases =
            mapOf(
                "input" to phase { frame -> frame.inputNanos },
                "animation" to phase { frame -> frame.animationNanos },
                "layoutMeasure" to phase { frame -> frame.layoutMeasureNanos },
                "draw" to phase { frame -> frame.drawNanos },
                "sync" to phase { frame -> frame.syncNanos },
                "command" to phase { frame -> frame.commandNanos },
                "gpu" to phase { frame -> frame.gpuNanos },
            ),
        firstDrawFrames = frames.count { frame -> frame.firstDraw },
        invalidFrames = frames.count { frame -> !frame.firstDraw && frame.totalNanos < 0L },
        deadlineSamples = deadlines.size,
        deadlineExceeded =
            if (deadlines.isEmpty()) null else deadlines.count { frame -> frame.totalNanos > requireNotNull(frame.deadlineNanos) },
        slowestFrames = valid.sortedByDescending { frame -> frame.totalNanos }.take(5),
    )
}

/** 原始采集完整保存窗口覆盖；统计只取正式动作区间，每个原始帧最多出现一次。 */
public fun BenchmarkRoundResult.measurementFrames(): List<BenchmarkFrameSample> {
    val measurement: List<BenchmarkStepResult> = steps.filter { step -> step.phase == BenchmarkStepPhase.Measurement }
    return capture.frames.filter { frame ->
        measurement.any { step -> frame.intendedVsyncNanos >= step.startNanos && frame.intendedVsyncNanos < step.endNanos }
    }
}

/** 文字、JSON 摘要、页面与比较共用同一正式动作范围。 */
public fun benchmarkRoundStatistics(round: BenchmarkRoundResult): BenchmarkFrameStatistics =
    benchmarkFrameStatistics(round.measurementFrames())

public data class BenchmarkScenarioComparison(
    public val scenarioId: String,
    public val comparable: Boolean,
    public val differences: List<String>,
    public val before: BenchmarkDistribution,
    public val after: BenchmarkDistribution,
    public val medianChangeNanos: Long?,
)

public data class BenchmarkComparison(
    public val beforeId: String,
    public val afterId: String,
    public val environmentChanges: List<String>,
    public val scenarios: List<BenchmarkScenarioComparison>,
)

/** 同时保留不可比较的原因；输入、步骤或设备变化不会生成变化数值。 */
public fun compareBenchmarks(
    before: BenchmarkReport,
    after: BenchmarkReport,
): BenchmarkComparison {
    val changes: MutableList<String> = mutableListOf()
    val previous: BenchmarkEnvironment? = before.environment
    val current: BenchmarkEnvironment? = after.environment
    val sameDevice: Boolean =
        previous != null && current != null &&
            previous.manufacturer == current.manufacturer && previous.model == current.model &&
            previous.apiLevel == current.apiLevel
    if (!sameDevice) changes += "device"
    if (previous?.buildType != current?.buildType) changes += "buildType"
    if (previous?.appVersion != current?.appVersion) changes += "appVersion"
    if (previous?.debuggable != current?.debuggable) changes += "debuggable"
    if (previous?.r8Enabled != current?.r8Enabled) changes += "r8Enabled"
    if (previous?.codeId != current?.codeId) changes += "codeId"
    if (previous?.theme != current?.theme) changes += "theme"
    if (previous?.language != current?.language) changes += "language"
    val observationKeys: Set<String> = previous?.observations.orEmpty().keys + current?.observations.orEmpty().keys
    observationKeys.sorted().forEach { key ->
        if (previous?.observations?.get(key) != current?.observations?.get(key)) changes += key
    }
    val ids: Set<String> = before.scenarios.map { scenario -> scenario.id }.toSet() + after.scenarios.map { scenario -> scenario.id }
    return BenchmarkComparison(
        beforeId = before.id,
        afterId = after.id,
        environmentChanges = changes,
        scenarios =
            ids.sorted().map { id ->
                val oldScenario: BenchmarkScenario? = before.scenarios.firstOrNull { scenario -> scenario.id == id }
                val newScenario: BenchmarkScenario? = after.scenarios.firstOrNull { scenario -> scenario.id == id }
                val oldRounds: List<BenchmarkRoundResult> = before.measuredRounds(id)
                val newRounds: List<BenchmarkRoundResult> = after.measuredRounds(id)
                val differences: MutableList<String> = mutableListOf()
                if (!sameDevice) differences += "device"
                if (before.config.scope != after.config.scope) differences += "scope"
                if (oldScenario == null || newScenario == null) differences += "missing-scenario"
                if (oldScenario?.version != newScenario?.version) differences += "scenario-version"
                if (oldScenario?.workloadId != newScenario?.workloadId) differences += "workload"
                if (oldScenario?.measureSteps != newScenario?.measureSteps) differences += "steps"
                if (oldRounds.map { result -> result.contentMetadata }.toSet() !=
                    newRounds.map { result -> result.contentMetadata }.toSet()
                ) {
                    differences += "content"
                }
                val oldDistribution: BenchmarkDistribution =
                    benchmarkFrameStatistics(
                        oldRounds.flatMap { result ->
                            result.measurementFrames()
                        },
                    ).total
                val newDistribution: BenchmarkDistribution =
                    benchmarkFrameStatistics(
                        newRounds.flatMap { result ->
                            result.measurementFrames()
                        },
                    ).total
                if (oldDistribution.sampleCount == 0 || newDistribution.sampleCount == 0) differences += "no-samples"
                val comparable: Boolean = differences.isEmpty()
                BenchmarkScenarioComparison(
                    scenarioId = id,
                    comparable = comparable,
                    differences = differences,
                    before = oldDistribution,
                    after = newDistribution,
                    medianChangeNanos =
                        if (comparable) requireNotNull(newDistribution.medianNanos) - requireNotNull(oldDistribution.medianNanos) else null,
                )
            },
    )
}

private fun BenchmarkReport.measuredRounds(id: String): List<BenchmarkRoundResult> =
    rounds.filter { result ->
        result.scenarioId == id && result.phase == BenchmarkPhase.Measuring && result.status == BenchmarkStatus.Completed
    }

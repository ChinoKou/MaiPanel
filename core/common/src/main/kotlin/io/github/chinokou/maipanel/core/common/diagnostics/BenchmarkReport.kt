package io.github.chinokou.maipanel.core.common.diagnostics

import kotlinx.serialization.Serializable

/** 缺失值携带原因，不能使用零值代替。 */
@Serializable
public data class BenchmarkObservation(
    public val value: String? = null,
    public val unavailableReason: String? = null,
) {
    init {
        require((value == null) != (unavailableReason == null))
    }
}

@Serializable
public data class BenchmarkEnvironment(
    public val manufacturer: String,
    public val model: String,
    public val apiLevel: Int,
    public val appVersion: String,
    public val codeId: String,
    public val buildType: String,
    public val debuggable: Boolean,
    public val r8Enabled: Boolean,
    public val theme: String,
    public val language: String,
    public val observations: Map<String, BenchmarkObservation> = emptyMap(),
)

/** 时间均为单调时钟纳秒；FrameMetrics 的各阶段可能重叠。 */
@Serializable
public data class BenchmarkFrameSample(
    public val windowId: String,
    public val intendedVsyncNanos: Long,
    public val firstDraw: Boolean,
    public val inputNanos: Long,
    public val animationNanos: Long,
    public val layoutMeasureNanos: Long,
    public val drawNanos: Long,
    public val syncNanos: Long,
    public val commandNanos: Long,
    public val totalNanos: Long,
    public val gpuNanos: Long? = null,
    public val deadlineNanos: Long? = null,
    public val unavailable: Map<String, String> = emptyMap(),
)

@Serializable
public data class BenchmarkMemorySample(
    public val timeNanos: Long,
    public val javaUsedBytes: Long,
    public val nativeHeapBytes: Long,
    public val pssBytes: Long,
    public val gcCount: Long? = null,
    public val gcTimeMillis: Long? = null,
    public val thermalStatus: Int? = null,
    public val unavailable: Map<String, String> = emptyMap(),
)

/** 只记录路径模板与本机实例代号，不记录地址、正文或鉴权信息。 */
@Serializable
public data class BenchmarkRequestEvent(
    public val method: String,
    public val pathTemplate: String,
    public val startNanos: Long,
    public val endNanos: Long,
    public val resultCategory: String,
    public val instanceCode: String,
)

@Serializable
public data class BenchmarkCapture(
    public val frames: List<BenchmarkFrameSample> = emptyList(),
    public val droppedReports: Int = 0,
    public val requests: List<BenchmarkRequestEvent> = emptyList(),
    public val limitations: List<String> = emptyList(),
)

@Serializable
public enum class BenchmarkStatus {
    Running,
    Completed,
    Unavailable,
    Failed,
    Cancelled,
    Interrupted,
    ExternalDriverRequired,
}

@Serializable
public enum class BenchmarkPhase {
    Environment,
    Preparing,
    FirstRun,
    Warmup,
    Measuring,
    Restoring,
    Reporting,
}

@Serializable
public data class BenchmarkEvent(
    public val stepId: String,
    public val targetId: String,
    public val generation: Long,
    public val timeNanos: Long,
    public val kind: BenchmarkEventKind,
    public val signal: BenchmarkSignalKind? = null,
)

@Serializable
public enum class BenchmarkEventKind {
    ActionStarted,
    ActionAccepted,
    ReadySignal,
    ActionCompleted,
}

/** 帧按照 Measurement 步骤的单调时间区间归属，准备和恢复保持独立。 */
@Serializable
public enum class BenchmarkStepPhase {
    Preparation,
    Measurement,
    Restoration,
}

@Serializable
public data class BenchmarkStepResult(
    public val stepId: String,
    public val actionId: String,
    public val targetId: String,
    public val generation: Long,
    public val status: BenchmarkStatus,
    public val startNanos: Long,
    public val endNanos: Long,
    public val events: List<BenchmarkEvent> = emptyList(),
    public val reason: String? = null,
    public val metadata: Map<String, String> = emptyMap(),
    public val phase: BenchmarkStepPhase = BenchmarkStepPhase.Measurement,
)

@Serializable
public data class BenchmarkRoundResult(
    public val scenarioId: String,
    public val scenarioVersion: Int,
    public val workloadId: String,
    public val phase: BenchmarkPhase,
    public val round: Int,
    public val status: BenchmarkStatus,
    public val steps: List<BenchmarkStepResult> = emptyList(),
    public val capture: BenchmarkCapture = BenchmarkCapture(),
    public val memoryBefore: BenchmarkMemorySample? = null,
    public val memoryAfter: BenchmarkMemorySample? = null,
    public val contentMetadata: Map<String, String> = emptyMap(),
    public val reason: String? = null,
)

/** 报告自身完整携带场景版本与输入，历史比较无需读取当前登记表。 */
@Serializable
public data class BenchmarkReport(
    public val id: String,
    public val createdAtEpochMillis: Long,
    public val config: BenchmarkConfig,
    public val status: BenchmarkStatus,
    public val environment: BenchmarkEnvironment? = null,
    public val scenarios: List<BenchmarkScenario> = emptyList(),
    public val rounds: List<BenchmarkRoundResult> = emptyList(),
    public val reason: String? = null,
    public val lastCompletedStepId: String? = null,
    public val formatVersion: Int = 1,
)

@Serializable
public data class BenchmarkReportSummary(
    public val id: String,
    public val createdAtEpochMillis: Long,
    public val status: BenchmarkStatus,
    public val scope: BenchmarkScope,
    public val buildType: String,
    public val scenarioCount: Int,
    public val measuredRounds: Int,
)

public fun BenchmarkReport.summary(): BenchmarkReportSummary =
    BenchmarkReportSummary(
        id = id,
        createdAtEpochMillis = createdAtEpochMillis,
        status = status,
        scope = config.scope,
        buildType = environment?.buildType.orEmpty(),
        scenarioCount = scenarios.size,
        measuredRounds = rounds.count { result -> result.phase == BenchmarkPhase.Measuring },
    )

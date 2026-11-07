package io.github.chinokou.maipanel.core.common.diagnostics

import kotlinx.coroutines.flow.StateFlow

public data class BenchmarkCapabilities(
    public val buildDescription: String,
    public val fixedWorkloadAvailable: Boolean,
    public val liveSessionAvailable: Boolean,
    public val unavailableReason: String? = null,
)

public data class BenchmarkProgress(
    public val runId: String,
    public val phase: BenchmarkPhase,
    public val scenarioId: String? = null,
    public val round: Int = 0,
    public val totalRounds: Int = 0,
    public val stepId: String? = null,
)

public data class BenchmarkState(
    public val capabilities: BenchmarkCapabilities,
    public val scenarios: List<BenchmarkScenario> = emptyList(),
    public val progress: BenchmarkProgress? = null,
    public val history: List<BenchmarkReportSummary> = emptyList(),
    public val latestReportId: String? = null,
    public val notice: String? = null,
    public val lastRunStatus: BenchmarkStatus? = null,
)

public enum class BenchmarkReportFormat {
    Readable,
    Json,
}

/** feature 经此入口启动诊断、读取报告和调用平台导出，不取得 Activity 或文件路径。 */
public interface BenchmarkController {
    public val state: StateFlow<BenchmarkState>

    public fun start(config: BenchmarkConfig)

    public fun cancel()

    public suspend fun refreshHistory()

    public suspend fun report(id: String): BenchmarkReport?

    public suspend fun copyReport(
        id: String,
        format: BenchmarkReportFormat,
    )

    public suspend fun shareReport(id: String)
}

/** Android 采集实现仅在用户启动运行时启用。 */
public interface BenchmarkPlatform {
    public suspend fun environment(
        themeName: String,
        language: String,
    ): BenchmarkEnvironment

    public fun memory(): BenchmarkMemorySample

    public fun beginCapture(enabled: Boolean)

    public suspend fun endCapture(): BenchmarkCapture

    public fun setKeepScreenOn(enabled: Boolean)
}

public interface BenchmarkReportStore {
    public suspend fun save(report: BenchmarkReport)

    public suspend fun read(id: String): BenchmarkReport?

    public suspend fun history(): List<BenchmarkReportSummary>

    public suspend fun recoverInterrupted()
}

public interface BenchmarkReportExporter {
    public suspend fun copy(
        report: BenchmarkReport,
        format: BenchmarkReportFormat,
    )

    public suspend fun share(report: BenchmarkReport)
}

/** 页面宿主为当前运行提供状态保存与恢复，协议不依赖平台导航类型。 */
public interface BenchmarkNavigationBinding {
    public val editInProgress: Boolean

    public fun unavailableReason(preconditionId: String): String?

    public fun captureRestore(): () -> Unit
}

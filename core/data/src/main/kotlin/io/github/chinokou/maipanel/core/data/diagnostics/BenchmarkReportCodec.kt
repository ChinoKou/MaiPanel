package io.github.chinokou.maipanel.core.data.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEnvironment
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkFrameStatistics
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkMemorySample
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportText
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepPhase
import io.github.chinokou.maipanel.core.common.diagnostics.benchmarkRoundStatistics
import io.github.chinokou.maipanel.core.data.LocalJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import javax.inject.Inject

/** 报告与本机设置共用 JSON 配置；文字与 JSON 来自相同结果对象。 */
public class BenchmarkReportCodec
    @Inject
    constructor() {
        public fun encode(report: BenchmarkReport): String = LocalJson.encodeToString(report)

        public fun decode(text: String): BenchmarkReport = LocalJson.decodeFromString<BenchmarkReport>(text)

        public fun readable(report: BenchmarkReport): String = BenchmarkReportText.render(report)

        /** 剪贴板保留统计与步骤结果，逐帧与逐请求记录通过完整文件导出。 */
        public fun clipboardJson(report: BenchmarkReport): String =
            LocalJson.encodeToString(
                ClipboardReport(
                    id = report.id,
                    formatVersion = report.formatVersion,
                    createdAtEpochMillis = report.createdAtEpochMillis,
                    config = report.config,
                    status = report.status,
                    environment = report.environment,
                    scenarios = report.scenarios,
                    reason = report.reason,
                    lastCompletedStepId = report.lastCompletedStepId,
                    rounds =
                        report.rounds.map { round ->
                            ClipboardRound(
                                scenarioId = round.scenarioId,
                                scenarioVersion = round.scenarioVersion,
                                workloadId = round.workloadId,
                                phase = round.phase,
                                round = round.round,
                                status = round.status,
                                statistics = benchmarkRoundStatistics(round).copy(slowestFrames = emptyList()),
                                droppedReports = round.capture.droppedReports,
                                requestCount = round.capture.requests.size,
                                memoryBefore = round.memoryBefore,
                                memoryAfter = round.memoryAfter,
                                limitations = round.capture.limitations,
                                contentMetadata = round.contentMetadata,
                                reason = round.reason,
                                steps =
                                    round.steps.map { step ->
                                        ClipboardStep(
                                            id = step.stepId,
                                            targetId = step.targetId,
                                            generation = step.generation,
                                            status = step.status,
                                            phase = step.phase,
                                            durationNanos = step.endNanos - step.startNanos,
                                            readinessNanos =
                                                step.events
                                                    .mapNotNull { event ->
                                                        event.signal?.let { signal -> signal to event.timeNanos }
                                                    }.toMap(),
                                            reason = step.reason,
                                        )
                                    },
                            )
                        },
                ),
            )
    }

@Serializable
private data class ClipboardReport(
    val id: String,
    val formatVersion: Int,
    val createdAtEpochMillis: Long,
    val config: BenchmarkConfig,
    val status: BenchmarkStatus,
    val environment: BenchmarkEnvironment?,
    val scenarios: List<BenchmarkScenario>,
    val rounds: List<ClipboardRound>,
    val reason: String?,
    val lastCompletedStepId: String?,
    val rawFramesOmitted: Boolean = true,
    val rawRequestsOmitted: Boolean = true,
)

@Serializable
private data class ClipboardRound(
    val scenarioId: String,
    val scenarioVersion: Int,
    val workloadId: String,
    val phase: BenchmarkPhase,
    val round: Int,
    val status: BenchmarkStatus,
    val statistics: BenchmarkFrameStatistics,
    val droppedReports: Int,
    val requestCount: Int,
    val memoryBefore: BenchmarkMemorySample?,
    val memoryAfter: BenchmarkMemorySample?,
    val limitations: List<String>,
    val contentMetadata: Map<String, String>,
    val steps: List<ClipboardStep>,
    val reason: String?,
)

@Serializable
private data class ClipboardStep(
    val id: String,
    val targetId: String,
    val generation: Long,
    val status: BenchmarkStatus,
    val phase: BenchmarkStepPhase,
    val durationNanos: Long,
    val readinessNanos: Map<BenchmarkSignalKind, Long>,
    val reason: String?,
)

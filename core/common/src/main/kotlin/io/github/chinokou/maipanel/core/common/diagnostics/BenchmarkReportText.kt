package io.github.chinokou.maipanel.core.common.diagnostics

import java.util.Locale

/** 可读报告保留身份、缺失原因与各轮统计；逐帧数据由 JSON 文件提供。 */
public object BenchmarkReportText {
    public fun render(report: BenchmarkReport): String =
        buildString {
            appendLine("MaiPanel benchmark ${report.id}")
            appendLine(
                "status=${report.status}; scope=${report.config.scope.reportId}; rounds=${report.config.rounds}; warmup=${report.config.warmupRounds}",
            )
            appendLine("createdAtEpochMillis=${report.createdAtEpochMillis}; format=${report.formatVersion}")
            report.reason?.let { reason -> appendLine("reason=$reason") }
            report.lastCompletedStepId?.let { step -> appendLine("lastCompletedStep=$step") }
            report.environment?.let { environment ->
                appendLine("device=${environment.manufacturer} ${environment.model}; api=${environment.apiLevel}")
                appendLine(
                    "app=${environment.appVersion}; code=${environment.codeId}; build=${environment.buildType}; R8=${environment.r8Enabled}; debug=${environment.debuggable}",
                )
                appendLine("theme=${environment.theme}; language=${environment.language}")
                environment.observations.toSortedMap().forEach { (name, observation) ->
                    appendLine("$name=${observation.value ?: "Unavailable: ${observation.unavailableReason}"}")
                }
            }
            appendLine("statistics=nearest-rank ceil(p*n); units=nanoseconds; first-draw excluded; phase durations overlap")
            appendLine("minimum samples: P90=10, P95=20, P99=100; smaller samples remain unavailable")
            report.scenarios.forEach { scenario ->
                appendLine()
                appendLine(
                    "scenario=${scenario.id}; version=${scenario.version}; workload=${scenario.workloadId}; scope=${scenario.scope.reportId}",
                )
                appendLine("steps=${scenario.measureSteps.joinToString { step -> step.id }}")
                report.rounds.filter { result -> result.scenarioId == scenario.id }.forEach { round ->
                    val statistics: BenchmarkFrameStatistics = benchmarkRoundStatistics(round)
                    appendLine(
                        "${round.phase} round=${round.round}; status=${round.status}; samples=${statistics.total.sampleCount}; droppedReports=${round.capture.droppedReports}",
                    )
                    appendLine(distributionText(statistics.total))
                    appendLine(
                        "firstDraw=${statistics.firstDrawFrames}; invalidFrames=${statistics.invalidFrames}; deadlineSamples=${statistics.deadlineSamples}; deadlineExceeded=${statistics.deadlineExceeded ?: "Unavailable"}",
                    )
                    statistics.phases.forEach { (name, distribution) -> appendLine("$name: ${distributionText(distribution)}") }
                    round.reason?.let { reason -> appendLine("reason=$reason") }
                    round.capture.limitations.forEach { limitation -> appendLine("coverage=$limitation") }
                    round.contentMetadata.toSortedMap().forEach { (name, value) -> appendLine("content.$name=$value") }
                    round.steps.forEach { step ->
                        appendLine(
                            "step=${step.stepId}; phase=${step.phase}; status=${step.status}; generation=${step.generation}; elapsedNs=${step.endNanos - step.startNanos}; reason=${step.reason.orEmpty()}",
                        )
                        step.metadata.toSortedMap().forEach { (key, value) -> appendLine("step.input.$key=$value") }
                        val readiness = step.events.filter { event -> event.kind == BenchmarkEventKind.ReadySignal }
                        appendLine("readinessNs=${readiness.joinToString { event -> "${event.signal}=${event.timeNanos}" }}")
                    }
                    statistics.slowestFrames.forEach { frame ->
                        appendLine(
                            "slowFrame: window=${frame.windowId}; vsyncNs=${frame.intendedVsyncNanos}; totalNs=${frame.totalNanos}; layoutNs=${frame.layoutMeasureNanos}; drawNs=${frame.drawNanos}; gpuNs=${frame.gpuNanos ?: "Unavailable"}",
                        )
                    }
                    round.memoryBefore?.let { memory -> appendLine("memoryBefore=$memory") }
                    round.memoryAfter?.let { memory -> appendLine("memoryAfter=$memory") }
                    round.capture.requests.groupBy { request -> "${request.method} ${request.pathTemplate}" }.forEach { (path, requests) ->
                        val durations = benchmarkDistribution(requests.map { request -> request.endNanos - request.startNanos })
                        appendLine("requests=$path; count=${requests.size}; ${distributionText(durations)}")
                    }
                }
            }
        }

    public fun renderComparison(comparison: BenchmarkComparison): String =
        buildString {
            appendLine("${comparison.beforeId} → ${comparison.afterId}")
            appendLine("environment changes: ${comparison.environmentChanges.joinToString().ifEmpty { "none" }}")
            comparison.scenarios.forEach { scenario ->
                appendLine("${scenario.scenarioId}: comparable=${scenario.comparable}; differences=${scenario.differences.joinToString()}")
                appendLine("before: ${distributionText(scenario.before)}")
                appendLine("after: ${distributionText(scenario.after)}")
                appendLine("median change ns=${scenario.medianChangeNanos ?: "Unavailable"}")
            }
        }

    private fun distributionText(distribution: BenchmarkDistribution): String =
        "medianNs=${distribution.medianNanos ?: "Unavailable"}; P90ns=${distribution.p90Nanos ?: "Unavailable"}; " +
            "P95ns=${distribution.p95Nanos ?: "Unavailable"}; P99ns=${distribution.p99Nanos ?: "Unavailable"}; " +
            "maximumNs=${distribution.maximumNanos ?: "Unavailable"}; unstable=${distribution.unstable}"

    /** 界面摘要使用毫秒；完整文字与 JSON 始终保留纳秒原值。 */
    public fun milliseconds(nanos: Long?): String =
        if (nanos == null) "Unavailable" else String.format(Locale.ROOT, "%.3f ms", nanos / 1_000_000.0)
}

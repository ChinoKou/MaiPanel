package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportStore
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportSummary
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.summary
import java.io.IOException

public class InMemoryBenchmarkReportStore : BenchmarkReportStore {
    public val reports: MutableMap<String, BenchmarkReport> = linkedMapOf()
    public var saves: Int = 0
        private set
    public var recoveries: Int = 0
        private set
    public var recoveryFailure: IOException? = null
    public var historyFailure: IOException? = null
    public var saveFailureFromCall: Int? = null

    override suspend fun save(report: BenchmarkReport) {
        if (saveFailureFromCall?.let { firstFailure -> saves + 1 >= firstFailure } == true) throw IOException("测试报告保存失败")
        reports[report.id] = report
        saves += 1
    }

    override suspend fun read(id: String): BenchmarkReport? = reports[id]

    override suspend fun history(): List<BenchmarkReportSummary> {
        historyFailure?.let { failure -> throw failure }
        return reports.values.sortedByDescending { report -> report.createdAtEpochMillis }.map { report -> report.summary() }
    }

    override suspend fun recoverInterrupted() {
        recoveryFailure?.let { failure -> throw failure }
        recoveries += 1
        reports.replaceAll { _, report ->
            if (report.status == BenchmarkStatus.Running) report.copy(status = BenchmarkStatus.Interrupted) else report
        }
    }
}

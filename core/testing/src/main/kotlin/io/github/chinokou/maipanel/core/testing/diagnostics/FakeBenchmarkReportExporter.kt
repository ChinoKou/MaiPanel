package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportExporter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat

public class FakeBenchmarkReportExporter : BenchmarkReportExporter {
    public val copies: MutableList<Pair<BenchmarkReport, BenchmarkReportFormat>> = mutableListOf()
    public val shares: MutableList<BenchmarkReport> = mutableListOf()

    override suspend fun copy(
        report: BenchmarkReport,
        format: BenchmarkReportFormat,
    ) {
        copies += report to format
    }

    override suspend fun share(report: BenchmarkReport) {
        shares += report
    }
}

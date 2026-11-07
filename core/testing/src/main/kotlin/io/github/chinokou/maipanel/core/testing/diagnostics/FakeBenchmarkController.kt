package io.github.chinokou.maipanel.core.testing.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapabilities
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkController
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

public class FakeBenchmarkController : BenchmarkController {
    public val mutableState: MutableStateFlow<BenchmarkState> =
        MutableStateFlow(
            BenchmarkState(
                capabilities = BenchmarkCapabilities("test debug", fixedWorkloadAvailable = true, liveSessionAvailable = false),
                scenarios = listOf(BenchmarkTestData.scenario()),
            ),
        )
    override val state: StateFlow<BenchmarkState> = mutableState.asStateFlow()
    public val started: MutableList<BenchmarkConfig> = mutableListOf()
    public val reports: MutableMap<String, BenchmarkReport> = linkedMapOf()
    public val copies: MutableList<Pair<String, BenchmarkReportFormat>> = mutableListOf()
    public val sharedIds: MutableList<String> = mutableListOf()
    public var cancellations: Int = 0
        private set
    public var refreshes: Int = 0
        private set
    public var storageFailure: IOException? = null

    override fun start(config: BenchmarkConfig) {
        started += config
    }

    override fun cancel() {
        cancellations += 1
    }

    override suspend fun refreshHistory() {
        storageFailure?.let { error -> throw error }
        refreshes += 1
    }

    override suspend fun report(id: String): BenchmarkReport? {
        storageFailure?.let { error -> throw error }
        return reports[id]
    }

    override suspend fun copyReport(
        id: String,
        format: BenchmarkReportFormat,
    ) {
        storageFailure?.let { error -> throw error }
        copies += id to format
    }

    override suspend fun shareReport(id: String) {
        storageFailure?.let { error -> throw error }
        sharedIds += id
    }
}

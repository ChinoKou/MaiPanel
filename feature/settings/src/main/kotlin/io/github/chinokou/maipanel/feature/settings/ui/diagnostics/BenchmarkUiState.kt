package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportSummary
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkState

/** 性能基准的内部页面；顶层返回与系统返回都回到上一页（docs/ARCHITECTURE.md §11.5 第 8 条）。 */
internal enum class BenchmarkPage {
    /** 测试配置、场景选择与最近结果。 */
    Overview,

    /** 一次运行的报告。 */
    Report,

    /** 全部历史报告。 */
    History,

    /** 为当前报告挑选比较对象。 */
    ComparisonPicker,
}

/** 报告操作的一次性结果；页面播报后请求清除。 */
internal enum class BenchmarkUiMessage {
    Copied,
    ShareOpened,
    ReportMissing,
    StorageError,
}

/** 一次比较的输入报告与比较结果。 */
internal data class BenchmarkComparisonState(
    val baseline: BenchmarkReport,
    val comparison: BenchmarkComparison,
)

/** 开始前可调整的测试配置。 */
internal data class BenchmarkConfigState(
    val scope: BenchmarkScope = BenchmarkScope.UiWorkload,
    val rounds: Int = DEFAULT_ROUNDS,
    val themeName: String? = null,
    val darkTheme: Boolean? = null,
    val deselectedScenarioIds: Set<String> = emptySet(),
) {
    companion object {
        /** 默认正式测量轮数。 */
        const val DEFAULT_ROUNDS: Int = 5

        /** 可选的正式测量轮数。 */
        val roundChoices: List<Int> = listOf(1, 3, 5, 10)

        /** 每轮之前的预热轮数，报告按实际值保留。 */
        const val WARMUP_ROUNDS: Int = 1
    }
}

/**
 * 性能基准页面状态。
 *
 * 运行器状态由 app 注入的控制器提供，配置、当前页面与报告读取状态属于页面自己。
 */
internal data class BenchmarkUiState(
    val runner: BenchmarkState,
    val config: BenchmarkConfigState = BenchmarkConfigState(),
    val page: BenchmarkPage = BenchmarkPage.Overview,
    val reportId: String? = null,
    val report: BenchmarkReport? = null,
    val comparison: BenchmarkComparisonState? = null,
    val busy: Boolean = false,
    val message: BenchmarkUiMessage? = null,
) {
    /** 当前测试类型下的全部场景。 */
    val scenariosInScope: List<BenchmarkScenario>
        get() = runner.scenarios.filter { scenario -> scenario.scope == config.scope }

    /** 可以由应用内动作自动执行的场景。 */
    val automaticScenarios: List<BenchmarkScenario>
        get() = scenariosInScope.filterNot { scenario -> scenario.externalDriverRequired }

    /** 本次测试实际执行的场景。 */
    val selectedScenarios: List<BenchmarkScenario>
        get() = automaticScenarios.filterNot { scenario -> scenario.id in config.deselectedScenarioIds }

    /** 一轮正式测量要执行的动作步数。 */
    val measurementSteps: Int
        get() = selectedScenarios.sumOf { scenario -> scenario.measureSteps.size }

    /** 当前测试类型是否可用。 */
    val scopeAvailable: Boolean
        get() =
            when (config.scope) {
                BenchmarkScope.UiWorkload -> runner.capabilities.fixedWorkloadAvailable
                BenchmarkScope.LiveSession -> runner.capabilities.liveSessionAvailable
            }

    /** 是否已有一次运行在进行。 */
    val running: Boolean
        get() = runner.progress != null

    /** 现在可以开始测试。 */
    val canStart: Boolean
        get() = !running && scopeAvailable && selectedScenarios.isNotEmpty()

    /** 可以被选中作为比较对象的历史报告。 */
    val comparisonCandidates: List<BenchmarkReportSummary>
        get() = runner.history.filter { summary -> summary.id != reportId }
}

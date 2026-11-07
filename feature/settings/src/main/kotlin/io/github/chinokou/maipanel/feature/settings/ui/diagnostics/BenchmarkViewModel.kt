package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkController
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkState
import io.github.chinokou.maipanel.core.common.diagnostics.compareBenchmarks
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.io.IOException
import javax.inject.Inject

/**
 * 页面自己持有的状态；运行器状态由 app 注入的控制器提供。
 *
 * 配置在页面之间保留，读取报告时只替换报告相关字段。
 */
private data class BenchmarkOwnState(
    val config: BenchmarkConfigState = BenchmarkConfigState(),
    val page: BenchmarkPage = BenchmarkPage.Overview,
    val reportId: String? = null,
    val report: BenchmarkReport? = null,
    val comparison: BenchmarkComparisonState? = null,
    val busy: Boolean = false,
    val message: BenchmarkUiMessage? = null,
)

/** 运行器独立于页面，ViewModel 只负责配置、页面流转与结果读取。 */
@HiltViewModel
internal class BenchmarkViewModel
    @Inject
    constructor(
        private val controller: BenchmarkController,
    ) : ViewModel() {
        private val own: MutableStateFlow<BenchmarkOwnState> = MutableStateFlow(BenchmarkOwnState())

        /** 页面状态：运行器状态与页面自己的状态合并。 */
        val state: StateFlow<BenchmarkUiState> =
            combine(controller.state, own) { runner: BenchmarkState, ownState: BenchmarkOwnState ->
                BenchmarkUiState(
                    runner = runner,
                    config = ownState.config,
                    page = ownState.page,
                    reportId = ownState.reportId,
                    report = ownState.report,
                    comparison = ownState.comparison,
                    busy = ownState.busy,
                    message = ownState.message,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = BenchmarkUiState(runner = controller.state.value),
            )
        private var operationJob: Job? = null
        private var operationToken: Long = 0L

        init {
            refreshHistory()
        }

        /** 切换测试类型；两种测试类型的场景集合互不相同，回到全部场景。 */
        fun selectScope(scope: BenchmarkScope) {
            own.update { state ->
                state.copy(config = state.config.copy(scope = scope, deselectedScenarioIds = emptySet()))
            }
        }

        fun selectRounds(rounds: Int) {
            require(rounds in MIN_ROUNDS..MAX_ROUNDS) { "轮数超出允许范围：$rounds" }
            own.update { state -> state.copy(config = state.config.copy(rounds = rounds)) }
        }

        fun selectTheme(themeName: String?) {
            require(themeName == null || themeName in THEME_NAMES) { "未知的主题：$themeName" }
            own.update { state -> state.copy(config = state.config.copy(themeName = themeName)) }
        }

        fun selectDarkTheme(darkTheme: Boolean?) {
            own.update { state -> state.copy(config = state.config.copy(darkTheme = darkTheme)) }
        }

        /** 开关单个场景；关闭的场景不参与下一次测试。 */
        fun setScenarioEnabled(
            scenarioId: String,
            enabled: Boolean,
        ) {
            own.update { state ->
                val deselected: Set<String> =
                    if (enabled) {
                        state.config.deselectedScenarioIds - scenarioId
                    } else {
                        state.config.deselectedScenarioIds + scenarioId
                    }
                state.copy(config = state.config.copy(deselectedScenarioIds = deselected))
            }
        }

        /** 按当前配置开始一次测试。 */
        fun start() {
            val current: BenchmarkUiState = state.value
            check(current.canStart) { "当前配置不能开始测试" }
            val automatic: List<String> = current.automaticScenarios.map { scenario -> scenario.id }
            val selected: List<String> = current.selectedScenarios.map { scenario -> scenario.id }
            val uiWorkload: Boolean = current.config.scope == BenchmarkScope.UiWorkload
            controller.start(
                BenchmarkConfig(
                    scope = current.config.scope,
                    scenarioIds = if (selected.size == automatic.size) emptySet() else selected.toSet(),
                    rounds = current.config.rounds,
                    warmupRounds = BenchmarkConfigState.WARMUP_ROUNDS,
                    themeName = current.config.themeName.takeIf { uiWorkload },
                    darkTheme = current.config.darkTheme.takeIf { uiWorkload },
                ),
            )
            own.update { state ->
                state.copy(
                    page = BenchmarkPage.Overview,
                    reportId = null,
                    report = null,
                    comparison = null,
                    message = null,
                )
            }
        }

        fun stop() {
            controller.cancel()
        }

        fun openHistory() {
            own.update { state -> state.copy(page = BenchmarkPage.History, comparison = null, message = null) }
        }

        fun closeHistory() {
            own.update { state -> state.copy(page = BenchmarkPage.Overview, message = null) }
        }

        fun openComparisonPicker() {
            own.update { state -> state.copy(page = BenchmarkPage.ComparisonPicker, message = null) }
        }

        fun closeComparisonPicker() {
            own.update { state -> state.copy(page = BenchmarkPage.Report, message = null) }
        }

        /** 打开一次运行报告。 */
        fun openReport(id: String) {
            own.update { state ->
                state.copy(
                    page = BenchmarkPage.Report,
                    reportId = id,
                    report = null,
                    comparison = null,
                    message = null,
                )
            }
            launchOperation {
                val report: BenchmarkReport? = controller.report(id)
                own.update { state ->
                    state.copy(
                        report = report,
                        message = if (report == null) BenchmarkUiMessage.ReportMissing else null,
                    )
                }
            }
        }

        /** 从报告返回配置页。 */
        fun closeReport() {
            operationJob?.cancel()
            own.update { state ->
                state.copy(
                    page = BenchmarkPage.Overview,
                    reportId = null,
                    report = null,
                    comparison = null,
                    message = null,
                )
            }
        }

        /** 与更早的一次运行比较当前报告。 */
        fun compare(baselineId: String) {
            val current: BenchmarkReport = checkNotNull(state.value.report) { "没有正在查看的报告" }
            own.update { state -> state.copy(page = BenchmarkPage.Report) }
            launchOperation {
                val baseline: BenchmarkReport? = controller.report(baselineId)
                if (baseline == null) {
                    own.update { state -> state.copy(message = BenchmarkUiMessage.ReportMissing) }
                    return@launchOperation
                }
                val comparison: BenchmarkComparison = compareBenchmarks(baseline, current)
                own.update { state ->
                    state.copy(comparison = BenchmarkComparisonState(baseline, comparison), message = null)
                }
            }
        }

        fun refreshHistory() {
            launchOperation { controller.refreshHistory() }
        }

        fun copy(format: BenchmarkReportFormat) {
            val report: BenchmarkReport = checkNotNull(state.value.report) { "没有正在查看的报告" }
            launchOperation {
                controller.copyReport(report.id, format)
                own.update { state -> state.copy(message = BenchmarkUiMessage.Copied) }
            }
        }

        fun share() {
            val report: BenchmarkReport = checkNotNull(state.value.report) { "没有正在查看的报告" }
            launchOperation {
                controller.shareReport(report.id)
                own.update { state -> state.copy(message = BenchmarkUiMessage.ShareOpened) }
            }
        }

        /** 串行执行一次读取或导出操作；过期的操作不覆盖新操作的状态。 */
        private fun launchOperation(block: suspend () -> Unit) {
            operationJob?.cancel()
            val token: Long = ++operationToken
            operationJob =
                viewModelScope.launch {
                    own.update { state -> state.copy(busy = true, message = null) }
                    try {
                        block()
                    } catch (_: IOException) {
                        failOperation(token)
                    } catch (_: SerializationException) {
                        failOperation(token)
                    } finally {
                        if (token == operationToken) {
                            own.update { state -> state.copy(busy = false) }
                        }
                    }
                }
        }

        private fun failOperation(token: Long) {
            if (token == operationToken) {
                own.update { state -> state.copy(message = BenchmarkUiMessage.StorageError) }
            }
        }

        private companion object {
            private const val MIN_ROUNDS: Int = 1
            private const val MAX_ROUNDS: Int = 20
            private val THEME_NAMES: Set<String> = setOf("Original", "Millennium")
        }
    }

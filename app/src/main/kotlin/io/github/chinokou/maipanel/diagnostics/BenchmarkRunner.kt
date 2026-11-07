package io.github.chinokou.maipanel.diagnostics

import io.github.chinokou.maipanel.BuildConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapabilities
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkController
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkNavigationBinding
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPlatform
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkProgress
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportExporter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportStore
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRoundResult
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenarioProvider
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkState
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepResult
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkWorkloadSource
import io.github.chinokou.maipanel.core.common.diagnostics.measurementFrames
import io.github.chinokou.maipanel.core.common.diagnostics.summary
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkActionRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** 固定内容的显示状态只影响诊断宿主，不写入应用偏好。 */
internal data class BenchmarkPresentation(
    val runId: String,
    val theme: String = "Original",
    val darkTheme: Boolean = false,
)

/** 每次固定内容运行独立登记动作，生产页面与上次运行无法满足本次宿主握手。 */
private class BenchmarkFixedSession(
    val runId: String,
) {
    val actions: BenchmarkActionRegistry = BenchmarkActionRegistry()
    val ready: CompletableDeferred<Unit> = CompletableDeferred()
    var binding: BenchmarkNavigationBinding? = null
    var metadata: () -> Map<String, String> = { emptyMap() }
}

/** 运行状态独立于 Navigation 3 entry，离开结果页仍会继续执行。 */
@Singleton
internal class BenchmarkRunner
    @Inject
    constructor(
        private val platform: BenchmarkPlatform,
        private val store: BenchmarkReportStore,
        private val exporter: BenchmarkReportExporter,
        private val source: BenchmarkWorkloadSource,
        private val logger: Logger,
        providers: Set<@JvmSuppressWildcards BenchmarkScenarioProvider>,
    ) : BenchmarkController {
        val actions: BenchmarkActionRegistry = BenchmarkActionRegistry()
        private var fixedSession: BenchmarkFixedSession? = null
        private var executingActions: BenchmarkActionRegistry = actions
        private var interruptedRound: BenchmarkRoundResult? = null

        fun fixedActions(runId: String): BenchmarkActionRegistry =
            checkNotNull(fixedSession)
                .also { session ->
                    check(session.runId == runId) { "固定负载宿主与当前运行身份不一致" }
                }.actions

        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val scenarios: List<BenchmarkScenario> =
            providers
                .flatMap { provider ->
                    provider.scenarios
                }.sortedBy { scenario -> scenario.id }
        private val mutableState: MutableStateFlow<BenchmarkState> =
            MutableStateFlow(
                BenchmarkState(
                    capabilities = BenchmarkCapabilities(BuildConfig.BUILD_TYPE, source.available, false),
                    scenarios = scenarios,
                ),
            )
        override val state: StateFlow<BenchmarkState> = mutableState.asStateFlow()
        private val mutablePresentation: MutableStateFlow<BenchmarkPresentation?> = MutableStateFlow(null)
        val presentation: StateFlow<BenchmarkPresentation?> = mutablePresentation.asStateFlow()

        fun chromePresentation(): BenchmarkPresentation = presentation.value ?: BenchmarkPresentation("live", themeName, darkTheme)

        private var job: Job? = null
        private var navigation: BenchmarkNavigationBinding? = null
        private var themeName: String = "Original"
        private var language: String = "und"
        private var darkTheme: Boolean = false
        private var sessionEditing: Boolean = false
        private var cancelReason: String = "用户停止"
        private var activeScope: BenchmarkScope? = null
        private var contentMetadata: () -> Map<String, String> = { emptyMap() }
        private val initialization: Job
        private var unsavedReport: BenchmarkReport? = null

        init {
            check(scenarios.map { scenario -> scenario.id }.distinct().size == scenarios.size)
            initialization =
                scope.launch {
                    try {
                        store.recoverInterrupted()
                    } catch (failure: IOException) {
                        mutableState.update { state ->
                            state.copy(notice = "读取中断报告失败，请检查本机存储。", lastRunStatus = BenchmarkStatus.Failed)
                        }
                    }
                    refreshHistory()
                }
        }

        fun updateEnvironment(
            themeName: String,
            language: String,
            liveAvailable: Boolean,
            darkTheme: Boolean = false,
            sessionEditing: Boolean = false,
        ) {
            this.themeName = themeName
            this.language = language
            this.darkTheme = darkTheme
            this.sessionEditing = sessionEditing
            mutableState.update { state ->
                state.copy(capabilities = state.capabilities.copy(liveSessionAvailable = liveAvailable))
            }
            if (!liveAvailable && activeScope == BenchmarkScope.LiveSession) cancel("实例会话变化")
        }

        fun setWorkloadTheme(theme: String) {
            require(theme == "Original" || theme == "Millennium")
            mutablePresentation.update { presentation -> presentation?.copy(theme = theme) }
        }

        fun bindNavigation(
            binding: BenchmarkNavigationBinding,
            runId: String? = null,
            metadata: () -> Map<String, String>,
        ): AutoCloseable {
            if (runId != null) {
                val session = checkNotNull(fixedSession)
                check(session.runId == runId)
                session.binding = binding
                session.metadata = metadata
                session.ready.complete(Unit)
                return AutoCloseable {
                    if (session.binding === binding) session.binding = null
                }
            }
            navigation = binding
            contentMetadata = metadata
            return AutoCloseable {
                if (navigation === binding) {
                    navigation = null
                    contentMetadata = { emptyMap() }
                }
            }
        }

        override fun start(config: BenchmarkConfig) {
            if (job?.isActive == true) return
            val unavailable: String? =
                when {
                    config.scope == BenchmarkScope.UiWorkload && !source.available -> "当前构建未打包固定内容，请使用 diagnostic 构建。"
                    config.scope == BenchmarkScope.LiveSession && !state.value.capabilities.liveSessionAvailable -> "当前实例尚未连接。"
                    navigation?.editInProgress == true || sessionEditing -> "存在尚未结束的编辑，请完成编辑后开始。"
                    else -> null
                }
            if (unavailable != null) {
                mutableState.update { state -> state.copy(notice = unavailable) }
                return
            }
            cancelReason = "用户停止"
            activeScope = config.scope
            job = scope.launch { run(config) }
        }

        override fun cancel() {
            cancel("用户停止")
        }

        fun cancel(reason: String) {
            cancelReason = reason
            job?.cancel()
        }

        override suspend fun refreshHistory() {
            try {
                val history =
                    store.history().filterNot { summary -> summary.id == unsavedReport?.id } +
                        listOfNotNull(unsavedReport?.summary())
                mutableState.update { state -> state.copy(history = history) }
            } catch (failure: IOException) {
                mutableState.update { state ->
                    state.copy(notice = "读取报告历史失败，请检查本机存储。", lastRunStatus = BenchmarkStatus.Failed)
                }
            }
        }

        override suspend fun report(id: String): BenchmarkReport? =
            try {
                unsavedReport?.takeIf { report -> report.id == id } ?: store.read(id)
            } catch (failure: IOException) {
                mutableState.update { state -> state.copy(notice = "读取报告失败，请检查本机存储。") }
                null
            }

        override suspend fun copyReport(
            id: String,
            format: BenchmarkReportFormat,
        ) {
            val report: BenchmarkReport =
                unsavedReport?.takeIf { report -> report.id == id }
                    ?: store.read(id) ?: throw IOException("报告不存在")
            exporter.copy(report, format)
        }

        override suspend fun shareReport(id: String) {
            val report: BenchmarkReport =
                unsavedReport?.takeIf { report -> report.id == id }
                    ?: store.read(id) ?: throw IOException("报告不存在")
            exporter.share(report)
        }

        private suspend fun run(config: BenchmarkConfig) {
            val selected: List<BenchmarkScenario> =
                scenarios.filter { scenario ->
                    scenario.scope == config.scope && (config.scenarioIds.isEmpty() || scenario.id in config.scenarioIds)
                }
            require(selected.isNotEmpty()) { "没有选择可执行场景" }
            val runId: String = UUID.randomUUID().toString()
            val session: BenchmarkFixedSession? = if (config.scope == BenchmarkScope.UiWorkload) BenchmarkFixedSession(runId) else null
            fixedSession = session
            executingActions = session?.actions ?: actions
            interruptedRound = null
            val restoreNavigation: (() -> Unit)? = if (config.scope == BenchmarkScope.LiveSession) navigation?.captureRestore() else null
            var report: BenchmarkReport =
                BenchmarkReport(runId, System.currentTimeMillis(), config, BenchmarkStatus.Running, scenarios = selected)
            var finalStatus: BenchmarkStatus = BenchmarkStatus.Failed
            var finalReason: String? = "运行未完成"
            try {
                progress(runId, BenchmarkPhase.Environment)
                initialization.join()
                platform.setKeepScreenOn(true)
                store.save(report)
                val actualTheme: String = if (config.scope == BenchmarkScope.UiWorkload) config.themeName ?: themeName else themeName
                report = report.copy(environment = platform.environment(actualTheme, language))
                store.save(report)
                if (config.scope == BenchmarkScope.UiWorkload) {
                    mutablePresentation.value = BenchmarkPresentation(runId, actualTheme, config.darkTheme ?: darkTheme)
                }
                val hostReady: Boolean =
                    withTimeoutOrNull(10_000L) {
                        session?.ready?.await()
                        executingActions.awaitAction("nav.home")
                        true
                    } ?: false
                if (!hostReady) {
                    finalStatus = BenchmarkStatus.Unavailable
                    finalReason = "导航宿主没有登记动作"
                    return
                }
                for (scenario in selected) {
                    val unavailableReason: String? =
                        scenario.preconditions.firstNotNullOfOrNull { precondition ->
                            val binding: BenchmarkNavigationBinding? = session?.binding ?: navigation
                            binding?.unavailableReason(precondition) ?: if (binding == null) "场景没有活动导航宿主" else null
                        }
                    val phases: List<Pair<BenchmarkPhase, Int>> =
                        listOf(
                            BenchmarkPhase.FirstRun to 1,
                            BenchmarkPhase.Warmup to config.warmupRounds,
                            BenchmarkPhase.Measuring to config.rounds,
                        )
                    for ((phase, rounds) in phases) {
                        repeat(rounds) { roundIndex ->
                            val result: BenchmarkRoundResult =
                                if (unavailableReason != null) {
                                    BenchmarkRoundResult(
                                        scenarioId = scenario.id,
                                        scenarioVersion = scenario.version,
                                        workloadId = scenario.workloadId,
                                        phase = phase,
                                        round = roundIndex + 1,
                                        status = BenchmarkStatus.Unavailable,
                                        reason = unavailableReason,
                                    )
                                } else if (scenario.externalDriverRequired) {
                                    BenchmarkRoundResult(
                                        scenario.id,
                                        scenario.version,
                                        scenario.workloadId,
                                        phase,
                                        roundIndex + 1,
                                        BenchmarkStatus.ExternalDriverRequired,
                                        reason = "需要外部输入驱动",
                                    )
                                } else {
                                    runRound(runId, scenario, phase, roundIndex + 1, rounds)
                                }
                            report =
                                report.copy(
                                    rounds = report.rounds + result,
                                    lastCompletedStepId =
                                        result.steps.lastOrNull { step -> step.status == BenchmarkStatus.Completed }?.stepId
                                            ?: report.lastCompletedStepId,
                                )
                            store.save(report)
                            currentCoroutineContext().ensureActive()
                        }
                    }
                }
                finalStatus =
                    when {
                        report.rounds.any { round -> round.status == BenchmarkStatus.Failed } -> BenchmarkStatus.Failed

                        report.rounds.any { round -> round.status == BenchmarkStatus.Unavailable } -> BenchmarkStatus.Unavailable

                        report.rounds.all { round ->
                            round.status == BenchmarkStatus.ExternalDriverRequired
                        } -> BenchmarkStatus.ExternalDriverRequired

                        else -> BenchmarkStatus.Completed
                    }
                finalReason = null
            } catch (cancelled: CancellationException) {
                finalStatus = BenchmarkStatus.Cancelled
                finalReason = cancelReason
            } catch (failure: IOException) {
                finalStatus = BenchmarkStatus.Failed
                finalReason = "保存报告失败，请检查存储空间。"
            } catch (failure: RuntimeException) {
                // 编程错误保留异常类型后继续抛出，报告不记录可能包含业务数据的异常正文。
                finalStatus = BenchmarkStatus.Failed
                finalReason = "运行发生内部错误：${failure.javaClass.simpleName}"
                interruptedRound?.let { partial -> report = report.copy(rounds = report.rounds + partial) }
                throw failure
            } finally {
                withContext(NonCancellable) {
                    progress(runId, BenchmarkPhase.Restoring)
                    try {
                        try {
                            executingActions.restoreChanges()
                        } finally {
                            restoreNavigation?.invoke()
                            mutablePresentation.value = null
                            fixedSession = null
                        }
                    } finally {
                        try {
                            platform.setKeepScreenOn(false)
                            progress(runId, BenchmarkPhase.Reporting)
                            var history = state.value.history
                            try {
                                history = store.history()
                            } catch (failure: IOException) {
                                finalStatus = BenchmarkStatus.Failed
                                finalReason = "读取报告历史失败，请检查本机存储。"
                            }
                            report = report.copy(status = finalStatus, reason = finalReason)
                            try {
                                store.save(report)
                            } catch (failure: IOException) {
                                finalStatus = BenchmarkStatus.Failed
                                finalReason = "保存报告失败；本次结果暂存在内存中，请导出报告并检查存储空间。"
                                report = report.copy(status = finalStatus, reason = finalReason)
                                unsavedReport = report
                            }
                            logger.info("Benchmark ${report.id} ${report.status} rounds=${report.rounds.size}")
                            val finalHistory =
                                (history.filterNot { summary -> summary.id == report.id } + report.summary())
                                    .sortedByDescending { summary -> summary.createdAtEpochMillis }
                            mutableState.update { state ->
                                state.copy(
                                    history = finalHistory,
                                    latestReportId = report.id,
                                    notice = finalReason.takeIf { finalStatus == BenchmarkStatus.Failed },
                                    lastRunStatus = finalStatus,
                                )
                            }
                        } finally {
                            mutableState.update { state -> state.copy(progress = null) }
                            activeScope = null
                        }
                    }
                }
            }
        }

        private suspend fun runRound(
            runId: String,
            scenario: BenchmarkScenario,
            phase: BenchmarkPhase,
            round: Int,
            rounds: Int,
        ): BenchmarkRoundResult {
            val steps: MutableList<BenchmarkStepResult> = mutableListOf()
            val observedMetadata: MutableMap<String, String> = mutableMapOf()
            progress(runId, BenchmarkPhase.Preparing, scenario.id, round, rounds)
            val before = platform.memory()
            platform.beginCapture(scenario.collectionEnabled)
            var capture =
                io.github.chinokou.maipanel.core.common.diagnostics
                    .BenchmarkCapture()
            var phaseCancelled: Boolean = false
            try {
                for (step in scenario.prepareSteps) {
                    progress(runId, BenchmarkPhase.Preparing, scenario.id, round, rounds, step.id)
                    val result: BenchmarkStepResult = executeRegisteredStep(step).copy(phase = BenchmarkStepPhase.Preparation)
                    steps += result
                    executingActions.contentMetadata(step.completion.targetId).forEach { (key, value) ->
                        observedMetadata["${step.completion.targetId}.$key"] =
                            value
                    }
                    if (result.status != BenchmarkStatus.Completed) break
                }
                if (steps.all { step -> step.status == BenchmarkStatus.Completed }) {
                    for (step in scenario.measureSteps) {
                        currentCoroutineContext().ensureActive()
                        progress(runId, phase, scenario.id, round, rounds, step.id)
                        val result: BenchmarkStepResult = executeRegisteredStep(step)
                        steps += result
                        executingActions.contentMetadata(step.completion.targetId).forEach { (key, value) ->
                            observedMetadata["${step.completion.targetId}.$key"] =
                                value
                        }
                        if (result.status != BenchmarkStatus.Completed) break
                    }
                }
            } catch (cancelled: CancellationException) {
                phaseCancelled = true
            } catch (failure: RuntimeException) {
                executingActions.lastFailedStep?.let { failed ->
                    val stepPhase: BenchmarkStepPhase =
                        if (scenario.prepareSteps.any { step -> step.id == failed.stepId }) {
                            BenchmarkStepPhase.Preparation
                        } else {
                            BenchmarkStepPhase.Measurement
                        }
                    steps += failed.copy(phase = stepPhase)
                }
                interruptedRound =
                    BenchmarkRoundResult(
                        scenarioId = scenario.id,
                        scenarioVersion = scenario.version,
                        workloadId = scenario.workloadId,
                        phase = phase,
                        round = round,
                        status = BenchmarkStatus.Failed,
                        steps = steps.toList(),
                        reason = "运行发生内部错误：${failure.javaClass.simpleName}",
                    )
                throw failure
            } finally {
                withContext(NonCancellable) { capture = platform.endCapture() }
                interruptedRound = interruptedRound?.copy(capture = capture)
            }
            val after = platform.memory()
            if (!phaseCancelled && steps.none { step -> step.status == BenchmarkStatus.Cancelled }) {
                for (step in scenario.restoreSteps) {
                    val result: BenchmarkStepResult = executeRegisteredStep(step).copy(phase = BenchmarkStepPhase.Restoration)
                    steps += result
                    if (result.status != BenchmarkStatus.Completed) break
                }
            }
            val completedSteps: List<BenchmarkStepResult> = steps.toList()
            val failure: BenchmarkStepResult? = completedSteps.firstOrNull { step -> step.status != BenchmarkStatus.Completed }
            val capturedRound =
                BenchmarkRoundResult(
                    scenarioId = scenario.id,
                    scenarioVersion = scenario.version,
                    workloadId = scenario.workloadId,
                    phase = phase,
                    round = round,
                    status = BenchmarkStatus.Running,
                    steps = completedSteps,
                    capture = capture,
                )
            val noSamples: Boolean =
                scenario.collectionEnabled &&
                    capturedRound
                        .measurementFrames()
                        .none { frame -> !frame.firstDraw && frame.totalNanos > 0L }
            val roundStatus: BenchmarkStatus =
                when {
                    phaseCancelled -> BenchmarkStatus.Cancelled
                    failure != null -> failure.status
                    noSamples -> BenchmarkStatus.Unavailable
                    else -> BenchmarkStatus.Completed
                }
            return BenchmarkRoundResult(
                scenario.id,
                scenario.version,
                scenario.workloadId,
                phase,
                round,
                roundStatus,
                completedSteps,
                capture,
                before,
                after,
                contentMetadata =
                    (fixedSession?.metadata?.invoke() ?: contentMetadata()) + observedMetadata +
                        mapOf(
                            "driver" to "in-app-actions",
                            "theme" to (presentation.value?.theme ?: themeName),
                            "darkTheme" to (presentation.value?.darkTheme ?: darkTheme).toString(),
                            "captureRange" to "prepare-and-measure",
                            "preparedStepIds" to scenario.prepareSteps.joinToString(",") { step -> step.id },
                            "measuredStepIds" to scenario.measureSteps.joinToString(",") { step -> step.id },
                            "fixtureId" to if (scenario.scope == BenchmarkScope.UiWorkload) source.contentId else "unavailable-live-input",
                        ),
                reason = if (phaseCancelled) cancelReason else failure?.reason ?: if (noSamples) "本轮没有有效的非首次绘制帧，无法生成性能结论" else null,
            )
        }

        private fun progress(
            runId: String,
            phase: BenchmarkPhase,
            scenarioId: String? = null,
            round: Int = 0,
            totalRounds: Int = 0,
            stepId: String? = null,
        ) {
            mutableState.update { state ->
                state.copy(progress = BenchmarkProgress(runId, phase, scenarioId, round, totalRounds, stepId), notice = null)
            }
        }

        private suspend fun executeRegisteredStep(step: BenchmarkStep): BenchmarkStepResult {
            val registered: Boolean =
                withTimeoutOrNull(step.timeoutMillis) {
                    executingActions.awaitAction(step.actionId)
                    true
                } ?: false
            if (!registered) {
                val time: Long = System.nanoTime()
                return BenchmarkStepResult(
                    stepId = step.id,
                    actionId = step.actionId,
                    targetId = step.completion.targetId,
                    generation = 0L,
                    status = BenchmarkStatus.Unavailable,
                    startNanos = time,
                    endNanos = time,
                    reason = "目标宿主没有登记动作：${step.actionId}",
                )
            }
            return executingActions.execute(step)
        }
    }

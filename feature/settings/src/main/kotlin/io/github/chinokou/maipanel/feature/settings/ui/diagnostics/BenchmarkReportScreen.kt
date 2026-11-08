package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEnvironment
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkFrameStatistics
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkObservation
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkRoundResult
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenarioComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.benchmarkFrameStatistics
import io.github.chinokou.maipanel.core.common.diagnostics.benchmarkRoundStatistics
import io.github.chinokou.maipanel.core.common.diagnostics.measurementFrames
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.settings.R
import java.util.Locale

/**
 * 运行报告页（docs/ARCHITECTURE.md §11.2 的详情模板、§11.5 第 8 条）。
 *
 * 摘要给出状态、运行时刻与计划轮数；场景结果只汇总已完成的正式测量，阶段耗时与每轮记录按需展开；
 * 设备环境与统计方法放在页面末尾。
 */
@Composable
internal fun BenchmarkReportScreen(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
    onBack: () -> Unit,
) {
    val report: BenchmarkReport? = state.report
    MaiDetailTemplate(
        title = stringResource(R.string.benchmark_report_title),
        onBack = onBack,
        summary = { BenchmarkReportSummary(report = report) },
        primaryAction = {
            MaiButton(
                text = stringResource(R.string.benchmark_share),
                onClick = callbacks.onShare,
                enabled = report != null && !state.busy,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag(BenchmarkTestTags.SHARE),
            )
        },
        sections = {
            benchmarkReportItems(state = state, report = report, callbacks = callbacks)
        },
    )
}

private fun LazyListScope.benchmarkReportItems(
    state: BenchmarkUiState,
    report: BenchmarkReport?,
    callbacks: BenchmarkCallbacks,
) {
    state.message?.let { message ->
        item(key = "benchmark-message") { BenchmarkMessageRow(message = message) }
    }
    if (report == null) {
        item(key = "benchmark-report-state") {
            if (state.busy) {
                MaiLoadingState(description = stringResource(R.string.benchmark_loading))
            } else {
                MaiEmptyState(
                    title = stringResource(R.string.benchmark_report_missing),
                    description = stringResource(R.string.benchmark_report_missing_hint),
                    icon = MaiIcons.Status.warning,
                )
            }
        }
        return
    }
    item(key = "benchmark-report-actions") { BenchmarkReportActions(state = state, callbacks = callbacks) }
    state.comparison?.let { comparison ->
        item(key = "benchmark-comparison") {
            BenchmarkComparisonSection(
                report = report,
                comparison = comparison,
                modifier = Modifier.testTag(BenchmarkTestTags.COMPARISON),
            )
        }
    }
    item(key = "benchmark-results-heading") {
        MaiSection(
            title = stringResource(R.string.benchmark_section_results),
            titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
        ) {
            BenchmarkParagraph(text = stringResource(R.string.benchmark_formal_only))
        }
    }
    report.scenarios.forEach { scenario ->
        item(key = "benchmark-scenario-${scenario.id}") {
            BenchmarkScenarioResult(report = report, scenario = scenario)
        }
    }
    item(key = "benchmark-environment") { BenchmarkEnvironmentSection(environment = report.environment) }
    item(key = "benchmark-statistics") {
        MaiSection(
            title = stringResource(R.string.benchmark_section_statistics),
            titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
        ) {
            BenchmarkParagraph(text = stringResource(R.string.benchmark_statistics_method))
            MaiListRow(
                title = stringResource(R.string.benchmark_report_id),
                subtitle = report.id,
            )
        }
    }
}

/** 报告摘要：状态、运行时刻与计划轮数。 */
@Composable
private fun BenchmarkReportSummary(report: BenchmarkReport?) {
    if (report == null) {
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        BenchmarkStatusPill(
            status = report.status,
            modifier = Modifier.testTag(BenchmarkTestTags.REPORT_STATUS),
        )
        MaiText(
            text = stringResource(R.string.benchmark_report_created, benchmarkTimestamp(report.createdAtEpochMillis)),
            role = MaiTextRole.Subtitle,
        )
        MaiText(
            text =
                stringResource(
                    R.string.benchmark_report_structure,
                    benchmarkScopeLabel(report.config.scope),
                    report.scenarios.size,
                    report.config.rounds,
                ),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        report.reason?.let { reason ->
            MaiText(text = reason, role = MaiTextRole.Body, tone = MaiTextTone.WarningText)
        }
    }
}

/** 一次性结果的播报。 */
@Composable
private fun BenchmarkMessageRow(message: BenchmarkUiMessage) {
    val tone: MaiTextTone =
        when (message) {
            BenchmarkUiMessage.Copied, BenchmarkUiMessage.ShareOpened -> MaiTextTone.SuccessText
            BenchmarkUiMessage.ReportMissing -> MaiTextTone.WarningText
            BenchmarkUiMessage.StorageError -> MaiTextTone.DangerText
        }
    BenchmarkLiveNotice(
        text =
            stringResource(
                when (message) {
                    BenchmarkUiMessage.Copied -> R.string.benchmark_message_copied
                    BenchmarkUiMessage.ShareOpened -> R.string.benchmark_message_share_opened
                    BenchmarkUiMessage.ReportMissing -> R.string.benchmark_message_report_missing
                    BenchmarkUiMessage.StorageError -> R.string.benchmark_message_storage_error
                },
            ),
        tone = tone,
        modifier = Modifier.testTag(BenchmarkTestTags.MESSAGE),
    )
}

/** 报告操作：复制与比较。 */
@Composable
private fun BenchmarkReportActions(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    MaiSection(
        title = stringResource(R.string.benchmark_section_actions),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        MaiListRow(
            title = stringResource(R.string.benchmark_copy_readable),
            subtitle = stringResource(R.string.benchmark_copy_readable_hint),
            leading = { MaiIcon(ref = MaiIcons.Action.copy, contentDescription = null) },
            onClick = if (state.busy) null else callbacks.onCopyReadable,
            modifier = Modifier.testTag(BenchmarkTestTags.COPY_READABLE),
        )
        MaiListRow(
            title = stringResource(R.string.benchmark_copy_json),
            subtitle = stringResource(R.string.benchmark_copy_json_hint),
            leading = { MaiIcon(ref = MaiIcons.Action.copy, contentDescription = null) },
            onClick = if (state.busy) null else callbacks.onCopyJson,
            modifier = Modifier.testTag(BenchmarkTestTags.COPY_JSON),
        )
        if (state.comparisonCandidates.isNotEmpty()) {
            MaiListRow(
                title = stringResource(R.string.benchmark_choose_comparison),
                subtitle = stringResource(R.string.benchmark_choose_comparison_hint),
                leading = { MaiIcon(ref = MaiIcons.Action.filter, contentDescription = null) },
                trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
                onClick = if (state.busy) null else callbacks.onOpenComparisonPicker,
                modifier = Modifier.testTag(BenchmarkTestTags.CHOOSE_COMPARISON),
            )
        }
    }
}

/** 与更早一次运行的比较：环境变化与逐场景中位数。 */
@Composable
private fun BenchmarkComparisonSection(
    report: BenchmarkReport,
    comparison: BenchmarkComparisonState,
    modifier: Modifier = Modifier,
) {
    val result: BenchmarkComparison = comparison.comparison
    MaiSection(
        title = stringResource(R.string.benchmark_section_comparison),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiText(
                text =
                    stringResource(
                        R.string.benchmark_comparison_target,
                        benchmarkTimestamp(comparison.baseline.createdAtEpochMillis),
                    ),
                role = MaiTextRole.Body,
            )
            if (result.environmentChanges.isEmpty()) {
                MaiText(
                    text = stringResource(R.string.benchmark_comparison_environment_same),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            } else {
                MaiText(
                    text =
                        stringResource(
                            R.string.benchmark_comparison_environment_changes,
                            result.environmentChanges.map { change -> benchmarkChangeLabel(change) }.joinToString(SEPARATOR),
                        ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.WarningText,
                )
            }
        }
        result.scenarios.forEach { scenario ->
            BenchmarkComparisonRow(report = report, result = scenario)
        }
    }
}

/** 单个场景的比较结果；不可比较时只给出原因。 */
@Composable
private fun BenchmarkComparisonRow(
    report: BenchmarkReport,
    result: BenchmarkScenarioComparison,
) {
    val title: String =
        report.scenarios.firstOrNull { scenario -> scenario.id == result.scenarioId }?.title ?: result.scenarioId
    val locale: Locale = benchmarkLocale()
    val unavailable: String = stringResource(R.string.benchmark_value_unavailable)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline / 2),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiText(text = title, role = MaiTextRole.Body)
        if (result.comparable) {
            MaiText(
                text =
                    stringResource(
                        R.string.benchmark_comparison_row,
                        millisecondsText(locale, result.before.medianNanos) ?: unavailable,
                        millisecondsText(locale, result.after.medianNanos) ?: unavailable,
                        changeText(locale, result.medianChangeNanos) ?: unavailable,
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        } else {
            MaiText(
                text =
                    stringResource(
                        R.string.benchmark_comparison_not_comparable,
                        result.differences.map { difference -> benchmarkDifferenceLabel(difference) }.joinToString(SEPARATOR),
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.WarningText,
            )
        }
    }
}

/** 一个场景的结果：正式测量的统计、阶段耗时与每轮记录。 */
@Composable
private fun BenchmarkScenarioResult(
    report: BenchmarkReport,
    scenario: BenchmarkScenario,
) {
    val rounds: List<BenchmarkRoundResult> =
        remember(report, scenario.id) { report.rounds.filter { result -> result.scenarioId == scenario.id } }
    val measured: List<BenchmarkRoundResult> =
        remember(rounds) {
            rounds.filter { result ->
                result.phase == BenchmarkPhase.Measuring && result.status == BenchmarkStatus.Completed
            }
        }
    val statistics: BenchmarkFrameStatistics =
        remember(measured) { benchmarkFrameStatistics(measured.flatMap { result -> result.measurementFrames() }) }
    var detailsExpanded: Boolean by rememberSaveable(scenario.id) { mutableStateOf(false) }
    val incomplete: List<BenchmarkStatus> =
        remember(rounds) {
            rounds.map { result -> result.status }.filter { status -> status != BenchmarkStatus.Completed }.distinct()
        }
    MaiSection(
        title = scenario.title,
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiText(
                text = benchmarkScenarioIdentity(scenario),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.padding(horizontal = MaiSpacing.page),
            )
            BenchmarkScenarioMetrics(scenario = scenario, statistics = statistics, measuredCount = measured.size)
            if (incomplete.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    incomplete.forEach { status ->
                        BenchmarkStatusPill(status = status)
                    }
                }
            }
            if (rounds.isNotEmpty()) {
                MaiButton(
                    text =
                        stringResource(
                            if (detailsExpanded) R.string.benchmark_hide_details else R.string.benchmark_show_details,
                        ),
                    onClick = { detailsExpanded = !detailsExpanded },
                    style = MaiButtonStyle.Text,
                    modifier =
                        Modifier
                            .padding(horizontal = MaiSpacing.page)
                            .testTag(BenchmarkTestTags.details(scenario.id)),
                )
            }
        }
        if (detailsExpanded) {
            Spacer(modifier = Modifier.height(MaiSpacing.field))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                BenchmarkSubheading(text = stringResource(R.string.benchmark_frame_heading))
                BenchmarkMetricGrid(metrics = statistics.stageMetrics())
            }
            Spacer(modifier = Modifier.height(MaiSpacing.field))
            BenchmarkSubheading(
                text = stringResource(R.string.benchmark_round_heading),
                modifier = Modifier.padding(horizontal = MaiSpacing.page),
            )
            rounds.forEach { result ->
                BenchmarkRoundRow(result = result)
            }
        }
    }
}

/** 场景的统计结果；没有可用样本或场景不适用时说明原因。 */
@Composable
private fun BenchmarkScenarioMetrics(
    scenario: BenchmarkScenario,
    statistics: BenchmarkFrameStatistics,
    measuredCount: Int,
) {
    val reason: String? =
        when {
            scenario.externalDriverRequired -> stringResource(R.string.benchmark_scenario_external_result)
            !scenario.collectionEnabled -> stringResource(R.string.benchmark_scenario_collection_disabled)
            statistics.total.sampleCount == 0 -> stringResource(R.string.benchmark_scenario_no_samples)
            else -> null
        }
    if (reason != null) {
        BenchmarkParagraph(text = reason, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        BenchmarkMetricGrid(metrics = statistics.totalMetrics())
        MaiText(
            text =
                stringResource(
                    R.string.benchmark_aggregate_samples,
                    measuredCount,
                    statistics.total.sampleCount,
                ),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        val deadlineExceeded: Int? = statistics.deadlineExceeded
        if (deadlineExceeded != null) {
            MaiText(
                text = stringResource(R.string.benchmark_deadline_summary, deadlineExceeded, statistics.deadlineSamples),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        if (statistics.total.unstable) {
            MaiText(
                text = stringResource(R.string.benchmark_samples_unstable),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

/** 一帧统计的五个分位数。 */
@Composable
private fun BenchmarkFrameStatistics.totalMetrics(): List<BenchmarkMetric> =
    listOf(
        BenchmarkMetric(stringResource(R.string.benchmark_metric_median), durationOrUnavailable(total.medianNanos)),
        BenchmarkMetric(stringResource(R.string.benchmark_metric_p90), durationOrUnavailable(total.p90Nanos)),
        BenchmarkMetric(stringResource(R.string.benchmark_metric_p95), durationOrUnavailable(total.p95Nanos)),
        BenchmarkMetric(stringResource(R.string.benchmark_metric_p99), durationOrUnavailable(total.p99Nanos)),
        BenchmarkMetric(stringResource(R.string.benchmark_metric_maximum), durationOrUnavailable(total.maximumNanos)),
    )

/** 各帧阶段的中位数。 */
@Composable
private fun BenchmarkFrameStatistics.stageMetrics(): List<BenchmarkMetric> =
    phases.entries.map { (name, distribution) ->
        BenchmarkMetric(benchmarkFrameStageLabel(name), durationOrUnavailable(distribution.medianNanos))
    }

/** 一轮记录：阶段、状态与统计摘要。 */
@Composable
private fun BenchmarkRoundRow(result: BenchmarkRoundResult) {
    val statistics: BenchmarkFrameStatistics = remember(result) { benchmarkRoundStatistics(result) }
    MaiListRow(
        title = stringResource(R.string.benchmark_round_row, result.round, benchmarkPhaseLabel(result.phase)),
        subtitle =
            stringResource(
                R.string.benchmark_round_row_summary,
                durationOrUnavailable(statistics.total.medianNanos),
                durationOrUnavailable(statistics.total.p95Nanos),
                statistics.total.sampleCount,
            ),
        trailing =
            if (result.status == BenchmarkStatus.Completed) {
                null
            } else {
                { BenchmarkStatusPill(status = result.status) }
            },
        modifier = Modifier.fillMaxWidth(),
    )
    result.reason?.let { reason ->
        BenchmarkParagraph(text = reason, tone = MaiTextTone.WarningText)
    }
}

/** 设备与环境：可读摘要与全部环境观测。 */
@Composable
private fun BenchmarkEnvironmentSection(environment: BenchmarkEnvironment?) {
    MaiSection(
        title = stringResource(R.string.benchmark_section_environment),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        if (environment == null) {
            BenchmarkParagraph(
                text = stringResource(R.string.benchmark_environment_missing),
                tone = MaiTextTone.WarningText,
            )
            return@MaiSection
        }
        var observationsExpanded: Boolean by rememberSaveable { mutableStateOf(false) }
        MaiListRow(
            title = stringResource(R.string.benchmark_environment_device),
            subtitle =
                stringResource(
                    R.string.benchmark_environment_device_value,
                    environment.manufacturer,
                    environment.model,
                    environment.apiLevel,
                ),
        )
        MaiListRow(
            title = stringResource(R.string.benchmark_environment_app),
            subtitle = stringResource(R.string.benchmark_environment_app_value, environment.appVersion, environment.codeId),
        )
        MaiListRow(
            title = stringResource(R.string.benchmark_environment_build),
            subtitle =
                listOf(
                    environment.buildType,
                    stringResource(
                        if (environment.debuggable) {
                            R.string.benchmark_environment_debuggable
                        } else {
                            R.string.benchmark_environment_not_debuggable
                        },
                    ),
                    stringResource(
                        if (environment.r8Enabled) {
                            R.string.benchmark_environment_r8_enabled
                        } else {
                            R.string.benchmark_environment_r8_disabled
                        },
                    ),
                ).joinToString(SEPARATOR),
        )
        MaiListRow(
            title = stringResource(R.string.benchmark_environment_theme),
            subtitle = stringResource(R.string.benchmark_environment_theme_value, environment.theme, environment.language),
        )
        MaiListRow(
            title =
                stringResource(
                    if (observationsExpanded) {
                        R.string.benchmark_environment_collapse
                    } else {
                        R.string.benchmark_environment_expand
                    },
                ),
            trailing = {
                MaiIcon(
                    ref = if (observationsExpanded) MaiIcons.Navigation.collapse else MaiIcons.Navigation.expand,
                    contentDescription = null,
                )
            },
            onClick = { observationsExpanded = !observationsExpanded },
        )
        if (observationsExpanded) {
            environment.observations.forEach { (key, observation) ->
                BenchmarkObservationRow(name = key, observation = observation)
            }
        }
    }
}

/** 一项环境观测；缺值时给出原因。 */
@Composable
private fun BenchmarkObservationRow(
    name: String,
    observation: BenchmarkObservation,
) {
    val value: String = observation.value ?: observation.unavailableReason.orEmpty()
    MaiListRow(
        title = benchmarkObservationLabel(name),
        subtitle =
            if (observation.value == null) {
                stringResource(R.string.benchmark_environment_unavailable, value)
            } else {
                value
            },
    )
}

/** 多个名称之间的分隔。 */
private const val SEPARATOR: String = " · "

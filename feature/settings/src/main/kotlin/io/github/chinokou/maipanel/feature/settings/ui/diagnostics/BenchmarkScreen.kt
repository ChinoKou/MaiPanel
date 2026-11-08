package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapabilities
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkProgress
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportSummary
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.navigation.MaiBackHandler
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R

/** 性能基准页面的回调；由 Route 接到 ViewModel。 */
internal class BenchmarkCallbacks(
    val onBack: () -> Unit = {},
    val onStart: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onSelectScope: (BenchmarkScope) -> Unit = {},
    val onSelectRounds: (Int) -> Unit = {},
    val onSelectTheme: (String?) -> Unit = {},
    val onSelectDarkTheme: (Boolean?) -> Unit = {},
    val onSetScenarioEnabled: (String, Boolean) -> Unit = { _, _ -> },
    val onOpenHistory: () -> Unit = {},
    val onCloseHistory: () -> Unit = {},
    val onRefreshHistory: () -> Unit = {},
    val onOpenReport: (String) -> Unit = {},
    val onCloseReport: () -> Unit = {},
    val onOpenComparisonPicker: () -> Unit = {},
    val onCloseComparisonPicker: () -> Unit = {},
    val onCompare: (String) -> Unit = {},
    val onCopyReadable: () -> Unit = {},
    val onCopyJson: () -> Unit = {},
    val onShare: () -> Unit = {},
)

/**
 * 性能基准页面（docs/ARCHITECTURE.md §11.5 第 8 条）。
 *
 * 配置、报告、历史与比较是同一次进入的四个页面：顶部返回与系统返回都回到上一页，只有配置页的返回离开
 * 本功能。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 */
@Composable
internal fun BenchmarkScreen(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    val back: () -> Unit =
        when (state.page) {
            BenchmarkPage.Overview -> callbacks.onBack
            BenchmarkPage.Report -> callbacks.onCloseReport
            BenchmarkPage.History -> callbacks.onCloseHistory
            BenchmarkPage.ComparisonPicker -> callbacks.onCloseComparisonPicker
        }
    MaiBackHandler(enabled = state.page != BenchmarkPage.Overview, onBack = back)
    val pages = rememberSaveableStateHolder()
    Crossfade(
        targetState = state.page,
        animationSpec = tween(durationMillis = MaiMotion.long, easing = MaiMotion.longEasing),
        label = "benchmarkPage",
    ) { page ->
        pages.SaveableStateProvider(page.name) {
            when (page) {
                BenchmarkPage.Overview -> BenchmarkOverviewScreen(state, callbacks, back)
                BenchmarkPage.Report -> BenchmarkReportScreen(state, callbacks, back)
                BenchmarkPage.History -> BenchmarkHistoryScreen(state, callbacks, back)
                BenchmarkPage.ComparisonPicker -> BenchmarkComparisonScreen(state, callbacks, back)
            }
        }
    }
}

/**
 * 配置页：测试类型、运行设置、场景选择与最近结果。
 *
 * 运行期间只保留运行状态，配置与历史不参与显示，避免中途改变正在执行的测试。
 */
@Composable
private fun BenchmarkOverviewScreen(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
    onBack: () -> Unit,
) {
    MaiCollectionTemplate(
        title = stringResource(R.string.benchmark_title),
        onBack = onBack,
        filterBar =
            if (state.running) {
                null
            } else {
                {
                    BenchmarkScopeFilter(selected = state.config.scope, onSelect = callbacks.onSelectScope)
                }
            },
        primaryAction = {
            BenchmarkPrimaryAction(state = state, callbacks = callbacks)
        },
        items = {
            item(key = "benchmark-build") {
                BenchmarkBuildLine(capabilities = state.runner.capabilities)
            }
            val notice: String? = state.runner.notice
            if (notice != null) {
                item(key = "benchmark-notice") {
                    BenchmarkLiveNotice(
                        text = notice,
                        modifier = Modifier.testTag(BenchmarkTestTags.NOTICE),
                    )
                }
            }
            if (state.running) {
                item(key = "benchmark-running") {
                    BenchmarkRunningSection(state = state)
                }
            } else {
                item(key = "benchmark-configuration") {
                    BenchmarkConfigurationSection(state = state, callbacks = callbacks)
                }
                item(key = "benchmark-scenarios") {
                    BenchmarkScenarioSection(state = state, callbacks = callbacks)
                }
                item(key = "benchmark-history") {
                    BenchmarkRecentHistory(state = state, callbacks = callbacks)
                }
            }
        },
    )
}

/** 测试类型：同一时刻只进行一种测试。 */
@Composable
private fun BenchmarkScopeFilter(
    selected: BenchmarkScope,
    onSelect: (BenchmarkScope) -> Unit,
) {
    MaiFilterBar(
        options =
            BenchmarkScope.entries.map { scope ->
                MaiFilterOption(id = scope.name, label = benchmarkScopeLabel(scope))
            },
        selectedId = selected.name,
        onSelect = { id ->
            onSelect(BenchmarkScope.valueOf(id))
        },
        modifier = Modifier.testTag(BenchmarkTestTags.SCOPES),
    )
}

/** 开始或停止测试；主要操作固定在底部，不随内容滚动。 */
@Composable
private fun BenchmarkPrimaryAction(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    if (state.running) {
        MaiButton(
            text = stringResource(R.string.benchmark_stop),
            onClick = callbacks.onStop,
            style = MaiButtonStyle.Primary,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag(BenchmarkTestTags.STOP),
        )
        return
    }
    MaiButton(
        text = stringResource(R.string.benchmark_start),
        onClick = callbacks.onStart,
        enabled = state.canStart,
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(BenchmarkTestTags.START),
    )
}

/** 当前构建与它能执行的测试类型。 */
@Composable
private fun BenchmarkBuildLine(capabilities: BenchmarkCapabilities) {
    val availability: Int =
        when {
            capabilities.fixedWorkloadAvailable && capabilities.liveSessionAvailable -> R.string.benchmark_capability_both
            capabilities.fixedWorkloadAvailable -> R.string.benchmark_capability_fixed
            capabilities.liveSessionAvailable -> R.string.benchmark_capability_live
            else -> R.string.benchmark_capability_none
        }
    MaiText(
        text =
            stringResource(
                R.string.benchmark_build_line,
                capabilities.buildDescription,
                stringResource(availability),
            ),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page)
                .testTag(BenchmarkTestTags.BUILD),
    )
}

/** 运行中的阶段、场景与轮次。 */
@Composable
private fun BenchmarkRunningSection(state: BenchmarkUiState) {
    val progress: BenchmarkProgress = state.runner.progress ?: return
    val scenarioTitle: String? =
        state.runner.scenarios
            .firstOrNull { scenario -> scenario.id == progress.scenarioId }
            ?.title
    MaiSection(
        title = stringResource(R.string.benchmark_running_section),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiStatusPill(
                text = benchmarkStatusLabel(BenchmarkStatus.Running),
                status = MaiStatus.Info,
            )
            MaiText(
                text = benchmarkPhaseLabel(progress.phase),
                role = MaiTextRole.Subtitle,
                modifier =
                    Modifier
                        .testTag(BenchmarkTestTags.PROGRESS)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (scenarioTitle != null) {
                MaiText(text = scenarioTitle, role = MaiTextRole.Body)
            }
            MaiProgress(progress = progress.fraction(), showLabel = false)
            if (progress.totalRounds > 0) {
                MaiText(
                    text = stringResource(R.string.benchmark_round_progress, progress.round, progress.totalRounds),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            MaiText(
                text = stringResource(R.string.benchmark_running_description),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
            MaiText(
                text =
                    stringResource(
                        R.string.benchmark_run_structure,
                        state.selectedScenarios.size,
                        state.config.rounds,
                        state.measurementSteps,
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

/** 运行设置：轮数、固定内容的主题与明暗。 */
@Composable
private fun BenchmarkConfigurationSection(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    val config: BenchmarkConfigState = state.config
    val uiWorkload: Boolean = config.scope == BenchmarkScope.UiWorkload
    MaiSection(
        title = stringResource(R.string.benchmark_section_configuration),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiText(
                text = benchmarkScopeDescription(config.scope),
                role = MaiTextRole.Body,
                tone = MaiTextTone.Secondary,
            )
            MaiSelectField(
                options =
                    BenchmarkConfigState.roundChoices.map { rounds ->
                        MaiSelectOption(id = rounds.toString(), label = stringResource(R.string.benchmark_round_value, rounds))
                    },
                selectedId = config.rounds.toString(),
                onSelect = { id -> callbacks.onSelectRounds(id.toInt()) },
                label = stringResource(R.string.benchmark_rounds),
                modifier = Modifier.testTag(BenchmarkTestTags.ROUNDS),
            )
            if (uiWorkload) {
                MaiSelectField(
                    options =
                        listOf(MaiSelectOption(id = THEME_CURRENT_ID, label = stringResource(R.string.benchmark_theme_current))) +
                            listOf(
                                MaiSelectOption(id = "Original", label = stringResource(R.string.settings_theme_style_original)),
                                MaiSelectOption(id = "Millennium", label = stringResource(R.string.settings_theme_style_millennium)),
                            ),
                    selectedId = config.themeName ?: THEME_CURRENT_ID,
                    onSelect = { id -> callbacks.onSelectTheme(id.takeUnless { value -> value == THEME_CURRENT_ID }) },
                    label = stringResource(R.string.benchmark_theme),
                    modifier = Modifier.testTag(BenchmarkTestTags.THEME),
                )
                MaiSelectField(
                    options =
                        listOf(
                            MaiSelectOption(id = BRIGHTNESS_SYSTEM_ID, label = stringResource(R.string.benchmark_brightness_system)),
                            MaiSelectOption(id = BRIGHTNESS_LIGHT_ID, label = stringResource(R.string.benchmark_brightness_light)),
                            MaiSelectOption(id = BRIGHTNESS_DARK_ID, label = stringResource(R.string.benchmark_brightness_dark)),
                        ),
                    selectedId = config.darkTheme.brightnessId(),
                    onSelect = { id -> callbacks.onSelectDarkTheme(id.darkTheme()) },
                    label = stringResource(R.string.benchmark_brightness),
                    modifier = Modifier.testTag(BenchmarkTestTags.BRIGHTNESS),
                )
            }
            MaiText(
                text =
                    stringResource(
                        R.string.benchmark_run_structure,
                        state.selectedScenarios.size,
                        config.rounds,
                        state.measurementSteps,
                    ),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            if (!state.scopeAvailable) {
                MaiText(
                    text =
                        state.runner.capabilities.unavailableReason
                            ?: stringResource(
                                if (uiWorkload) R.string.benchmark_fixed_unavailable else R.string.benchmark_live_unavailable,
                            ),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.WarningText,
                )
            }
        }
    }
}

/** 场景选择：关闭的场景不参与下一次测试。 */
@Composable
private fun BenchmarkScenarioSection(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    val scenarios: List<BenchmarkScenario> = state.scenariosInScope
    MaiSection(
        title = stringResource(R.string.benchmark_section_scenarios),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            if (scenarios.isEmpty()) {
                MaiText(
                    text = stringResource(R.string.benchmark_scenario_empty),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                return@Column
            }
            MaiText(
                text = stringResource(R.string.benchmark_scenario_selection_hint),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            scenarios.forEach { scenario ->
                BenchmarkScenarioToggle(scenario = scenario, state = state, callbacks = callbacks)
            }
        }
    }
}

/** 单个场景：标题、可执行性与测量步骤数。 */
@Composable
private fun BenchmarkScenarioToggle(
    scenario: BenchmarkScenario,
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    val externalNote: String = stringResource(R.string.benchmark_scenario_external)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiSwitch(
            checked = scenario.id !in state.config.deselectedScenarioIds,
            onCheckedChange = { enabled -> callbacks.onSetScenarioEnabled(scenario.id, enabled) },
            label = scenario.title,
            enabled = !scenario.externalDriverRequired,
            stateDescription = if (scenario.externalDriverRequired) externalNote else null,
            modifier = Modifier.testTag(BenchmarkTestTags.scenario(scenario.id)),
        )
        MaiText(
            text =
                if (scenario.externalDriverRequired) {
                    externalNote
                } else {
                    benchmarkScenarioIdentity(scenario)
                },
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

/** 最近三次运行与完整历史的入口。 */
@Composable
private fun BenchmarkRecentHistory(
    state: BenchmarkUiState,
    callbacks: BenchmarkCallbacks,
) {
    val history: List<BenchmarkReportSummary> = state.runner.history
    MaiSection(
        title = stringResource(R.string.benchmark_section_history),
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        if (history.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiText(text = stringResource(R.string.benchmark_history_empty), role = MaiTextRole.Body)
                MaiText(
                    text = stringResource(R.string.benchmark_history_empty_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        } else {
            history.take(RECENT_HISTORY_COUNT).forEach { summary ->
                BenchmarkHistoryRow(summary = summary, onClick = { callbacks.onOpenReport(summary.id) })
            }
            MaiListRow(
                title = stringResource(R.string.benchmark_all_history),
                leading = { MaiIcon(ref = MaiIcons.Action.sort, contentDescription = null) },
                trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
                onClick = callbacks.onOpenHistory,
                modifier = Modifier.testTag(BenchmarkTestTags.ALL_HISTORY),
            )
        }
    }
}

/** 历史报告的一行：时刻、状态、场景数与测量轮数。 */
@Composable
internal fun BenchmarkHistoryRow(
    summary: BenchmarkReportSummary,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    MaiListRow(
        title = benchmarkTimestamp(summary.createdAtEpochMillis),
        subtitle =
            stringResource(
                R.string.benchmark_history_summary,
                benchmarkStatusLabel(summary.status),
                summary.scenarioCount,
                summary.measuredRounds,
            ),
        leading = { MaiIcon(ref = benchmarkScopeIcon(summary.scope), contentDescription = null) },
        trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
        onClick = onClick,
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(BenchmarkTestTags.historyRow(summary.id)),
    )
}

/** 运行进度；没有轮次时显示不确定进度。 */
private fun BenchmarkProgress.fraction(): Float? =
    if (totalRounds <= 0) null else (round.toFloat() / totalRounds.toFloat()).coerceIn(0f, 1f)

/** 明暗设置对应的选项标识。 */
private fun Boolean?.brightnessId(): String =
    when (this) {
        null -> BRIGHTNESS_SYSTEM_ID
        false -> BRIGHTNESS_LIGHT_ID
        true -> BRIGHTNESS_DARK_ID
    }

/** 明暗选项标识对应的取值。 */
private fun String.darkTheme(): Boolean? =
    when (this) {
        BRIGHTNESS_SYSTEM_ID -> null
        BRIGHTNESS_LIGHT_ID -> false
        BRIGHTNESS_DARK_ID -> true
        else -> throw IllegalArgumentException("未知的明暗选项：$this")
    }

private const val THEME_CURRENT_ID: String = "current"

private const val BRIGHTNESS_SYSTEM_ID: String = "system"

private const val BRIGHTNESS_LIGHT_ID: String = "light"

private const val BRIGHTNESS_DARK_ID: String = "dark"

/** 配置页显示的最近运行条数。 */
private const val RECENT_HISTORY_COUNT: Int = 3

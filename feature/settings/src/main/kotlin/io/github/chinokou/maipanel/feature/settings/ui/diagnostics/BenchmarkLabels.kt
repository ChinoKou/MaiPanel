package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScope
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.feature.settings.R

/**
 * 诊断页面的文字映射。
 *
 * 报告里的标识只出现在映射不到的文字上；用户能看懂的结果一律给中文与英文文案
 * （docs/ARCHITECTURE.md §11.9 第 1 条）。
 */
@Composable
internal fun benchmarkStatusLabel(status: BenchmarkStatus): String =
    stringResource(
        when (status) {
            BenchmarkStatus.Running -> R.string.benchmark_status_running
            BenchmarkStatus.Completed -> R.string.benchmark_status_completed
            BenchmarkStatus.Unavailable -> R.string.benchmark_status_unavailable
            BenchmarkStatus.Failed -> R.string.benchmark_status_failed
            BenchmarkStatus.Cancelled -> R.string.benchmark_status_cancelled
            BenchmarkStatus.Interrupted -> R.string.benchmark_status_interrupted
            BenchmarkStatus.ExternalDriverRequired -> R.string.benchmark_status_external
        },
    )

/** 状态标签的颜色之外还有图标与文字，颜色不单独承担含义。 */
internal fun benchmarkStatusKind(status: BenchmarkStatus): MaiStatus =
    when (status) {
        BenchmarkStatus.Completed -> MaiStatus.Success
        BenchmarkStatus.Failed -> MaiStatus.Danger
        BenchmarkStatus.Unavailable, BenchmarkStatus.Interrupted -> MaiStatus.Warning
        BenchmarkStatus.Running -> MaiStatus.Info
        BenchmarkStatus.Cancelled, BenchmarkStatus.ExternalDriverRequired -> MaiStatus.Neutral
    }

@Composable
internal fun benchmarkPhaseLabel(phase: BenchmarkPhase): String =
    stringResource(
        when (phase) {
            BenchmarkPhase.Environment -> R.string.benchmark_phase_environment
            BenchmarkPhase.Preparing -> R.string.benchmark_phase_preparing
            BenchmarkPhase.FirstRun -> R.string.benchmark_phase_first
            BenchmarkPhase.Warmup -> R.string.benchmark_phase_warmup
            BenchmarkPhase.Measuring -> R.string.benchmark_phase_measuring
            BenchmarkPhase.Restoring -> R.string.benchmark_phase_restoring
            BenchmarkPhase.Reporting -> R.string.benchmark_phase_reporting
        },
    )

@Composable
internal fun benchmarkScopeLabel(scope: BenchmarkScope): String =
    stringResource(
        when (scope) {
            BenchmarkScope.UiWorkload -> R.string.benchmark_scope_ui
            BenchmarkScope.LiveSession -> R.string.benchmark_scope_live
        },
    )

@Composable
internal fun benchmarkScopeDescription(scope: BenchmarkScope): String =
    stringResource(
        when (scope) {
            BenchmarkScope.UiWorkload -> R.string.benchmark_scope_ui_description
            BenchmarkScope.LiveSession -> R.string.benchmark_scope_live_description
        },
    )

internal fun benchmarkScopeIcon(scope: BenchmarkScope): MaiIconRef =
    when (scope) {
        BenchmarkScope.UiWorkload -> MaiIcons.Domain.monitor
        BenchmarkScope.LiveSession -> MaiIcons.Domain.connection
    }

/** 场景的身份：测量步骤数与场景版本。 */
@Composable
internal fun benchmarkScenarioIdentity(scenario: BenchmarkScenario): String {
    val steps: Int = scenario.measureSteps.size
    val stepsText: String =
        LocalResources.current.getQuantityString(R.plurals.benchmark_scenario_steps, steps, steps)
    return stringResource(R.string.benchmark_scenario_identity, stepsText, scenario.version)
}

/**
 * 帧阶段名称。
 *
 * 阶段名由统计层给出，认不出的名称按原样显示，报告来自其他版本时仍能读出。
 */
@Composable
internal fun benchmarkFrameStageLabel(stage: String): String =
    when (stage) {
        "input" -> stringResource(R.string.benchmark_frame_input)
        "animation" -> stringResource(R.string.benchmark_frame_animation)
        "layoutMeasure" -> stringResource(R.string.benchmark_frame_layout)
        "draw" -> stringResource(R.string.benchmark_frame_draw)
        "sync" -> stringResource(R.string.benchmark_frame_sync)
        "command" -> stringResource(R.string.benchmark_frame_command)
        "gpu" -> stringResource(R.string.benchmark_frame_gpu)
        else -> stage
    }

/** 比较时的环境变化名称；观测项取观测项自己的名称。 */
@Composable
internal fun benchmarkChangeLabel(change: String): String =
    when (change) {
        "device" -> stringResource(R.string.benchmark_change_device)
        "buildType" -> stringResource(R.string.benchmark_change_build_type)
        "appVersion" -> stringResource(R.string.benchmark_change_app_version)
        "debuggable" -> stringResource(R.string.benchmark_change_debuggable)
        "r8Enabled" -> stringResource(R.string.benchmark_change_r8)
        "codeId" -> stringResource(R.string.benchmark_change_code_id)
        "theme" -> stringResource(R.string.benchmark_change_theme)
        "language" -> stringResource(R.string.benchmark_change_language)
        else -> benchmarkObservationLabel(change)
    }

/** 不可直接比较的原因名称。 */
@Composable
internal fun benchmarkDifferenceLabel(difference: String): String =
    when (difference) {
        "device" -> stringResource(R.string.benchmark_difference_device)
        "scope" -> stringResource(R.string.benchmark_difference_scope)
        "missing-scenario" -> stringResource(R.string.benchmark_difference_missing_scenario)
        "scenario-version" -> stringResource(R.string.benchmark_difference_scenario_version)
        "workload" -> stringResource(R.string.benchmark_difference_workload)
        "steps" -> stringResource(R.string.benchmark_difference_steps)
        "content" -> stringResource(R.string.benchmark_difference_content)
        "no-samples" -> stringResource(R.string.benchmark_difference_no_samples)
        else -> difference
    }

/** 环境观测项名称；认不出的键按原样显示。 */
@Composable
internal fun benchmarkObservationLabel(key: String): String =
    when (key) {
        "systemRelease" -> stringResource(R.string.benchmark_observation_system_release)
        "abis" -> stringResource(R.string.benchmark_observation_abis)
        "density" -> stringResource(R.string.benchmark_observation_density)
        "densityDpi" -> stringResource(R.string.benchmark_observation_density_dpi)
        "fontScale" -> stringResource(R.string.benchmark_observation_font_scale)
        "screenWidthPx" -> stringResource(R.string.benchmark_observation_screen_width)
        "screenHeightPx" -> stringResource(R.string.benchmark_observation_screen_height)
        "windowWidthPx" -> stringResource(R.string.benchmark_observation_window_width)
        "windowHeightPx" -> stringResource(R.string.benchmark_observation_window_height)
        "orientation" -> stringResource(R.string.benchmark_observation_orientation)
        "displayMode" -> stringResource(R.string.benchmark_observation_display_mode)
        "modeRefreshRateHz" -> stringResource(R.string.benchmark_observation_refresh_rate)
        "observedRefreshPeriodNanos" -> stringResource(R.string.benchmark_observation_observed_refresh)
        "refreshPeriodSource" -> stringResource(R.string.benchmark_observation_refresh_source)
        "windowAnimationScale" -> stringResource(R.string.benchmark_observation_window_animation)
        "transitionAnimationScale" -> stringResource(R.string.benchmark_observation_transition_animation)
        "animatorDurationScale" -> stringResource(R.string.benchmark_observation_animator_duration)
        "batteryPercent" -> stringResource(R.string.benchmark_observation_battery)
        "charging" -> stringResource(R.string.benchmark_observation_charging)
        "powerSaveMode" -> stringResource(R.string.benchmark_observation_power_save)
        "thermalStatus" -> stringResource(R.string.benchmark_observation_thermal)
        else -> key
    }

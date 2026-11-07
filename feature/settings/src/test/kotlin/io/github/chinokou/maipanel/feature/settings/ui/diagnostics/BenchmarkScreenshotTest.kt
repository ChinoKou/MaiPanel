package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCapabilities
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkDistribution
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkPhase
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkProgress
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportSummary
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenario
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkScenarioComparison
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkState
import io.github.chinokou.maipanel.core.common.diagnostics.summary
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.theme.MaiThemeStyle
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 诊断页面覆盖三种宽度、两套主题、明暗、语言与大字号（docs/ARCHITECTURE.md §11.10）。 */
@RunWith(AndroidJUnit4::class)
class BenchmarkScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun overviewCompactOriginal() {
        capture("benchmark/overview-compact-original")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun overviewCompactMillennium() {
        capture("benchmark/overview-compact-millennium", style = MaiThemeStyle.Millennium)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w700dp-h900dp-mdpi")
    fun overviewMediumOriginal() {
        capture("benchmark/overview-medium-original")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w1280dp-h900dp-mdpi")
    fun overviewExpandedMillennium() {
        capture("benchmark/overview-expanded-millennium", style = MaiThemeStyle.Millennium)
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h900dp-mdpi")
    fun overviewEnglishDark() {
        capture(
            "benchmark/overview-compact-english-dark",
            style = MaiThemeStyle.Millennium,
            dark = true,
            language = FixtureLanguage.English,
        )
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun overviewFontScaleTwo() {
        capture("benchmark/overview-compact-font-scale-two", fontScale = 2f)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun runningCompactOriginal() {
        capture("benchmark/running-compact-original", progress = progress())
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun reportCompactOriginal() {
        capture("benchmark/report-compact-original", page = BenchmarkPage.Report, report = report())
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun reportCompactMillennium() {
        capture(
            "benchmark/report-compact-millennium",
            style = MaiThemeStyle.Millennium,
            page = BenchmarkPage.Report,
            report = report(),
        )
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun reportDetailsCompactOriginal() {
        capture(
            "benchmark/report-details-compact-original",
            page = BenchmarkPage.Report,
            report = report(),
            expandDetails = MEASURED_IDS.first(),
        )
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun reportWithComparison() {
        val baseline: BenchmarkReport = report(id = BASELINE_ID, createdAt = BASELINE_TIME_MILLIS)
        capture(
            "benchmark/report-comparison-compact-original",
            page = BenchmarkPage.Report,
            report = report(id = CURRENT_ID, createdAt = CURRENT_TIME_MILLIS),
            comparison = BenchmarkComparisonState(baseline = baseline, comparison = comparison(baseline.id)),
        )
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun historyCompactOriginal() {
        capture("benchmark/history-compact-original", page = BenchmarkPage.History)
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
    fun comparisonPickerCompactOriginal() {
        capture(
            "benchmark/comparison-picker-compact-original",
            page = BenchmarkPage.ComparisonPicker,
            report = report(id = CURRENT_ID, createdAt = CURRENT_TIME_MILLIS),
        )
    }

    private fun capture(
        name: String,
        style: MaiThemeStyle = MaiThemeStyle.Original,
        dark: Boolean = false,
        fontScale: Float = 1f,
        language: FixtureLanguage = FixtureLanguage.Chinese,
        page: BenchmarkPage = BenchmarkPage.Overview,
        report: BenchmarkReport? = null,
        progress: BenchmarkProgress? = null,
        comparison: BenchmarkComparisonState? = null,
        expandDetails: String? = null,
    ) {
        val state =
            BenchmarkUiState(
                runner =
                    BenchmarkState(
                        capabilities =
                            BenchmarkCapabilities(
                                buildDescription = "diagnostic",
                                fixedWorkloadAvailable = true,
                                liveSessionAvailable = false,
                            ),
                        scenarios = scenarios(language),
                        progress = progress,
                        history = history(language),
                    ),
                page = page,
                reportId = report?.id,
                report = report,
                comparison = comparison,
            )
        composeRule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                MaiTheme(style = style, darkTheme = dark, dynamicColor = false) {
                    BenchmarkScreen(state = state, callbacks = BenchmarkCallbacks())
                }
            }
        }
        composeRule.waitForIdle()
        if (expandDetails != null) {
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag(BenchmarkTestTags.details(expandDetails)))
            composeRule.onNodeWithTag(BenchmarkTestTags.details(expandDetails)).performClick()
            composeRule.waitForIdle()
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("每轮记录"))
        }
        composeRule.onRoot().captureRoboImage("$name.png")
    }

    private fun scenarios(language: FixtureLanguage): List<BenchmarkScenario> =
        SCENARIO_IDS.map { (id, external) ->
            scenario(id = id, title = language.title(id), external = external)
        }

    private fun scenario(
        id: String,
        title: String,
        external: Boolean = false,
    ): BenchmarkScenario =
        BenchmarkTestData
            .scenario(id = id)
            .copy(title = title, externalDriverRequired = external)

    private fun report(
        id: String = CURRENT_ID,
        createdAt: Long = CURRENT_TIME_MILLIS,
        language: FixtureLanguage = FixtureLanguage.Chinese,
    ): BenchmarkReport {
        val measured: List<BenchmarkScenario> =
            MEASURED_IDS.map { scenarioId -> scenario(id = scenarioId, title = language.title(scenarioId)) }
        return BenchmarkTestData
            .reportWithRounds(id = id, scenarios = measured)
            .copy(createdAtEpochMillis = createdAt)
    }

    private fun comparison(baselineId: String): BenchmarkComparison =
        BenchmarkComparison(
            beforeId = baselineId,
            afterId = CURRENT_ID,
            environmentChanges = listOf("buildType"),
            scenarios =
                listOf(
                    BenchmarkScenarioComparison(
                        scenarioId = MEASURED_IDS.first(),
                        comparable = true,
                        differences = emptyList(),
                        before = distribution(14_200_000L),
                        after = distribution(15_800_000L),
                        medianChangeNanos = 1_600_000L,
                    ),
                    BenchmarkScenarioComparison(
                        scenarioId = MEASURED_IDS.last(),
                        comparable = false,
                        differences = listOf("content"),
                        before = distribution(11_000_000L),
                        after = distribution(12_000_000L),
                        medianChangeNanos = null,
                    ),
                ),
        )

    private fun distribution(medianNanos: Long): BenchmarkDistribution =
        BenchmarkDistribution(
            sampleCount = 240,
            medianNanos = medianNanos,
            p90Nanos = medianNanos + 1_000_000L,
            p95Nanos = medianNanos + 2_000_000L,
            p99Nanos = medianNanos + 3_000_000L,
            maximumNanos = medianNanos + 4_000_000L,
            unstable = false,
        )

    private fun history(language: FixtureLanguage): List<BenchmarkReportSummary> =
        listOf(
            report(id = CURRENT_ID, createdAt = CURRENT_TIME_MILLIS, language = language).summary(),
            report(id = BASELINE_ID, createdAt = BASELINE_TIME_MILLIS, language = language).summary(),
            report(id = OLDER_ID, createdAt = OLDER_TIME_MILLIS, language = language).summary(),
        )

    private fun progress(): BenchmarkProgress =
        BenchmarkProgress(
            runId = "run",
            phase = BenchmarkPhase.Measuring,
            scenarioId = MEASURED_IDS.first(),
            round = 2,
            totalRounds = 5,
        )

    /** 截图输入的场景标题；真实标题由 app 的资源给出。 */
    private enum class FixtureLanguage(
        private val titles: Map<String, String>,
    ) {
        Chinese(
            mapOf(
                "settings-round-trip" to "设置页往返",
                "settings-scroll" to "设置页滚动",
                "top-level-switch" to "首页、聊天与日志切换",
                "instance-switcher" to "实例切换面板",
                "cold-start" to "进程冷启动",
            ),
        ),
        English(
            mapOf(
                "settings-round-trip" to "Settings round trip",
                "settings-scroll" to "Settings scroll",
                "top-level-switch" to "Home, chat and journal switching",
                "instance-switcher" to "Instance switcher panel",
                "cold-start" to "Cold start",
            ),
        ),

        ;

        fun title(id: String): String = titles.getValue(id)
    }

    private companion object {
        private const val CURRENT_ID: String = "current"
        private const val BASELINE_ID: String = "baseline"
        private const val OLDER_ID: String = "older"
        private const val CURRENT_TIME_MILLIS: Long = 1_760_000_000_000L
        private const val BASELINE_TIME_MILLIS: Long = 1_759_000_000_000L
        private const val OLDER_TIME_MILLIS: Long = 1_758_000_000_000L
        private val SCENARIO_IDS: List<Pair<String, Boolean>> =
            listOf(
                "settings-round-trip" to false,
                "settings-scroll" to false,
                "top-level-switch" to false,
                "instance-switcher" to false,
                "cold-start" to true,
            )
        private val MEASURED_IDS: List<String> =
            listOf("settings-round-trip", "settings-scroll")
    }
}

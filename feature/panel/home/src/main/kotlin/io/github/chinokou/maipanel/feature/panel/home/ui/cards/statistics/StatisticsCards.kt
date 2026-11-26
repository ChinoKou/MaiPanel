package io.github.chinokou.maipanel.feature.panel.home.ui.cards.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricItem
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactMetricStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterKeycap
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiMeter
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.chart.MaiChartData
import io.github.chinokou.maipanel.core.ui.chart.MaiChartKind
import io.github.chinokou.maipanel.core.ui.chart.MaiChartSeries
import io.github.chinokou.maipanel.core.ui.chart.MaiRankedBar
import io.github.chinokou.maipanel.core.ui.chart.MaiRankedBarChart
import io.github.chinokou.maipanel.core.ui.chart.MaiTimeSeriesChart
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.home.HomeCardScope
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.ModelStat
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsDashboard
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsRange
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsSummary
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.TimeSeriesPoint
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 统计卡的共享 ViewModel 键；全部统计卡取同一个实例。 */
private const val STATISTICS_VIEW_MODEL_KEY: String = "statistics-cards"

private enum class OverviewSubTab(
    val id: String,
) {
    Summary("summary"),
    Cache("cache"),
}

private enum class UsageTrendSubTab(
    val id: String,
) {
    Requests("requests"),
    Tokens("tokens"),
    Cost("cost"),
}

private enum class ModelUsageSubTab(
    val id: String,
) {
    Distribution("distribution"),
    Details("details"),
}

/** 统计总览卡：卡片内可快速切换「总览」与「缓存」视图。 */
@Composable
internal fun overviewPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel) { dashboard, _ ->
        OverviewWithCacheCardBody(summary = dashboard.summary)
    }

/** 用量趋势卡：同一张卡片内快速切换请求折线图、Token 输入/输出柱状图与费用柱状图。 */
@Composable
internal fun usageTrendPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel) { dashboard, range ->
        UsageTrendCardBody(
            points = dashboard.pointsFor(range),
            hourly = range.isHourly(),
        )
    }

/** 模型用量卡：同一张卡片内快速切换前十模型分布条形图与各模型指标明细。 */
@Composable
internal fun modelUsagePresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel) { dashboard, _ ->
        ModelUsageCardBody(
            summary = dashboard.summary,
            models = dashboard.modelStats,
        )
    }

@Composable
private fun statisticsPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel,
    body: @Composable (StatisticsDashboard, StatisticsRange) -> Unit,
): HomeCardPresentation {
    val state: ContentState<StatisticsDashboard> by viewModel.state.collectAsStateWithLifecycle()
    val range: StatisticsRange by viewModel.range.collectAsStateWithLifecycle()
    LaunchedEffect(scope.refreshToken) {
        viewModel.onRefreshSignal(scope.refreshToken)
    }
    LaunchedEffect(scope.homeActive, range) {
        if (scope.homeActive) {
            viewModel.refresh()
        }
    }
    return HomeCardPresentation(
        visible = true,
        actions = {
            RangeSelector(range = range, onSelect = viewModel::selectRange)
        },
        content = {
            MaiStateContainer(
                state = state,
                onRetry = viewModel::refresh,
                empty = {
                    EmptyStatisticsText()
                },
            ) { dashboard: StatisticsDashboard ->
                body(dashboard, range)
            }
        },
    )
}

/** 紧凑范围切换键帽组；全部统计卡共用同一个来源。 */
@Composable
internal fun RangeSelector(
    range: StatisticsRange,
    onSelect: (StatisticsRange) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        StatisticsRange.entries.forEach { option ->
            MaiFilterKeycap(
                label = stringResource(option.labelRes()),
                selected = option == range,
                onSelect = { onSelect(option) },
                compact = true,
            )
        }
    }
}

internal fun StatisticsRange.labelRes(): Int =
    when (this) {
        StatisticsRange.Last24Hours -> R.string.statistics_range_24h
        StatisticsRange.Last7Days -> R.string.statistics_range_7d
        StatisticsRange.Last30Days -> R.string.statistics_range_30d
    }

internal fun StatisticsRange.isHourly(): Boolean = this == StatisticsRange.Last24Hours

internal fun StatisticsDashboard.pointsFor(range: StatisticsRange): List<TimeSeriesPoint> = if (range.isHourly()) hourly else daily

@Composable
private fun axisLabels(
    points: List<TimeSeriesPoint>,
    hourly: Boolean,
): List<String> {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return remember(points, hourly, locale) {
        val formatter: DateTimeFormatter =
            if (hourly) {
                DateTimeFormatter.ofPattern(HOURLY_LABEL_PATTERN, locale)
            } else {
                DateTimeFormatter.ofPattern(DAILY_LABEL_PATTERN, locale)
            }
        points.map { point -> point.time?.format(formatter) ?: point.label }
    }
}

@Composable
private fun OverviewWithCacheCardBody(summary: StatisticsSummary) {
    var activeTabId: String by rememberSaveable { mutableStateOf(OverviewSubTab.Summary.id) }
    val options: List<MaiSegmentedOption> =
        listOf(
            MaiSegmentedOption(
                id = OverviewSubTab.Summary.id,
                label = stringResource(R.string.statistics_tab_overview),
            ),
            MaiSegmentedOption(
                id = OverviewSubTab.Cache.id,
                label = stringResource(R.string.statistics_tab_cache),
            ),
        )
    val motionShort: Int = MaiMotion.short

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiSegmentedBar(
            options = options,
            selectedId = activeTabId,
            onSelect = { activeTabId = it },
            compact = true,
        )
        AnimatedContent(
            targetState = activeTabId,
            transitionSpec = {
                fadeIn(tween(durationMillis = motionShort)) togetherWith
                    fadeOut(tween(durationMillis = motionShort))
            },
            label = "statisticsOverviewTab",
        ) { tabId ->
            if (tabId == OverviewSubTab.Cache.id) {
                CacheBody(summary = summary)
            } else {
                OverviewBody(summary = summary)
            }
        }
    }
}

@Composable
private fun UsageTrendCardBody(
    points: List<TimeSeriesPoint>,
    hourly: Boolean,
) {
    var activeTabId: String by rememberSaveable { mutableStateOf(UsageTrendSubTab.Requests.id) }
    val options: List<MaiSegmentedOption> =
        listOf(
            MaiSegmentedOption(
                id = UsageTrendSubTab.Requests.id,
                label = stringResource(R.string.statistics_tab_requests),
            ),
            MaiSegmentedOption(
                id = UsageTrendSubTab.Tokens.id,
                label = stringResource(R.string.statistics_tab_tokens),
            ),
            MaiSegmentedOption(
                id = UsageTrendSubTab.Cost.id,
                label = stringResource(R.string.statistics_tab_cost),
            ),
        )
    val motionShort: Int = MaiMotion.short

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiSegmentedBar(
            options = options,
            selectedId = activeTabId,
            onSelect = { activeTabId = it },
            compact = true,
        )
        AnimatedContent(
            targetState = activeTabId,
            transitionSpec = {
                fadeIn(tween(durationMillis = motionShort)) togetherWith
                    fadeOut(tween(durationMillis = motionShort))
            },
            label = "statisticsUsageTrendTab",
        ) { tabId ->
            when (tabId) {
                UsageTrendSubTab.Tokens.id -> TokenTrendBody(points = points, hourly = hourly)
                UsageTrendSubTab.Cost.id -> CostTrendBody(points = points, hourly = hourly)
                else -> RequestTrendBody(points = points, hourly = hourly)
            }
        }
    }
}

@Composable
private fun ModelUsageCardBody(
    summary: StatisticsSummary,
    models: List<ModelStat>,
) {
    var activeTabId: String by rememberSaveable { mutableStateOf(ModelUsageSubTab.Distribution.id) }
    val options: List<MaiSegmentedOption> =
        listOf(
            MaiSegmentedOption(
                id = ModelUsageSubTab.Distribution.id,
                label = stringResource(R.string.statistics_tab_distribution),
            ),
            MaiSegmentedOption(
                id = ModelUsageSubTab.Details.id,
                label = stringResource(R.string.statistics_tab_details),
            ),
        )
    val motionShort: Int = MaiMotion.short

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiSegmentedBar(
            options = options,
            selectedId = activeTabId,
            onSelect = { activeTabId = it },
            compact = true,
        )
        AnimatedContent(
            targetState = activeTabId,
            transitionSpec = {
                fadeIn(tween(durationMillis = motionShort)) togetherWith
                    fadeOut(tween(durationMillis = motionShort))
            },
            label = "statisticsModelUsageTab",
        ) { tabId ->
            if (tabId == ModelUsageSubTab.Details.id) {
                ModelDetailsBody(models = models)
            } else {
                ModelDistributionBody(summary = summary, models = models)
            }
        }
    }
}

@Composable
private fun OverviewBody(summary: StatisticsSummary) {
    val totalTokens: Long = summary.inputTokens + summary.outputTokens
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiCompactMetricStrip(
            items =
                listOf(
                    MaiCompactMetricItem(
                        label = stringResource(R.string.statistics_metric_requests),
                        value = numberText(summary.totalRequests),
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.statistics_metric_cost),
                        value = costText(summary.totalCost),
                    ),
                    MaiCompactMetricItem(
                        label = stringResource(R.string.statistics_metric_tokens),
                        value = numberText(totalTokens),
                    ),
                ),
        )
        Column {
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_tokens_io),
                value = "${numberText(summary.inputTokens)} / ${numberText(summary.outputTokens)}",
                monospaceValue = true,
            )
            MaiDivider()
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_avg_response),
                value = secondsText(summary.avgResponseTimeSeconds),
                monospaceValue = true,
            )
            MaiDivider()
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_messages_replies),
                value = "${numberText(summary.totalMessages)} / ${numberText(summary.totalReplies)}",
                monospaceValue = true,
            )
            MaiDivider()
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_online),
                value = hoursText(summary.onlineSeconds),
                monospaceValue = true,
            )
        }
    }
}

@Composable
private fun CacheBody(summary: StatisticsSummary) {
    val overallRate: Float = summary.cacheHitRate?.toFloat() ?: 0f
    val chatRate: Float = summary.chatCacheHitRate?.toFloat() ?: 0f
    val chatEligibleTokens: Long = summary.chatCacheHitTokens + summary.chatCacheMissTokens

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        MaiMeter(
            fraction = overallRate,
            label = stringResource(R.string.statistics_metric_cache_rate),
            valueText = percentText(summary.cacheHitRate),
            status = MaiStatus.Success,
        )
        MaiMeter(
            fraction = chatRate,
            label = stringResource(R.string.statistics_metric_chat_cache_rate),
            valueText = percentText(summary.chatCacheHitRate),
            status = MaiStatus.Info,
        )
        Column {
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_cache_hit),
                value = numberText(summary.cacheHitTokens),
                monospaceValue = true,
            )
            MaiDivider()
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_cache_miss),
                value = numberText(summary.cacheMissTokens),
                monospaceValue = true,
            )
            MaiDivider()
            MaiKeyValueRow(
                label = stringResource(R.string.statistics_metric_chat_cache_total),
                value = numberText(chatEligibleTokens),
                monospaceValue = true,
            )
        }
    }
}

@Composable
private fun RequestTrendBody(
    points: List<TimeSeriesPoint>,
    hourly: Boolean,
) {
    if (points.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        ChartScreenFrame {
            MaiTimeSeriesChart(
                data =
                    MaiChartData(
                        labels = axisLabels(points = points, hourly = hourly),
                        series = listOf(MaiChartSeries(values = points.map { point -> point.requests.toDouble() })),
                    ),
                kind = MaiChartKind.Line,
            )
        }
        MaiTag(
            text = stringResource(R.string.statistics_label_requests, numberText(points.sumOf { point -> point.requests })),
            tone = MaiTagTone.Neutral,
        )
    }
}

@Composable
private fun TokenTrendBody(
    points: List<TimeSeriesPoint>,
    hourly: Boolean,
) {
    if (points.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    val inputColor: Color = MaiColor.accent
    val outputColor: Color = MaiColor.accentSide
    val totalTokens: Long = points.sumOf { point -> point.inputTokens + point.outputTokens }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        ChartScreenFrame {
            MaiTimeSeriesChart(
                data =
                    MaiChartData(
                        labels = axisLabels(points = points, hourly = hourly),
                        series =
                            listOf(
                                MaiChartSeries(
                                    values = points.map { point -> point.inputTokens.toDouble() },
                                    name = stringResource(R.string.statistics_legend_input),
                                    color = inputColor,
                                ),
                                MaiChartSeries(
                                    values = points.map { point -> point.outputTokens.toDouble() },
                                    name = stringResource(R.string.statistics_legend_output),
                                    color = outputColor,
                                ),
                            ),
                    ),
                kind = MaiChartKind.Column,
            )
        }
        MaiTag(
            text = stringResource(R.string.statistics_label_tokens, numberText(totalTokens)),
            tone = MaiTagTone.Neutral,
        )
    }
}

@Composable
private fun CostTrendBody(
    points: List<TimeSeriesPoint>,
    hourly: Boolean,
) {
    if (points.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        ChartScreenFrame {
            MaiTimeSeriesChart(
                data =
                    MaiChartData(
                        labels = axisLabels(points = points, hourly = hourly),
                        series = listOf(MaiChartSeries(values = points.map { point -> point.cost })),
                    ),
                kind = MaiChartKind.Column,
            )
        }
        MaiTag(
            text = stringResource(R.string.statistics_label_cost, costText(points.sumOf { point -> point.cost })),
            tone = MaiTagTone.Neutral,
        )
    }
}

@Composable
private fun ModelDistributionBody(
    summary: StatisticsSummary,
    models: List<ModelStat>,
) {
    if (models.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    val bars: List<MaiRankedBar> =
        models.take(MODEL_ROWS).map { model ->
            MaiRankedBar(
                label = model.modelName,
                fraction =
                    if (summary.totalRequests > 0) {
                        model.requestCount.toDouble() / summary.totalRequests
                    } else {
                        0.0
                    },
                valueText = numberText(model.requestCount),
            )
        }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        ChartScreenFrame {
            MaiRankedBarChart(items = bars)
        }
        MaiText(
            text = stringResource(R.string.statistics_range_mismatch_note),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelDetailsBody(models: List<ModelStat>) {
    if (models.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    val visibleModels: List<ModelStat> = models.take(MODEL_ROWS)
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        visibleModels.forEachIndexed { index, model ->
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiText(
                        text = model.modelName,
                        role = MaiTextRole.Body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    MaiTag(
                        text = stringResource(R.string.statistics_label_requests, numberText(model.requestCount)),
                        tone = MaiTagTone.Accent,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                ) {
                    MaiTag(
                        text = stringResource(R.string.statistics_label_tokens, numberText(model.totalTokens)),
                        tone = MaiTagTone.Neutral,
                    )
                    MaiTag(
                        text = stringResource(R.string.statistics_label_cost, costText(model.totalCost)),
                        tone = MaiTagTone.Neutral,
                    )
                    MaiTag(
                        text = stringResource(R.string.statistics_label_cache_rate, percentText(model.cacheHitRate)),
                        tone = MaiTagTone.Neutral,
                    )
                    MaiTag(
                        text =
                            stringResource(
                                R.string.statistics_label_avg_response,
                                secondsText(model.avgResponseTimeSeconds),
                            ),
                        tone = MaiTagTone.Neutral,
                    )
                }
            }
            if (index < visibleModels.lastIndex) {
                MaiDivider()
            }
        }
    }
}

@Composable
private fun ChartScreenFrame(content: @Composable () -> Unit) {
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MaiSpacing.inline),
    ) {
        content()
    }
}

@Composable
private fun EmptyStatisticsText() {
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        shape = MaiShape.field,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MaiSpacing.field),
    ) {
        MaiText(
            text = stringResource(R.string.statistics_empty),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
internal fun numberText(value: Long): String {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return NumberFormat.getIntegerInstance(locale).format(value)
}

internal fun costText(value: Double): String {
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 2
    format.maximumFractionDigits = 4
    return format.format(value)
}

@Composable
internal fun secondsText(value: Double): String {
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 1
    return stringResource(R.string.statistics_unit_seconds, format.format(value))
}

@Composable
internal fun hoursText(seconds: Double): String {
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 1
    return stringResource(R.string.statistics_unit_hours, format.format(seconds / SECONDS_PER_HOUR))
}

@Composable
internal fun percentText(rate: Double?): String {
    if (rate == null) {
        return UNKNOWN_VALUE
    }
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 1
    return stringResource(R.string.statistics_unit_percent, format.format(rate * PERCENT_SCALE))
}

private const val UNKNOWN_VALUE: String = "—"
private const val HOURLY_LABEL_PATTERN: String = "HH:mm"
private const val DAILY_LABEL_PATTERN: String = "MM-dd"
private const val MODEL_ROWS: Int = 10
private const val SECONDS_PER_HOUR: Double = 3_600.0
private const val PERCENT_SCALE: Double = 100.0

package io.github.chinokou.maipanel.feature.statistics.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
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
import io.github.chinokou.maipanel.feature.statistics.R
import io.github.chinokou.maipanel.feature.statistics.domain.ModelStat
import io.github.chinokou.maipanel.feature.statistics.domain.StatisticsDashboard
import io.github.chinokou.maipanel.feature.statistics.domain.StatisticsRange
import io.github.chinokou.maipanel.feature.statistics.domain.StatisticsSummary
import io.github.chinokou.maipanel.feature.statistics.domain.TimeSeriesPoint
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 统计卡的共享 ViewModel 键；全部统计卡取同一个实例。 */
private const val STATISTICS_VIEW_MODEL_KEY: String = "statistics-cards"

/** 统计总览卡。 */
@Composable
internal fun overviewPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        OverviewBody(summary = dashboard.summary)
    }

/** 请求趋势卡。 */
@Composable
internal fun requestTrendPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        val range: StatisticsRange = viewModel.currentRange()
        RequestTrendBody(points = dashboard.pointsFor(range), hourly = range.isHourly())
    }

@Composable
internal fun tokenTrendPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        val range: StatisticsRange = viewModel.currentRange()
        TokenTrendBody(points = dashboard.pointsFor(range), hourly = range.isHourly())
    }

/** Prompt 缓存卡。 */
@Composable
internal fun promptCachePresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        CacheBody(summary = dashboard.summary)
    }

/** 费用趋势卡。 */
@Composable
internal fun costTrendPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        val range: StatisticsRange = viewModel.currentRange()
        CostTrendBody(points = dashboard.pointsFor(range), hourly = range.isHourly())
    }

/** 模型分布卡：前十模型按请求数排列，份额以汇总请求数为分母。 */
@Composable
internal fun modelDistributionPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        ModelDistributionBody(summary = dashboard.summary, models = dashboard.modelStats)
    }

/** 模型明细卡。 */
@Composable
internal fun modelDetailsPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = true) { dashboard ->
        ModelDetailsBody(models = dashboard.modelStats)
    }

/** 按日统计卡。 */
@Composable
internal fun dailyStatisticsPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel = hiltViewModel(key = STATISTICS_VIEW_MODEL_KEY),
): HomeCardPresentation =
    statisticsPresentation(scope = scope, viewModel = viewModel, withRange = false) { dashboard ->
        DailyBody(points = dashboard.daily)
    }

/** 统计卡的公共准备逻辑：共享状态、范围控件与读取时机。 */
@Composable
private fun statisticsPresentation(
    scope: HomeCardScope,
    viewModel: StatisticsCardsViewModel,
    withRange: Boolean,
    body: @Composable (StatisticsDashboard) -> Unit,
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
        actions =
            if (withRange) {
                {
                    RangeSelector(range = range, onSelect = viewModel::selectRange)
                }
            } else {
                null
            },
        content = {
            MaiStateContainer(
                state = state,
                onRetry = viewModel::refresh,
                onViewRawData = null,
                empty = {
                    MaiText(
                        text = stringResource(R.string.statistics_empty),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                },
            ) { dashboard: StatisticsDashboard ->
                body(dashboard)
            }
        },
    )
}

/** 范围切换控件；全部统计卡使用同一个来源。 */
@Composable
internal fun RangeSelector(
    range: StatisticsRange,
    onSelect: (StatisticsRange) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        StatisticsRange.entries.forEach { option ->
            MaiButton(
                text = stringResource(option.labelRes()),
                onClick = { onSelect(option) },
                style = if (option == range) MaiButtonStyle.Primary else MaiButtonStyle.Text,
                size = MaiButtonSize.Small,
            )
        }
    }
}

/** 范围对应的界面文字。 */
internal fun StatisticsRange.labelRes(): Int =
    when (this) {
        StatisticsRange.Last24Hours -> R.string.statistics_range_24h
        StatisticsRange.Last7Days -> R.string.statistics_range_7d
        StatisticsRange.Last30Days -> R.string.statistics_range_30d
    }

/** 当前范围；范围卡片读取时用它选择小时或日粒度。 */
internal fun StatisticsCardsViewModel.currentRange(): StatisticsRange = range.value

/** 24 小时范围按小时聚合，7 天与 30 天范围按日聚合。 */
internal fun StatisticsRange.isHourly(): Boolean = this == StatisticsRange.Last24Hours

/** 24 小时用小时序列，7 天与 30 天用日序列；空数组不补数据。 */
internal fun StatisticsDashboard.pointsFor(range: StatisticsRange): List<TimeSeriesPoint> = if (range.isHourly()) hourly else daily

/**
 * 图表横轴的时间标签（docs/ARCHITECTURE.md §11.5）。
 *
 * 服务端的 `timestamp` 是 `2026-11-08T10:00:00` 这样的文本；横轴按粒度显示：小时序列显示时与分，日序列
 * 显示月与日。时间无法解析时退回服务端原文。
 */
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
private fun OverviewBody(summary: StatisticsSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        MaiText(text = stringResource(R.string.statistics_label_requests, numberText(summary.totalRequests)), role = MaiTextRole.Body)
        MaiText(text = stringResource(R.string.statistics_label_cost, costText(summary.totalCost)), role = MaiTextRole.Body)
        MaiText(
            text =
                stringResource(
                    R.string.statistics_label_tokens,
                    stringResource(R.string.statistics_label_input, numberText(summary.inputTokens)) + " / " +
                        stringResource(R.string.statistics_label_output, numberText(summary.outputTokens)),
                ),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(
            text = stringResource(R.string.statistics_label_avg_response, secondsText(summary.avgResponseTimeSeconds)),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(
            text =
                stringResource(R.string.statistics_label_messages, numberText(summary.totalMessages)) + "  " +
                    stringResource(R.string.statistics_label_replies, numberText(summary.totalReplies)),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(
            text = stringResource(R.string.statistics_label_online, hoursText(summary.onlineSeconds)),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun CacheBody(summary: StatisticsSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        MaiText(
            text = stringResource(R.string.statistics_label_cache_rate, percentText(summary.cacheHitRate)),
            role = MaiTextRole.Body,
        )
        MaiText(
            text =
                stringResource(R.string.statistics_label_cache_hit, numberText(summary.cacheHitTokens)) + "  " +
                    stringResource(R.string.statistics_label_cache_miss, numberText(summary.cacheMissTokens)),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiText(
            text =
                stringResource(R.string.statistics_label_cache_rate, percentText(summary.chatCacheHitRate)),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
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
    MaiTimeSeriesChart(
        data =
            MaiChartData(
                labels = axisLabels(points = points, hourly = hourly),
                series = listOf(MaiChartSeries(values = points.map { point -> point.requests.toDouble() })),
            ),
        kind = MaiChartKind.Line,
    )
    MaiText(
        text = stringResource(R.string.statistics_label_requests, numberText(points.sumOf { point -> point.requests })),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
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

@Composable
private fun CostTrendBody(
    points: List<TimeSeriesPoint>,
    hourly: Boolean,
) {
    if (points.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    MaiTimeSeriesChart(
        data =
            MaiChartData(
                labels = axisLabels(points = points, hourly = hourly),
                series = listOf(MaiChartSeries(values = points.map { point -> point.cost })),
            ),
        kind = MaiChartKind.Line,
    )
    MaiText(
        text = stringResource(R.string.statistics_label_cost, costText(points.sumOf { point -> point.cost })),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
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
    MaiRankedBarChart(items = bars)
    MaiText(
        text = stringResource(R.string.statistics_range_mismatch_note),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
}

@Composable
private fun ModelDetailsBody(models: List<ModelStat>) {
    if (models.isEmpty()) {
        MaiText(
            text = stringResource(R.string.statistics_empty),
            role = MaiTextRole.Body,
            tone = MaiTextTone.Secondary,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        models.take(MODEL_ROWS).forEach { model ->
            MaiText(text = model.modelName, role = MaiTextRole.Body)
            MaiText(
                text =
                    stringResource(R.string.statistics_label_requests, numberText(model.requestCount)) + "  " +
                        stringResource(R.string.statistics_label_tokens, numberText(model.totalTokens)) + "  " +
                        stringResource(R.string.statistics_label_cost, costText(model.totalCost)),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
            MaiText(
                text =
                    stringResource(R.string.statistics_label_cache_rate, percentText(model.cacheHitRate)) + "  " +
                        stringResource(R.string.statistics_label_avg_response, secondsText(model.avgResponseTimeSeconds)),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
    }
}

@Composable
private fun DailyBody(points: List<TimeSeriesPoint>) {
    if (points.isEmpty()) {
        EmptyStatisticsText()
        return
    }
    MaiTimeSeriesChart(
        data =
            MaiChartData(
                labels = axisLabels(points = points, hourly = false),
                series = listOf(MaiChartSeries(values = points.map { point -> point.requests.toDouble() })),
            ),
        kind = MaiChartKind.Column,
    )
    MaiText(
        text = stringResource(R.string.statistics_label_requests, numberText(points.sumOf { point -> point.requests })),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
    MaiText(
        text = stringResource(R.string.statistics_label_cost, costText(points.sumOf { point -> point.cost })),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
    )
}

/** 空数据的统一文案。 */
@Composable
private fun EmptyStatisticsText() {
    MaiText(
        text = stringResource(R.string.statistics_empty),
        role = MaiTextRole.Body,
        tone = MaiTextTone.Secondary,
    )
}

/** 整数按当前界面语言分组。 */
@Composable
internal fun numberText(value: Long): String {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return NumberFormat.getIntegerInstance(locale).format(value)
}

/** 费用保留两位到四位小数。 */
internal fun costText(value: Double): String {
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 2
    format.maximumFractionDigits = 4
    return format.format(value)
}

/** 秒数保留一位小数。 */
@Composable
internal fun secondsText(value: Double): String {
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 1
    return stringResource(R.string.statistics_unit_seconds, format.format(value))
}

/** 秒数换算成小时并保留一位小数。 */
@Composable
internal fun hoursText(seconds: Double): String {
    val format: NumberFormat = NumberFormat.getNumberInstance()
    format.minimumFractionDigits = 0
    format.maximumFractionDigits = 1
    return stringResource(R.string.statistics_unit_hours, format.format(seconds / SECONDS_PER_HOUR))
}

/** 比率换算为百分比；null 显示未知。 */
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

/** 无法计算时的显示文字。 */
private const val UNKNOWN_VALUE: String = "—"

/** 小时序列的横轴标签：时与分。 */
private const val HOURLY_LABEL_PATTERN: String = "HH:mm"

/** 日序列的横轴标签：月与日。 */
private const val DAILY_LABEL_PATTERN: String = "MM-dd"

private const val MODEL_ROWS: Int = 10

private const val SECONDS_PER_HOUR: Double = 3_600.0

private const val PERCENT_SCALE: Double = 100.0

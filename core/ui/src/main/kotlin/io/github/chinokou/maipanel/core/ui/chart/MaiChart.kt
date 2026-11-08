package io.github.chinokou.maipanel.core.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToLong

/** 坐标轴标签的字号。 */
private val AxisLabelSize: TextUnit = 11.sp

/** 坐标轴描边的厚度。 */
private val AxisLineThickness: Dp = 1.dp

/** 图表形态。 */
public enum class MaiChartKind {
    /** 折线。 */
    Line,

    /** 柱状。 */
    Column,
}

/** 一条序列；长度与 [MaiChartData.labels] 相同。 */
public data class MaiChartSeries(
    public val values: List<Double>,
    public val name: String? = null,
    public val color: Color? = null,
)

/**
 * 图表数据：横轴标签与一至多条序列。
 *
 * 横轴按标签顺序等距排列；原始数值不在这里汇总或舍入。
 */
public data class MaiChartData(
    public val labels: List<String>,
    public val series: List<MaiChartSeries>,
)

/** 排行榜的一项。 */
public data class MaiRankedBar(
    public val label: String,
    public val fraction: Double,
    public val valueText: String,
)

/**
 * 时间序列图（docs/ARCHITECTURE.md §11.5）。
 *
 * 折线、柱状共用一份数据与横轴标签；背景、网格、文字与线条颜色来自 Mai token。
 *
 * @param data 标签与序列。
 * @param modifier 修饰符。
 * @param kind 图表形态。
 */
@Composable
public fun MaiTimeSeriesChart(
    data: MaiChartData,
    modifier: Modifier = Modifier,
    kind: MaiChartKind = MaiChartKind.Line,
) {
    if (data.labels.isEmpty() || data.series.isEmpty()) {
        return
    }
    val labelsKey: ExtraStore.Key<List<String>> = remember { ExtraStore.Key() }
    val modelProducer: CartesianChartModelProducer = remember { CartesianChartModelProducer() }
    LaunchedEffect(data, kind) {
        modelProducer.runTransaction {
            when (kind) {
                MaiChartKind.Line -> {
                    lineModel {
                        data.series.forEach { series -> series(y = series.values) }
                    }
                }

                MaiChartKind.Column -> {
                    columnModel {
                        data.series.forEach { series -> series(y = series.values) }
                    }
                }
            }
            extras { extras -> extras[labelsKey] = data.labels }
        }
    }
    val defaultSeriesColor: Color = MaiColor.accent
    val lineProvider =
        LineCartesianLayer.LineProvider.series(
            data.series.map { series ->
                LineCartesianLayer.rememberLine(
                    fill =
                        LineCartesianLayer.LineFill.single(
                            Fill(series.color ?: defaultSeriesColor),
                        ),
                    areaFill = null,
                )
            },
        )
    val columnProvider =
        ColumnCartesianLayer.ColumnProvider.series(
            data.series.map { series ->
                rememberLineComponent(
                    fill = Fill(series.color ?: defaultSeriesColor),
                    thickness = ColumnThickness,
                )
            },
        )
    val axisLine: com.patrykandpatrick.vico.compose.common.component.LineComponent =
        rememberLineComponent(fill = Fill(MaiColor.divider), thickness = AxisLineThickness)
    val axisLabel: com.patrykandpatrick.vico.compose.common.component.TextComponent =
        rememberTextComponent(
            TextStyle(color = MaiColor.contentSecondary, fontSize = AxisLabelSize),
        )
    val chart =
        rememberCartesianChart(
            when (kind) {
                MaiChartKind.Line -> {
                    rememberLineCartesianLayer(lineProvider = lineProvider)
                }

                MaiChartKind.Column -> {
                    rememberColumnCartesianLayer(
                        columnProvider = columnProvider,
                        mergeMode = { ColumnCartesianLayer.MergeMode.Stacked },
                    )
                }
            },
            startAxis =
                VerticalAxis.rememberStart(
                    line = axisLine,
                    label = axisLabel,
                    guideline = axisLine,
                    tick = axisLine,
                    valueFormatter =
                        CartesianValueFormatter { _, value, _ ->
                            formatAxisValue(value)
                        },
                ),
            bottomAxis =
                HorizontalAxis.rememberBottom(
                    line = axisLine,
                    label = axisLabel,
                    guideline = axisLine,
                    tick = axisLine,
                    valueFormatter =
                        CartesianValueFormatter { context, x, _ ->
                            context.model.extraStore[labelsKey]
                                .getOrNull(x.toInt())
                                .orEmpty()
                        },
                ),
        )
    Column(modifier = modifier.fillMaxWidth()) {
        CartesianChartHost(
            chart = chart,
            modelProducer = modelProducer,
            modifier = Modifier.fillMaxWidth().height(ChartHeight),
            scrollState = rememberVicoScrollState(scrollEnabled = false),
        )
        val named: List<MaiChartSeries> = data.series.filter { series -> series.name != null }
        if (named.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = MaiSpacing.inline / 2),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                named.forEach { series ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier =
                                Modifier
                                    .size(LegendDot)
                                    .background(color = series.color ?: defaultSeriesColor),
                        )
                        io.github.chinokou.maipanel.core.designsystem.component.MaiText(
                            text = series.name.orEmpty(),
                            role = io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole.Caption,
                            tone = io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone.Secondary,
                            modifier = Modifier.padding(start = MaiSpacing.inline / 2),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 横向排行榜：名称、数值与按份额绘制的横条（docs/ARCHITECTURE.md §11.5）。
 *
 * 条目按 [columns] 列排布，同一行内各列等宽；列数由调用方按可用宽度决定。长名称可换行，横条只表达
 * 份额，不依赖悬停显示关键数据。
 *
 * @param items 已排序的条目。
 * @param modifier 修饰符。
 * @param columns 每行的条目数，至少 1。
 */
@Composable
public fun MaiRankedBarChart(
    items: List<MaiRankedBar>,
    modifier: Modifier = Modifier,
    columns: Int = 1,
) {
    require(columns >= 1) { "排行榜的列数至少是 1（docs/ARCHITECTURE.md §11.5）" }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        items.chunked(columns).forEach { rowItems: List<MaiRankedBar> ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                rowItems.forEach { item: MaiRankedBar ->
                    Box(modifier = Modifier.weight(1f)) {
                        RankedBar(item = item)
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** 一条横条：名称与数值一行，下面按份额画横条。 */
@Composable
private fun RankedBar(item: MaiRankedBar) {
    val barColor: Color = MaiColor.accent
    val trackColor: Color = MaiColor.surfaceSunken
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                MaiText(text = item.label, role = MaiTextRole.Caption)
            }
            MaiText(
                text = item.valueText,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.padding(start = MaiSpacing.inline),
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .background(color = trackColor),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(item.fraction.coerceIn(0.0, 1.0).toFloat())
                        .height(BarHeight)
                        .background(color = barColor),
            )
        }
    }
}

/** 图表高度。 */
private val ChartHeight: Dp = 156.dp

/**
 * 纵轴刻度文字（docs/ARCHITECTURE.md §11.5）。
 *
 * 小于 [AXIS_COMPACT_THRESHOLD] 的取值按整数显示；更大的取值用 K、M、B 缩写，最多保留一位小数。图表库
 * 默认的 Double 文本会输出 `2.7E7` 这类科学计数法，刻度不可读。
 *
 * @param value 刻度值。
 */
internal fun formatAxisValue(value: Double): String {
    if (!value.isFinite()) {
        return ""
    }
    val sign: String = if (value < 0) "-" else ""
    val magnitude: Double = abs(value)
    return when {
        magnitude < AXIS_DECIMAL_LIMIT -> sign + plainNumber(magnitude)
        magnitude < AXIS_COMPACT_THRESHOLD -> sign + magnitude.roundToLong().toString()
        magnitude < AXIS_MILLION -> sign + abbreviated(magnitude / AXIS_THOUSAND) + "K"
        magnitude < AXIS_BILLION -> sign + abbreviated(magnitude / AXIS_MILLION) + "M"
        else -> sign + abbreviated(magnitude / AXIS_BILLION) + "B"
    }
}

/** 小数值：最多两位小数，整数不带小数点。 */
private fun plainNumber(value: Double): String {
    val rounded: Double = round(value * 100) / 100
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}

/** 缩写数值：最多一位小数，整数不带小数点。 */
private fun abbreviated(value: Double): String {
    val rounded: Double = round(value * 10) / 10
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}

/** 保留小数的取值上限，金额这类小数值最多显示两位小数。 */
private const val AXIS_DECIMAL_LIMIT: Double = 1_000.0

/** 从多大开始使用缩写。 */
private const val AXIS_COMPACT_THRESHOLD: Double = 100_000.0

/** 一千。 */
private const val AXIS_THOUSAND: Double = 1_000.0

/** 一百万。 */
private const val AXIS_MILLION: Double = 1_000_000.0

/** 十亿。 */
private const val AXIS_BILLION: Double = 1_000_000_000.0

/** 横条高度。 */
private val BarHeight: Dp = 6.dp

/** 柱宽。 */
private val ColumnThickness: Dp = 10.dp

/** 图例色块边长。 */
private val LegendDot: Dp = 8.dp

package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatusPill
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/** 一个统计值：名称在上、数值在下。 */
internal data class BenchmarkMetric(
    val label: String,
    val value: String,
)

/**
 * 统计值网格：每行两个，数值使用等宽数字，逐行对齐便于比较。
 *
 * @param metrics 统计值，按显示顺序给出。
 * @param modifier 修饰符。
 */
@Composable
internal fun BenchmarkMetricGrid(
    metrics: List<BenchmarkMetric>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        metrics.chunked(METRICS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.card)) {
                row.forEach { metric ->
                    BenchmarkMetricCell(metric = metric, modifier = Modifier.weight(1f))
                }
                repeat(METRICS_PER_ROW - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BenchmarkMetricCell(
    metric: BenchmarkMetric,
    modifier: Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
    ) {
        MaiText(text = metric.label, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary, maxLines = 1)
        MaiText(text = metric.value, role = MaiTextRole.Number, maxLines = 1)
    }
}

/** 分组内的一行说明文字；与列表行使用相同的左右边距。 */
@Composable
internal fun BenchmarkParagraph(
    text: String,
    modifier: Modifier = Modifier,
    role: MaiTextRole = MaiTextRole.Caption,
    tone: MaiTextTone = MaiTextTone.Secondary,
) {
    MaiText(
        text = text,
        role = role,
        tone = tone,
        modifier = modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
    )
}

/** 需要读屏软件播报的说明，例如运行失败的原因。 */
@Composable
internal fun BenchmarkLiveNotice(
    text: String,
    modifier: Modifier = Modifier,
    role: MaiTextRole = MaiTextRole.Body,
    tone: MaiTextTone = MaiTextTone.WarningText,
) {
    MaiText(
        text = text,
        role = role,
        tone = tone,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** 分组内部的次级标题，使用 heading 语义。 */
@Composable
internal fun BenchmarkSubheading(
    text: String,
    modifier: Modifier = Modifier,
) {
    MaiText(
        text = text,
        role = MaiTextRole.Subtitle,
        modifier = modifier.semantics { heading() },
    )
}

/** 状态标签：颜色之外另有图标与文字。 */
@Composable
internal fun BenchmarkStatusPill(
    status: BenchmarkStatus,
    modifier: Modifier = Modifier,
) {
    MaiStatusPill(
        text = benchmarkStatusLabel(status),
        status = benchmarkStatusKind(status),
        modifier = modifier,
    )
}

/** 统计值网格每行的数值个数。 */
private const val METRICS_PER_ROW: Int = 2

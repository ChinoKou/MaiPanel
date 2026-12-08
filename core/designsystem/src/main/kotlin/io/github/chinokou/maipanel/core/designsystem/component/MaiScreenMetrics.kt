package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * [MaiScreenMetricRow] 中的单格指标项。
 *
 * @param label 指标说明文字。
 * @param value 指标数值文本。
 * @param valueTone 数值颜色取向，默认使用下沉屏幕主文字色。
 * @param weight 横向列宽权重，默认均分 `1f`。
 * @param onClick 可选点击回调；传入后该指标格可直接轻触跳转。
 */
public data class MaiScreenMetric(
    public val label: String,
    public val value: String,
    public val valueTone: MaiTextTone = MaiTextTone.ScreenContent,
    public val weight: Float = 1f,
    public val onClick: (() -> Unit)? = null,
)

/**
 * 下沉屏幕多列指标条：以 [MaiSurfaceKind.Screen] 为载体，横向均分若干指标格并在列间绘制竖线分隔。
 *
 * 适用于模型库概览三栏计数、推理耗时/Token 三栏与状态弹窗指标行；需要附加底部进度条或说明时经 [footer] 插入。
 *
 * @param metrics 指标项列表，为空时不渲染。
 * @param modifier 修饰符。
 * @param valueRole 数值排版角色，默认 [MaiTextRole.Subtitle]。
 * @param footer 可选底部扩展内容（例如分隔线与占比进度条）。
 */
@Composable
public fun MaiScreenMetricRow(
    metrics: List<MaiScreenMetric>,
    modifier: Modifier = Modifier,
    valueRole: MaiTextRole = MaiTextRole.Subtitle,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (metrics.isEmpty()) {
        return
    }
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                metrics.forEachIndexed { index, metric ->
                    if (index > 0) {
                        ScreenVerticalDivider(height = METRIC_DIVIDER_HEIGHT)
                    }
                    val cellModifier =
                        Modifier
                            .weight(metric.weight.coerceAtLeast(0.1f))
                            .let { base ->
                                val handler = metric.onClick
                                if (handler != null) {
                                    base
                                        .clip(MaiShape.field)
                                        .clickable(role = Role.Button, onClick = handler)
                                } else {
                                    base
                                }
                            }.padding(horizontal = MaiSpacing.inline / 2, vertical = 2.dp)
                            .semantics(mergeDescendants = true) {}
                    Column(
                        modifier = cellModifier,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MaiText(
                            text = metric.label,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.ScreenSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        MaiText(
                            text = metric.value,
                            role = valueRole,
                            tone = metric.valueTone,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (footer != null) {
                footer()
            }
        }
    }
}

/**
 * [MaiScreenSpecGrid] 中的单项规格键值。
 *
 * @param label 属性名。
 * @param value 属性值。
 * @param valueTone 属性值颜色取向。
 */
public data class MaiScreenSpecItem(
    public val label: String,
    public val value: String,
    public val valueTone: MaiTextTone = MaiTextTone.ScreenContent,
)

/**
 * 下沉屏幕两列规格网格：以 [MaiSurfaceKind.Screen] 承载两列紧凑键值行，奇数末行自动横跨整行。
 *
 * @param items 规格条目列表，为空时不渲染。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiScreenSpecGrid(
    items: List<MaiScreenSpecItem>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        return
    }
    val rows: List<List<MaiScreenSpecItem>> = remember(items) { items.chunked(2) }
    MaiSurface(
        kind = MaiSurfaceKind.Screen,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = SPEC_CONTAINER_VERTICAL_PADDING),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { rowIndex, rowItems ->
                if (rowIndex > 0) {
                    MaiDivider(engraved = false)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = SPEC_ROW_VERTICAL_PADDING),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (rowItems.size == 1) {
                        ScreenSpecCell(
                            item = rowItems[0],
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        ScreenSpecCell(
                            item = rowItems[0],
                            modifier = Modifier.weight(1f).padding(end = SPEC_COLUMN_GAP),
                        )
                        ScreenVerticalDivider(height = SPEC_DIVIDER_HEIGHT)
                        ScreenSpecCell(
                            item = rowItems[1],
                            modifier = Modifier.weight(1f).padding(start = SPEC_COLUMN_GAP),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenSpecCell(
    item: MaiScreenSpecItem,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SPEC_LABEL_VALUE_GAP),
    ) {
        MaiText(
            text = item.label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.ScreenSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MaiText(
            text = item.value,
            role = MaiTextRole.Number,
            tone = item.valueTone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ScreenVerticalDivider(height: Dp) {
    Box(
        modifier =
            Modifier
                .width(1.dp)
                .height(height)
                .background(MaiColor.divider),
    )
}

private val METRIC_DIVIDER_HEIGHT: Dp = 28.dp
private val SPEC_DIVIDER_HEIGHT: Dp = 18.dp
private val SPEC_CONTAINER_VERTICAL_PADDING: Dp = 6.dp
private val SPEC_ROW_VERTICAL_PADDING: Dp = 5.dp
private val SPEC_COLUMN_GAP: Dp = 8.dp
private val SPEC_LABEL_VALUE_GAP: Dp = 6.dp

@MaiPreviews
@Composable
private fun MaiScreenMetricsPreview() {
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiScreenMetricRow(
                metrics =
                    listOf(
                        MaiScreenMetric(label = "厂商", value = "4 家"),
                        MaiScreenMetric(label = "模型", value = "12 个", valueTone = MaiTextTone.SuccessText),
                        MaiScreenMetric(label = "工具", value = "3 项"),
                    ),
            )
            MaiScreenSpecGrid(
                items =
                    listOf(
                        MaiScreenSpecItem(label = "上下文", value = "18 条"),
                        MaiScreenSpecItem(label = "工具定义", value = "6 个"),
                        MaiScreenSpecItem(label = "生成速度", value = "48.2 tok/s"),
                    ),
            )
        }
    }
}

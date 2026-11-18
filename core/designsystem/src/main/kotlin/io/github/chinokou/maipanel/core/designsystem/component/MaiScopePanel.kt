package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 示波屏面板内展示的一组结构化读数条目。
 *
 * @property label 指标名称。
 * @property value 指标数值（建议简短）。
 * @property valueColor 数值文字覆写颜色，为空时使用示波屏前景色。
 */
public data class MaiScopeMetric(
    public val label: String,
    public val value: String,
    public val valueColor: Color? = null,
)

/**
 * 示波屏与遥测状态视口容器。
 *
 * 基于 [MaiSurfaceKind.Scope] 绘制网格底纹、内凹暗边与高对比等宽前景色，适合作为概览页、运行监测、实例状态的主视觉仪表面板。
 */
@Composable
public fun MaiScopePanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalMaiThemeTokens.current
    MaiSurface(
        kind = MaiSurfaceKind.Scope,
        modifier = modifier.heightIn(min = MaiComponentMetrics.scopeMinHeight),
        onClick = onClick,
        contentPadding = PaddingValues(MaiSpacing.inline),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaiColor.scopeText) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (title != null || headerTrailing != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (title != null) {
                            MaiText(
                                text = title,
                                role = MaiTextRole.Label,
                                tone = MaiTextTone.ScopeContent,
                                modifier = Modifier.weight(1f).semantics { heading() },
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        if (headerTrailing != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                                content = headerTrailing,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(MaiSpacing.inline))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(tokens.depth.lineWidth)
                                .background(MaiColor.scopeGrid),
                    )
                    Spacer(modifier = Modifier.height(MaiSpacing.field))
                }
                content()
            }
        }
    }
}

/**
 * 示波屏面板内的单条等宽数字指标。
 */
@Composable
public fun MaiScopeMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 4),
    ) {
        MaiColoredText(
            text = label,
            role = MaiTextRole.Caption,
            color = MaiColor.scopeText.copy(alpha = 0.72f),
        )
        MaiColoredText(
            text = value,
            role = MaiTextRole.Number,
            color = valueColor ?: MaiColor.scopeText,
        )
    }
}

/**
 * 示波屏面板内等宽排列的多列遥测指标行，条目之间由网格分割线分隔。
 */
@Composable
public fun MaiScopeMetricRow(
    metrics: List<MaiScopeMetric>,
    modifier: Modifier = Modifier,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val gridColor = MaiColor.scopeGrid
    val dividerHeight = MaiSpacing.section + MaiSpacing.field
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        metrics.forEachIndexed { index, metric ->
            if (index > 0) {
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
                Box(
                    modifier =
                        Modifier
                            .width(lineWidth)
                            .height(dividerHeight)
                            .background(gridColor),
                )
                Spacer(modifier = Modifier.width(MaiSpacing.inline))
            }
            MaiScopeMetricItem(
                label = metric.label,
                value = metric.value,
                valueColor = metric.valueColor,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@MaiPreviews
@Composable
private fun MaiScopePanelPreview() {
    MaiPreviewSurface {
        MaiScopePanel(
            title = "MAIBOT // LIVE TELEMETRY",
            headerTrailing = {
                MaiStatusDot(status = MaiStatus.Success)
                MaiText(text = "ONLINE", role = MaiTextRole.Code, tone = MaiTextTone.ScopeContent)
            },
        ) {
            MaiScopeMetricRow(
                metrics =
                    listOf(
                        MaiScopeMetric(label = "已就绪分区", value = "32 / 36"),
                        MaiScopeMetric(label = "待同步改动", value = "3", valueColor = MaiColor.warning),
                        MaiScopeMetric(label = "延迟", value = "18ms"),
                    ),
            )
        }
    }
}

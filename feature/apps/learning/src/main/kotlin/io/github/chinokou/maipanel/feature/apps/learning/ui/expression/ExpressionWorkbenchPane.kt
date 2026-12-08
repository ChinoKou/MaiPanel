package io.github.chinokou.maipanel.feature.apps.learning.ui.expression

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiProgress
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorBuildState
import io.github.chinokou.maipanel.feature.apps.learning.ui.ExpressionUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningWorkbenchActionCard
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningWorkbenchCompactTile

/**
 * 表达方式二级工作台：分为「浏览与审核」和「导入与导出」两大职责分区。
 */
@Composable
internal fun ExpressionWorkbenchPane(
    state: ExpressionUiState,
    onRefresh: () -> Unit,
    onOpenBrowseList: () -> Unit,
    onOpenQuickReview: () -> Unit,
    onOpenReviewLogs: () -> Unit,
    onOpenClusters: () -> Unit,
    onOpenTextLearning: () -> Unit,
    onOpenJsonImport: () -> Unit,
    onOpenExportSheet: () -> Unit,
    onOpenLegacyImport: () -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val stats = state.stats
    val review = state.reviewStats
    val vectorBuild = state.vectorBuildProgress

    MaiPullToRefresh(
        isRefreshing = state.loading,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = MaiSpacing.page,
                    top = 2.dp,
                    end = MaiSpacing.page,
                    bottom = MaiSpacing.section + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "exp_workbench_metrics") {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = stringResource(R.string.learning_exp_metric_total), value = stats.total.toString()),
                            MaiScreenMetric(label = stringResource(R.string.learning_exp_metric_recent7), value = "+${stats.recent7Days}"),
                            MaiScreenMetric(
                                label = "已精选",
                                value = review.userChecked.toString(),
                                valueTone = MaiTextTone.SuccessText,
                            ),
                            MaiScreenMetric(
                                label = stringResource(R.string.learning_exp_metric_unchecked),
                                value = review.unchecked.toString(),
                                valueTone = if (review.unchecked > 0) MaiTextTone.WarningText else MaiTextTone.ScreenContent,
                            ),
                        ),
                )
            }

            if (vectorBuild.state == ExpressionVectorBuildState.Pending ||
                vectorBuild.state == ExpressionVectorBuildState.Running
            ) {
                item(key = "exp_workbench_vector_progress") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        MaiInlineFeedbackStrip(
                            text = "表达向量索引正在补建：${vectorBuild.completed}/${vectorBuild.total}（${vectorBuild.percent.toInt()}%）",
                            status = MaiStatus.Info,
                            useStatusLed = true,
                        )
                        MaiProgress(progress = (vectorBuild.percent / 100.0).toFloat().coerceIn(0f, 1f))
                    }
                }
            }

            // 分区 1：浏览与审核
            item(key = "section_browse") {
                MaiText(
                    text = "浏览与审核",
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.Secondary,
                )
            }

            item(key = "entry_browse_list") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_exp_workbench_browse_title),
                    subtitle =
                        if (stats.chatCount > 0) {
                            "共 ${stats.total} 条表达 · 覆盖 ${stats.chatCount} 个聊天"
                        } else {
                            "按范围、审核状态与排序检索或新增表达"
                        },
                    icon = MaiIcons.BotSettings.expression,
                    accentColor = MaiColor.accent,
                    onClick = onOpenBrowseList,
                )
            }

            item(key = "entry_quick_review") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_exp_quick_review),
                    subtitle =
                        if (review.unchecked > 0) {
                            "逐条筛选：人工精选保留，拒绝直接删除"
                        } else {
                            "当前无未精选条目，可复核已精选表达"
                        },
                    icon = MaiIcons.Status.success,
                    accentColor = if (review.unchecked > 0) MaiColor.warning else null,
                    onClick = onOpenQuickReview,
                )
            }

            item(key = "entry_browse_secondary_pair") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LearningWorkbenchCompactTile(
                        title = stringResource(R.string.learning_exp_review_logs),
                        subtitle = "查看 AI 审核与人工通过",
                        icon = MaiIcons.Domain.logs,
                        onClick = onOpenReviewLogs,
                        modifier = Modifier.weight(1f),
                    )
                    LearningWorkbenchCompactTile(
                        title = stringResource(R.string.learning_exp_clusters_short),
                        subtitle = "聚类簇与向量空间",
                        icon = MaiIcons.Domain.statistics,
                        onClick = onOpenClusters,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 分区 2：导入与导出
            item(key = "section_transfer") {
                MaiText(
                    text = "导入与导出",
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.Secondary,
                )
            }

            item(key = "entry_text_learning") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_action_text_learning),
                    subtitle = "粘贴聊天记录或文章，自动分块抽取并导入表达",
                    icon = MaiIcons.Domain.learning,
                    accentColor = MaiColor.info,
                    onClick = onOpenTextLearning,
                )
            }

            item(key = "entry_import_export_pair") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LearningWorkbenchCompactTile(
                        title = stringResource(R.string.learning_action_import),
                        subtitle = "从 JSON 文件导入",
                        icon = MaiIcons.Action.attachFile,
                        onClick = onOpenJsonImport,
                        modifier = Modifier.weight(1f),
                    )
                    LearningWorkbenchCompactTile(
                        title = stringResource(R.string.learning_action_export),
                        subtitle = "按范围导出 JSON",
                        icon = MaiIcons.Action.download,
                        onClick = onOpenExportSheet,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "entry_legacy_import") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_exp_legacy_import),
                    subtitle = "解析旧版 MaiBot SQLite 数据库并映射导入",
                    icon = MaiIcons.Domain.server,
                    onClick = onOpenLegacyImport,
                )
            }
        }
    }
}

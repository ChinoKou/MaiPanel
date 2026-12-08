package io.github.chinokou.maipanel.feature.apps.learning.ui.jargon

import androidx.compose.foundation.layout.Arrangement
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
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import io.github.chinokou.maipanel.feature.apps.learning.ui.JargonUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningWorkbenchActionCard
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningWorkbenchCompactTile

/**
 * 黑话词库二级工作台：展示词库真实统计、词库浏览主入口与导入导出工具。
 */
@Composable
internal fun JargonWorkbenchPane(
    state: JargonUiState,
    onRefresh: () -> Unit,
    onOpenBrowseList: () -> Unit,
    onOpenTextLearning: () -> Unit,
    onOpenJsonImport: () -> Unit,
    onOpenExportDialog: () -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val stats = state.stats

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
            item(key = "jargon_workbench_metrics") {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = stringResource(R.string.learning_exp_metric_total), value = stats.total.toString()),
                            MaiScreenMetric(
                                label = "有效黑话",
                                value = stats.confirmedJargon.toString(),
                                valueTone = MaiTextTone.SuccessText,
                            ),
                            MaiScreenMetric(
                                label = "非黑话",
                                value = stats.confirmedNotJargon.toString(),
                            ),
                            MaiScreenMetric(
                                label = "已推断",
                                value = stats.completeCount.toString(),
                            ),
                        ),
                )
            }

            // 分区 1：词库管理
            item(key = "jargon_section_browse") {
                MaiText(
                    text = "词库管理",
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.Secondary,
                )
            }

            item(key = "jargon_entry_browse_all") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_jargon_workbench_browse_title),
                    subtitle =
                        if (stats.chatCount > 0) {
                            "有效黑话 ${stats.confirmedJargon} 条 · 覆盖 ${stats.chatCount} 个聊天"
                        } else {
                            "按范围、分类与排序检索或新增黑话词条"
                        },
                    icon = MaiIcons.BotSettings.jargon,
                    accentColor = MaiColor.info,
                    onClick = onOpenBrowseList,
                )
            }

            // 分区 2：导入与导出
            item(key = "jargon_section_transfer") {
                MaiText(
                    text = "导入与导出",
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.Secondary,
                )
            }

            item(key = "jargon_entry_text_learning") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_action_text_learning),
                    subtitle = "粘贴聊天记录或文章，自动分块抽取并导入黑话",
                    icon = MaiIcons.Domain.learning,
                    accentColor = MaiColor.info,
                    onClick = onOpenTextLearning,
                )
            }

            item(key = "jargon_entry_import_export_pair") {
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
                        onClick = onOpenExportDialog,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

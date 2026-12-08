package io.github.chinokou.maipanel.feature.apps.learning.ui.emoji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import io.github.chinokou.maipanel.feature.apps.learning.ui.EmojiUiState
import io.github.chinokou.maipanel.feature.apps.learning.ui.components.LearningWorkbenchActionCard

/**
 * 表情包库二级工作台：展示统计概览、「查看表情包」浏览主入口以及「上传表情包」「缩略图缓存维护」工具入口。
 */
@Composable
internal fun EmojiWorkbenchPane(
    state: EmojiUiState,
    onRefresh: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenCacheMaintenance: () -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val stats = state.stats
    val pendingCount = stats.known + stats.unknown
    val topFormats =
        remember(stats.formats) {
            stats.formats.entries
                .sortedByDescending { it.value }
                .take(3)
                .joinToString(" · ") { "${it.key.uppercase()} ${it.value}" }
        }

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
            item(key = "emoji_workbench_metrics") {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(label = stringResource(R.string.learning_exp_metric_total), value = stats.total.toString()),
                            MaiScreenMetric(
                                label = stringResource(R.string.learning_emoji_status_adopted),
                                value = stats.adopted.toString(),
                                valueTone = MaiTextTone.SuccessText,
                            ),
                            MaiScreenMetric(
                                label = "待整理",
                                value = pendingCount.toString(),
                                valueTone = if (pendingCount > 0L) MaiTextTone.WarningText else MaiTextTone.ScreenContent,
                            ),
                            MaiScreenMetric(
                                label = stringResource(R.string.learning_exp_metric_recent7),
                                value = "+${stats.recentCount}",
                            ),
                        ),
                )
            }

            item(key = "emoji_section_browse") {
                MaiText(
                    text = "表情包管理",
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.Secondary,
                )
            }

            item(key = "emoji_entry_browse_all") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_emoji_workbench_browse_title),
                    subtitle =
                        if (topFormats.isNotBlank()) {
                            "据为己用 ${stats.adopted} 张 · $topFormats"
                        } else {
                            "按状态、格式与排序浏览或编辑表情包"
                        },
                    icon = MaiIcons.BotSettings.emoji,
                    accentColor = MaiColor.success,
                    onClick = onOpenGallery,
                )
            }

            item(key = "emoji_section_tools") {
                MaiText(
                    text = "上传与维护",
                    role = MaiTextRole.Label,
                    tone = MaiTextTone.Secondary,
                )
            }

            item(key = "emoji_entry_upload") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_emoji_upload),
                    subtitle = "选取本地图片或动图，单张或批量上传并注册",
                    icon = MaiIcons.Action.imageAdd,
                    accentColor = MaiColor.info,
                    onClick = onOpenUpload,
                )
            }

            item(key = "emoji_entry_cache") {
                LearningWorkbenchActionCard(
                    title = stringResource(R.string.learning_emoji_cache_title),
                    subtitle = "查看服务端缩略图覆盖率，执行预热或清理",
                    icon = MaiIcons.Domain.tools,
                    onClick = onOpenCacheMaintenance,
                )
            }
        }
    }
}

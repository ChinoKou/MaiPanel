package io.github.chinokou.maipanel.feature.apps.memory.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiPullToRefresh
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.R
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryHealthLevel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryRuntimeAlertBanner
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryWorkbenchActionCard
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.healthLevelMeta

/**
 * 长期记忆一级工作台首页：
 * 顶部 4 格可点击指标屏 + 快捷搜索条；
 * 下方按「核心记忆（高频人物印象与知识图谱置顶）」「导入与迁移（统一导入中心）」「维护与治理（含自然语言纠错）」分组，
 * 并排双列严格等高齐平，标题绝不被角标挤压截断。
 */
@Composable
internal fun MemoryWorkbenchPane(
    state: MemoryUiState,
    onRefresh: () -> Unit,
    onOpenRecordsSearch: (expandSearch: Boolean) -> Unit,
    onOpenNewFact: () -> Unit,
    onOpenProfilesBrowser: () -> Unit,
    onOpenTimelineBrowser: () -> Unit,
    onOpenImagesBrowser: () -> Unit,
    onOpenGraphFull: () -> Unit,
    onOpenImportCenter: () -> Unit,
    onOpenBundlesManager: () -> Unit,
    onOpenGovernanceSubPage: (MemorySubPage) -> Unit,
    onOpenRuntimeOverview: () -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val overview = state.runtimeOverview
    val (healthLabel, healthStatus) =
        if (overview != null) {
            healthLevelMeta(overview.healthLevel)
        } else {
            "检测中" to MaiStatus.Neutral
        }
    val healthTone =
        when (healthStatus) {
            MaiStatus.Success -> MaiTextTone.SuccessText
            MaiStatus.Warning -> MaiTextTone.WarningText
            MaiStatus.Danger -> MaiTextTone.DangerText
            MaiStatus.Info -> MaiTextTone.InfoText
            MaiStatus.Neutral -> MaiTextTone.ScreenContent
        }
    val totalVectors = overview?.pools?.sumOf { it.numVectors } ?: 0L
    val personStats = state.search.personStats
    val profileCount = state.search.profileCount
    val imageStatus = state.explore.imageStatus
    val episodeStatus = state.governance.episodeStatus
    val importTasks = (state.transfer.tasksContent as? ContentState.Content)?.value.orEmpty()
    val activeImports = importTasks.count { it.isActive }
    val failedImports = importTasks.count { it.status.equals("failed", ignoreCase = true) }

    val peopleMetricValue =
        when {
            profileCount != null && profileCount > 0 -> "$profileCount"
            personStats.total > 0 -> personStats.total.toString()
            else -> "—"
        }
    val episodesMetricValue =
        when {
            episodeStatus.done > 0 -> episodeStatus.done.toString()
            episodeStatus.total > 0 -> episodeStatus.total.toString()
            else -> "—"
        }

    MaiPullToRefresh(
        isRefreshing = state.workbenchLoading,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = MaiSpacing.page,
                    top = MaiSpacing.inline,
                    end = MaiSpacing.page,
                    bottom = MaiSpacing.section + bottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (overview != null &&
                (
                    overview.healthLevel == MemoryHealthLevel.RebuildRequired ||
                        overview.healthLevel == MemoryHealthLevel.Degraded ||
                        overview.healthLevel == MemoryHealthLevel.Unavailable
                )
            ) {
                item(key = "memory_workbench_alert") {
                    MemoryRuntimeAlertBanner(
                        overview = overview,
                        onOpenRuntime = onOpenRuntimeOverview,
                    )
                }
            }

            item(key = "memory_workbench_metrics") {
                MaiScreenMetricRow(
                    metrics =
                        listOf(
                            MaiScreenMetric(
                                label = "运行状态",
                                value = healthLabel,
                                valueTone = healthTone,
                                onClick = onOpenRuntimeOverview,
                            ),
                            MaiScreenMetric(
                                label = "记忆向量",
                                value = if (overview != null) totalVectors.toString() else "—",
                                onClick = { onOpenRecordsSearch(false) },
                            ),
                            MaiScreenMetric(
                                label = "人物印象",
                                value = peopleMetricValue,
                                onClick = onOpenProfilesBrowser,
                            ),
                            MaiScreenMetric(
                                label = "情景故事",
                                value = episodesMetricValue,
                                onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceEpisodes) },
                            ),
                        ),
                )
            }

            item(key = "memory_quick_search_bar") {
                MaiCard(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { onOpenRecordsSearch(true) },
                    accentColor = MaiColor.accent,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    contentSpacing = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Action.search,
                            contentDescription = null,
                            tint = MaiColor.accentText,
                            modifier = Modifier.size(18.dp),
                        )
                        MaiText(
                            text =
                                if (overview != null && overview.availableChannels.isNotEmpty()) {
                                    "搜记忆、人物、事实、关系…（${overview.availableChannels.size} 路召回）"
                                } else {
                                    "搜记忆、人物、事实、关系…"
                                },
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                            modifier = Modifier.weight(1f),
                        )
                        MaiIcon(
                            ref = MaiIcons.Navigation.forward,
                            contentDescription = null,
                            tint = MaiColor.contentSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // ------------------------------------------------ 分组一：核心记忆（高频人物印象与知识图谱置顶）
            item(key = "memory_group_core") {
                WorkbenchSectionHeader(title = "核心记忆")
            }

            item(key = "memory_entry_profiles") {
                val peopleSubtitle =
                    buildString {
                        if (profileCount != null && profileCount > 0) {
                            append("已建立 $profileCount 份活跃 AI 画像")
                            if (personStats.total > 0) {
                                append(" · 认识 ${personStats.total} 位联系人")
                            }
                        } else if (personStats.total > 0) {
                            append("查看 AI 画像、支撑证据与全部 ${personStats.total} 位联系人")
                        } else {
                            append("查看 AI 人物画像、事实证据、别名覆写与联系人名册")
                        }
                    }
                MemoryWorkbenchActionCard(
                    title = "人物印象",
                    subtitle = peopleSubtitle,
                    icon = MaiIcons.Domain.user,
                    iconTint = MaiColor.infoText,
                    accentColor = MaiColor.info,
                    onClick = onOpenProfilesBrowser,
                )
            }

            item(key = "memory_entry_graph") {
                MemoryWorkbenchActionCard(
                    title = "知识图谱",
                    subtitle = "浏览核心实体关系网络、关系排行与三层证据子图",
                    icon = MaiIcons.Domain.memory,
                    iconTint = MaiColor.accentText,
                    accentColor = MaiColor.accent,
                    onClick = onOpenGraphFull,
                )
            }

            item(key = "memory_entry_stories_timeline_row") {
                val episodeSubtitle =
                    when {
                        episodeStatus.done > 0 && episodeStatus.pending > 0 -> {
                            "已归纳 ${episodeStatus.done} 段 · ${episodeStatus.pending} 待整理"
                        }

                        episodeStatus.done > 0 -> {
                            "已归纳 ${episodeStatus.done} 段群聊与经历故事"
                        }

                        else -> {
                            "按事件脉络浏览完整情景故事"
                        }
                    }
                EqualHeightCardRow {
                    MemoryWorkbenchActionCard(
                        title = "情景故事",
                        subtitle = episodeSubtitle,
                        icon = MaiIcons.BotSettings.messages,
                        iconTint = MaiColor.infoText,
                        compact = true,
                        onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceEpisodes) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    MemoryWorkbenchActionCard(
                        title = "记忆动态",
                        subtitle = "按群聊查看近期新增与演变记录",
                        icon = MaiIcons.Domain.clock,
                        iconTint = MaiColor.warningText,
                        compact = true,
                        onClick = onOpenTimelineBrowser,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            item(key = "memory_entry_fact_images_row") {
                val imageEnabled = imageStatus != null && imageStatus.disabled != true && imageStatus.enabled != false
                val imageSubtitle =
                    when {
                        imageStatus != null && imageEnabled -> {
                            "共 ${imageStatus.assetCount} 张 · 已索引 ${imageStatus.readyVectorCount}"
                        }

                        else -> {
                            "服务端当前未启用图片记忆"
                        }
                    }
                EqualHeightCardRow {
                    MemoryWorkbenchActionCard(
                        title = "新增事实",
                        subtitle = "直接为人物或聊天写入确定事实",
                        icon = MaiIcons.Action.add,
                        iconTint = MaiColor.accentText,
                        compact = true,
                        onClick = onOpenNewFact,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    MemoryWorkbenchActionCard(
                        title = "图片记忆",
                        subtitle = imageSubtitle,
                        icon = MaiIcons.BotSettings.visual,
                        iconTint = MaiColor.infoText,
                        compact = true,
                        onClick = onOpenImagesBrowser,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            // ------------------------------------------------ 分组二：导入与迁移
            item(key = "memory_group_transfer") {
                WorkbenchSectionHeader(title = "导入与迁移")
            }

            item(key = "memory_entry_transfer_row") {
                val importSubtitle =
                    when {
                        activeImports > 0 -> "$activeImports 个任务进行中 · 新建或查看进度"
                        failedImports > 0 -> "$failedImports 个任务失败 · 重试或新建导入"
                        else -> "新建文本/文件导入与查看任务队列"
                    }
                val queueBadge =
                    when {
                        activeImports > 0 -> "$activeImports 进行中"
                        failedImports > 0 -> "$failedImports 失败"
                        else -> null
                    }
                val queueBadgeTone =
                    if (failedImports > 0 && activeImports == 0) {
                        MaiTagTone.Status(MaiStatus.Danger)
                    } else {
                        MaiTagTone.Status(MaiStatus.Info)
                    }
                EqualHeightCardRow {
                    MemoryWorkbenchActionCard(
                        title = "导入中心",
                        subtitle = importSubtitle,
                        icon = MaiIcons.Action.attachFile,
                        iconTint = MaiColor.infoText,
                        badge = queueBadge,
                        badgeTone = queueBadgeTone,
                        compact = true,
                        onClick = onOpenImportCenter,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    MemoryWorkbenchActionCard(
                        title = "记忆包管理",
                        subtitle = "导出、安装与卸载 .amembundle",
                        icon = MaiIcons.BotSettings.files,
                        iconTint = MaiColor.accentText,
                        compact = true,
                        onClick = onOpenBundlesManager,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            // ------------------------------------------------ 分组三：维护与治理（含自然语言纠错）
            item(key = "memory_group_governance") {
                WorkbenchSectionHeader(title = "维护与治理")
            }

            item(key = "memory_entry_correction") {
                MemoryWorkbenchActionCard(
                    title = "自然语言纠错",
                    subtitle = "直接用口语告诉麦麦哪里记错了，预览修正计划后生效并可回滚",
                    icon = MaiIcons.Action.edit,
                    iconTint = MaiColor.accentText,
                    accentColor = MaiColor.warning,
                    onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceCorrection) },
                )
            }

            item(key = "memory_gov_row_1") {
                EqualHeightCardRow {
                    MemoryWorkbenchActionCard(
                        title = stringResource(R.string.memory_gov_maintenance),
                        subtitle = "强化、冻结、限时保护与回收站",
                        icon = MaiIcons.Domain.tools,
                        iconTint = MaiColor.warningText,
                        compact = true,
                        onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceMaintenance) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    MemoryWorkbenchActionCard(
                        title = stringResource(R.string.memory_gov_delete),
                        subtitle = "按来源清理、软删除回溯与清空",
                        icon = MaiIcons.Action.delete,
                        iconTint = MaiColor.dangerText,
                        compact = true,
                        onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceDelete) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            item(key = "memory_gov_row_2") {
                EqualHeightCardRow {
                    MemoryWorkbenchActionCard(
                        title = stringResource(R.string.memory_gov_feedback),
                        subtitle = "自动反馈纠错历史与回滚",
                        icon = MaiIcons.Action.refresh,
                        iconTint = MaiColor.accentText,
                        compact = true,
                        onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceFeedback) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    MemoryWorkbenchActionCard(
                        title = stringResource(R.string.memory_gov_tuning),
                        subtitle = "自动召回调优任务与参数档案",
                        icon = MaiIcons.Navigation.settings,
                        iconTint = MaiColor.infoText,
                        compact = true,
                        onClick = { onOpenGovernanceSubPage(MemorySubPage.GovernanceTuning) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualHeightCardRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun WorkbenchSectionHeader(title: String) {
    MaiText(
        text = title,
        role = MaiTextRole.Label,
        tone = MaiTextTone.Secondary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

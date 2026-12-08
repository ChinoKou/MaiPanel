package io.github.chinokou.maipanel.feature.apps.memory.ui.runtime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryVectorSpaceItem
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryRuntimeUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatByteSize
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.healthLevelMeta

/**
 * 运行诊断二级页：
 * 顶部采用下沉指标屏直观呈现运行态与双向量池规模；
 * Embedding 自检卡片复用模型管理同款流动脉冲高亮边框与下沉结果卡，原地完成自检反馈而不打断顶栏。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryRuntimeScreen(
    state: MemoryRuntimeUiState,
    onRetry: () -> Unit,
    onRunSelfCheck: () -> Unit,
    onToggleAutoSave: (Boolean) -> Unit,
    onSaveRuntimeState: () -> Unit,
    onDeleteVectorSpace: (MemoryVectorSpaceItem) -> Unit,
    onPreviewRebuild: () -> Unit,
    onExecuteRebuild: (total: Long) -> Unit,
) {
    when (val content = state.overviewContent) {
        is ContentState.Loading -> {
            MaiLoadingState(description = "正在加载长期记忆运行诊断…")
        }

        is ContentState.Failed -> {
            MemoryErrorState(error = content.error, onRetry = onRetry)
        }

        is ContentState.Empty -> {
            MaiEmptyState(title = "无法获取运行状态", description = "请检查后端长期记忆组件是否已启用。")
        }

        is ContentState.Content -> {
            val ov = content.value
            val (healthLabel, healthStatus) = healthLevelMeta(ov.healthLevel)
            val healthTone =
                when (healthStatus) {
                    MaiStatus.Success -> MaiTextTone.SuccessText
                    MaiStatus.Warning -> MaiTextTone.WarningText
                    MaiStatus.Danger -> MaiTextTone.DangerText
                    MaiStatus.Info -> MaiTextTone.InfoText
                    MaiStatus.Neutral -> MaiTextTone.ScreenContent
                }
            val paragraphVectors =
                ov.pools.firstOrNull { it.name.contains("paragraph", ignoreCase = true) }?.numVectors
                    ?: ov.pools.firstOrNull()?.numVectors
                    ?: 0L
            val graphVectors =
                ov.pools.firstOrNull { it.name.contains("graph", ignoreCase = true) }?.numVectors ?: 0L

            val selfCheckHighlight =
                when {
                    state.selfChecking -> MaiHighlightState.Running
                    state.selfCheckError != null -> MaiHighlightState.Error
                    state.selfCheckReport?.ok == true -> MaiHighlightState.Success
                    state.selfCheckReport?.ok == false -> MaiHighlightState.Error
                    else -> MaiHighlightState.None
                }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "runtime_metrics_screen") {
                    MaiScreenMetricRow(
                        metrics =
                            listOf(
                                MaiScreenMetric(label = "运行状态", value = healthLabel, valueTone = healthTone),
                                MaiScreenMetric(label = "段落向量", value = paragraphVectors.toString()),
                                MaiScreenMetric(label = "图谱向量", value = graphVectors.toString()),
                                MaiScreenMetric(
                                    label = "向量维度",
                                    value = if (ov.embeddingDimension > 0) ov.embeddingDimension.toString() else "—",
                                ),
                            ),
                    )
                }

                // Embedding 连通性自检（复用模型管理同款脉冲动画与下沉结果卡，单按钮直测）
                item(key = "self_check_card") {
                    MaiCard(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .maiHighlightBorder(selfCheckHighlight),
                        accentColor =
                            when (selfCheckHighlight) {
                                MaiHighlightState.Running -> MaiColor.info
                                MaiHighlightState.Success -> MaiColor.success
                                MaiHighlightState.Error -> MaiColor.danger
                                else -> MaiColor.accent
                            },
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                MaiText(text = "Embedding 连通性自检", role = MaiTextRole.Subtitle)
                                MaiText(
                                    text = "实测向量编码耗时与存储维度是否一致",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            MaiCompactActionButton(
                                icon = MaiIcons.Action.test,
                                contentDescription = "执行 Embedding 自检",
                                label = if (state.selfChecking) "检测中" else "自检",
                                loading = state.selfChecking,
                                tint = MaiColor.accentText,
                                highlight = selfCheckHighlight,
                                onClick = onRunSelfCheck,
                            )
                        }

                        AnimatedVisibility(
                            visible = state.selfChecking || state.selfCheckReport != null || state.selfCheckError != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            MaiRecessedCard(highlight = selfCheckHighlight) {
                                when {
                                    state.selfChecking -> {
                                        MaiText(
                                            text = "正在发起一次实时向量编码探测，请稍候…",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }

                                    state.selfCheckError != null -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            MaiTag(text = "自检失败", tone = MaiTagTone.Status(MaiStatus.Danger))
                                            MaiText(
                                                text = state.selfCheckError,
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.DangerText,
                                            )
                                        }
                                    }

                                    state.selfCheckReport != null -> {
                                        val rep = state.selfCheckReport
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                MaiTag(
                                                    text = if (rep.ok) "自检通过" else "自检未通过",
                                                    tone =
                                                        MaiTagTone.Status(
                                                            if (rep.ok) MaiStatus.Success else MaiStatus.Danger,
                                                        ),
                                                )
                                                MaiText(
                                                    text = "${"%.1f".format(rep.elapsedMs)} ms",
                                                    role = MaiTextRole.Number,
                                                    tone = if (rep.ok) MaiTextTone.SuccessText else MaiTextTone.DangerText,
                                                )
                                            }
                                            if (rep.message.isNotBlank()) {
                                                MaiText(text = rep.message, role = MaiTextRole.Body)
                                            }
                                            MaiText(
                                                text =
                                                    "维度核对：配置 ${rep.configuredDimension} · 编码 ${rep.encodedDimension} · 存储 ${rep.vectorStoreDimension}",
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.Secondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 检索引擎与通道状态
                item(key = "engine_status_card") {
                    MaiCard(
                        title = "检索引擎与通道",
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        if (ov.availableChannels.isNotEmpty() || ov.unavailableChannels.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ov.availableChannels.forEach { ch ->
                                    MaiTag(text = "✓ ${formatChannelLabel(ch)}", tone = MaiTagTone.Status(MaiStatus.Success))
                                }
                                ov.unavailableChannels.forEach { ch ->
                                    MaiTag(text = "✗ ${formatChannelLabel(ch)}", tone = MaiTagTone.Status(MaiStatus.Danger))
                                }
                            }
                        }
                        MaiRecessedCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MaiKeyValueRow(label = "检索模式", value = formatRetrievalMode(ov.retrievalMode))
                                MaiKeyValueRow(label = "向量池架构", value = formatPoolMode(ov.vectorPoolsEffectiveMode))
                                MaiKeyValueRow(label = "指纹校验", value = formatFingerprintStatus(ov.embeddingFingerprintStatus))
                                MaiKeyValueRow(label = "关系向量", value = if (ov.relationVectorsEnabled) "已启用" else "未启用")
                                val backfillText =
                                    if (ov.backfillPending == 0 && ov.backfillRunning == 0 && ov.backfillFailed == 0) {
                                        "空闲（已完成 ${ov.backfillDone}）"
                                    } else {
                                        "待办 ${ov.backfillPending} · 运行 ${ov.backfillRunning} · 失败 ${ov.backfillFailed}"
                                    }
                                MaiKeyValueRow(label = "段落回填", value = backfillText)
                            }
                        }
                        if (ov.dataDir.isNotBlank()) {
                            MaiText(
                                text = "数据目录：${ov.dataDir}",
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // 持久化与索引重建
                item(key = "persistence_rebuild_card") {
                    MaiCard(
                        title = "存储与索引维护",
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        MaiSettingSwitch(
                            title = "启用自动保存",
                            subtitle = "定期将内存索引变更自动落盘；切换后需点击保存持久化开关",
                            checked = ov.autoSave,
                            onCheckedChange = onToggleAutoSave,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MaiButton(
                                text = if (state.runtimeBusy) "保存中…" else "立即保存落盘",
                                onClick = onSaveRuntimeState,
                                enabled = !state.runtimeBusy,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.weight(1f),
                            )
                            MaiButton(
                                text = "重建预检",
                                onClick = onPreviewRebuild,
                                enabled = !state.runtimeBusy,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        state.rebuildDryRunPreview?.let { prev ->
                            MaiRecessedCard(highlight = MaiHighlightState.Modified) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MaiText(
                                        text = "预检统计：段落 ${prev.paragraphs} · 实体 ${prev.entities} · 关系 ${prev.relations}（合计 ${prev.total}）",
                                        role = MaiTextRole.Caption,
                                    )
                                    MaiButton(
                                        text = "确认执行全量重建（${prev.total}）",
                                        onClick = { onExecuteRebuild(prev.total) },
                                        enabled = !state.runtimeBusy,
                                        style = MaiButtonStyle.Danger,
                                        size = MaiButtonSize.Small,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        state.lastRebuildResult?.let { done ->
                            MaiBanner(
                                title = "上次重建完成",
                                message = "成功 ${done.done} · 失败 ${done.failed} ${done.advice}",
                                status = if (done.failed > 0L) MaiStatus.Warning else MaiStatus.Success,
                            )
                        }
                    }
                }

                if (state.vectorSpacesSupported && state.vectorSpaces.isNotEmpty()) {
                    item(key = "vector_spaces_header") {
                        MaiText(text = "已归档向量空间（${state.vectorSpaces.size}）", role = MaiTextRole.Label, tone = MaiTextTone.Secondary)
                    }
                    items(state.vectorSpaces, key = { it.spaceId }) { space ->
                        MaiCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp),
                            contentSpacing = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MaiText(
                                            text = space.model.ifBlank { formatCompactId(space.spaceId) },
                                            role = MaiTextRole.Subtitle,
                                        )
                                        val spaceTone =
                                            if (space.state.equals("active", ignoreCase = true)) {
                                                MaiTagTone.Status(MaiStatus.Success)
                                            } else {
                                                MaiTagTone.Muted
                                            }
                                        MaiTag(text = formatRecordStatusLabel(space.state), tone = spaceTone)
                                    }
                                    val spaceDesc =
                                        "${space.provider.ifBlank { "默认提供方" }} · ${space.dimension} 维 · " +
                                            "${space.vectorCount} 向量 · ${formatByteSize(space.sizeBytes)}"
                                    MaiText(
                                        text = spaceDesc,
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                    MaiText(
                                        text = "最近使用：${formatMemoryTime(space.lastUsedAtMillis)}",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                }
                                if (space.canDelete) {
                                    MaiButton(
                                        text = "删除",
                                        onClick = { onDeleteVectorSpace(space) },
                                        style = MaiButtonStyle.Danger,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatPoolMode(raw: String): String =
    when (raw.trim().lowercase()) {
        "dual" -> "双池（段落 + 图谱）"
        "single" -> "单向量池"
        else -> raw.ifBlank { "—" }
    }

private fun formatRetrievalMode(raw: String): String =
    when (raw.trim().lowercase()) {
        "hybrid" -> "混合检索"
        "vector" -> "向量检索"
        "sparse" -> "关键词稀疏检索"
        "graph" -> "图谱检索"
        else -> raw.ifBlank { "—" }
    }

private fun formatChannelLabel(raw: String): String =
    when (raw.trim().lowercase()) {
        "metadata" -> "元数据"
        "sparse" -> "稀疏检索"
        "graph" -> "知识图谱"
        "vector_read" -> "向量读取"
        "vector_write" -> "向量写入"
        "embedding" -> "向量编码"
        else -> raw
    }

private fun formatFingerprintStatus(raw: String): String =
    when (raw.trim().lowercase()) {
        "matched", "match", "ok" -> "指纹匹配"
        "mismatch" -> "指纹不一致（需重建）"
        "missing" -> "缺失指纹"
        else -> raw.ifBlank { "—" }
    }

package io.github.chinokou.maipanel.feature.apps.memory.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetric
import io.github.chinokou.maipanel.core.designsystem.component.MaiScreenMetricRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.media.MaiImageLightboxDialog
import io.github.chinokou.maipanel.core.ui.media.MaiMediaThumbnail
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryExploreUiState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatByteSize
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordTypeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta

/** 图片记忆详情、认知增修、关联管理与以图搜图三级页。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryImageDetailScreen(
    assetId: String,
    state: MemoryExploreUiState,
    onRetry: () -> Unit,
    onOpenLightbox: (Boolean) -> Unit,
    onDeleteOccurrence: (occurrenceId: String, chatName: String) -> Unit,
    onAddObservation: (occurrenceId: String, text: String, supersedesId: String?) -> Unit,
    onInvalidateLink: (linkId: String) -> Unit,
    onUpdateThreshold: (Double) -> Unit,
    onSearchSimilar: (chatId: String?) -> Unit,
    onOpenHitAsset: (String) -> Unit,
    onOpenRecordDetail: (rawType: String, id: String) -> Unit,
) {
    when (val content = state.imageDetailContent) {
        is ContentState.Loading -> {
            MaiLoadingState(description = "正在加载图片记忆详情…")
        }

        is ContentState.Failed -> {
            MemoryErrorState(error = content.error, onRetry = onRetry)
        }

        is ContentState.Empty -> {
            MaiEmptyState(title = "图片不存在", description = "该图片资产可能已被删除。")
        }

        is ContentState.Content -> {
            val detail = content.value
            val asset = detail.asset
            var obsText by remember(assetId) { mutableStateOf("") }
            var revisingObsId by remember(assetId) { mutableStateOf<String?>(null) }
            var thresholdText by remember(assetId, state.imageSearchThreshold) {
                mutableStateOf("%.2f".format(state.imageSearchThreshold).trimEnd('0').trimEnd('.'))
            }
            val defaultOccId =
                detail.occurrences
                    .firstOrNull()
                    ?.occurrenceId
                    .orEmpty()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "preview") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .aspectRatio(1.3f)
                                    .clip(MaiShape.card)
                                    .background(MaiColor.surfaceSunken)
                                    .clickable { onOpenLightbox(true) },
                            contentAlignment = Alignment.Center,
                        ) {
                            MaiMediaThumbnail(
                                source = MediaSource.SessionPath(path = asset.contentPath),
                                contentDescription = asset.assetId,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        MaiText(
                            text = "轻触图片可全屏缩放查看",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }

                item(key = "asset_meta") {
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 4.dp,
                    ) {
                        MaiKeyValueRow(label = "图片编号", value = formatCompactId(asset.assetId))
                        MaiKeyValueRow(label = "尺寸与格式", value = "${asset.width}×${asset.height} · ${asset.mimeType}")
                        MaiKeyValueRow(label = "文件体积", value = formatByteSize(asset.byteSize))
                        MaiKeyValueRow(label = "内容摘要", value = formatCompactId(asset.contentHash))
                        MaiKeyValueRow(label = "当前状态", value = formatRecordStatusLabel(asset.status))
                    }
                }

                item(key = "occ_header") {
                    MaiText(text = "出现记录（${detail.occurrences.size}）", role = MaiTextRole.Subtitle)
                }
                items(detail.occurrences, key = { it.occurrenceId }) { occ ->
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        contentSpacing = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                MaiText(text = occ.chatName.ifBlank { "未知聊天" }, role = MaiTextRole.Subtitle)
                                MaiText(
                                    text = "${formatImageSourceKind(occ.sourceKind)} · ${formatMemoryTime(occ.occurredAtMillis)}",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                            MaiButton(
                                text = "删除",
                                onClick = { onDeleteOccurrence(occ.occurrenceId, occ.chatName) },
                                style = MaiButtonStyle.Danger,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                }

                item(key = "obs_header") {
                    MaiText(text = "图片认知说明（${detail.observations.size}）", role = MaiTextRole.Subtitle)
                }
                items(detail.observations, key = { it.observationId }) { obs ->
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 6.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiTag(
                                text = "${formatImageSourceKind(obs.sourceKind)} · v${obs.version}",
                                tone = MaiTagTone.Accent,
                            )
                            MaiButton(
                                text = "修订",
                                onClick = {
                                    revisingObsId = obs.observationId
                                    obsText = obs.text
                                },
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                        MaiText(text = obs.text, role = MaiTextRole.Body)
                    }
                }

                if (defaultOccId.isNotBlank()) {
                    item(key = "obs_editor") {
                        MaiCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp),
                            contentSpacing = 10.dp,
                        ) {
                            MaiText(
                                text = if (revisingObsId != null) "修订已有认知说明" else "新增人工认知说明",
                                role = MaiTextRole.Subtitle,
                            )
                            MaiTextField(
                                value = obsText,
                                onValueChange = { obsText = it },
                                label = "图片描述与语义说明",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                MaiButton(
                                    text = "提交说明",
                                    onClick = {
                                        onAddObservation(defaultOccId, obsText.trim(), revisingObsId)
                                        obsText = ""
                                        revisingObsId = null
                                    },
                                    enabled = obsText.isNotBlank(),
                                    style = MaiButtonStyle.Primary,
                                    size = MaiButtonSize.Small,
                                    modifier = Modifier.weight(1f),
                                )
                                if (revisingObsId != null) {
                                    MaiButton(
                                        text = "取消修订",
                                        onClick = {
                                            revisingObsId = null
                                            obsText = ""
                                        },
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }
                }

                if (detail.links.isNotEmpty()) {
                    item(key = "links_header") {
                        MaiText(text = "关联文本记忆（${detail.links.size}）", role = MaiTextRole.Subtitle)
                    }
                    items(detail.links, key = { it.linkId }) { link ->
                        MaiCard(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenRecordDetail(link.targetType, link.targetId) },
                            contentPadding = PaddingValues(14.dp),
                            contentSpacing = 6.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaiTag(
                                    text = "${formatRecordTypeLabel(link.targetType)} · ${formatRecordStatusLabel(link.status)}",
                                    tone = MaiTagTone.Muted,
                                )
                                if (link.status.equals("active", ignoreCase = true)) {
                                    MaiButton(
                                        text = "使失效",
                                        onClick = { onInvalidateLink(link.linkId) },
                                        style = MaiButtonStyle.Danger,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                            MaiText(
                                text = link.memoryContent.ifBlank { formatCompactId(link.targetId) },
                                role = MaiTextRole.Body,
                            )
                        }
                    }
                }

                item(key = "similar_search") {
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        MaiText(text = "以图搜图", role = MaiTextRole.Subtitle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiTextField(
                                value = thresholdText,
                                onValueChange = { raw ->
                                    if (raw.isEmpty() || raw.matches(Regex("^-?\\d*\\.?\\d*$"))) {
                                        thresholdText = raw
                                        raw.toDoubleOrNull()?.let(onUpdateThreshold)
                                    }
                                },
                                label = "相似度阈值（-1 至 1）",
                                modifier = Modifier.weight(1f),
                            )
                            MaiButton(
                                text = if (state.imageSearching) "检索中…" else "开始搜图",
                                onClick = { onSearchSimilar(null) },
                                enabled = !state.imageSearching,
                                style = MaiButtonStyle.Primary,
                                size = MaiButtonSize.Medium,
                            )
                        }
                        state.imageSearchResult?.let { searchRes ->
                            val searchSummary =
                                "命中 ${searchRes.hits.size} 张 · 耗时 ${"%.1f".format(searchRes.totalMs)} ms"
                            MaiText(
                                text = searchSummary,
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                            searchRes.hits.forEach { hit ->
                                MaiCard(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenHitAsset(hit.assetId) },
                                    contentPadding = PaddingValues(8.dp),
                                    contentSpacing = 0.dp,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        MaiMediaThumbnail(
                                            source = MediaSource.SessionPath(path = hit.contentPath),
                                            contentDescription = hit.assetId,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.clip(MaiShape.card).heightIn(max = 64.dp).aspectRatio(1f),
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                MaiTag(
                                                    text = if (hit.matchKind == "exact_hash") "精确同图" else "视觉相似",
                                                    tone = MaiTagTone.Accent,
                                                )
                                                MaiText(
                                                    text = "相似度 ${"%.3f".format(hit.similarity)}",
                                                    role = MaiTextRole.Caption,
                                                    tone = MaiTextTone.Secondary,
                                                )
                                            }
                                            if (hit.observationPreview.isNotBlank()) {
                                                MaiText(text = hit.observationPreview, role = MaiTextRole.Caption, maxLines = 2)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.imageLightboxOpen) {
                MaiImageLightboxDialog(
                    source = MediaSource.SessionPath(path = asset.contentPath),
                    onDismiss = { onOpenLightbox(false) },
                    title = "图片记忆 ${formatCompactId(assetId)}",
                )
            }
        }
    }
}

/**
 * 图片索引维护三级页：
 * 顶部四格下沉指标屏展示索引规模与双队列总量；
 * 中间单卡整合「向量索引推进」与「历史消息图片回填」（带运行脉冲高亮与下沉结果卡）；
 * 下方通过分段栏切换「嵌入与描述任务」与「接收侧写回队列」，状态筛选由顶栏筛选浮层即时生效。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryImageMaintenanceScreen(
    state: MemoryExploreUiState,
    filterSheetOpen: Boolean,
    onDismissFilterSheet: () -> Unit,
    onReindexRound: () -> Unit,
    onFilterQueues: (jobStatus: String?, writebackStatus: String?) -> Unit,
    onRetryImageJobs: () -> Unit,
    onRetryWritebackJobs: () -> Unit,
    onRunBackfill: (preview: Boolean, beforeId: Int?, upperId: Int?) -> Unit,
) {
    var queueTab by rememberSaveable("mem_img_maint_tab") { mutableIntStateOf(0) }
    val busyHighlight =
        when {
            state.imageMaintenanceBusy -> MaiHighlightState.Running
            state.imageBackfillResult != null -> MaiHighlightState.Success
            else -> MaiHighlightState.None
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "index_metrics") {
            val st = state.imageStatus
            MaiScreenMetricRow(
                metrics =
                    listOf(
                        MaiScreenMetric(
                            label = "已索引",
                            value = (st?.indexReady ?: 0).toString(),
                            valueTone = MaiTextTone.SuccessText,
                        ),
                        MaiScreenMetric(
                            label = "待索引",
                            value = (st?.indexRemaining ?: 0).toString(),
                            valueTone = if ((st?.indexRemaining ?: 0) > 0) MaiTextTone.WarningText else MaiTextTone.Secondary,
                        ),
                        MaiScreenMetric(label = "嵌入任务", value = state.imageJobsTotal.toString()),
                        MaiScreenMetric(label = "写回队列", value = state.imageWritebackTotal.toString()),
                    ),
            )
        }

        item(key = "index_operations_card") {
            MaiCard(
                title = "索引推进与历史回填",
                accentColor = MaiColor.accent,
                modifier = Modifier.fillMaxWidth().maiHighlightBorder(busyHighlight),
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 12.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MaiText(text = "图片向量索引推进", role = MaiTextRole.Subtitle)
                        MaiText(
                            text = "触发一轮后台增量向量编码与图文描述",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                    MaiCompactActionButton(
                        icon = MaiIcons.Action.refresh,
                        contentDescription = "手动推进一轮图片索引",
                        label = if (state.imageMaintenanceBusy) "处理中" else "推进一轮",
                        loading = state.imageMaintenanceBusy,
                        tint = MaiColor.accentText,
                        highlight = if (state.imageMaintenanceBusy) MaiHighlightState.Running else MaiHighlightState.None,
                        onClick = onReindexRound,
                    )
                }

                MaiDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        MaiText(text = "历史消息图片回填", role = MaiTextRole.Subtitle)
                        MaiText(
                            text = "先预检扫描历史聊天记录，再按批次写入索引",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MaiButton(
                        text = "预检扫描",
                        onClick = { onRunBackfill(true, null, null) },
                        enabled = !state.imageMaintenanceBusy,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                    MaiButton(
                        text = "执行本批回填",
                        onClick = {
                            val prev = state.imageBackfillResult
                            onRunBackfill(false, prev?.nextBeforeId, prev?.upperId)
                        },
                        enabled = !state.imageMaintenanceBusy,
                        style = MaiButtonStyle.Primary,
                        size = MaiButtonSize.Small,
                        modifier = Modifier.weight(1f),
                    )
                }

                state.imageBackfillResult?.let { bf ->
                    MaiRecessedCard(highlight = MaiHighlightState.Success) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MaiKeyValueRow(label = "扫描 / 处理", value = "${bf.scannedMessages} / ${bf.processedMessages}")
                            MaiKeyValueRow(label = "失败 / 下一游标", value = "${bf.failedMessages} / ${bf.nextBeforeId ?: "已到底"}")
                            if (bf.counts.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    bf.counts.forEach { (k, v) ->
                                        MaiTag(text = "${formatBackfillCountKey(k)} $v", tone = MaiTagTone.Muted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "queue_tabs") {
            MaiSegmentedBar(
                options =
                    listOf(
                        MaiSegmentedOption("0", "嵌入任务 (${state.imageJobsTotal})"),
                        MaiSegmentedOption("1", "写回队列 (${state.imageWritebackTotal})"),
                    ),
                selectedId = queueTab.toString(),
                onSelect = { id -> queueTab = id.toIntOrNull() ?: 0 },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (queueTab == 0) {
            item(key = "jobs_toolbar") {
                val filterLabel =
                    when (state.imageJobsStatusFilter) {
                        "pending" -> "仅看排队中"
                        "running" -> "仅看运行中"
                        "failed" -> "仅看失败"
                        else -> "全部状态"
                    }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = "$filterLabel · 展示前 ${state.imageJobs.size.coerceAtMost(20)} / ${state.imageJobsTotal} 条",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiButton(
                        text = "重试全部失败",
                        onClick = onRetryImageJobs,
                        enabled = !state.imageMaintenanceBusy,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }
            if (state.imageJobs.isEmpty()) {
                item(key = "jobs_empty") {
                    MaiEmptyState(title = "暂无嵌入与描述任务", description = "当前筛选条件下没有待处理或历史嵌入任务。")
                }
            } else {
                items(state.imageJobs.take(20), key = { "${it.kind}_${it.id}" }) { job ->
                    val (statusText, statusTone) = formatTaskStatusMeta(job.status)
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 5.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(text = formatImageJobKind(job.kind), role = MaiTextRole.Subtitle)
                            MaiTag(text = statusText, tone = MaiTagTone.Status(statusTone))
                        }
                        val meta =
                            buildList {
                                if (job.assetId.isNotBlank()) add("图片 ${formatCompactId(job.assetId)}")
                                add("尝试 ${job.attemptCount} 次")
                            }.joinToString(" · ")
                        MaiText(text = meta, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                        if (job.lastError.isNotBlank()) {
                            MaiText(text = job.lastError, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                        }
                    }
                }
            }
        } else {
            item(key = "wb_toolbar") {
                val filterLabel =
                    when (state.imageWritebackStatusFilter) {
                        "pending" -> "仅看排队中"
                        "done" -> "仅看已完成"
                        "failed" -> "仅看失败"
                        else -> "全部状态"
                    }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaiText(
                        text = "$filterLabel · 展示前 ${state.imageWritebackJobs.size.coerceAtMost(20)} / ${state.imageWritebackTotal} 条",
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                    MaiButton(
                        text = "重试全部失败",
                        onClick = onRetryWritebackJobs,
                        enabled = !state.imageMaintenanceBusy,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Small,
                    )
                }
            }
            if (state.imageWritebackJobs.isEmpty()) {
                item(key = "wb_empty") {
                    MaiEmptyState(title = "暂无写回队列记录", description = "当前筛选条件下没有图片写回任务。")
                }
            } else {
                items(state.imageWritebackJobs.take(20), key = { "${it.sessionId}_${it.messageId}" }) { wb ->
                    val (wbStatusText, wbStatusTone) = formatTaskStatusMeta(wb.status)
                    MaiCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 5.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = wb.chatName.ifBlank { "未知聊天" },
                                role = MaiTextRole.Subtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            MaiTag(text = wbStatusText, tone = MaiTagTone.Status(wbStatusTone))
                        }
                        MaiText(
                            text = "消息 ${formatCompactId(wb.messageId)} · 重试 ${wb.attempts} 次",
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        if (wb.lastError.isNotBlank()) {
                            MaiText(text = wb.lastError, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                        }
                    }
                }
            }
        }
    }

    if (filterSheetOpen) {
        val hasActive = state.imageJobsStatusFilter.isNotBlank() || state.imageWritebackStatusFilter.isNotBlank()
        val jobOptions =
            remember {
                listOf(
                    MaiChoiceOption("", "全部状态"),
                    MaiChoiceOption("pending", "排队中"),
                    MaiChoiceOption("running", "运行中"),
                    MaiChoiceOption("failed", "失败"),
                )
            }
        val wbOptions =
            remember {
                listOf(
                    MaiChoiceOption("", "全部状态"),
                    MaiChoiceOption("pending", "排队中"),
                    MaiChoiceOption("done", "已完成"),
                    MaiChoiceOption("failed", "失败"),
                )
            }
        MaiEditorSheet(
            visible = true,
            title = "筛选维护队列",
            onDismiss = onDismissFilterSheet,
        ) {
            MaiCard(
                title = "队列状态筛选",
                accentColor = MaiColor.accent,
                headerTrailing = {
                    if (hasActive) {
                        MaiButton(
                            text = "重置",
                            onClick = { onFilterQueues("", "") },
                            style = MaiButtonStyle.Text,
                            size = MaiButtonSize.Small,
                        )
                    }
                },
                contentPadding = PaddingValues(14.dp),
                contentSpacing = 10.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                MemoryCollapsibleChoiceSelector(
                    title = "嵌入与描述任务",
                    options = jobOptions,
                    selectedId = state.imageJobsStatusFilter,
                    onSelect = { status -> onFilterQueues(status, null) },
                    stateKey = "mem_img_job_status_f",
                    modified = state.imageJobsStatusFilter.isNotBlank(),
                )
                MemoryCollapsibleChoiceSelector(
                    title = "接收侧写回队列",
                    options = wbOptions,
                    selectedId = state.imageWritebackStatusFilter,
                    onSelect = { status -> onFilterQueues(null, status) },
                    stateKey = "mem_img_wb_status_f",
                    modified = state.imageWritebackStatusFilter.isNotBlank(),
                )
            }
        }
    }
}

private fun formatImageSourceKind(raw: String): String =
    when (raw.lowercase()) {
        "manual" -> "人工说明"
        "vlm", "model", "auto", "caption" -> "自动识别"
        "chat", "message" -> "聊天消息"
        "import", "imported" -> "外部导入"
        "backfill" -> "历史回填"
        else -> raw.ifBlank { "未知来源" }
    }

private fun formatImageJobKind(raw: String): String =
    when (raw.lowercase()) {
        "embedding", "embed" -> "向量编码"
        "caption", "describe", "vlm", "observation" -> "图文描述"
        "index" -> "索引构建"
        else -> raw
    }

private fun formatBackfillCountKey(raw: String): String =
    when (raw.lowercase()) {
        "created", "added" -> "新增"
        "updated" -> "更新"
        "skipped" -> "跳过"
        "failed", "errors" -> "失败"
        "linked" -> "关联"
        "images" -> "图片"
        else -> raw
    }

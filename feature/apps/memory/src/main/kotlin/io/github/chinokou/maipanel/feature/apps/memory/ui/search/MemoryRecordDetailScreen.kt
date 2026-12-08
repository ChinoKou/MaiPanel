package io.github.chinokou.maipanel.feature.apps.memory.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.json.MaiJsonView
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.timeline.MaiTimelineRailBlock
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryDeleteSelectorSpec
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactClaim
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryNavigationTarget
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryRecordItem
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.extractProfilePreviewText
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordStatusLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordTypeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatScopeLabel
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatTaskStatusMeta
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.isNormalActiveStatus

/**
 * 记忆详情页：
 * 主卡去重呈现记录正文、下沉元信息与规整等宽操作栏；
 * 涉及实体以轻盈胶囊流直接展示，其余关联上下文采用带动画的 `MaiExpandablePanel` + 分割列表行，消除套娃双层边框与自身重复项。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryRecordDetailScreen(
    content: ContentState<MemoryRecordDetail>,
    onRetry: () -> Unit,
    onNavigate: (MemoryNavigationTarget) -> Unit,
    onEditFact: (MemoryFactClaim) -> Unit,
    onRetractFact: (claimId: String, factKey: String) -> Unit,
    onRestoreFact: (claimId: String) -> Unit,
    onRequestDeletePreview: (mode: String, selector: MemoryDeleteSelectorSpec) -> Unit,
) {
    when (content) {
        is ContentState.Loading -> {
            MaiLoadingState(description = "正在加载记录详情…")
        }

        is ContentState.Failed -> {
            MemoryErrorState(error = content.error, onRetry = onRetry)
        }

        is ContentState.Empty -> {
            MaiEmptyState(title = "记录不存在", description = "未找到对应记录或其已被清理。")
        }

        is ContentState.Content -> {
            val detail = content.value
            val record = detail.record
            val actions = detail.availableActions

            // 过滤掉指向当前记录自身的自引用项，避免“自己关联自己”
            val otherParagraphs =
                remember(record.id, detail.relatedParagraphs) {
                    detail.relatedParagraphs.filter { it.id != record.id }
                }
            val otherEntities =
                remember(record.id, detail.relatedEntities) {
                    detail.relatedEntities.filter { it.id != record.id }
                }
            val otherRelations =
                remember(record.id, detail.relatedRelations) {
                    detail.relatedRelations.filter { it.id != record.id }
                }
            val otherFacts =
                remember(record.id, detail.relatedFacts) {
                    detail.relatedFacts.filter { it.id != record.id }
                }
            val otherEpisodes =
                remember(record.id, detail.relatedEpisodes) {
                    detail.relatedEpisodes.filter { it.id != record.id }
                }

            var expandParagraphs by remember(record.id) { mutableStateOf(false) }
            var expandRelations by remember(record.id) { mutableStateOf(false) }
            var expandFacts by remember(record.id) { mutableStateOf(false) }
            var expandEpisodes by remember(record.id) { mutableStateOf(false) }
            var expandProfiles by remember(record.id) { mutableStateOf(false) }
            var expandEvidence by remember(record.id) { mutableStateOf(false) }
            var expandTransitions by remember(record.id) { mutableStateOf(false) }
            var expandProjection by remember(record.id) { mutableStateOf(false) }
            var expandMetadata by remember(record.id) { mutableStateOf(false) }

            val normalActionButtons =
                buildRecordNormalActions(
                    detail = detail,
                    actions = actions,
                    onEditFact = onEditFact,
                    onRestoreFact = onRestoreFact,
                    onNavigate = onNavigate,
                )
            val dangerActionButton =
                buildRecordDangerAction(
                    detail = detail,
                    actions = actions,
                    onRetractFact = onRetractFact,
                    onRequestDeletePreview = onRequestDeletePreview,
                )

            val cleanTitle = record.title.trim()
            val cleanSummary = record.summary.trim()
            val normalizedTitle = cleanTitle.replace(Regex("\\s+"), "")
            val normalizedSummary = cleanSummary.replace(Regex("\\s+"), "")
            val isLongParagraphTitle =
                record.rawType.equals("paragraph", ignoreCase = true) ||
                    (normalizedTitle.isNotEmpty() && normalizedSummary.isNotEmpty() && normalizedTitle == normalizedSummary) ||
                    (
                        normalizedSummary.isNotEmpty() && normalizedTitle.length > 36 &&
                            normalizedSummary.startsWith(
                                normalizedTitle.take(24),
                            )
                    )
            val bodyText =
                when {
                    cleanSummary.isNotBlank() -> cleanSummary
                    cleanTitle.isNotBlank() -> cleanTitle
                    else -> formatCompactId(record.id)
                }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "record_main_card") {
                    MaiCard(
                        accentColor = recordTypeAccentColor(record.rawType),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                MaiTag(text = formatRecordTypeLabel(record.rawType), tone = MaiTagTone.Accent)
                                if (record.status.isNotBlank() && !isNormalActiveStatus(record.status)) {
                                    MaiTag(
                                        text = formatRecordStatusLabel(record.status),
                                        tone = MaiTagTone.Status(MaiStatus.Warning),
                                    )
                                }
                            }
                            MaiText(
                                text = formatMemoryTime(record.updatedAtMillis ?: record.createdAtMillis),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                            )
                        }

                        if (!isLongParagraphTitle && cleanTitle.isNotBlank()) {
                            MaiText(text = cleanTitle, role = MaiTextRole.Title)
                            if (cleanSummary.isNotBlank() && normalizedSummary != normalizedTitle) {
                                MaiText(text = cleanSummary, role = MaiTextRole.Body)
                            }
                        } else {
                            MaiText(text = bodyText, role = MaiTextRole.Body)
                        }

                        MaiRecessedCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (record.sourceLabel.isNotBlank()) {
                                    MaiKeyValueRow(label = "来源", value = record.sourceLabel)
                                }
                                MaiKeyValueRow(label = "记录编号", value = formatCompactId(record.id), monospaceValue = true)
                                detail.factClaim?.let { claim ->
                                    MaiKeyValueRow(label = "归属对象", value = formatScopeLabel(claim.scopeType, claim.scopeId))
                                    MaiKeyValueRow(label = "归入分类", value = formatProfileSectionLabel(claim.profileSection))
                                    MaiKeyValueRow(
                                        label = "性质与确信度",
                                        value =
                                            "${formatPolarityLabel(claim.polarity)} · ${formatStabilityLabel(claim.stability)} · " +
                                                "${"%.0f%%".format(claim.confidence * 100)}",
                                    )
                                }
                            }
                        }

                        if (normalActionButtons.isNotEmpty() || dangerActionButton != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                normalActionButtons.chunked(2).forEach { rowActions ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        rowActions.forEach { act ->
                                            MaiButton(
                                                text = act.label,
                                                onClick = act.onClick,
                                                style = if (act.primary) MaiButtonStyle.Primary else MaiButtonStyle.Secondary,
                                                size = MaiButtonSize.Small,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                                dangerActionButton?.let { danger ->
                                    MaiButton(
                                        text = danger.label,
                                        onClick = danger.onClick,
                                        style = MaiButtonStyle.Danger,
                                        size = MaiButtonSize.Small,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                // 涉及实体：用紧凑胶囊流直观呈现，轻触直达对应实体详情
                if (otherEntities.isNotEmpty()) {
                    item(key = "rel_entities_chips") {
                        MaiCard(
                            title = "涉及实体（${otherEntities.size}）",
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(14.dp),
                            contentSpacing = 10.dp,
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                otherEntities.forEach { entity ->
                                    val label = entity.title.ifBlank { formatCompactId(entity.id) }
                                    Box(
                                        modifier =
                                            Modifier
                                                .clip(MaiShape.field)
                                                .background(MaiColor.surfaceSunken)
                                                .border(1.dp, MaiColor.border, MaiShape.field)
                                                .clickable {
                                                    onNavigate(MemoryNavigationTarget.OpenRecordDetail(entity.rawType, entity.id))
                                                }.padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MaiText(text = label, role = MaiTextRole.Label, maxLines = 1)
                                            if (entity.summary.isNotBlank()) {
                                                val shortHint = Regex("\\d+").find(entity.summary)?.value
                                                if (shortHint != null) {
                                                    MaiText(
                                                        text = shortHint,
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
                    }
                }

                if (otherRelations.isNotEmpty()) {
                    item(key = "rel_relations") {
                        val preview = otherRelations.first().let { it.title.ifBlank { it.summary } }
                        MaiExpandablePanel(
                            title = "关联关系（${otherRelations.size}）",
                            subtitle = preview.take(36),
                            expanded = expandRelations,
                            onToggleExpanded = { expandRelations = !expandRelations },
                            stateKey = "rec_det_rel_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactLinkedRecordsList(
                                items = otherRelations,
                                onNavigate = onNavigate,
                            )
                        }
                    }
                }

                if (otherFacts.isNotEmpty()) {
                    item(key = "rel_facts") {
                        val preview = otherFacts.first().let { it.title.ifBlank { it.summary } }
                        MaiExpandablePanel(
                            title = "关联事实（${otherFacts.size}）",
                            subtitle = preview.take(36),
                            expanded = expandFacts,
                            onToggleExpanded = { expandFacts = !expandFacts },
                            stateKey = "rec_det_fact_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactLinkedRecordsList(
                                items = otherFacts,
                                onNavigate = onNavigate,
                            )
                        }
                    }
                }

                if (otherEpisodes.isNotEmpty()) {
                    item(key = "rel_episodes") {
                        val preview = otherEpisodes.first().title.ifBlank { otherEpisodes.first().summary }
                        MaiExpandablePanel(
                            title = "所属情景故事（${otherEpisodes.size}）",
                            subtitle = preview.take(36),
                            expanded = expandEpisodes,
                            onToggleExpanded = { expandEpisodes = !expandEpisodes },
                            stateKey = "rec_det_ep_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                otherEpisodes.forEachIndexed { idx, ep ->
                                    if (idx > 0) MaiDivider()
                                    CompactLinkedRow(
                                        title = ep.title.ifBlank { formatCompactId(ep.id) },
                                        subtitle = ep.summary.ifBlank { "包含 ${ep.paragraphCount} 段" },
                                        trailingMeta = "${ep.paragraphCount} 段",
                                        onClick = { onNavigate(MemoryNavigationTarget.OpenEpisodeWork(episodeId = ep.id)) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (detail.relatedProfiles.isNotEmpty()) {
                    item(key = "rel_profiles") {
                        val firstProf = detail.relatedProfiles.first()
                        val preview = extractProfilePreviewText(firstProf.profileText).take(36)
                        MaiExpandablePanel(
                            title = "关联人物画像（${detail.relatedProfiles.size}）",
                            subtitle = preview.ifBlank { "点击查看涉及的人物画像" },
                            expanded = expandProfiles,
                            onToggleExpanded = { expandProfiles = !expandProfiles },
                            stateKey = "rec_det_prof_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                detail.relatedProfiles.forEachIndexed { idx, prof ->
                                    if (idx > 0) MaiDivider()
                                    val previewBody = extractProfilePreviewText(prof.profileText)
                                    CompactLinkedRow(
                                        title = "人物 ${formatCompactId(prof.personId)}",
                                        subtitle = previewBody.ifBlank { "查看完整人物画像" },
                                        trailingMeta = "v${prof.profileVersion}",
                                        onClick = { onNavigate(MemoryNavigationTarget.OpenProfileDetail(prof.personId)) },
                                    )
                                }
                            }
                        }
                    }
                }

                if (otherParagraphs.isNotEmpty()) {
                    item(key = "rel_paragraphs") {
                        val preview = otherParagraphs.first().let { it.summary.ifBlank { it.title } }
                        MaiExpandablePanel(
                            title = "相关原文段落（${otherParagraphs.size}）",
                            subtitle = preview.take(36),
                            expanded = expandParagraphs,
                            onToggleExpanded = { expandParagraphs = !expandParagraphs },
                            stateKey = "rec_det_para_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            CompactLinkedRecordsList(
                                items = otherParagraphs,
                                onNavigate = onNavigate,
                            )
                        }
                    }
                }

                if (detail.factEvidence.isNotEmpty()) {
                    item(key = "fact_evidence") {
                        MaiExpandablePanel(
                            title = "事实支撑证据（${detail.factEvidence.size}）",
                            subtitle = "查看支撑或反驳该事实的来源权重",
                            expanded = expandEvidence,
                            onToggleExpanded = { expandEvidence = !expandEvidence },
                            stateKey = "rec_det_ev_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                detail.factEvidence.forEachIndexed { idx, ev ->
                                    if (idx > 0) MaiDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            MaiText(
                                                text = "${formatRecordTypeLabel(ev.evidenceType)} · ${formatStanceLabel(ev.stance)}",
                                                role = MaiTextRole.Label,
                                            )
                                            MaiText(
                                                text = "编号 ${formatCompactId(ev.evidenceId)}",
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.Secondary,
                                            )
                                        }
                                        MaiText(
                                            text = "权重 ${"%.2f".format(ev.weight)}",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (detail.factTransitions.isNotEmpty()) {
                    item(key = "fact_transitions") {
                        MaiExpandablePanel(
                            title = "状态变迁时间线（${detail.factTransitions.size}）",
                            subtitle = "查看事实创建、修改与撤回历史",
                            expanded = expandTransitions,
                            onToggleExpanded = { expandTransitions = !expandTransitions },
                            stateKey = "rec_det_tr_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                detail.factTransitions.forEach { tr ->
                                    MaiTimelineRailBlock(railColor = MaiColor.accent) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            MaiTag(
                                                text = formatTransitionLabel(tr.transitionType),
                                                tone = MaiTagTone.Status(MaiStatus.Info),
                                            )
                                            MaiText(
                                                text = formatMemoryTime(tr.createdAtMillis),
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.Secondary,
                                            )
                                        }
                                        if (tr.reason.isNotBlank()) {
                                            MaiText(text = tr.reason, role = MaiTextRole.Body)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (detail.graphJobs.isNotEmpty() || detail.graphPendingCount > 0) {
                    item(key = "graph_jobs") {
                        MaiExpandablePanel(
                            title = "图谱同步任务",
                            subtitle = "待处理 ${detail.graphPendingCount} 条 · 历史任务 ${detail.graphJobs.size} 条",
                            expanded = expandProjection,
                            onToggleExpanded = { expandProjection = !expandProjection },
                            stateKey = "rec_det_gj_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                                detail.graphJobs.forEachIndexed { idx, job ->
                                    if (idx > 0) MaiDivider()
                                    val (statusText, statusTone) = formatTaskStatusMeta(job.status)
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MaiText(text = "关系 ${formatCompactId(job.relationHash)}", role = MaiTextRole.Body)
                                            MaiTag(text = statusText, tone = MaiTagTone.Status(statusTone))
                                        }
                                        if (!job.lastError.isNullOrBlank()) {
                                            MaiText(text = job.lastError, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (record.metadataPretty.isNotBlank()) {
                    item(key = "raw_metadata") {
                        MaiExpandablePanel(
                            title = "原始元数据",
                            subtitle = "供排障查看的完整 JSON 结构",
                            expanded = expandMetadata,
                            onToggleExpanded = { expandMetadata = !expandMetadata },
                            stateKey = "rec_det_meta_${record.id}",
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MaiJsonView(jsonText = record.metadataPretty, showToolbar = false)
                        }
                    }
                }

                item(key = "bottom_pad") { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }
}

private data class RecordDetailAction(
    val label: String,
    val primary: Boolean = false,
    val onClick: () -> Unit,
)

private fun buildRecordNormalActions(
    detail: MemoryRecordDetail,
    actions: Set<String>,
    onEditFact: (MemoryFactClaim) -> Unit,
    onRestoreFact: (String) -> Unit,
    onNavigate: (MemoryNavigationTarget) -> Unit,
): List<RecordDetailAction> {
    val record = detail.record
    return buildList {
        if ("edit_fact" in actions && detail.factClaim != null) {
            add(RecordDetailAction(label = "编辑事实", primary = true) { onEditFact(detail.factClaim) })
        }
        if ("graph" in actions) {
            add(
                RecordDetailAction(label = "在图谱中查看") {
                    val target =
                        when (record.rawType.lowercase()) {
                            "paragraph" -> MemoryNavigationTarget.OpenGraphFocus(paragraphHash = record.id)
                            "entity" -> MemoryNavigationTarget.OpenGraphFocus(entityId = record.title.ifBlank { record.id })
                            else -> MemoryNavigationTarget.OpenGraphFocus(paragraphHash = detail.relatedParagraphs.firstOrNull()?.id)
                        }
                    onNavigate(target)
                },
            )
        }
        if ("correct" in actions) {
            add(
                RecordDetailAction(label = "自然语言纠错") {
                    onNavigate(
                        MemoryNavigationTarget.OpenCorrectionWork(
                            presetRequest = "修正记录：${record.title.ifBlank { record.summary.take(40) }}",
                            scope = "memory",
                            targetType = record.rawType,
                            targetId = record.id,
                        ),
                    )
                },
            )
        }
        if ("profile" in actions) {
            val personId = detail.relatedProfiles.firstOrNull()?.personId ?: detail.factClaim?.scopeId
            if (!personId.isNullOrBlank()) {
                add(RecordDetailAction(label = "查看人物画像") { onNavigate(MemoryNavigationTarget.OpenProfileDetail(personId)) })
            }
        }
        if ("episode" in actions) {
            val epId = if (record.rawType == "episode") record.id else detail.relatedEpisodes.firstOrNull()?.id
            add(
                RecordDetailAction(label = "查看情景故事") {
                    val src = record.source.takeIf { it.isNotBlank() }
                    onNavigate(MemoryNavigationTarget.OpenEpisodeWork(episodeId = epId, source = src))
                },
            )
        }
        val firstMaint = listOf("status", "reinforce", "freeze", "protect").firstOrNull { it in actions }
        if (firstMaint != null) {
            add(
                RecordDetailAction(label = "状态维护") {
                    onNavigate(MemoryNavigationTarget.OpenMaintenanceWork(targetId = record.id, presetAction = firstMaint))
                },
            )
        }
        if ("restore_fact" in actions && detail.factClaim != null) {
            add(RecordDetailAction(label = "恢复事实") { onRestoreFact(detail.factClaim.claimId) })
        }
    }
}

private fun buildRecordDangerAction(
    detail: MemoryRecordDetail,
    actions: Set<String>,
    onRetractFact: (claimId: String, factKey: String) -> Unit,
    onRequestDeletePreview: (mode: String, selector: MemoryDeleteSelectorSpec) -> Unit,
): RecordDetailAction? {
    val record = detail.record
    return when {
        "retract_fact" in actions && detail.factClaim != null -> {
            RecordDetailAction(label = "撤回此事实") {
                onRetractFact(detail.factClaim.claimId, detail.factClaim.factKey)
            }
        }

        "delete" in actions -> {
            RecordDetailAction(label = "抹除此条记忆") {
                val mode =
                    when (record.rawType.lowercase()) {
                        "paragraph", "entity", "relation" -> record.rawType.lowercase()
                        else -> "paragraph"
                    }
                val selector =
                    if (mode == "entity") {
                        MemoryDeleteSelectorSpec.EntityNames(names = listOf(record.title.ifBlank { record.id }))
                    } else {
                        MemoryDeleteSelectorSpec.Hashes(hashes = listOf(record.id))
                    }
                onRequestDeletePreview(mode, selector)
            }
        }

        else -> {
            null
        }
    }
}

@Composable
private fun CompactLinkedRecordsList(
    items: List<MemoryRecordItem>,
    onNavigate: (MemoryNavigationTarget) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        items.forEachIndexed { idx, item ->
            if (idx > 0) MaiDivider()
            val t = item.title.trim()
            val s = item.summary.trim()
            val primaryText = t.ifBlank { s.ifBlank { formatCompactId(item.id) } }
            val secondaryText =
                when {
                    s.isNotBlank() && s != primaryText -> s
                    item.sourceLabel.isNotBlank() -> "来源：${item.sourceLabel}"
                    else -> ""
                }
            CompactLinkedRow(
                title = primaryText,
                subtitle = secondaryText,
                trailingMeta = formatMemoryTime(item.updatedAtMillis ?: item.createdAtMillis),
                onClick = { onNavigate(MemoryNavigationTarget.OpenRecordDetail(item.rawType, item.id)) },
            )
        }
    }
}

@Composable
private fun CompactLinkedRow(
    title: String,
    subtitle: String,
    trailingMeta: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            MaiText(
                text = title,
                role = MaiTextRole.Body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                MaiText(
                    text = subtitle,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailingMeta.isNotBlank() && trailingMeta != "—") {
            MaiText(
                text = trailingMeta,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                maxLines = 1,
            )
        }
        MaiIcon(
            ref = MaiIcons.Navigation.forward,
            contentDescription = null,
            tint = MaiColor.contentSecondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun recordTypeAccentColor(rawType: String): Color =
    when (rawType.trim().lowercase()) {
        "entity" -> MaiColor.accent
        "relation" -> MaiColor.info
        "fact" -> MaiColor.success
        "episode" -> MaiColor.warning
        else -> MaiColor.border
    }

private fun formatPolarityLabel(raw: String): String =
    when (raw.lowercase()) {
        "positive" -> "肯定事实"
        "negative" -> "否定事实"
        else -> raw
    }

private fun formatStabilityLabel(raw: String): String =
    when (raw.lowercase()) {
        "stable" -> "长期有效"
        "temporal" -> "短期时效"
        "uncertain" -> "待核实"
        else -> raw
    }

private fun formatProfileSectionLabel(raw: String): String =
    when (raw.lowercase()) {
        "identity_settings" -> "身份设定"
        "relationship_settings" -> "关系设定"
        "stable_facts" -> "稳定了解"
        "interaction_preferences" -> "相处偏好"
        "recent_interactions" -> "近期互动"
        "uncertain_notes" -> "待确认信息"
        else -> raw
    }

private fun formatStanceLabel(raw: String): String =
    when (raw.lowercase()) {
        "support", "supports" -> "支持"
        "contradict", "contradicts", "refute" -> "反驳"
        "neutral" -> "中性"
        else -> raw
    }

private fun formatTransitionLabel(raw: String): String =
    when (raw.lowercase()) {
        "create", "created" -> "创建"
        "update", "updated" -> "更新"
        "retract", "retracted" -> "撤回"
        "restore", "restored" -> "恢复"
        "confirm", "confirmed" -> "确认"
        "supersede", "superseded" -> "替换"
        else -> raw
    }

package io.github.chinokou.maipanel.feature.apps.memory.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterChip
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.markdown.MaiMarkdown
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileAliases
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileDetail
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileEvidencePage
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryErrorState
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.cleanProfileMarkdownBody
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatMemoryTime
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatRecordTypeLabel

private enum class ProfileDetailSection(
    val index: Int,
    val label: String,
) {
    Profile(0, "画像"),
    Override(1, "覆写"),
    Evidence(2, "证据"),
    Aliases(3, "别名"),
}

/** 人物画像详情与维护三级页（画像 / 人工覆写 / 支撑证据 / 别名维护）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryProfileDetailScreen(
    personId: String,
    content: ContentState<MemoryProfileDetail>,
    basicPerson: BasicPersonItem?,
    selectedTab: Int,
    overrideDraft: String,
    aliases: MemoryProfileAliases?,
    aliasesDraft: List<String>,
    evidence: MemoryProfileEvidencePage?,
    saving: Boolean,
    onSelectTab: (Int) -> Unit,
    onForceRefresh: () -> Unit,
    onOverrideDraftChange: (String) -> Unit,
    onSaveOverride: () -> Unit,
    onDeleteOverride: () -> Unit,
    onAliasesDraftChange: (List<String>) -> Unit,
    onSaveAliases: () -> Unit,
    onDeleteAliases: () -> Unit,
    onCorrectEvidence: (evidenceType: String, hash: String, summary: String) -> Unit,
    onOpenNewFactForPerson: () -> Unit,
    onOpenRecordDetail: (rawType: String, id: String) -> Unit,
    onRetry: () -> Unit,
) {
    var newAliasInput by remember(personId) { mutableStateOf("") }
    var showAutoProfile by remember(personId) { mutableStateOf(false) }
    var expandUncertain by remember(personId) { mutableStateOf(false) }

    val activeSection =
        ProfileDetailSection.entries.firstOrNull { it.index == selectedTab } ?: ProfileDetailSection.Profile

    when (content) {
        is ContentState.Loading -> {
            MaiLoadingState(description = "正在加载人物画像…")
        }

        is ContentState.Failed -> {
            MemoryErrorState(error = content.error, onRetry = onRetry)
        }

        is ContentState.Empty -> {
            MaiEmptyState(title = "暂无画像数据", description = "尚未生成该人物的长期记忆画像。")
        }

        is ContentState.Content -> {
            val detail = content.value
            val hasDistinctAuto =
                detail.autoProfileText.isNotBlank() &&
                    detail.autoProfileText.trim() != detail.profileText.trim()
            val displayName =
                detail.personName.ifBlank {
                    basicPerson
                        ?.personName
                        ?.ifBlank { basicPerson.nickname }
                        .orEmpty()
                        .ifBlank { formatCompactId(detail.personId) }
                }
            val groupCardText =
                remember(basicPerson?.groupCards) {
                    basicPerson
                        ?.groupCards
                        ?.map { it.groupCardName }
                        ?.filter { it.isNotBlank() }
                        ?.distinct()
                        ?.joinToString(" / ")
                        .orEmpty()
                }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "header") {
                    MaiCard(
                        accentColor = MaiColor.accent,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                        contentSpacing = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaiText(
                                text = displayName,
                                role = MaiTextRole.Title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MaiTag(text = "v${detail.profileVersion}", tone = MaiTagTone.Muted)
                                if (detail.hasManualOverride) {
                                    MaiTag(text = "人工覆写", tone = MaiTagTone.Status(MaiStatus.Info))
                                }
                            }
                        }

                        MaiRecessedCard(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (basicPerson != null) {
                                    MaiKeyValueRow(
                                        label = "平台账号",
                                        value = "${basicPerson.platform.ifBlank { "未知" }} · ${basicPerson.userId.ifBlank { "—" }}",
                                    )
                                    if (basicPerson.nickname.isNotBlank() && basicPerson.nickname != displayName) {
                                        MaiKeyValueRow(label = "平台昵称", value = basicPerson.nickname)
                                    }
                                    if (groupCardText.isNotBlank()) {
                                        MaiKeyValueRow(label = "群名片", value = groupCardText)
                                    }
                                    MaiKeyValueRow(
                                        label = "互动认识",
                                        value = "累计 ${basicPerson.knowTimes} 次 · 最近 ${formatMemoryTime(basicPerson.lastKnowMillis)}",
                                    )
                                }
                                MaiKeyValueRow(
                                    label = "画像更新",
                                    value = formatMemoryTime(detail.updatedAtMillis),
                                )
                                MaiKeyValueRow(
                                    label = "人物编号",
                                    value = formatCompactId(detail.personId),
                                )
                            }
                        }

                        MaiDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MaiButton(
                                text = "重算画像",
                                icon = MaiIcons.Action.refresh,
                                onClick = onForceRefresh,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.weight(1f),
                            )
                            MaiButton(
                                text = "新增事实",
                                icon = MaiIcons.Action.add,
                                onClick = onOpenNewFactForPerson,
                                style = MaiButtonStyle.Primary,
                                size = MaiButtonSize.Small,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                item(key = "section_bar") {
                    MaiSegmentedBar(
                        options = ProfileDetailSection.entries.map { MaiSegmentedOption(it.index.toString(), it.label) },
                        selectedId = activeSection.index.toString(),
                        onSelect = { id -> onSelectTab(id.toIntOrNull() ?: 0) },
                    )
                }

                when (activeSection) {
                    ProfileDetailSection.Profile -> {
                        item(key = "profile_body") {
                            MaiCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 10.dp,
                            ) {
                                MaiText(
                                    text = if (showAutoProfile) "模型自动画像" else "当前生效画像",
                                    role = MaiTextRole.Subtitle,
                                )
                                if (hasDistinctAuto) {
                                    MaiSegmentedBar(
                                        options =
                                            listOf(
                                                MaiSegmentedOption("effective", "当前生效"),
                                                MaiSegmentedOption("auto", "自动推导"),
                                            ),
                                        selectedId = if (showAutoProfile) "auto" else "effective",
                                        onSelect = { id -> showAutoProfile = id == "auto" },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                val rawBody =
                                    if (showAutoProfile) {
                                        detail.autoProfileText.ifBlank { "暂无自动画像内容" }
                                    } else {
                                        detail.profileText.ifBlank { "暂无画像内容" }
                                    }
                                val bodyText =
                                    remember(rawBody) {
                                        cleanProfileMarkdownBody(rawBody).ifBlank { rawBody }
                                    }
                                MaiMarkdown(
                                    content = bodyText,
                                    onLinkResult = {},
                                    framed = true,
                                    title = if (showAutoProfile) "Markdown · 模型自动推导" else "Markdown · 生效画像正文",
                                )
                            }
                        }

                        if (detail.uncertainCandidates.isNotEmpty()) {
                            item(key = "uncertain_candidates") {
                                MaiExpandablePanel(
                                    title = "待确认候选事实（${detail.uncertainCandidates.size}）",
                                    subtitle = "展开核验尚未写入稳定画像的候选记录",
                                    expanded = expandUncertain,
                                    onToggleExpanded = { expandUncertain = !expandUncertain },
                                    stateKey = "mem_profile_uncertain_$personId",
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        detail.uncertainCandidates.forEachIndexed { idx, candidate ->
                                            if (idx > 0) MaiDivider(engraved = false)
                                            val rowModifier =
                                                if (candidate.claimId.isNotBlank()) {
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .clickable { onOpenRecordDetail("fact", candidate.claimId) }
                                                        .padding(vertical = 8.dp)
                                                } else {
                                                    Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                                }
                                            Column(
                                                modifier = rowModifier,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                MaiText(text = candidate.text, role = MaiTextRole.Body)
                                                if (candidate.claimId.isNotBlank()) {
                                                    MaiText(
                                                        text = "轻触查看并核验该候选事实",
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

                    ProfileDetailSection.Override -> {
                        item(key = "override_card") {
                            MaiCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 10.dp,
                            ) {
                                MaiText(text = "人工覆写画像", role = MaiTextRole.Subtitle)
                                MaiText(
                                    text = "保存后会优先展示人工覆写内容，不影响底层自动推导画像。",
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                                MaiTextField(
                                    value = overrideDraft,
                                    onValueChange = onOverrideDraftChange,
                                    label = "覆写正文",
                                    placeholder = "输入希望覆盖自动画像的文案",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                    MaiButton(
                                        text = if (saving) "保存中…" else "保存覆写",
                                        onClick = onSaveOverride,
                                        enabled = !saving,
                                        style = MaiButtonStyle.Primary,
                                        size = MaiButtonSize.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (detail.hasManualOverride) {
                                        MaiButton(
                                            text = "移除覆写",
                                            onClick = onDeleteOverride,
                                            enabled = !saving,
                                            style = MaiButtonStyle.Danger,
                                            size = MaiButtonSize.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ProfileDetailSection.Evidence -> {
                        val evItems = evidence?.items.orEmpty()
                        if (evItems.isEmpty()) {
                            item(key = "evidence_empty") {
                                MaiEmptyState(
                                    title = "暂无支撑证据",
                                    description = "该人物尚未关联可用于画像推导的支撑证据。",
                                )
                            }
                        } else {
                            items(evItems, key = { "${it.evidenceType}:${it.hash}:${it.evidenceKey}" }) { item ->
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
                                            text = formatRecordTypeLabel(item.evidenceType),
                                            tone = MaiTagTone.Accent,
                                        )
                                        item.confidence?.let { conf ->
                                            MaiText(
                                                text = "置信度 ${"%.2f".format(conf)}",
                                                role = MaiTextRole.Caption,
                                                tone = MaiTextTone.Secondary,
                                            )
                                        }
                                    }
                                    MaiText(text = item.content, role = MaiTextRole.Body)
                                    if (item.source.isNotBlank()) {
                                        MaiText(
                                            text = "来源：${item.source}",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                    if (item.deletable) {
                                        MaiButton(
                                            text = "停用纠错并刷新画像",
                                            onClick = { onCorrectEvidence(item.evidenceType, item.hash, item.content) },
                                            style = MaiButtonStyle.Danger,
                                            size = MaiButtonSize.Small,
                                        )
                                    } else if (item.notDeletableReason.isNotBlank()) {
                                        MaiText(
                                            text = "不可纠错：${item.notDeletableReason}",
                                            role = MaiTextRole.Caption,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ProfileDetailSection.Aliases -> {
                        item(key = "aliases_card") {
                            MaiCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(14.dp),
                                contentSpacing = 10.dp,
                            ) {
                                MaiText(
                                    text = "主名称：${aliases?.primaryName?.ifBlank { null } ?: detail.personName.ifBlank {
                                        formatCompactId(
                                            personId,
                                        )
                                    }}",
                                    role = MaiTextRole.Subtitle,
                                )
                                if (aliases != null && aliases.effectiveAliases.isNotEmpty()) {
                                    MaiText(text = "当前生效别名", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        aliases.effectiveAliases.forEach { alias ->
                                            MaiTag(text = alias, tone = MaiTagTone.Accent)
                                        }
                                    }
                                }
                                if (aliases != null && aliases.derivedAliases.isNotEmpty()) {
                                    MaiText(text = "自动派生别名", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        aliases.derivedAliases.forEach { alias ->
                                            MaiTag(text = alias, tone = MaiTagTone.Muted)
                                        }
                                    }
                                }
                                if (aliases != null && aliases.suggestedAliases.isNotEmpty()) {
                                    MaiText(
                                        text = "候选别名建议（点选加入人工别名）",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        aliases.suggestedAliases.forEach { suggestion ->
                                            MaiFilterChip(
                                                label = "+ $suggestion",
                                                selected = suggestion in aliasesDraft,
                                                onClick = {
                                                    val next =
                                                        if (suggestion in aliasesDraft) {
                                                            aliasesDraft - suggestion
                                                        } else {
                                                            aliasesDraft + suggestion
                                                        }
                                                    onAliasesDraftChange(next)
                                                },
                                            )
                                        }
                                    }
                                }
                                MaiText(text = "人工别名（点选移除）", role = MaiTextRole.Subtitle)
                                if (aliasesDraft.isEmpty()) {
                                    MaiText(
                                        text = "尚未添加人工别名",
                                        role = MaiTextRole.Caption,
                                        tone = MaiTextTone.Secondary,
                                    )
                                } else {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        aliasesDraft.forEach { alias ->
                                            MaiFilterChip(
                                                label = "$alias ×",
                                                selected = true,
                                                onClick = { onAliasesDraftChange(aliasesDraft - alias) },
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MaiTextField(
                                        value = newAliasInput,
                                        onValueChange = { newAliasInput = it },
                                        label = "添加人工别名",
                                        modifier = Modifier.weight(1f),
                                    )
                                    MaiButton(
                                        text = "加入",
                                        onClick = {
                                            val value = newAliasInput.trim()
                                            if (value.isNotEmpty()) {
                                                onAliasesDraftChange((aliasesDraft + value).distinct())
                                                newAliasInput = ""
                                            }
                                        },
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Medium,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                    MaiButton(
                                        text = if (saving) "保存中…" else "保存人工别名",
                                        onClick = onSaveAliases,
                                        enabled = !saving,
                                        style = MaiButtonStyle.Primary,
                                        size = MaiButtonSize.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (aliases?.hasOverride == true) {
                                        MaiButton(
                                            text = "清空覆写",
                                            onClick = onDeleteAliases,
                                            enabled = !saving,
                                            style = MaiButtonStyle.Danger,
                                            size = MaiButtonSize.Medium,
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
}

package io.github.chinokou.maipanel.feature.apps.memory.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.memory.domain.BasicPersonItem
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryChatTargetOption
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryFactDraft
import io.github.chinokou.maipanel.feature.apps.memory.domain.MemoryProfileSummary
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryChatStreamExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryCollapsibleChoiceSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.MemoryPersonExpandableSelector
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatCompactId
import io.github.chinokou.maipanel.feature.apps.memory.ui.components.formatScopeLabel

/**
 * 新增 / 编辑事实表单页：
 * 主表单只保留直观核心信息（归属人物或聊天、事实主题、具体内容、归入画像分类）；
 * 极性、同主题处理方式、有效时长、信息来源与确信度收进默认折叠的高级属性面板。
 */
@Composable
internal fun MemoryFactEditorScreen(
    draft: MemoryFactDraft,
    chatTargets: List<MemoryChatTargetOption>,
    profiles: List<MemoryProfileSummary>,
    persons: List<BasicPersonItem>,
    saving: Boolean,
    onUpdateDraft: ((MemoryFactDraft) -> MemoryFactDraft) -> Unit,
    onSave: () -> Unit,
) {
    var advancedExpanded by rememberSaveable(draft.claimId ?: "new_fact") { mutableStateOf(false) }
    var confidenceText by remember(draft.claimId) {
        mutableStateOf("%.2f".format(draft.confidence).trimEnd('0').trimEnd('.'))
    }
    val parsedConfidence = confidenceText.trim().toDoubleOrNull()
    val confidenceValid = parsedConfidence != null && parsedConfidence in 0.0..1.0

    val sectionOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "stable_facts", label = "稳定了解", description = "长期成立的个人情况，如喜好、职业、习惯"),
                MaiChoiceOption(id = "identity_settings", label = "身份设定", description = "称呼、身份、角色与基本背景"),
                MaiChoiceOption(id = "relationship_settings", label = "关系设定", description = "与麦麦或他人的社交关系"),
                MaiChoiceOption(id = "interaction_preferences", label = "相处偏好", description = "聊天风格、雷区与沟通偏好"),
                MaiChoiceOption(id = "recent_interactions", label = "近期互动", description = "最近发生的事情或阶段性动态"),
                MaiChoiceOption(id = "uncertain_notes", label = "待确认信息", description = "尚未核实、暂作参考的线索"),
            )
        }
    val polarityOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "positive", label = "肯定事实", description = "记录「是这样 / 喜欢某事物」"),
                MaiChoiceOption(id = "negative", label = "否定事实", description = "记录「不是这样 / 不喜欢某事物」"),
            )
        }
    val cardinalityOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "set", label = "允许保留多条", description = "同一主题可同时存在多项，例如多个爱好"),
                MaiChoiceOption(id = "single", label = "新值覆盖旧值", description = "同一主题只保留最新一条，例如当前城市"),
            )
        }
    val stabilityOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "stable", label = "长期有效", description = "不易随时间失效的稳定信息"),
                MaiChoiceOption(id = "temporal", label = "短期时效", description = "仅在某段时间内有效"),
                MaiChoiceOption(id = "uncertain", label = "待核实", description = "暂不确定真实性"),
            )
        }
    val authorityOptions =
        remember {
            listOf(
                MaiChoiceOption(id = "manual", label = "人工录入", description = "由管理员在面板手动填写，可信度最高"),
                MaiChoiceOption(id = "direct_user", label = "用户直述", description = "用户本人直接说明"),
                MaiChoiceOption(id = "imported", label = "外部导入", description = "从外部文件或旧库导入"),
                MaiChoiceOption(id = "summary_derived", label = "摘要推导", description = "由聊天摘要提炼"),
            )
        }

    val advancedSummary =
        remember(draft.polarity, draft.cardinality, draft.stability, draft.confidence) {
            val pol = if (draft.polarity == "negative") "否定事实" else "肯定事实"
            val card = if (draft.cardinality == "single") "覆盖旧值" else "保留多条"
            val stab =
                when (draft.stability) {
                    "temporal" -> "短期时效"
                    "uncertain" -> "待核实"
                    else -> "长期有效"
                }
            "$pol · $card · $stab · 确信度 ${"%.0f%%".format(draft.confidence * 100)}"
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MaiSpacing.page, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MaiCard(
            title = if (draft.claimId == null) "填写事实信息" else "修改事实信息",
            accentColor = MaiColor.accent,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            contentSpacing = 10.dp,
        ) {
            if (draft.claimId == null) {
                MaiSegmentedBar(
                    options =
                        listOf(
                            MaiSegmentedOption("person", "归属人物"),
                            MaiSegmentedOption("chat", "归属聊天"),
                        ),
                    selectedId = draft.scopeType,
                    onSelect = { nextType ->
                        if (nextType != draft.scopeType) {
                            onUpdateDraft { it.copy(scopeType = nextType, scopeId = "") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (draft.scopeType == "chat") {
                    MemoryChatStreamExpandableSelector(
                        chatTargets = chatTargets,
                        selectedChatId = draft.scopeId,
                        onSelectChat = { chatId -> onUpdateDraft { it.copy(scopeId = chatId) } },
                        stateKey = "fact_editor_chat",
                        emptyOptionLabel = null,
                    )
                } else {
                    MemoryPersonExpandableSelector(
                        profiles = profiles,
                        persons = persons,
                        selectedPersonId = draft.scopeId,
                        onSelectPerson = { personId, _ -> onUpdateDraft { it.copy(scopeId = personId) } },
                        stateKey = "fact_editor_person",
                        titlePrefix = "请选择人物",
                        emptyOptionLabel = null,
                    )
                }
            } else {
                MaiText(
                    text = "编号 ${formatCompactId(draft.claimId)} · ${formatScopeLabel(draft.scopeType, draft.scopeId)}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }

            MaiTextField(
                value = draft.factKey,
                onValueChange = { v -> onUpdateDraft { it.copy(factKey = v) } },
                label = "事实主题",
                placeholder = "例如：喜好、生日、职业、常驻城市",
                modifier = Modifier.fillMaxWidth(),
            )
            MaiTextField(
                value = draft.valueText,
                onValueChange = { v -> onUpdateDraft { it.copy(valueText = v) } },
                label = "具体内容",
                placeholder = "用一句话描述这条确定的事实",
                modifier = Modifier.fillMaxWidth(),
            )
            MemoryCollapsibleChoiceSelector(
                title = "归入分类",
                options = sectionOptions,
                selectedId = draft.profileSection,
                onSelect = { v -> onUpdateDraft { it.copy(profileSection = v) } },
                stateKey = "fact_editor_section",
                modified = draft.profileSection != "stable_facts",
            )
        }

        MaiExpandablePanel(
            title = "高级属性（可选）",
            subtitle = advancedSummary,
            expanded = advancedExpanded,
            onToggleExpanded = { advancedExpanded = !advancedExpanded },
            stateKey = "fact_editor_adv_panel",
            modifier = Modifier.fillMaxWidth(),
        ) {
            MemoryCollapsibleChoiceSelector(
                title = "表达方式",
                options = polarityOptions,
                selectedId = draft.polarity,
                onSelect = { v -> onUpdateDraft { it.copy(polarity = v) } },
                stateKey = "fact_editor_polarity",
                modified = draft.polarity != "positive",
            )
            MemoryCollapsibleChoiceSelector(
                title = "同主题处理方式",
                options = cardinalityOptions,
                selectedId = draft.cardinality,
                onSelect = { v -> onUpdateDraft { it.copy(cardinality = v) } },
                stateKey = "fact_editor_cardinality",
                modified = draft.cardinality != "set",
            )
            MemoryCollapsibleChoiceSelector(
                title = "有效时长",
                options = stabilityOptions,
                selectedId = draft.stability,
                onSelect = { v -> onUpdateDraft { it.copy(stability = v) } },
                stateKey = "fact_editor_stability",
                modified = draft.stability != "stable",
            )
            MemoryCollapsibleChoiceSelector(
                title = "信息来源",
                options = authorityOptions,
                selectedId = draft.authority,
                onSelect = { v -> onUpdateDraft { it.copy(authority = v) } },
                stateKey = "fact_editor_authority",
                modified = draft.authority != "manual",
            )
            MaiTextField(
                value = confidenceText,
                onValueChange = { input ->
                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                        confidenceText = input
                        input.toDoubleOrNull()?.let { num ->
                            if (num in 0.0..1.0) {
                                onUpdateDraft { it.copy(confidence = num) }
                            }
                        }
                    }
                },
                label = "确信度（0 到 1 之间，默认 1）",
                placeholder = "例如 1 或 0.85",
                modifier = Modifier.fillMaxWidth(),
            )
            if (!confidenceValid) {
                MaiText(
                    text = "请输入 0 到 1 之间的数值",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.DangerText,
                )
            }
            MaiTextField(
                value = draft.reason,
                onValueChange = { v -> onUpdateDraft { it.copy(reason = v) } },
                label = "记录备注（可选）",
                placeholder = "用于追溯本次录入或修改的原因",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        MaiButton(
            text =
                if (saving) {
                    "保存中…"
                } else if (draft.claimId == null) {
                    "保存新增事实"
                } else {
                    "保存修改"
                },
            onClick = onSave,
            enabled =
                !saving &&
                    confidenceValid &&
                    draft.scopeId.isNotBlank() &&
                    draft.factKey.isNotBlank() &&
                    draft.valueText.isNotBlank(),
            style = MaiButtonStyle.Primary,
            size = MaiButtonSize.Medium,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

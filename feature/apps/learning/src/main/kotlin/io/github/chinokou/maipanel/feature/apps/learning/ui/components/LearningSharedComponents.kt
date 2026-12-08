package io.github.chinokou.maipanel.feature.apps.learning.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiExpandablePanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiFilterChip
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSearchField
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.apps.learning.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 学习领域二级工作台通用的全宽入口卡片（表达方式、黑话词库共用）。 */
@Composable
internal fun LearningWorkbenchActionCard(
    title: String,
    subtitle: String,
    icon: MaiIconRef,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
) {
    MaiCard(
        onClick = onClick,
        accentColor = accentColor,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = accentColor ?: MaiColor.accentText,
                modifier = Modifier.size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MaiText(
                    text = title,
                    role = MaiTextRole.Subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MaiText(
                    text = subtitle,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
}

/** 学习领域二级工作台通用的紧凑双列瓷砖卡片（表达方式、黑话词库共用）。 */
@Composable
internal fun LearningWorkbenchCompactTile(
    title: String,
    subtitle: String,
    icon: MaiIconRef,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
) {
    MaiCard(
        onClick = onClick,
        accentColor = accentColor,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        contentSpacing = 4.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MaiIcon(
                ref = icon,
                contentDescription = null,
                tint = accentColor ?: MaiColor.accentText,
                modifier = Modifier.size(16.dp),
            )
            MaiText(
                text = title,
                role = MaiTextRole.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        MaiText(
            text = subtitle,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** JSON 导出对话框的受控生命周期状态。 */
internal enum class LearningExportPhase {
    Configuring,
    Fetching,
    Saving,
    Error,
}

/** 表达方式 / 黑话 JSON 导出对话框状态。 */
internal data class LearningExportDialogState(
    val visible: Boolean = false,
    val phase: LearningExportPhase = LearningExportPhase.Configuring,
    val errorMessage: String? = null,
) {
    val busy: Boolean
        get() = phase == LearningExportPhase.Fetching || phase == LearningExportPhase.Saving
}

private val DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val YEAR_DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
private val FULL_DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** 将 epoch 毫秒格式化为紧凑月日时分（跨年自动补齐年份）。 */
internal fun formatShortEpochMillis(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return ""
    return runCatching {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        val formatter = if (zoned.year == LocalDate.now().year) DATE_TIME_FORMATTER else YEAR_DATE_TIME_FORMATTER
        zoned.format(formatter)
    }.getOrDefault("")
}

/** 将服务端 ISO / RFC 时间字符串（如 `2026-12-02T00:12:45`）格式化为人类可读时间。 */
internal fun formatServerTimeText(raw: String?): String {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return ""
    val currentYear = LocalDate.now().year
    runCatching { OffsetDateTime.parse(text).atZoneSameInstant(ZoneId.systemDefault()) }
        .getOrNull()
        ?.let { zoned ->
            val fmt = if (zoned.year == currentYear) DATE_TIME_FORMATTER else YEAR_DATE_TIME_FORMATTER
            return zoned.format(fmt)
        }
    runCatching { Instant.parse(text).atZone(ZoneId.systemDefault()) }
        .getOrNull()
        ?.let { zoned ->
            val fmt = if (zoned.year == currentYear) DATE_TIME_FORMATTER else YEAR_DATE_TIME_FORMATTER
            return zoned.format(fmt)
        }
    runCatching { LocalDateTime.parse(text.replace(' ', 'T')) }
        .getOrNull()
        ?.let { local ->
            val fmt = if (local.year == currentYear) DATE_TIME_FORMATTER else YEAR_DATE_TIME_FORMATTER
            return local.format(fmt)
        }
    return text.replace('T', ' ').substringBefore('.')
}

/** 将 epoch 毫秒格式化为完整年月日时分秒。 */
internal fun formatFullEpochMillis(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "—"
    return runCatching {
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(FULL_DATE_TIME_FORMATTER)
    }.getOrDefault("—")
}

/** 顶部紧凑范围选择胶囊：单行展示当前浏览范围，点击弹出范围选择器。 */
@Composable
internal fun LearningScopePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (active) MaiColor.accent.copy(alpha = 0.14f) else MaiColor.surfaceSunken
    val borderColor = if (active) MaiColor.accent.copy(alpha = 0.7f) else MaiColor.border
    val contentTint = if (active) MaiColor.accentText else MaiColor.content
    Row(
        modifier =
            modifier
                .widthIn(max = 176.dp)
                .clip(MaiShape.pill)
                .background(bgColor)
                .border(1.dp, borderColor, MaiShape.pill)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MaiIcon(
            ref = MaiIcons.Domain.chat,
            contentDescription = null,
            tint = contentTint,
            modifier = Modifier.size(13.dp),
        )
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = if (active) MaiTextTone.AccentText else MaiTextTone.Content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        MaiIcon(
            ref = MaiIcons.Navigation.expand,
            contentDescription = stringResource(R.string.learning_action_change_scope),
            tint = contentTint,
            modifier = Modifier.size(12.dp),
        )
    }
}

/**
 * 顶部多选上下文操作栏（参照模型管理页 `LibraryToolbar`）。
 *
 * 仅在多选模式开启时紧贴顶栏下方展开：左侧为三态全选复选框与已选计数，右侧为批量动作与「完成」退出按钮；
 * 底部分页栏始终保留在原位，不被顶替。
 */
@Composable
internal fun LearningSelectionTopBar(
    visible: Boolean,
    selectedCount: Int,
    allPageSelected: Boolean,
    onToggleSelectAllPage: () -> Unit,
    onExitSelection: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaiColor.surface),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MaiSpacing.page, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier =
                        Modifier
                            .clip(MaiShape.field)
                            .clickable(role = Role.Checkbox, onClick = onToggleSelectAllPage)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MaiCheckbox(
                        checked = allPageSelected,
                        indeterminate = !allPageSelected && selectedCount > 0,
                        onCheckedChange = { onToggleSelectAllPage() },
                        contentDescription = if (allPageSelected) "取消全选" else "全选本页",
                        compactSize = true,
                    )
                    MaiText(
                        text =
                            if (allPageSelected) {
                                "取消 ($selectedCount)"
                            } else {
                                "全选 ($selectedCount)"
                            },
                        role = MaiTextRole.Label,
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    actions()
                    MaiButton(
                        text = stringResource(R.string.learning_action_clear_selection),
                        onClick = onExitSelection,
                        style = MaiButtonStyle.Text,
                        size = MaiButtonSize.Small,
                    )
                }
            }
            MaiDivider()
        }
    }
}

/**
 * 默认折叠态单选列表选择器（参考麦麦日志 `MaiExpandableSelect` 与推理过程 `SessionInlineExpandableSelector`）。
 *
 * 收起时仅占单行展示当前选中值；展开后提供可选搜索框与限高滚动列表，避免几十个聊天流拉长表单。
 */
@Composable
internal fun CollapsibleChoiceSelector(
    title: String,
    options: List<MaiChoiceOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    stateKey: String,
    modifier: Modifier = Modifier,
    searchable: Boolean = false,
    searchPlaceholder: String = "搜索聊天名称或 ID…",
    emptyText: String = "暂无可选项",
    modified: Boolean = false,
    showChatIcon: Boolean = false,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    var query by remember(stateKey, expanded) { mutableStateOf("") }

    val selectedOption = remember(options, selectedId) { options.firstOrNull { it.id == selectedId } }
    val filteredOptions =
        remember(options, query, searchable) {
            val q = query.trim()
            if (!searchable || q.isEmpty()) {
                options
            } else {
                options.filter { opt ->
                    opt.label.contains(q, ignoreCase = true) ||
                        opt.id.contains(q, ignoreCase = true) ||
                        (opt.description?.contains(q, ignoreCase = true) == true)
                }
            }
        }

    MaiExpandablePanel(
        title = title,
        subtitle =
            selectedOption?.label
                ?: if (options.isEmpty()) emptyText else "点击展开选择",
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        stateKey = stateKey,
        modifier = modifier,
        leading =
            if (showChatIcon) {
                {
                    MaiIcon(
                        ref = MaiIcons.Domain.chat,
                        contentDescription = null,
                        tint = if (modified) MaiColor.accentText else MaiColor.contentSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                null
            },
        trailingSummary = {
            if (modified) {
                MaiTag(text = "已选", tone = MaiTagTone.Accent)
            } else if (searchable && options.isNotEmpty()) {
                MaiText(
                    text = "${options.size}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        },
        contentPaddingTop = 4.dp,
        contentSpacing = 6.dp,
    ) {
        if (searchable && options.size > 5) {
            MaiInlineSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = searchPlaceholder,
            )
        }
        if (filteredOptions.isEmpty()) {
            MaiText(
                text = emptyText,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        } else {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                filteredOptions.forEach { option ->
                    MaiChoiceCard(
                        option = option,
                        selected = option.id == selectedId,
                        onClick = {
                            onSelect(option.id)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

/**
 * 默认折叠态多选列表选择器（与 `CollapsibleChoiceSelector` 保持统一视觉与交互）。
 *
 * 收起时单行展示当前已选摘要与数量标签；展开后提供搜索框与限高滚动列表，彻底避免长聊天列表铺满表单。
 */
@Composable
internal fun CollapsibleMultiChoiceSelector(
    title: String,
    options: List<MaiChoiceOption>,
    selectedIds: List<String>,
    onSelectedIdsChange: (List<String>) -> Unit,
    stateKey: String,
    modifier: Modifier = Modifier,
    searchable: Boolean = true,
    searchPlaceholder: String = "搜索聊天名称或 ID…",
    emptyText: String = "暂无可选聊天目标",
    showChatIcon: Boolean = true,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    var query by remember(stateKey, expanded) { mutableStateOf("") }

    val selectedSet = remember(selectedIds) { selectedIds.toSet() }
    val selectedLabels =
        remember(options, selectedSet) {
            options.filter { it.id in selectedSet }.map(MaiChoiceOption::label)
        }
    val summaryText =
        when {
            selectedLabels.size > 1 -> "${selectedLabels.first()} 等 ${selectedLabels.size} 个"
            selectedLabels.size == 1 -> selectedLabels.first()
            selectedSet.isNotEmpty() -> "已选 ${selectedSet.size} 个聊天"
            options.isEmpty() -> emptyText
            else -> "点击展开选择（可多选）"
        }
    val filteredOptions =
        remember(options, query, searchable) {
            val q = query.trim()
            if (!searchable || q.isEmpty()) {
                options
            } else {
                options.filter { opt ->
                    opt.label.contains(q, ignoreCase = true) ||
                        opt.id.contains(q, ignoreCase = true) ||
                        (opt.description?.contains(q, ignoreCase = true) == true)
                }
            }
        }

    MaiExpandablePanel(
        title = title,
        subtitle = summaryText,
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        stateKey = stateKey,
        modifier = modifier,
        leading =
            if (showChatIcon) {
                {
                    MaiIcon(
                        ref = MaiIcons.Domain.chat,
                        contentDescription = null,
                        tint = if (selectedSet.isNotEmpty()) MaiColor.accentText else MaiColor.contentSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            } else {
                null
            },
        trailingSummary = {
            if (selectedSet.isNotEmpty()) {
                MaiTag(text = "已选 ${selectedSet.size}", tone = MaiTagTone.Accent)
            } else if (searchable && options.isNotEmpty()) {
                MaiText(
                    text = "${options.size}",
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        },
        contentPaddingTop = 4.dp,
        contentSpacing = 6.dp,
    ) {
        if (searchable && options.size > 5) {
            MaiInlineSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = searchPlaceholder,
            )
        }
        if (filteredOptions.isEmpty()) {
            MaiText(
                text = if (options.isEmpty()) emptyText else "无匹配的聊天流",
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            )
        } else {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                filteredOptions.forEach { option ->
                    val checked = option.id in selectedSet
                    MaiChoiceCard(
                        option = option,
                        selected = checked,
                        onClick = {
                            val next =
                                if (checked) {
                                    selectedIds - option.id
                                } else {
                                    (selectedIds + option.id).distinct()
                                }
                            onSelectedIdsChange(next)
                        },
                    )
                }
            }
        }
    }
}

/** 情绪标签流式芯片增删编辑器（用于表情包详情与上传）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EmotionTagEditor(
    emotions: List<String>,
    onEmotionsChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var inputText by remember { mutableStateOf("") }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = "添加情绪标签",
                placeholder = "例如：开心、无语、疑惑",
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
            MaiButton(
                text = "添加",
                onClick = {
                    val newTags =
                        inputText
                            .split(',', '，', ' ')
                            .map(String::trim)
                            .filter(String::isNotEmpty)
                    if (newTags.isNotEmpty()) {
                        onEmotionsChange((emotions + newTags).distinct())
                        inputText = ""
                    }
                },
                enabled = enabled && inputText.isNotBlank(),
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
            )
        }
        if (emotions.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                emotions.forEach { tag ->
                    MaiFilterChip(
                        label = tag,
                        selected = true,
                        onClick = {},
                        onClear =
                            if (enabled) {
                                { onEmotionsChange(emotions.filterNot { it == tag }) }
                            } else {
                                null
                            },
                        clearContentDescription = "移除 $tag",
                        enabled = enabled,
                    )
                }
            }
        }
    }
}

/** 学习页内共享的双主题预览，校验紧凑范围胶囊与多选底栏布局。 */
@MaiPreviews
@Composable
private fun LearningSharedComponentsPreview() {
    MaiPreviewSurface {
        Column(
            modifier = Modifier.padding(MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearningScopePill(label = "全部范围", active = false, onClick = {})
                LearningScopePill(label = "测试群聊", active = true, onClick = {})
            }
            LearningSelectionTopBar(
                visible = true,
                selectedCount = 3,
                allPageSelected = false,
                onToggleSelectAllPage = {},
                onExitSelection = {},
            ) {
                MaiButton(
                    text = "精选",
                    onClick = {},
                    style = MaiButtonStyle.Primary,
                    size = MaiButtonSize.Small,
                )
                MaiButton(
                    text = "删除",
                    onClick = {},
                    style = MaiButtonStyle.Danger,
                    size = MaiButtonSize.Small,
                    icon = MaiIcons.Action.delete,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

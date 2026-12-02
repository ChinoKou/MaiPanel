package io.github.chinokou.maipanel.feature.apps.logs.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.ui.log.MaiLogDetailBlock
import io.github.chinokou.maipanel.core.ui.log.MaiLogTypographySettingsCard
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.core.ui.time.MaiTimeRangeField
import io.github.chinokou.maipanel.feature.apps.logs.R
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults

/**
 * 底部抽屉或宽屏侧面板形式的日志筛选与排版表单。
 *
 * 卡片顺序依次为：筛选与回放 -> 示波屏排版 -> 模块筛选。
 */
@Composable
internal fun LogsFilterAndSettingsSheet(
    visible: Boolean,
    state: LogsUiState,
    callbacks: LogsScreenCallbacks,
    onDismiss: () -> Unit,
) {
    val levelOptions: List<MaiSelectOption> = buildLevelSelectOptions()
    val replayOptions: List<MaiSelectOption> = buildReplaySelectOptions()

    MaiEditorSheet(
        visible = visible,
        title = stringResource(R.string.logs_sheet_title),
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.logs_sheet_close),
        onConfirm = onDismiss,
        modifier = Modifier.testTag(LogsTestTags.FILTER_SHEET),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            // 1. 筛选与回放分组卡片
            LogsSettingsGroupCard(
                title = stringResource(R.string.logs_sheet_card_filters),
                trailing =
                    if (hasActiveFilters(state)) {
                        {
                            MaiButton(
                                text = stringResource(R.string.logs_action_reset_filters),
                                onClick = callbacks.onResetAllFilters,
                                style = MaiButtonStyle.Text,
                                size = MaiButtonSize.Small,
                            )
                        }
                    } else {
                        null
                    },
            ) {
                MaiExpandableSelect(
                    title = stringResource(R.string.logs_sheet_section_level),
                    options = levelOptions,
                    selectedId = state.minLevel,
                    onSelect = callbacks.onSetMinLevel,
                    modified = state.minLevel != LogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
                    stateKey = "logs_sheet_min_level",
                )
                MaiTimeRangeField(
                    timeRange = state.timeRange,
                    onSelectTimeRange = callbacks.onSetTimeRange,
                )
                MaiExpandableSelect(
                    title = stringResource(R.string.logs_replay_limit),
                    options = replayOptions,
                    selectedId = state.replayCount.toString(),
                    onSelect = { selected ->
                        selected.toIntOrNull()?.let(callbacks.onSetReplayCount)
                    },
                    stateKey = "logs_sheet_replay_limit",
                )
            }

            // 2. 示波屏排版分组卡片
            MaiLogTypographySettingsCard(
                typography = state.typography,
                fontSizeRange = LogsPreferenceDefaults.MIN_FONT_SIZE_SP..LogsPreferenceDefaults.MAX_FONT_SIZE_SP,
                lineSpacingRange = LogsPreferenceDefaults.MIN_LINE_SPACING_DP..LogsPreferenceDefaults.MAX_LINE_SPACING_DP,
                onUpdateWrapMode = callbacks.onUpdateWrapMode,
                onUpdateFontSizeSp = callbacks.onUpdateFontSizeSp,
                onUpdateLineSpacingDp = callbacks.onUpdateLineSpacingDp,
                title = stringResource(R.string.logs_sheet_section_typography),
                accentColor = MaiColor.accent,
                wrapSoftDescription = stringResource(R.string.logs_sheet_wrap_mode_wrap_desc),
                wrapCompactDescription = stringResource(R.string.logs_sheet_wrap_mode_compact_desc),
                wrapScrollDescription = stringResource(R.string.logs_sheet_wrap_mode_single_line_desc),
                recessedSliders = true,
                stateKeyPrefix = "logs_sheet",
            )

            // 3. 模块筛选分组卡片（默认全部勾选，取消勾选即隐藏展示，无搜索框与屏蔽按钮）
            val totalModuleCount: Int = state.moduleOptions.size
            val visibleModuleCount: Int = state.moduleOptions.count { option -> option.visible }
            val modulesSubtitle: String =
                if (totalModuleCount > 0 && visibleModuleCount < totalModuleCount) {
                    stringResource(
                        R.string.logs_sheet_card_modules_summary,
                        visibleModuleCount,
                        totalModuleCount,
                    )
                } else {
                    stringResource(R.string.logs_sheet_card_modules_subtitle)
                }
            LogsSettingsGroupCard(
                title = stringResource(R.string.logs_sheet_card_modules),
                subtitle = modulesSubtitle,
            ) {
                if (state.moduleOptions.isEmpty()) {
                    MaiText(
                        text = stringResource(R.string.logs_sheet_module_empty),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                        state.moduleOptions.forEach { option ->
                            ModuleFilterRow(
                                option = option,
                                onToggleVisible = { callbacks.onToggleModuleVisible(option.rawId) },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(MaiSpacing.inline))
        }
    }
}

/** 统一卡片化设置分组容器，与模型管理、麦麦设置的编辑分组视觉一致。 */
@Composable
private fun LogsSettingsGroupCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    MaiCard(
        title = title,
        subtitle = subtitle,
        accentColor = MaiColor.accent,
        headerTrailing = trailing,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            content = content,
        )
    }
}

/** 供抽屉弹窗与大屏侧边检视栏共用的单条日志详情内容。 */
@Composable
internal fun LogsDetailContent(
    detail: LogsDetailUiModel,
    modifier: Modifier = Modifier,
) {
    val metadataRows: List<Pair<String, String>> =
        buildList {
            add(stringResource(R.string.logs_detail_time) to detail.fullTimestamp)
            add(stringResource(R.string.logs_detail_level) to detail.level.label)
            add(stringResource(R.string.logs_detail_module) to detail.moduleLabel)
            if (detail.moduleRaw.isNotEmpty() && detail.moduleRaw != detail.moduleLabel) {
                add(stringResource(R.string.logs_detail_module_raw) to detail.moduleRaw)
            }
        }
    MaiLogDetailBlock(
        metadataRows = metadataRows,
        messageText = detail.message,
        modifier = modifier,
    )
}

@Composable
private fun ModuleFilterRow(
    option: LogsModuleUiOption,
    onToggleVisible: () -> Unit,
) {
    val lineWidth = LocalMaiThemeTokens.current.depth.lineWidth
    val containerColor: Color =
        if (option.visible) {
            MaiColor.surfaceSunken.copy(alpha = 0.35f)
        } else {
            MaiColor.surfaceSunken.copy(alpha = 0.68f)
        }
    val borderColor: Color = if (option.visible) MaiColor.border else MaiColor.border.copy(alpha = 0.55f)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(MaiShape.field)
                .background(containerColor)
                .border(width = lineWidth, color = borderColor, shape = MaiShape.field)
                .clickable(role = Role.Checkbox, onClick = onToggleVisible)
                .padding(horizontal = MaiSpacing.field, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiCheckbox(
            checked = option.visible,
            onCheckedChange = { onToggleVisible() },
            contentDescription = option.displayName,
            compactSize = true,
        )
        Column(modifier = Modifier.weight(1f)) {
            MaiText(
                text = option.displayName,
                role = MaiTextRole.Body,
                tone = if (option.visible) MaiTextTone.Content else MaiTextTone.Disabled,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle: String =
                if (option.displayName != option.rawId) {
                    "${option.rawId} · ${option.entryCount}"
                } else {
                    "${option.entryCount}"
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
}

@Composable
private fun buildLevelSelectOptions(): List<MaiSelectOption> =
    LogsPreferenceDefaults.allowedLevels.map { level ->
        MaiSelectOption(
            id = level,
            label = levelDisplayLabel(level),
            description = levelDescription(level),
        )
    }

@Composable
private fun buildReplaySelectOptions(): List<MaiSelectOption> =
    LogsPreferenceDefaults.replayChoices.map { count ->
        MaiSelectOption(
            id = count.toString(),
            label = stringResource(R.string.logs_replay_option_label, count),
            description = stringResource(R.string.logs_replay_option_desc, count),
        )
    }

@Composable
private fun levelDescription(level: String): String =
    when (level) {
        LogsPreferenceDefaults.LEVEL_ALL -> stringResource(R.string.logs_level_desc_all)
        "DEBUG" -> stringResource(R.string.logs_level_desc_debug)
        "INFO" -> stringResource(R.string.logs_level_desc_info)
        "WARNING" -> stringResource(R.string.logs_level_desc_warning)
        "ERROR" -> stringResource(R.string.logs_level_desc_error)
        "CRITICAL" -> stringResource(R.string.logs_level_desc_critical)
        else -> ""
    }

@Composable
internal fun levelDisplayLabel(level: String): String =
    if (level == LogsPreferenceDefaults.LEVEL_ALL) {
        stringResource(R.string.logs_level_all)
    } else {
        level
    }

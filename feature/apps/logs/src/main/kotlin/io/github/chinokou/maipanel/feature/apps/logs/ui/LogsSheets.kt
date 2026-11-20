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
import androidx.compose.foundation.text.selection.SelectionContainer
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
import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography
import io.github.chinokou.maipanel.core.form.ui.MaiExpandableSelect
import io.github.chinokou.maipanel.core.form.ui.MaiSwitchField
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.template.MaiEditorSheet
import io.github.chinokou.maipanel.feature.apps.logs.R
import kotlin.math.roundToInt

/**
 * 底部抽屉或宽屏侧面板形式的日志筛选、排版与后台设置表单。
 *
 * 卡片顺序依次为：筛选条件 -> 示波屏排版 -> 模块筛选 -> 接收与提醒。
 */
@Composable
internal fun LogsFilterAndSettingsSheet(
    visible: Boolean,
    state: LogsUiState,
    callbacks: LogsScreenCallbacks,
    onDismiss: () -> Unit,
) {
    val levelOptions: List<MaiSelectOption> = buildLevelSelectOptions()
    val wrapModeOptions: List<MaiSelectOption> = buildWrapModeSelectOptions()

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
            // 1. 筛选条件分组卡片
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
                LogsTimeRangeExpandableField(
                    timeRange = state.timeRange,
                    onSelectTimeRange = callbacks.onSetTimeRange,
                )
            }

            // 2. 示波屏排版分组卡片（位于筛选条件卡片下方、模块筛选卡片上方）
            LogsSettingsGroupCard(
                title = stringResource(R.string.logs_sheet_section_typography),
            ) {
                MaiExpandableSelect(
                    title = stringResource(R.string.logs_sheet_wrap_mode_title),
                    options = wrapModeOptions,
                    selectedId = state.typography.wrapMode.name,
                    onSelect = { selected ->
                        LogTextWrapMode.entries
                            .firstOrNull { mode -> mode.name == selected }
                            ?.let(callbacks.onUpdateWrapMode)
                    },
                    stateKey = "logs_sheet_wrap_mode",
                )
                MaiSlider(
                    value = state.typography.fontSizeSp.toFloat(),
                    onValueChange = { raw -> callbacks.onUpdateFontSizeSp(raw.roundToInt()) },
                    range =
                        LogsPreferenceDefaults.MIN_FONT_SIZE_SP.toFloat()..LogsPreferenceDefaults.MAX_FONT_SIZE_SP.toFloat(),
                    steps = LogsPreferenceDefaults.MAX_FONT_SIZE_SP - LogsPreferenceDefaults.MIN_FONT_SIZE_SP - 1,
                    label = stringResource(R.string.logs_sheet_font_size, state.typography.fontSizeSp),
                    valueText = "${state.typography.fontSizeSp} sp",
                )
                MaiSlider(
                    value = state.typography.lineSpacingDp.toFloat(),
                    onValueChange = { raw -> callbacks.onUpdateLineSpacingDp(raw.roundToInt()) },
                    range =
                        LogsPreferenceDefaults.MIN_LINE_SPACING_DP.toFloat()..LogsPreferenceDefaults.MAX_LINE_SPACING_DP.toFloat(),
                    steps = LogsPreferenceDefaults.MAX_LINE_SPACING_DP - LogsPreferenceDefaults.MIN_LINE_SPACING_DP - 1,
                    label = stringResource(R.string.logs_sheet_line_spacing, state.typography.lineSpacingDp),
                    valueText = "${state.typography.lineSpacingDp} dp",
                )
            }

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

            // 4. 接收与提醒分组卡片
            LogsSettingsGroupCard(
                title = stringResource(R.string.logs_sheet_section_reception),
            ) {
                MaiSwitchField(
                    title = stringResource(R.string.logs_sheet_outside_receiving),
                    subtitle = stringResource(R.string.logs_sheet_outside_receiving_desc),
                    checked = state.keepReceivingOutsidePage,
                    onCheckedChange = callbacks.onSetKeepReceivingOutsidePage,
                    stateKey = "logs_sheet_outside_receiving",
                )
                MaiSwitchField(
                    title = stringResource(R.string.logs_sheet_background_keepalive),
                    subtitle = stringResource(R.string.logs_sheet_background_keepalive_desc),
                    checked = state.backgroundKeepAlive,
                    onCheckedChange = callbacks.onSetBackgroundKeepAlive,
                    stateKey = "logs_sheet_background_keepalive",
                )
                MaiSwitchField(
                    title = stringResource(R.string.logs_sheet_error_notify),
                    subtitle = stringResource(R.string.logs_sheet_error_notify_desc),
                    checked = state.errorNotificationEnabled,
                    onCheckedChange = callbacks.onSetErrorNotificationEnabled,
                    stateKey = "logs_sheet_error_notify",
                )
                MaiButton(
                    text = stringResource(R.string.logs_sheet_readiness_button),
                    onClick = callbacks.onOpenReadinessSheet,
                    style = MaiButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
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

/** 紧凑与中等宽度窗口下使用的日志详情底部抽屉。 */
@Composable
internal fun LogsDetailBottomSheet(
    detail: LogsDetailUiModel?,
    onDismiss: () -> Unit,
) {
    MaiEditorSheet(
        visible = detail != null,
        title = stringResource(R.string.logs_detail_title),
        onDismiss = onDismiss,
        confirmLabel = null,
        onConfirm = null,
        modifier = Modifier.testTag(LogsTestTags.DETAIL_SHEET),
    ) {
        if (detail != null) {
            LogsDetailContent(detail = detail)
        }
    }
}

/** 供抽屉弹窗与大屏侧边检视栏共用的单条日志详情内容。 */
@Composable
internal fun LogsDetailContent(
    detail: LogsDetailUiModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                DetailFieldRow(
                    label = stringResource(R.string.logs_detail_time),
                    value = detail.fullTimestamp,
                )
                DetailFieldRow(
                    label = stringResource(R.string.logs_detail_level),
                    value = detail.level.label,
                )
                DetailFieldRow(
                    label = stringResource(R.string.logs_detail_module),
                    value = detail.moduleLabel,
                )
                if (detail.moduleRaw.isNotEmpty() && detail.moduleRaw != detail.moduleLabel) {
                    DetailFieldRow(
                        label = stringResource(R.string.logs_detail_module_raw),
                        value = detail.moduleRaw,
                    )
                }
            }
        }

        MaiSurface(
            kind = MaiSurfaceKind.Scope,
            shape = MaiShape.field,
            modifier = Modifier.fillMaxWidth(),
        ) {
            SelectionContainer {
                androidx.compose.foundation.text.BasicText(
                    text = detail.message,
                    style = MaiTypography.code.copy(color = MaiColor.scopeText),
                    modifier = Modifier.fillMaxWidth().padding(MaiSpacing.card),
                )
            }
        }
    }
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
        MaiCompactCheckbox(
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
private fun buildWrapModeSelectOptions(): List<MaiSelectOption> =
    listOf(
        MaiSelectOption(
            id = LogTextWrapMode.Wrap.name,
            label = stringResource(R.string.logs_sheet_wrap_mode_wrap),
            description = stringResource(R.string.logs_sheet_wrap_mode_wrap_desc),
        ),
        MaiSelectOption(
            id = LogTextWrapMode.CompactPreview.name,
            label = stringResource(R.string.logs_sheet_wrap_mode_compact),
            description = stringResource(R.string.logs_sheet_wrap_mode_compact_desc),
        ),
        MaiSelectOption(
            id = LogTextWrapMode.SingleLineScroll.name,
            label = stringResource(R.string.logs_sheet_wrap_mode_single_line),
            description = stringResource(R.string.logs_sheet_wrap_mode_single_line_desc),
        ),
    )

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
private fun DetailFieldRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        verticalAlignment = Alignment.Top,
    ) {
        MaiText(
            text = label,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            modifier = Modifier.weight(0.28f),
        )
        MaiText(
            text = value,
            role = MaiTextRole.Body,
            modifier = Modifier.weight(0.72f),
        )
    }
}

@Composable
internal fun levelDisplayLabel(level: String): String =
    if (level == LogsPreferenceDefaults.LEVEL_ALL) {
        stringResource(R.string.logs_level_all)
    } else {
        level
    }

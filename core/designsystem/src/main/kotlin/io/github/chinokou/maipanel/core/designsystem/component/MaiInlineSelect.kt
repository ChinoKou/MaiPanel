package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 选项的基础定义（用于表单与设置项的单选列表）。
 *
 * @param id 选项唯一标识。
 * @param label 显示标题。
 * @param description 辅助说明。
 * @param enabled 是否可选。
 */
public data class MaiSelectOption(
    public val id: String,
    public val label: String,
    public val description: String? = null,
    public val enabled: Boolean = true,
)

/**
 * 卡片化选项定义：供 [MaiChoiceCard]、[MaiChoiceGroup] 与 [MaiInlineSelect] 使用。
 *
 * @param id 选项唯一标识。
 * @param label 显示标题。
 * @param description 辅助说明。
 * @param icon 可选前置图标。
 * @param badge 可选尾部小标签文字。
 * @param enabled 是否可选。
 */
public data class MaiChoiceOption(
    public val id: String,
    public val label: String,
    public val description: String? = null,
    public val icon: MaiIconRef? = null,
    public val badge: String? = null,
    public val enabled: Boolean = true,
)

/** 将基础 [MaiSelectOption] 列表转换为 [MaiChoiceOption] 列表。 */
public fun List<MaiSelectOption>.toChoiceOptions(): List<MaiChoiceOption> =
    map { option ->
        MaiChoiceOption(
            id = option.id,
            label = option.label,
            description = option.description,
            enabled = option.enabled,
        )
    }

/**
 * 通用详细说明弹窗：长按带有说明的设置控件时弹出。
 *
 * @param title 弹窗标题。
 * @param details 段落列表。
 * @param onDismiss 关闭回调。
 * @param closeLabel 关闭按钮文字。
 */
@Composable
public fun MaiInfoDialog(
    title: String,
    details: List<String>,
    onDismiss: () -> Unit,
    closeLabel: String = stringResource(R.string.mai_action_close),
) {
    val lines: List<String> = details.filter { line -> line.isNotBlank() }
    if (lines.isEmpty()) return
    MaiDialogContent(
        title = title,
        onDismiss = onDismiss,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                lines.forEach { text ->
                    MaiText(text = text, role = MaiTextRole.Body, tone = MaiTextTone.Secondary)
                }
            }
        },
        buttons = {
            MaiButton(
                text = closeLabel,
                onClick = onDismiss,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
            )
        },
    )
}

/**
 * 拟物下沉边框可展开容器：与表单高级字段、麦麦设置和模型管理共用的统一容器外观。
 *
 * 收起时显示标题、副标题、可选前置槽位、右侧摘要与旋转箭头；长按存在 [infoDetails] 时弹出
 * [MaiInfoDialog]；点击标题行以流畅动画展开内部卡片或输入区。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun MaiExpandablePanel(
    title: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = emptyList(),
    enabled: Boolean = true,
    errorText: String? = null,
    stateDescription: String? = null,
    containerModifier: Modifier? = null,
    headerModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailingSummary: (@Composable RowScope.() -> Unit)? = null,
    contentPaddingTop: Dp = 6.dp,
    contentSpacing: Dp = 8.dp,
    stateKey: String = title,
    content: @Composable ColumnScope.() -> Unit,
) {
    val validInfoDetails: List<String> = infoDetails.filter { line -> line.isNotBlank() }
    var infoDialogOpen: Boolean by remember(stateKey) { mutableStateOf(false) }
    val motionMedium: Int = MaiMotion.medium
    val motionShort: Int = MaiMotion.short

    val expandRotation: Float by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
        label = "maiExpandablePanelRotation",
    )

    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val resolvedContainerModifier: Modifier =
        containerModifier ?: Modifier
            .border(
                width = lineWidth,
                color =
                    when {
                        errorText != null -> MaiColor.danger
                        expanded -> MaiColor.accent.copy(alpha = 0.65f)
                        else -> MaiColor.border.copy(alpha = 0.35f)
                    },
                shape = MaiShape.field,
            ).background(
                color = MaiColor.surfaceSunken.copy(alpha = 0.45f),
                shape = MaiShape.field,
            )

    Column(
        modifier =
            modifier.semantics(mergeDescendants = false) {
                if (stateDescription != null) {
                    this.stateDescription = stateDescription
                }
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(MaiShape.field)
                    .then(resolvedContainerModifier)
                    .padding(all = 4.dp),
        ) {
            Row(
                modifier =
                    headerModifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(MaiShape.field)
                        .combinedClickable(
                            enabled = enabled,
                            role = Role.Button,
                            onClick = onToggleExpanded,
                            onLongClick =
                                if (validInfoDetails.isNotEmpty()) {
                                    { infoDialogOpen = true }
                                } else {
                                    null
                                },
                        ).semantics {
                            if (expanded) {
                                collapse {
                                    if (enabled) onToggleExpanded()
                                    true
                                }
                            } else {
                                expand {
                                    if (enabled) onToggleExpanded()
                                    true
                                }
                            }
                        }.padding(horizontal = MaiSpacing.field, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                if (leading != null) {
                    leading()
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    MaiText(
                        text = title,
                        role = MaiTextRole.Body,
                        tone = if (enabled) MaiTextTone.Content else MaiTextTone.Disabled,
                    )
                    subtitle?.takeIf { text -> text.isNotBlank() }?.let { desc ->
                        MaiText(
                            text = desc,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    trailingSummary?.invoke(this)
                    MaiIcon(
                        ref = MaiIcons.Navigation.expand,
                        contentDescription = null,
                        tint = if (enabled) MaiColor.contentSecondary else MaiColor.contentDisabled,
                        modifier =
                            Modifier
                                .size(16.dp)
                                .rotate(expandRotation),
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter =
                    expandVertically(
                        animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(animationSpec = tween(durationMillis = motionMedium, easing = MaiMotion.mediumEasing)),
                exit =
                    shrinkVertically(
                        animationSpec = tween(durationMillis = motionShort, easing = MaiMotion.mediumEasing),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(animationSpec = tween(durationMillis = motionShort, easing = MaiMotion.mediumEasing)),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = contentPaddingTop, start = 4.dp, end = 4.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(contentSpacing),
                    content = content,
                )
            }
        }
        if (!errorText.isNullOrBlank()) {
            MaiText(
                text = errorText,
                role = MaiTextRole.Caption,
                tone = MaiTextTone.DangerText,
                modifier =
                    Modifier
                        .padding(horizontal = MaiSpacing.inline / 2)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    if (infoDialogOpen && validInfoDetails.isNotEmpty()) {
        MaiInfoDialog(
            title = title,
            details = validInfoDetails,
            onDismiss = { infoDialogOpen = false },
        )
    }
}

/**
 * 行内展开式单选选择器：采用与麦麦设置、模型管理一致的折叠卡片列表样式。
 *
 * 收起时显示标题、单行说明与右侧带动画切换的选中值；点击后在行内顺滑展开全部 [MaiChoiceCard] 选项，
 * 并以高亮描边与对勾突出选中项。
 */
@Composable
public fun MaiInlineSelect(
    title: String,
    options: List<MaiChoiceOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    infoDetails: List<String> = emptyList(),
    placeholder: String = stringResource(R.string.mai_select_placeholder),
    enabled: Boolean = true,
    errorText: String? = null,
    stateDescription: String? = null,
    containerModifier: Modifier? = null,
    headerModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    summaryMaxWidth: Dp = DEFAULT_INLINE_SUMMARY_MAX_WIDTH,
    stateKey: String = title,
) {
    val currentId: String = selectedId.orEmpty()
    val selectedOption: MaiChoiceOption? = options.firstOrNull { option -> option.id == currentId }
    val displayLabel: String = selectedOption?.label ?: currentId.ifBlank { placeholder }
    val resolvedSubtitle: String? =
        subtitle?.takeIf { it.isNotBlank() } ?: selectedOption?.description?.takeIf { it.isNotBlank() }
    val resolvedInfoDetails: List<String> =
        infoDetails.filter { it.isNotBlank() }.ifEmpty { listOfNotNull(resolvedSubtitle) }
    var expanded: Boolean by remember(stateKey) { mutableStateOf(false) }
    val motionShort: Int = MaiMotion.short

    LaunchedEffect(enabled) {
        if (!enabled) {
            expanded = false
        }
    }

    MaiExpandablePanel(
        title = title,
        expanded = expanded && enabled,
        onToggleExpanded = { expanded = !expanded },
        modifier = modifier,
        subtitle = resolvedSubtitle,
        infoDetails = resolvedInfoDetails,
        enabled = enabled,
        errorText = errorText,
        stateDescription = stateDescription ?: displayLabel,
        containerModifier = containerModifier,
        headerModifier = headerModifier,
        leading = leading,
        stateKey = stateKey,
        trailingSummary = {
            AnimatedContent(
                targetState = displayLabel,
                transitionSpec = {
                    fadeIn(tween(durationMillis = motionShort)) togetherWith
                        fadeOut(tween(durationMillis = motionShort))
                },
                label = "maiInlineSelectLabel",
            ) { label ->
                MaiText(
                    text = label,
                    role = MaiTextRole.Body,
                    tone =
                        when {
                            !enabled -> MaiTextTone.Disabled
                            currentId.isBlank() -> MaiTextTone.Secondary
                            else -> MaiTextTone.Content
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = summaryMaxWidth),
                )
            }
        },
    ) {
        options.forEach { option ->
            val isSelected: Boolean = option.id == currentId
            MaiChoiceCard(
                option = option,
                selected = isSelected,
                enabled = enabled && option.enabled,
                onClick = {
                    onSelect(option.id)
                    expanded = false
                },
                modifier = Modifier.testTag(MaiTestTags.selectOption(option.id)),
            )
        }
    }
}

/**
 * 卡片式单选条目：显示图标、名称、说明、标签与选中对勾，选中态附带强调色背景与描边动画。
 */
@Composable
public fun MaiChoiceCard(
    option: MaiChoiceOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = option.enabled,
) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val targetBg: Color =
        if (selected) {
            MaiColor.accent.copy(alpha = 0.12f)
        } else {
            MaiColor.surface
        }
    val targetBorder: Color =
        if (selected) {
            MaiColor.accent
        } else {
            MaiColor.border.copy(alpha = 0.55f)
        }
    val bgColor: Color by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = MaiMotion.short),
        label = "maiChoiceBg",
    )
    val borderColor: Color by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = MaiMotion.short),
        label = "maiChoiceBorder",
    )

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(MaiShape.field)
                .background(bgColor)
                .border(
                    width = if (selected) maxOf(lineWidth, 1.5.dp) else lineWidth,
                    color = borderColor,
                    shape = MaiShape.field,
                ).selectable(
                    selected = selected,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = onClick,
                ).padding(horizontal = MaiSpacing.field, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (option.icon != null) {
            MaiIcon(
                ref = option.icon,
                contentDescription = null,
                tint =
                    when {
                        !enabled -> MaiColor.contentDisabled
                        selected -> MaiColor.accentText
                        else -> MaiColor.contentSecondary
                    },
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            ) {
                MaiText(
                    text = option.label,
                    role = MaiTextRole.Body,
                    tone =
                        when {
                            !enabled -> MaiTextTone.Disabled
                            selected -> MaiTextTone.AccentText
                            else -> MaiTextTone.Content
                        },
                )
                option.badge?.takeIf { it.isNotBlank() }?.let { badgeText ->
                    MaiTag(
                        text = badgeText,
                        tone = if (selected) MaiTagTone.Status(MaiStatus.Info) else MaiTagTone.Neutral,
                    )
                }
            }
            option.description?.takeIf { it.isNotBlank() }?.let { desc ->
                MaiText(
                    text = desc,
                    role = MaiTextRole.Caption,
                    tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                )
            }
        }
        if (selected) {
            MaiIcon(
                ref = MaiIcons.Status.success,
                contentDescription = null,
                tint = MaiColor.accentText,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * 平铺卡片式单选组：适合 2 至 5 个需要一目了然比较说明的选项，支持单列与双列排布。
 */
@Composable
public fun MaiChoiceGroup(
    options: List<MaiChoiceOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 1,
    enabled: Boolean = true,
    itemTag: (String) -> String? = { null },
) {
    val safeColumns: Int = columns.coerceAtLeast(1)
    if (safeColumns == 1) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            options.forEach { option ->
                val tagModifier: Modifier = itemTag(option.id)?.let { Modifier.testTag(it) } ?: Modifier
                MaiChoiceCard(
                    option = option,
                    selected = option.id == selectedId,
                    enabled = enabled && option.enabled,
                    onClick = { onSelect(option.id) },
                    modifier = tagModifier,
                )
            }
        }
    } else {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            options.chunked(safeColumns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    rowItems.forEach { option ->
                        val tagModifier: Modifier = itemTag(option.id)?.let { Modifier.testTag(it) } ?: Modifier
                        Box(modifier = Modifier.weight(1f)) {
                            MaiChoiceCard(
                                option = option,
                                selected = option.id == selectedId,
                                enabled = enabled && option.enabled,
                                onClick = { onSelect(option.id) },
                                modifier = tagModifier,
                            )
                        }
                    }
                    repeat(safeColumns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private val DEFAULT_INLINE_SUMMARY_MAX_WIDTH: Dp = 152.dp

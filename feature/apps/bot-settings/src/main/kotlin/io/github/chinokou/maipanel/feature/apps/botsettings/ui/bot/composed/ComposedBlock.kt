package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedBlockKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedBlockSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedFieldGroup
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ComposedBlockUi
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement

/**
 * 组合页的一个块：常显卡片或折叠块（docs/ARCHITECTURE.md §11.8）。
 *
 * 块头显示标题、说明、字段数与至多一个状态圆点；折叠块点击块头展开或收起，块内有失败或待修正
 * 字段时自动展开。块内字段组按表面分派给 [ComposedFieldGroupForm]。
 */
@Composable
internal fun ComposedBlock(
    block: ComposedBlockSpec,
    page: ComposedPageSpec,
    ui: ComposedBlockUi,
    content: EditScopeContent.Composed,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    focusFieldToken: Long,
    savedRecently: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
    editorContext: FormEditorContext = FormEditorContext.Empty,
    modifier: Modifier = Modifier,
    showGroupDividers: Boolean = false,
    showGroupTitles: Boolean = false,
    summary: String? = null,
    headerExtra: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val title: String = stringResource(block.titleRes)
    val subtitle: String? = block.subtitleRes?.let { res -> stringResource(res) }
    val fieldCount: String = stringResource(R.string.config_bot_composed_block_field_count, block.paths.size)
    val focus: ComposedPageFocus = LocalComposedPageFocus.current
    val requester = remember { BringIntoViewRequester() }
    val isFocusTarget: Boolean = focus.targetBlockId == block.id
    var highlightActive: Boolean by remember(block.id) { mutableStateOf(false) }
    LaunchedEffect(focus.token, isFocusTarget) {
        if (isFocusTarget && focus.token > 0L) {
            highlightActive = true
            requester.bringIntoView()
            delay(FOCUS_EXPAND_SETTLE_DELAY_MS)
            requester.bringIntoView()
            delay(FOCUS_HIGHLIGHT_DURATION_MS)
            highlightActive = false
        } else {
            highlightActive = false
        }
    }
    val highlightAlpha: Float by animateFloatAsState(
        targetValue = if (highlightActive) 1f else 0f,
        animationSpec = tween(durationMillis = MaiMotion.medium, easing = MaiMotion.mediumEasing),
        label = "composedBlockHighlight",
    )
    val accentColor =
        when {
            ui.failed -> MaiColor.danger
            highlightActive -> MaiColor.primaryAction
            block.kind == ComposedBlockKind.Fold -> MaiColor.contentSecondary
            else -> MaiColor.accent
        }
    val highlightWidth = LocalMaiThemeTokens.current.depth.lineWidth * 2
    val highlightModifier: Modifier =
        if (highlightAlpha > 0f) {
            Modifier.border(
                width = highlightWidth,
                color = MaiColor.primaryAction.copy(alpha = highlightAlpha),
                shape = MaiShape.card,
            )
        } else {
            Modifier
        }
    val focusModifier: Modifier =
        if (isFocusTarget) {
            Modifier.bringIntoViewRequester(requester)
        } else {
            Modifier
        }
    if (block.kind == ComposedBlockKind.Fold) {
        MaiCard(
            modifier = modifier.fillMaxWidth().then(focusModifier).then(highlightModifier),
            accentColor = accentColor,
        ) {
            FoldBlockHeader(
                title = title,
                subtitle = subtitle,
                expanded = expanded,
                onToggleExpanded = onToggleExpanded,
            ) {
                summary?.let { text -> HeaderText(text = text) }
                HeaderText(text = fieldCount)
                BlockStatusDot(ui = ui)
                headerExtra?.invoke(this)
            }
            if (expanded) {
                MaiDivider(modifier = Modifier.padding(vertical = MaiSpacing.field))
                BlockGroups(
                    block = block,
                    page = page,
                    content = content,
                    focusFieldToken = focusFieldToken,
                    savedRecently = savedRecently,
                    showGroupDividers = showGroupDividers,
                    showGroupTitles = showGroupTitles,
                    onChange = onChange,
                    editorContext = editorContext,
                )
                if (footer != null) {
                    MaiDivider(modifier = Modifier.padding(vertical = MaiSpacing.field))
                    footer()
                }
            }
        }
    } else {
        MaiCard(
            modifier = modifier.fillMaxWidth().then(focusModifier).then(highlightModifier),
            title = title,
            subtitle = subtitle,
            accentColor = accentColor,
            headerTrailing = {
                summary?.let { text -> HeaderText(text = text) }
                HeaderText(text = fieldCount)
                BlockStatusDot(ui = ui)
                headerExtra?.invoke(this)
            },
            footer = footer,
        ) {
            BlockGroups(
                block = block,
                page = page,
                content = content,
                focusFieldToken = focusFieldToken,
                savedRecently = savedRecently,
                showGroupDividers = showGroupDividers,
                showGroupTitles = showGroupTitles,
                onChange = onChange,
                editorContext = editorContext,
            )
        }
    }
}

@Composable
private fun FoldBlockHeader(
    title: String,
    subtitle: String?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggleExpanded),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
            MaiText(text = title, role = MaiTextRole.Subtitle)
            if (!subtitle.isNullOrBlank()) {
                MaiText(text = subtitle, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
            content = trailing,
        )
        MaiIcon(
            ref = MaiIcons.Navigation.expand,
            contentDescription = null,
            tint = MaiColor.contentSecondary,
            modifier = Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
        )
    }
}

@Composable
private fun HeaderText(text: String) {
    MaiText(text = text, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
}

/** 块状态圆点的状态；优先级为保存失败、待修正、已修改。 */
internal enum class ComposedBlockStatus {
    /** 保存失败。 */
    Failed,

    /** 有本地校验错误或服务端 422 错误。 */
    Invalid,

    /** 有未保存修改。 */
    Dirty,

    /** 没有状态。 */
    None,
}

/** 由块的动态状态推出要显示的状态圆点。 */
internal fun ComposedBlockUi.status(): ComposedBlockStatus =
    when {
        failed -> ComposedBlockStatus.Failed
        invalid -> ComposedBlockStatus.Invalid
        dirty -> ComposedBlockStatus.Dirty
        else -> ComposedBlockStatus.None
    }

/**
 * 块头状态圆点：未保存为黄色呼吸圆点，保存失败为红色圆点，待修正为橙色圆点。
 *
 * 圆点本身不占文字宽度，状态文字只进入无障碍描述，避免挤压标题与字段数。
 */
@Composable
private fun BlockStatusDot(ui: ComposedBlockUi) {
    val status: ComposedBlockStatus = ui.status()
    val description: String =
        when (status) {
            ComposedBlockStatus.Failed -> stringResource(R.string.config_bot_composed_block_failed)
            ComposedBlockStatus.Invalid -> stringResource(R.string.config_bot_composed_block_invalid)
            ComposedBlockStatus.Dirty -> stringResource(R.string.config_bot_composed_block_modified)
            ComposedBlockStatus.None -> return
        }
    val color: Color =
        when (status) {
            ComposedBlockStatus.Failed -> MaiColor.danger
            ComposedBlockStatus.Invalid -> MaiColor.primaryAction
            ComposedBlockStatus.Dirty -> MaiColor.warning
            ComposedBlockStatus.None -> return
        }
    val alpha: Float =
        if (status == ComposedBlockStatus.Dirty) {
            val transition = rememberInfiniteTransition(label = "composedBlockDirtyDot")
            val animated: Float by
                transition.animateFloat(
                    initialValue = 0.35f,
                    targetValue = 1f,
                    animationSpec =
                        infiniteRepeatable(
                            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                    label = "composedBlockDirtyDotAlpha",
                )
            animated
        } else {
            1f
        }
    Box(
        modifier =
            Modifier
                .size(BLOCK_STATUS_DOT_SIZE)
                .clip(MaiShape.pill)
                .background(color.copy(alpha = alpha))
                .semantics { contentDescription = description },
    )
}

@Composable
private fun BlockGroups(
    block: ComposedBlockSpec,
    page: ComposedPageSpec,
    content: EditScopeContent.Composed,
    focusFieldToken: Long,
    savedRecently: Boolean,
    showGroupDividers: Boolean,
    showGroupTitles: Boolean,
    onChange: (FieldPath, JsonElement) -> Unit,
    editorContext: FormEditorContext,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
        block.groups.forEachIndexed { index, group: ComposedFieldGroup ->
            if (showGroupDividers && index > 0) {
                MaiDivider()
            }
            val sectionForm = content.sections.firstOrNull { section -> section.section == group.section }?.form
            if (showGroupTitles) {
                val title: String =
                    group.paths
                        .firstNotNullOfOrNull { path -> sectionForm?.fieldView(path)?.field?.section }
                        .orEmpty()
                if (title.isNotBlank()) {
                    MaiText(text = title, role = MaiTextRole.Body, tone = MaiTextTone.Content)
                }
            }
            val keepTopErrors: Boolean = page.firstBlockOf(group.section)?.id == block.id
            ComposedFieldGroupForm(
                group = group,
                sectionForm = sectionForm,
                keepTopErrors = keepTopErrors,
                savedRecently = savedRecently,
                focusFieldToken = if (index == 0) focusFieldToken else 0L,
                editorContext = editorContext,
                onChange = onChange,
            )
        }
    }
}

private const val FOCUS_EXPAND_SETTLE_DELAY_MS: Long = 120L
private const val FOCUS_HIGHLIGHT_DURATION_MS: Long = 2_200L
private val BLOCK_STATUS_DOT_SIZE: Dp = 8.dp

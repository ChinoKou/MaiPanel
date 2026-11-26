package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FieldState
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.MaiFieldDiff
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedBlockSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageId
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPageSpec
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedPages
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ComposedBlockUi
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.ScopeFailure
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** 组合页的回调。 */
internal data class ComposedPageCallbacks(
    val onChange: (FieldPath, JsonElement) -> Unit,
    val onRetry: () -> Unit,
    val onConfirmDiff: () -> Unit,
    val onDismissDiff: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

/** 组合页的渲染输入。 */
internal data class ComposedPageUi(
    val spec: ComposedPageSpec,
    val content: EditScopeContent.Composed,
    val savedRecently: Boolean,
    val focusBlockId: String?,
    val focusToken: Long,
)

/** 组合页的定位目标：块标识与一次性令牌。 */
internal data class ComposedPageFocus(
    val targetBlockId: String?,
    val token: Long,
)

/** 组合页内部的定位信号；块自己读取它决定是否滚动到可见位置。 */
internal val LocalComposedPageFocus = compositionLocalOf { ComposedPageFocus(targetBlockId = null, token = 0L) }

/** 折叠块的展开状态；按块标识保存，旋转后保持。 */
internal class ComposedBlockExpansion(
    private val expandedIds: MutableState<Set<String>>,
) {
    /** 块是否被用户展开。 */
    fun isExpanded(blockId: String): Boolean = blockId in expandedIds.value

    /** 强制展开指定块；用于概览或校验跳转直达折叠区块。 */
    fun expand(blockId: String) {
        if (blockId !in expandedIds.value) {
            expandedIds.value = expandedIds.value + blockId
        }
    }

    /** 切换一个块的展开状态。 */
    fun toggle(blockId: String) {
        expandedIds.value =
            if (blockId in expandedIds.value) {
                expandedIds.value - blockId
            } else {
                expandedIds.value + blockId
            }
    }
}

/**
 * 组合页的宿主（docs/ARCHITECTURE.md §11.8）。
 *
 * 负责加载容器、提交反馈、待确认差异、校验横幅与定位滚动；块顺序、列布局与文案由四个页面
 * Composable 给出。
 */
@Composable
internal fun ComposedPageHost(
    load: ContentState<Unit>,
    content: EditScopeContent.Composed?,
    failure: ApiError?,
    failures: List<ScopeFailure>,
    validationFailed: Boolean,
    savedRecently: Boolean,
    focusFieldToken: Long,
    wide: Boolean,
    callbacks: ComposedPageCallbacks,
    editorContext: FormEditorContext = FormEditorContext.Empty,
    modifier: Modifier = Modifier,
    focusBlockId: String? = null,
) {
    MaiStateContainer(
        state = load,
        onRetry = callbacks.onRetry,
        modifier = modifier.fillMaxSize(),
        empty = { MaiText(text = stringResource(R.string.config_bot_section_empty)) },
    ) {
        if (content == null) {
            MaiText(text = stringResource(R.string.config_bot_section_loading), role = MaiTextRole.Caption)
            return@MaiStateContainer
        }
        val spec: ComposedPageSpec = ComposedPages.of(content.pageId)
        val resolvedFocusBlockId: String? =
            remember(focusFieldToken, focusBlockId, content) {
                resolveFocusBlockId(
                    spec = spec,
                    content = content,
                    failures = failures,
                    requestedBlockId = focusBlockId,
                )
            }
        val ui =
            ComposedPageUi(
                spec = spec,
                content = content,
                savedRecently = savedRecently,
                focusBlockId = resolvedFocusBlockId,
                focusToken = focusFieldToken,
            )
        val showValidationBanner: Boolean =
            validationFailed || content.blocks.values.any { block -> block.invalid }
        MaiEditorContent(
            submitState = failure?.let { error -> SubmitState.Failed(error) } ?: SubmitState.Idle,
            onDismissFeedback = callbacks.onDismissFeedback,
            modifier = Modifier.fillMaxSize(),
            diff = null,
        ) {
            CompositionLocalProvider(LocalComposedPageFocus provides ComposedPageFocus(resolvedFocusBlockId, focusFieldToken)) {
                ComposedPageBody(
                    ui = ui,
                    callbacks = callbacks,
                    wide = wide,
                    showValidationBanner = showValidationBanner,
                    editorContext = editorContext,
                )
            }
        }
        val diffEntries: List<FieldDiff> = content.pendingDiff
        if (diffEntries.isNotEmpty()) {
            MaiDialogContent(
                title = stringResource(R.string.config_bot_baseline_changed),
                onDismiss = callbacks.onDismissDiff,
                body = {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                        MaiText(
                            text = stringResource(R.string.config_bot_baseline_changed_hint),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                        MaiFieldDiff(entries = diffEntries)
                    }
                },
                buttons = {
                    MaiButton(
                        text = stringResource(R.string.config_bot_cancel),
                        onClick = callbacks.onDismissDiff,
                        style = MaiButtonStyle.Text,
                    )
                    MaiButton(
                        text = stringResource(R.string.config_bot_continue_save),
                        onClick = callbacks.onConfirmDiff,
                    )
                },
            )
        }
    }
}

@Composable
private fun ComposedPageBody(
    ui: ComposedPageUi,
    callbacks: ComposedPageCallbacks,
    wide: Boolean,
    showValidationBanner: Boolean,
    editorContext: FormEditorContext,
) {
    val expansion: ComposedBlockExpansion = rememberComposedBlockExpansion(pageId = ui.spec.pageId)
    LaunchedEffect(ui.focusToken, ui.focusBlockId) {
        val targetId: String? = ui.focusBlockId
        if (ui.focusToken > 0L && targetId != null) {
            expansion.expand(targetId)
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        if (showValidationBanner) {
            MaiBanner(
                title = stringResource(R.string.config_bot_composed_validation_title),
                message = stringResource(R.string.config_bot_composed_validation_message),
                status = MaiStatus.Warning,
            )
            Spacer(modifier = Modifier.height(MaiSpacing.field))
        }
        when (ui.spec.pageId) {
            ComposedPageId.Identity -> {
                IdentityComposedPage(
                    ui = ui,
                    callbacks = callbacks,
                    wide = wide,
                    expansion = expansion,
                    editorContext = editorContext,
                )
            }

            ComposedPageId.Chat -> {
                ChatComposedPage(
                    ui = ui,
                    callbacks = callbacks,
                    wide = wide,
                    expansion = expansion,
                    editorContext = editorContext,
                )
            }

            ComposedPageId.Memory -> {
                MemoryComposedPage(
                    ui = ui,
                    callbacks = callbacks,
                    wide = wide,
                    expansion = expansion,
                    editorContext = editorContext,
                )
            }

            ComposedPageId.Messages -> {
                MessagesComposedPage(
                    ui = ui,
                    callbacks = callbacks,
                    wide = wide,
                    expansion = expansion,
                    editorContext = editorContext,
                )
            }
        }
    }
}

/** 组合页的列布局：宽窗口两列，其余单列；单列顺序由页面给出。 */
@Composable
internal fun ComposedPageColumns(
    wide: Boolean,
    singleColumn: List<ComposedBlockSpec>,
    leftColumn: List<ComposedBlockSpec>,
    rightColumn: List<ComposedBlockSpec>,
    renderBlock: @Composable (ComposedBlockSpec) -> Unit,
) {
    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            verticalAlignment = Alignment.Top,
        ) {
            BlockColumn(modifier = Modifier.weight(1f), blocks = leftColumn, renderBlock = renderBlock)
            BlockColumn(modifier = Modifier.weight(1f), blocks = rightColumn, renderBlock = renderBlock)
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            singleColumn.forEach { block -> renderBlock(block) }
        }
    }
}

@Composable
private fun BlockColumn(
    modifier: Modifier,
    blocks: List<ComposedBlockSpec>,
    renderBlock: @Composable (ComposedBlockSpec) -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        blocks.forEach { block -> renderBlock(block) }
    }
}

/** 页面按标识取块；块标识来自页面规格，缺失即编程错误。 */
internal fun ComposedPageSpec.block(id: String): ComposedBlockSpec =
    blocks.firstOrNull { block -> block.id == id }
        ?: throw IllegalArgumentException("组合页 ${pageId.value} 没有块 $id")

/** 组合页里一个分区的字段状态；分区或字段不存在时为空。 */
internal fun EditScopeContent.Composed.fieldState(
    section: String,
    path: String,
): FieldState? = sections.firstOrNull { candidate -> candidate.section == section }?.form?.fieldState(FieldPath.parse(path))

/** 组合页里一个布尔字段的当前值；字段不存在或不是布尔时为空。 */
internal fun EditScopeContent.Composed.booleanValue(
    section: String,
    path: String,
): Boolean? = (fieldState(section = section, path = path)?.current as? JsonPrimitive)?.booleanOrNull

/** 组合页里一个数组字段的当前条数；字段不存在或不是数组时为零。 */
internal fun EditScopeContent.Composed.arraySize(
    section: String,
    path: String,
): Int = (fieldState(section = section, path = path)?.current as? JsonArray)?.size ?: 0

/** 渲染一个块：读取块状态、展开状态与定位令牌。 */
@Composable
internal fun ComposedBlockSlot(
    block: ComposedBlockSpec,
    ui: ComposedPageUi,
    expansion: ComposedBlockExpansion,
    callbacks: ComposedPageCallbacks,
    editorContext: FormEditorContext = FormEditorContext.Empty,
    showGroupDividers: Boolean = false,
    showGroupTitles: Boolean = false,
    summary: String? = null,
    headerExtra: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val blockUi: ComposedBlockUi = ui.content.blocks[block.id] ?: ComposedBlockUi()
    ComposedBlock(
        block = block,
        page = ui.spec,
        ui = blockUi,
        content = ui.content,
        expanded = blockUi.isExpanded(expansion = expansion, blockId = block.id),
        onToggleExpanded = { expansion.toggle(block.id) },
        focusFieldToken = if (block.id == ui.focusBlockId) ui.focusToken else 0L,
        savedRecently = ui.savedRecently,
        onChange = callbacks.onChange,
        editorContext = editorContext,
        showGroupDividers = showGroupDividers,
        showGroupTitles = showGroupTitles,
        summary = summary,
        headerExtra = headerExtra,
        footer = footer,
    )
}

/** 块的展开状态：失败或待修正时强制展开。 */
internal fun ComposedBlockUi.isExpanded(
    expansion: ComposedBlockExpansion,
    blockId: String,
): Boolean = failed || invalid || expansion.isExpanded(blockId)

@Composable
private fun rememberComposedBlockExpansion(pageId: ComposedPageId): ComposedBlockExpansion {
    val state: MutableState<Set<String>> =
        rememberSaveable(pageId, saver = BlockExpansionSaver) { mutableStateOf(emptySet()) }
    return remember(state) { ComposedBlockExpansion(state) }
}

private val BlockExpansionSaver: Saver<MutableState<Set<String>>, List<String>> =
    Saver(
        save = { state -> state.value.toList() },
        restore = { saved -> mutableStateOf(saved.toSet()) },
    )

/** 定位目标：显式指定的区块优先，其次第一个失败分区的第一个块，再其次第一个有修改或待修正的块。 */
private fun resolveFocusBlockId(
    spec: ComposedPageSpec,
    content: EditScopeContent.Composed,
    failures: List<ScopeFailure>,
    requestedBlockId: String? = null,
): String? {
    if (requestedBlockId != null && spec.blocks.any { block -> block.id == requestedBlockId }) {
        return requestedBlockId
    }
    val failedSections: Set<String> = failures.firstOrNull()?.sections.orEmpty()
    val firstFailedSection: String? = spec.sections.firstOrNull { section -> section in failedSections }
    if (firstFailedSection != null) {
        return spec.firstBlockOf(firstFailedSection)?.id
    }
    spec.blocks.firstOrNull { block -> content.blocks[block.id]?.dirty == true }?.let { block -> return block.id }
    return spec.blocks.firstOrNull { block -> content.blocks[block.id]?.invalid == true }?.id
}

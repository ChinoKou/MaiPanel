package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeEditor
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeSearchState
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeSearchToolbar
import io.github.chinokou.maipanel.core.ui.editor.rememberMaiCodeSearchState
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.RawDiffUi
import io.github.chinokou.maipanel.feature.config.R

/**
 * 源文件编辑（docs/ARCHITECTURE.md §11.6 第 6 条）。
 *
 * 纯文本代码编辑器显示 TOML 原文；保存前显示整份差异并要求风险确认。这是删除配置键的唯一通道。
 * 标题栏、保存与刷新由页面提供，编辑器不再自带侧栏入口。
 */
@Composable
internal fun BotSourceView(
    load: ContentState<Unit>,
    content: EditScopeContent.Source?,
    failure: ApiError?,
    searchOpen: Boolean,
    onSearchOpenChange: (Boolean) -> Unit,
    onTextChange: (String) -> Unit,
    onRetry: () -> Unit,
    onDismissDiff: () -> Unit,
    onConfirmSave: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val text: String = content?.text.orEmpty()
    val textState: TextFieldState = remember { TextFieldState(text) }
    val searchState: MaiCodeSearchState = rememberMaiCodeSearchState()
    val syncState: SourceTextSyncState = remember { SourceTextSyncState(initialText = text) }
    val latestOnTextChange: (String) -> Unit by rememberUpdatedState(onTextChange)
    // 以队列区分本地编辑回流与服务端刷新：回流仅弹出记录，服务端刷新或丢弃草稿时同步回填编辑器。
    LaunchedEffect(text) {
        if (syncState.consumeExternal(text) && textState.text.toString() != text) {
            textState.setTextAndPlaceCursorAtEnd(text)
        }
    }
    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect { current ->
            if (syncState.recordLocalEdit(current)) {
                latestOnTextChange(current)
            }
        }
    }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = MaiSpacing.page)
                .padding(top = MaiSpacing.inline),
    ) {
        MaiCodeSearchToolbar(
            textState = textState,
            searchState = searchState,
            expanded = searchOpen,
            onExpandedChange = onSearchOpenChange,
            showCollapsedTrigger = false,
            modifier = Modifier.padding(bottom = if (searchOpen) MaiSpacing.field else 0.dp),
        )
        if (failure != null) {
            MaiSubmitFeedback(
                state = SubmitState.Failed(failure),
                onDismiss = onDismissFeedback,
                contentPadding = PaddingValues(bottom = MaiSpacing.field),
            )
        }
        MaiStateContainer(
            state = load,
            onRetry = onRetry,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            empty = { MaiText(text = stringResource(R.string.config_bot_source_empty)) },
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiCodeEditor(
                    state = textState,
                    language = CodeLanguage.PlainText,
                    searchState = searchState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                val diff: RawDiffUi? = content?.diff
                if (diff != null) {
                    MaiText(
                        text =
                            stringResource(
                                R.string.config_bot_source_diff_summary,
                                diff.addedLines,
                                diff.removedLines,
                            ),
                        role = MaiTextRole.Body,
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
                    ) {
                        diff.lines.forEach { line ->
                            MaiText(text = line, role = MaiTextRole.Code)
                        }
                    }
                }
            }
        }
    }
    val diff: RawDiffUi? = content?.diff
    if (diff != null) {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Destructive,
            title = stringResource(R.string.config_bot_source_risk_title),
            summary = stringResource(R.string.config_bot_source_risk_summary),
            confirmLabel = stringResource(R.string.config_bot_source_confirm),
            onConfirm = onConfirmSave,
            onDismiss = onDismissDiff,
        )
    }
}

/** 源文件编辑器的本地文本与外部状态双向同步协调器，避免异步回流覆盖连续输入或误报外部刷新。 */
internal class SourceTextSyncState(
    initialText: String,
) {
    private var lastSynced: String = initialText
    private val pendingReported: ArrayDeque<String> = ArrayDeque()

    /** 处理外部状态文本变化；返回 true 表示需要回填编辑器，false 表示属于本地编辑的回流。 */
    fun consumeExternal(externalText: String): Boolean {
        val ackIndex: Int = pendingReported.indexOf(externalText)
        if (ackIndex >= 0) {
            repeat(ackIndex + 1) { pendingReported.removeFirst() }
            return false
        }
        pendingReported.clear()
        lastSynced = externalText
        return true
    }

    /** 记录编辑器本地文本变化；返回 true 表示需要将新文本上报给外部状态。 */
    fun recordLocalEdit(currentText: String): Boolean {
        if (currentText == lastSynced) {
            return false
        }
        lastSynced = currentText
        pendingReported.addLast(currentText)
        return true
    }
}

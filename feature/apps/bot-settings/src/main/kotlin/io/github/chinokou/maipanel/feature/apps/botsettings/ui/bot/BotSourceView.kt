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
import androidx.compose.runtime.remember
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
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeSearchToolbar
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
    onTextChange: (String) -> Unit,
    onRetry: () -> Unit,
    onDismissDiff: () -> Unit,
    onConfirmSave: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
) {
    val text: String = content?.text.orEmpty()
    val textState: TextFieldState = remember { TextFieldState(text) }
    // 以 content.text 为键单向回填：服务端刷新把文本换成原文时编辑器跟随；用户输入写回状态后两者相等，不会回冲。
    LaunchedEffect(text) {
        if (textState.text.toString() != text) {
            textState.setTextAndPlaceCursorAtEnd(text)
        }
    }
    LaunchedEffect(textState.text.toString()) {
        if (textState.text.toString() != text) {
            onTextChange(textState.text.toString())
        }
    }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = MaiSpacing.page)
                .padding(top = if (wide) MaiSpacing.inline else 0.dp),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiCodeSearchToolbar(textState = textState)
        MaiSubmitFeedback(
            state = failure?.let { error -> SubmitState.Failed(error) } ?: SubmitState.Idle,
            onDismiss = onDismissFeedback,
            contentPadding = PaddingValues(0.dp),
        )
        MaiStateContainer(
            state = load,
            onRetry = onRetry,
            empty = { MaiText(text = stringResource(R.string.config_bot_source_empty)) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                MaiCodeEditor(
                    state = textState,
                    language = CodeLanguage.PlainText,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp),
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

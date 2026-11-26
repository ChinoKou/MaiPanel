package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.model.FieldDiff
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.FormFieldEditor
import io.github.chinokou.maipanel.core.form.ui.MaiFieldDiff
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorContent
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeContent
import io.github.chinokou.maipanel.feature.config.R
import kotlinx.serialization.json.JsonElement

/** 图形域表单的回调。 */
internal data class BotSectionCallbacks(
    val onChange: (FieldPath, JsonElement) -> Unit,
    val onRetry: () -> Unit,
    val onConfirmDiff: () -> Unit,
    val onDismissDiff: () -> Unit,
    val onDismissFeedback: () -> Unit,
)

/**
 * 图形域的页面内容（docs/ARCHITECTURE.md §11.8）。
 *
 * 只渲染当前页签当前页面的分区表单；页面写出范围之外与隐藏的字段由 [fieldFilter] 过滤。
 */
@Composable
internal fun BotSectionContent(
    load: ContentState<Unit>,
    content: EditScopeContent.Graphical?,
    failure: ApiError?,
    validationFailed: Boolean,
    savedRecently: Boolean,
    showAdvanced: Boolean,
    fieldEditors: Map<String, FormFieldEditor>,
    editorContext: FormEditorContext,
    callbacks: BotSectionCallbacks,
    modifier: Modifier = Modifier,
    fieldFilter: ((FormFieldView) -> Boolean)? = null,
    focusFieldToken: Long = 0L,
) {
    MaiStateContainer(
        state = load,
        onRetry = callbacks.onRetry,
        modifier = modifier.fillMaxSize(),
        empty = { MaiText(text = stringResource(R.string.config_bot_section_empty)) },
    ) {
        val graphical: EditScopeContent.Graphical? = content
        if (graphical == null) {
            MaiText(text = stringResource(R.string.config_bot_section_loading), role = MaiTextRole.Caption)
            return@MaiStateContainer
        }
        val form: FormViewState? = graphical.form
        val diffEntries: List<FieldDiff> = graphical.pendingDiff
        MaiEditorContent(
            submitState = failure?.let { error -> SubmitState.Failed(error) } ?: SubmitState.Idle,
            onDismissFeedback = callbacks.onDismissFeedback,
            modifier = Modifier.fillMaxSize(),
            // 差异只在确认对话框里呈现一次。
            diff = null,
            editor = {
                if (validationFailed) {
                    MaiText(
                        text = stringResource(R.string.config_bot_validation_failed),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Danger,
                    )
                }
                if (form != null) {
                    MaiForm(
                        state = form,
                        onChange = callbacks.onChange,
                        showAdvanced = showAdvanced,
                        fieldEditors = fieldEditors,
                        editorContext = editorContext,
                        passwordResetKey = savedRecently,
                        fieldFilter = fieldFilter,
                        focusFieldToken = focusFieldToken,
                    )
                } else {
                    MaiText(text = stringResource(R.string.config_bot_section_loading), role = MaiTextRole.Caption)
                }
            },
        )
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

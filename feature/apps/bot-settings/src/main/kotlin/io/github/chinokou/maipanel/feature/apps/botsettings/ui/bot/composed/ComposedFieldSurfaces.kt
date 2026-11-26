package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.composed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.FormViewState
import io.github.chinokou.maipanel.core.form.model.textValue
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.MaiForm
import io.github.chinokou.maipanel.core.form.ui.formFieldErrorText
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.configFieldEditors
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedFieldGroup
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ComposedFieldSurface
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * 组合页的字段组表面（docs/ARCHITECTURE.md §11.8）。
 *
 * 两种表面共用同一份读取与写回约定：从分区表单投影取标签、说明、当前值与错误，写回经 `onChange`
 * 提交完整字段路径；页面不持有 `FormState`，也不改基线。
 */
@Composable
internal fun ComposedFieldGroupForm(
    group: ComposedFieldGroup,
    sectionForm: FormViewState?,
    keepTopErrors: Boolean,
    savedRecently: Boolean,
    focusFieldToken: Long,
    editorContext: FormEditorContext,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val form: FormViewState = sectionForm ?: return
    when (val surface: ComposedFieldSurface = group.surface) {
        ComposedFieldSurface.Form -> {
            val paths: Set<FieldPath> = group.paths.toSet()
            MaiForm(
                state = if (keepTopErrors) form else form.copy(topErrors = emptyList()),
                onChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                showAdvanced = true,
                fieldEditors = configFieldEditors(),
                editorContext = editorContext,
                passwordResetKey = savedRecently,
                fieldFilter = { view -> view.field.path in paths },
                focusFieldToken = focusFieldToken,
            )
        }

        is ComposedFieldSurface.InlineText -> {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                group.paths.forEach { path ->
                    ComposedInlineText(
                        form = form,
                        path = path,
                        minLines = surface.minLines,
                        onChange = onChange,
                    )
                }
            }
        }
    }
}

/** 页内直接编辑的多行文本。 */
@Composable
private fun ComposedInlineText(
    form: FormViewState,
    path: FieldPath,
    minLines: Int,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val view: FormFieldView = form.fieldView(path) ?: return
    MaiTextField(
        value = view.state.current.textValue(),
        onValueChange = { text -> onChange(path, JsonPrimitive(text)) },
        label = view.field.label,
        modifier = Modifier.fillMaxWidth(),
        helperText = view.field.description,
        errorText = formFieldErrorText(view.state),
        labelPlacement = MaiFieldLabelPlacement.Above,
        minLines = minLines,
        maxLines = INLINE_TEXT_MAX_LINES,
    )
}

private const val INLINE_TEXT_MAX_LINES: Int = 12

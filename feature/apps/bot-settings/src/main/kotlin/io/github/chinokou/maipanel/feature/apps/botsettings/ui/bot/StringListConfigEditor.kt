package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.ui.FormEditorContext
import io.github.chinokou.maipanel.core.form.ui.FormFieldEditor
import io.github.chinokou.maipanel.core.form.ui.MaiStringListEditor
import io.github.chinokou.maipanel.core.form.ui.formFieldErrorText
import kotlinx.serialization.json.JsonElement

/**
 * 字符串列表的双列可折叠编辑器：共用于 `bot.alias_names` 与过滤列表等 `x-widget: custom` 设置项，
 * 交互与 `FormControl.Tags` 共用 [MaiStringListEditor]。
 */
internal object StringListConfigEditor : FormFieldEditor {
    @Composable
    override fun Editor(
        view: FormFieldView,
        onChange: (JsonElement) -> Unit,
        context: FormEditorContext,
        showAdvanced: Boolean,
    ) {
        MaiStringListEditor(
            view = view,
            errorText = formFieldErrorText(view.state),
            onChange = onChange,
        )
    }
}

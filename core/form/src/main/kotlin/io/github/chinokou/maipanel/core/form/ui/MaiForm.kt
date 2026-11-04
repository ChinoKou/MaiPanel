package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiNumberField
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSlider
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagsField
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.R
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FieldState
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormError
import io.github.chinokou.maipanel.core.form.model.FormField
import io.github.chinokou.maipanel.core.form.model.FormState
import io.github.chinokou.maipanel.core.form.model.displayText
import io.github.chinokou.maipanel.core.form.model.numberValue
import io.github.chinokou.maipanel.core.form.model.sliderSteps
import io.github.chinokou.maipanel.core.form.model.stringList
import io.github.chinokou.maipanel.core.form.model.textValue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/**
 * 动态表单（docs/ARCHITECTURE.md §11.8）。
 *
 * 按字段描述渲染设计系统的输入组件；字段错误显示在字段下方并以 live region 播报。
 *
 * @param state 表单状态。
 * @param onChange 字段变化回调。
 * @param modifier 修饰符。
 */
@Composable
public fun MaiForm(
    state: FormState,
    onChange: (FieldPath, JsonElement) -> Unit,
    modifier: Modifier = Modifier,
) {
    var advancedExpanded: Boolean by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        if (state.topErrors.isNotEmpty()) {
            state.topErrors.forEach { message ->
                MaiText(
                    text = message,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Danger,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        val normalFields: List<FormField> = state.fields.filterNot { field -> field.advanced }
        val advancedFields: List<FormField> = state.fields.filter { field -> field.advanced }
        FieldGroups(
            fields = normalFields,
            state = state,
            onChange = onChange,
        )
        if (advancedFields.isNotEmpty()) {
            MaiButton(
                text =
                    stringResource(
                        if (advancedExpanded) R.string.form_advanced_less else R.string.form_advanced_more,
                    ),
                onClick = { advancedExpanded = !advancedExpanded },
                style = MaiButtonStyle.Text,
            )
            if (advancedExpanded) {
                FieldGroups(
                    fields = advancedFields,
                    state = state,
                    onChange = onChange,
                )
            }
        }
    }
}

@Composable
private fun FieldGroups(
    fields: List<FormField>,
    state: FormState,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    groupedBySection(fields).forEach { (section, sectionFields) ->
        if (section == null) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                sectionFields.forEach { field ->
                    FormFieldItem(
                        field = field,
                        state = state,
                        onChange = onChange,
                    )
                }
            }
        } else {
            MaiSection(title = section) {
                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                    sectionFields.forEach { field ->
                        FormFieldItem(
                            field = field,
                            state = state,
                            onChange = onChange,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FormFieldItem(
    field: FormField,
    state: FormState,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val fieldState: FieldState = state.fieldState(field.path) ?: return
    if (!fieldState.visible) {
        return
    }
    val errorText: String? = fieldErrorText(fieldState)
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        when (val control: FormControl = field.control) {
            FormControl.Text -> {
                MaiTextField(
                    value = fieldState.current.textValue(),
                    onValueChange = { text -> onChange(field.path, JsonPrimitive(text)) },
                    label = field.label,
                    enabled = fieldState.editable,
                    errorText = errorText,
                )
            }

            is FormControl.Number -> {
                MaiNumberField(
                    value = fieldState.current.textValue(),
                    onValueChange = { text -> onChange(field.path, JsonPrimitive(text)) },
                    label = field.label,
                    enabled = fieldState.editable,
                    errorText = errorText,
                    allowDecimal = !control.integer,
                )
            }

            FormControl.Password -> {
                PasswordFieldItem(
                    field = field,
                    state = state,
                    fieldState = fieldState,
                    onChange = onChange,
                )
            }

            FormControl.Switch -> {
                MaiSwitch(
                    checked = fieldState.current.textValue() == "true",
                    onCheckedChange = { checked -> onChange(field.path, JsonPrimitive(checked)) },
                    label = field.label,
                    enabled = fieldState.editable,
                )
                ErrorLine(errorText = errorText)
            }

            is FormControl.TextArea -> {
                MaiTextField(
                    value = fieldState.current.textValue(),
                    onValueChange = { text -> onChange(field.path, JsonPrimitive(text)) },
                    label = field.label,
                    enabled = fieldState.editable,
                    errorText = errorText,
                )
            }

            FormControl.Select -> {
                if (field.options.isEmpty()) {
                    MaiTextField(
                        value = fieldState.current.textValue(),
                        onValueChange = { text -> onChange(field.path, JsonPrimitive(text)) },
                        label = field.label,
                        enabled = fieldState.editable,
                        errorText = errorText,
                    )
                } else {
                    MaiSelectField(
                        options = field.options,
                        selectedId = fieldState.current.textValue(),
                        onSelect = { id -> onChange(field.path, JsonPrimitive(id)) },
                        label = field.label,
                        enabled = fieldState.editable,
                        errorText = errorText,
                    )
                }
            }

            FormControl.Slider -> {
                val range: ClosedFloatingPointRange<Double> = field.range ?: DEFAULT_SLIDER_RANGE
                val value: Float =
                    fieldState.current
                        .numberValue(fallback = range.start)
                        .toFloat()
                        .coerceIn(range.start.toFloat(), range.endInclusive.toFloat())
                MaiSlider(
                    value = value,
                    onValueChange = { number -> onChange(field.path, JsonPrimitive(number.toDouble())) },
                    range = range.start.toFloat()..range.endInclusive.toFloat(),
                    steps = field.sliderSteps(),
                    label = field.label,
                    valueText = fieldState.current.numberValue(fallback = range.start).displayText(),
                    enabled = fieldState.editable,
                )
                ErrorLine(errorText = errorText)
            }

            FormControl.DiscreteSlider -> {
                val selectedIndex: Int =
                    field.options
                        .indexOfFirst { option -> option.id == fieldState.current.textValue() }
                        .coerceAtLeast(0)
                val selectedLabel: String =
                    field.options
                        .getOrNull(selectedIndex)
                        ?.label
                        .orEmpty()
                MaiSlider(
                    value = selectedIndex.toFloat(),
                    onValueChange = { index ->
                        field.options.getOrNull(index.roundToInt())?.let { option ->
                            onChange(field.path, JsonPrimitive(option.id))
                        }
                    },
                    range = 0f..(field.options.size - 1).coerceAtLeast(1).toFloat(),
                    steps = (field.options.size - 2).coerceAtLeast(0),
                    label = field.label,
                    valueText = selectedLabel,
                    enabled = fieldState.editable,
                )
                ErrorLine(errorText = errorText)
            }

            FormControl.Tags -> {
                MaiTagsField(
                    values = fieldState.current.stringList(),
                    onValuesChange = { values ->
                        onChange(field.path, JsonArray(values.map { value -> JsonPrimitive(value) }))
                    },
                    label = field.label,
                    enabled = fieldState.editable,
                    errorText = errorText,
                )
            }

            FormControl.CommaList -> {
                MaiTextField(
                    value = fieldState.current.stringList().joinToString(separator = ", "),
                    onValueChange = { text -> onChange(field.path, JsonPrimitive(text)) },
                    label = field.label,
                    enabled = fieldState.editable,
                    errorText = errorText,
                )
            }

            FormControl.RawJson -> {
                MaiTextField(
                    value = state.rawText(field.path),
                    onValueChange = { text -> onChange(field.path, JsonPrimitive(text)) },
                    label = field.label,
                    enabled = fieldState.editable,
                    errorText = errorText,
                )
            }
        }
        field.description?.let { description ->
            MaiText(text = description, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        }
    }
}

@Composable
private fun PasswordFieldItem(
    field: FormField,
    state: FormState,
    fieldState: FieldState,
    onChange: (FieldPath, JsonElement) -> Unit,
) {
    val textState: TextFieldState = remember(field.path) { TextFieldState() }
    var edited: Boolean by remember(field.path) { mutableStateOf(false) }
    LaunchedEffect(field.path) {
        snapshotFlow { textState.text.toString() }.collect { text ->
            if (text.isEmpty()) {
                if (edited) {
                    onChange(field.path, JsonPrimitive(""))
                }
            } else {
                edited = true
                onChange(field.path, JsonPrimitive(text))
            }
        }
    }
    MaiSecretField(
        state = textState,
        label = field.label,
        enabled = fieldState.editable,
        errorText = fieldErrorText(fieldState),
    )
    if (state.isModified(field.path)) {
        MaiText(
            text = stringResource(R.string.form_password_modified),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
    }
}

@Composable
private fun ErrorLine(errorText: String?) {
    if (errorText == null) {
        return
    }
    MaiText(
        text = errorText,
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Danger,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun fieldErrorText(fieldState: FieldState): String? = fieldState.localError?.message() ?: fieldState.serverError

@Composable
private fun FormError.message(): String =
    when (this) {
        FormError.Required -> stringResource(R.string.form_error_required)
        is FormError.BelowMinimum -> stringResource(R.string.form_error_minimum, minimum.displayText())
        is FormError.AboveMaximum -> stringResource(R.string.form_error_maximum, maximum.displayText())
        FormError.NotInteger -> stringResource(R.string.form_error_integer)
        is FormError.InvalidNumber -> stringResource(R.string.form_error_number, text)
        is FormError.NotInOptions -> stringResource(R.string.form_error_options, options.joinToString(separator = "、"))
        is FormError.NotMultiple -> stringResource(R.string.form_error_step, step.displayText())
        FormError.TalkTimeFormat -> stringResource(R.string.form_error_talk_time)
        is FormError.InvalidJson -> stringResource(R.string.form_error_json, reason)
    }

private fun groupedBySection(fields: List<FormField>): List<Pair<String?, List<FormField>>> {
    val groups: MutableList<Pair<String?, MutableList<FormField>>> = mutableListOf()
    fields.forEach { field ->
        val existingIndex: Int = groups.indexOfFirst { group -> group.first == field.section }
        if (existingIndex >= 0) {
            groups[existingIndex].second += field
        } else {
            groups += field.section to mutableListOf(field)
        }
    }
    return groups.map { (section, sectionFields) -> section to sectionFields.toList() }
}

private val DEFAULT_SLIDER_RANGE: ClosedFloatingPointRange<Double> = 0.0..100.0

@MaiPreviews
@Composable
private fun MaiFormPreview() {
    MaiPreviewSurface {
        MaiForm(state = previewFormState(error = false), onChange = { _, _ -> })
    }
}

@MaiPreviews
@Composable
private fun MaiFormErrorPreview() {
    MaiPreviewSurface {
        MaiForm(state = previewFormState(error = true), onChange = { _, _ -> })
    }
}

private fun previewFormState(error: Boolean): FormState {
    val fields: List<FormField> =
        listOf(
            FormField(
                path = FieldPath(listOf("bot", "nickname")),
                label = "机器人昵称",
                control = FormControl.Text,
                required = true,
            ),
            FormField(path = FieldPath(listOf("bot", "api_key")), label = "访问密钥", control = FormControl.Password),
            FormField(path = FieldPath(listOf("bot", "advanced")), label = "高级选项", control = FormControl.Text, advanced = true),
        )
    val baseline: JsonObject =
        JsonObject(
            mapOf(
                "bot" to
                    JsonObject(
                        mapOf(
                            "nickname" to JsonPrimitive("麦麦"),
                            "api_key" to JsonPrimitive("saved"),
                            "advanced" to JsonPrimitive("x"),
                        ),
                    ),
            ),
        )
    val state: FormState = FormState(baseline = baseline, fields = fields)
    return if (error) state.update(FieldPath(listOf("bot", "nickname")), JsonPrimitive("")) else state
}

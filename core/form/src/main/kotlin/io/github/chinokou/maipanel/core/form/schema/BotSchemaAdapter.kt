package io.github.chinokou.maipanel.core.form.schema

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldPresentation
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.contract.config.LabelSource
import io.github.chinokou.maipanel.core.contract.config.fieldKind
import io.github.chinokou.maipanel.core.contract.config.localizedLabel
import io.github.chinokou.maipanel.core.contract.config.widgetHint
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.form.model.DEFAULT_TEXTAREA_ROWS
import io.github.chinokou.maipanel.core.form.model.FieldFormat
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.model.FormControl
import io.github.chinokou.maipanel.core.form.model.FormField
import java.util.Locale

/**
 * 把服务端配置 schema 转成表单字段（docs/ARCHITECTURE.md §11.8 第 2 条）。
 *
 * 服务端的 `fields` 同时列出对象字段与它在 `nested` 中的 schema：`type` 为对象的字段在 `nested`
 * 中有同名项时不生成自身控件，只生成分组；`type` 为数组的字段在 `nested` 存在时生成对象列表控件，
 * 无 `nested` 且元素为字符串时生成标签控件，未标注结构的复杂对象数组退回原始 JSON。
 *
 * 标签按“真实本地化标签 → 覆盖表 → 字段说明 → 字段名”的顺序取值，最后的字段名是占位标签。
 *
 * @param schema 当前层的 schema。
 * @param root 当前层相对表单根的路径。
 * @param language 标签取值优先使用的语言键（如 `zh_CN`）。
 * @param overrides 客户端覆盖表；默认使用 [ConfigOverrides]。
 */
public fun formFieldsOf(
    schema: ConfigSchemaDto,
    root: FieldPath,
    language: String = schemaLanguageKey(),
    overrides: SchemaOverrides = ConfigOverrides,
): List<FormField> {
    if (schema.fields.isEmpty()) {
        return listOf(
            FormField(
                path = root,
                label = schema.uiLabel ?: root.toString(),
                description = schema.classDoc,
                control = FormControl.RawJson,
                section = null,
                advanced = false,
            ),
        )
    }
    return fieldsOf(
        schema = schema,
        root = root,
        language = language,
        section = null,
        overrides = overrides,
    )
}

private fun fieldsOf(
    schema: ConfigSchemaDto,
    root: FieldPath,
    language: String,
    section: String?,
    overrides: SchemaOverrides,
): List<FormField> =
    schema.fields.flatMap { field ->
        if (field.hidden == true) {
            return@flatMap emptyList()
        }
        val path: FieldPath = root.child(field.name)
        val nested: ConfigSchemaDto? = schema.nested[field.name]
        if (field.type == OBJECT_TYPE && nested != null) {
            val sectionLabel: String =
                resolveSectionLabel(
                    field = field,
                    path = path,
                    nested = nested,
                    language = language,
                    overrides = overrides,
                )
            fieldsOf(
                schema = nested,
                root = path,
                language = language,
                section = sectionLabel,
                overrides = overrides,
            )
        } else {
            listOf(
                fieldOf(
                    field = field,
                    path = path,
                    language = language,
                    section = section,
                    advanced = field.advanced == true,
                    nested = nested,
                    overrides = overrides,
                ),
            )
        }
    }

/** 当前界面语言对应的 schema 语言键（如 `zh_CN`）。 */
public fun schemaLanguageKey(): String {
    val locale: Locale = Locale.getDefault()
    return when (locale.language) {
        "zh" -> ZH_CN
        "en" -> EN_US
        else -> locale.toLanguageTag().replace('-', '_')
    }
}

private fun fieldOf(
    field: FieldSchemaDto,
    path: FieldPath,
    language: String,
    section: String?,
    advanced: Boolean,
    nested: ConfigSchemaDto?,
    overrides: SchemaOverrides,
): FormField {
    val options: List<MaiSelectOption> = optionList(field)
    val control: FormControl = overrides.control(path) ?: controlOf(field = field, options = options, nested = nested)
    val resolvedLabel: ResolvedLabel = labelOf(field = field, path = path, language = language, overrides = overrides)
    return FormField(
        path = path,
        label = resolvedLabel.label,
        description = field.description,
        control = control,
        required = field.required,
        readOnly = field.readOnly == true,
        advanced = advanced,
        options = options,
        schemaType = field.type,
        itemsType = field.items?.type,
        range = sliderRange(field = field, control = control),
        minValue = field.minValue,
        maxValue = field.maxValue,
        step = field.step,
        format = if (field.widgetHint() == TALK_TIME_WIDGET) FieldFormat.TalkTime else FieldFormat.Plain,
        section = section,
        presentation =
            FieldPresentation(
                label = resolvedLabel.label,
                labelSource = resolvedLabel.source,
                kind = field.fieldKind(),
                advanced = advanced,
                hidden = field.hidden == true,
            ),
    )
}

/** 控件选择：先看 `x-widget`，不识别的建议与 `custom` 按字段类型退回默认控件。 */
private fun controlOf(
    field: FieldSchemaDto,
    options: List<MaiSelectOption>,
    nested: ConfigSchemaDto?,
): FormControl =
    when (field.widgetHint()) {
        "password" -> {
            FormControl.Password
        }

        "input" -> {
            inputControl(field)
        }

        "number" -> {
            FormControl.Number(integer = field.type == INTEGER_TYPE)
        }

        "switch" -> {
            FormControl.Switch
        }

        "textarea" -> {
            FormControl.TextArea(rows = field.textareaRows ?: DEFAULT_TEXTAREA_ROWS)
        }

        "select" -> {
            // 后端声明 select 却没有选项时退回文本控件，避免出现空下拉。
            if (options.isEmpty()) defaultControl(field = field, options = options, nested = nested) else FormControl.Select
        }

        "slider" -> {
            FormControl.Slider
        }

        "discrete-slider" -> {
            FormControl.DiscreteSlider
        }

        "tags" -> {
            FormControl.Tags
        }

        "comma-list" -> {
            FormControl.CommaList
        }

        "talk-time" -> {
            FormControl.Text
        }

        "custom", null -> {
            defaultControl(field = field, options = options, nested = nested)
        }

        else -> {
            defaultControl(field = field, options = options, nested = nested)
        }
    }

private fun inputControl(field: FieldSchemaDto): FormControl =
    when (field.type) {
        INTEGER_TYPE -> FormControl.Number(integer = true)
        NUMBER_TYPE -> FormControl.Number(integer = false)
        else -> FormControl.Text
    }

private fun defaultControl(
    field: FieldSchemaDto,
    options: List<MaiSelectOption>,
    nested: ConfigSchemaDto?,
): FormControl =
    when {
        field.type == ARRAY_TYPE && nested != null -> FormControl.ObjectList(nested)
        field.type == ARRAY_TYPE && field.items?.type == STRING_TYPE -> FormControl.Tags
        field.type == ARRAY_TYPE -> FormControl.RawJson
        field.type == OBJECT_TYPE -> FormControl.KeyValuePairs
        field.type == BOOLEAN_TYPE -> FormControl.Switch
        field.type == SELECT_TYPE && options.isNotEmpty() -> FormControl.Select
        field.type == INTEGER_TYPE -> FormControl.Number(integer = true)
        field.type == NUMBER_TYPE -> FormControl.Number(integer = false)
        else -> FormControl.Text
    }

private fun sliderRange(
    field: FieldSchemaDto,
    control: FormControl,
): ClosedFloatingPointRange<Double>? =
    when (control) {
        FormControl.Slider -> (field.minValue ?: DEFAULT_SLIDER_MINIMUM)..(field.maxValue ?: DEFAULT_SLIDER_MAXIMUM)
        FormControl.DiscreteSlider -> null
        else -> null
    }

private fun optionList(field: FieldSchemaDto): List<MaiSelectOption> =
    field.options.orEmpty().map { option ->
        MaiSelectOption(
            id = option,
            label = field.optionLabels?.get(option) ?: option,
            description = field.optionDescriptions?.get(option),
        )
    }

private data class ResolvedLabel(
    val label: String,
    val source: LabelSource,
)

/**
 * 标签按“纠正标签 → 真实本地化标签 → 覆盖表 → 字段说明 → 字段名”的顺序取值。
 *
 * 本地化标签等于字段名时视为占位，继续向后取；最终只剩字段名时标记为 [LabelSource.Placeholder]。
 */
private fun labelOf(
    field: FieldSchemaDto,
    path: FieldPath,
    language: String,
    overrides: SchemaOverrides,
): ResolvedLabel {
    overrides.correctedLabel(path = path, language = language)?.let { corrected ->
        return ResolvedLabel(label = corrected, source = LabelSource.Override)
    }
    val labels: Map<String, String> = field.localizedLabel()
    val localized: String? = labels[language] ?: labels[ZH_CN] ?: labels[EN_US] ?: labels[""]
    if (localized != null && localized != field.name) {
        return ResolvedLabel(label = localized, source = LabelSource.Localized)
    }
    overrides.label(path = path, language = language)?.let { override ->
        return ResolvedLabel(label = override, source = LabelSource.Override)
    }
    val docstring: String? = field.description?.trim()?.ifBlank { null }
    if (docstring != null) {
        return ResolvedLabel(label = docstring, source = LabelSource.Docstring)
    }
    return ResolvedLabel(label = localized ?: field.name, source = LabelSource.Placeholder)
}

private fun resolveSectionLabel(
    field: FieldSchemaDto,
    path: FieldPath,
    nested: ConfigSchemaDto,
    language: String,
    overrides: SchemaOverrides,
): String {
    val uiLabel: String? = nested.uiLabel?.ifBlank { null }
    if (uiLabel != null) {
        return uiLabel
    }
    overrides.sectionLabel(path = path, language = language)?.let { override ->
        return override
    }
    val fieldLabel: ResolvedLabel = labelOf(field = field, path = path, language = language, overrides = overrides)
    if (fieldLabel.source != LabelSource.Placeholder) {
        return fieldLabel.label
    }
    val classDoc: String? =
        nested.classDoc
            ?.trim()
            ?.trimEnd('。', '.', '；', ';')
            ?.ifBlank { null }
    if (classDoc != null) {
        return classDoc
    }
    return fieldLabel.label
}

private const val OBJECT_TYPE: String = "object"
private const val ARRAY_TYPE: String = "array"
private const val BOOLEAN_TYPE: String = "boolean"
private const val INTEGER_TYPE: String = "integer"
private const val NUMBER_TYPE: String = "number"
private const val STRING_TYPE: String = "string"
private const val SELECT_TYPE: String = "select"
private const val TALK_TIME_WIDGET: String = "talk-time"
private const val ZH_CN: String = "zh_CN"
private const val EN_US: String = "en_US"
private const val DEFAULT_SLIDER_MINIMUM: Double = 0.0
private const val DEFAULT_SLIDER_MAXIMUM: Double = 100.0

package io.github.chinokou.maipanel.core.form.schema

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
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
 * 中有同名项时不生成自身控件，只生成分组；`type` 为数组的字段即使有 `nested` 也不分组
 * （元素数量可变，单实例分组无法绑定），按原始 JSON 编辑。
 *
 * @param schema 当前层的 schema。
 * @param root 当前层相对表单根的路径。
 * @param language 标签取值优先使用的语言键（如 `zh_CN`）。
 */
public fun formFieldsOf(
    schema: ConfigSchemaDto,
    root: FieldPath,
    language: String = currentLanguageKey(),
): List<FormField> {
    if (schema.fields.isEmpty()) {
        return listOf(
            FormField(
                path = root,
                label = schema.uiLabel ?: root.toString(),
                description = schema.classDoc,
                control = FormControl.RawJson,
                section = null,
                advanced = schema.uiAdvanced,
            ),
        )
    }
    return fieldsOf(
        schema = schema,
        root = root,
        language = language,
        section = null,
        sectionAdvanced = schema.uiAdvanced,
    )
}

private fun fieldsOf(
    schema: ConfigSchemaDto,
    root: FieldPath,
    language: String,
    section: String?,
    sectionAdvanced: Boolean,
): List<FormField> =
    schema.fields.flatMap { field ->
        if (field.hidden == true) {
            return@flatMap emptyList()
        }
        val path: FieldPath = root.child(field.name)
        val nested: ConfigSchemaDto? = schema.nested[field.name]
        if (field.type == OBJECT_TYPE && nested != null) {
            fieldsOf(
                schema = nested,
                root = path,
                language = language,
                section = labelOf(field, language),
                sectionAdvanced = sectionAdvanced || field.advanced == true || nested.uiAdvanced,
            )
        } else {
            listOf(
                fieldOf(
                    field = field,
                    path = path,
                    language = language,
                    section = section,
                    advanced = sectionAdvanced || field.advanced == true,
                ),
            )
        }
    }

private fun fieldOf(
    field: FieldSchemaDto,
    path: FieldPath,
    language: String,
    section: String?,
    advanced: Boolean,
): FormField {
    val options: List<MaiSelectOption> = optionList(field)
    val control: FormControl = controlOf(field = field, options = options)
    return FormField(
        path = path,
        label = labelOf(field, language),
        description = field.description,
        control = control,
        required = field.required,
        readOnly = field.readOnly == true,
        advanced = advanced,
        options = options,
        range = sliderRange(field = field, control = control),
        minValue = field.minValue,
        maxValue = field.maxValue,
        step = field.step,
        format = if (field.widgetHint() == TALK_TIME_WIDGET) FieldFormat.TalkTime else FieldFormat.Plain,
        section = section,
    )
}

/** 控件选择：先看 `x-widget`，不识别的建议与 `custom` 按字段类型退回默认控件。 */
private fun controlOf(
    field: FieldSchemaDto,
    options: List<MaiSelectOption>,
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
            FormControl.Select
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
            defaultControl(field = field, options = options)
        }

        else -> {
            defaultControl(field = field, options = options)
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
): FormControl =
    when (field.type) {
        ARRAY_TYPE, OBJECT_TYPE -> FormControl.RawJson
        BOOLEAN_TYPE -> FormControl.Switch
        SELECT_TYPE -> if (options.isEmpty()) FormControl.Text else FormControl.Select
        INTEGER_TYPE -> FormControl.Number(integer = true)
        NUMBER_TYPE -> FormControl.Number(integer = false)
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

/** 标签按当前语言、`zh_CN`、`en_US`、无语言标记的字符串、字段键的顺序取值。 */
private fun labelOf(
    field: FieldSchemaDto,
    language: String,
): String {
    val labels: Map<String, String> = field.localizedLabel()
    return labels[language]
        ?: labels[ZH_CN]
        ?: labels[EN_US]
        ?: labels[""]
        ?: field.name
}

/** 当前界面语言对应的 schema 语言键。 */
private fun currentLanguageKey(): String {
    val locale: Locale = Locale.getDefault()
    return when (locale.language) {
        "zh" -> ZH_CN
        "en" -> EN_US
        else -> locale.toLanguageTag().replace('-', '_')
    }
}

private const val OBJECT_TYPE: String = "object"
private const val ARRAY_TYPE: String = "array"
private const val BOOLEAN_TYPE: String = "boolean"
private const val INTEGER_TYPE: String = "integer"
private const val NUMBER_TYPE: String = "number"
private const val SELECT_TYPE: String = "select"
private const val TALK_TIME_WIDGET: String = "talk-time"
private const val ZH_CN: String = "zh_CN"
private const val EN_US: String = "en_US"
private const val DEFAULT_SLIDER_MINIMUM: Double = 0.0
private const val DEFAULT_SLIDER_MAXIMUM: Double = 100.0

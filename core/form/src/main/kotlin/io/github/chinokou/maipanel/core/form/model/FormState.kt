package io.github.chinokou.maipanel.core.form.model

import io.github.chinokou.maipanel.core.common.result.FieldError
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.security.SecretSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement

/**
 * 一个由 schema 驱动的表单（docs/ARCHITECTURE.md §11.8）。
 *
 * 值模型是服务端返回的原始 [baseline] 对象；[toSubmission] 从基线出发只替换修改过的路径，
 * 客户端不识别的键原样保留。实例不可变：[update]、[rebase]、[applyServerErrors] 都返回新实例。
 *
 * 密码控件的值不在 [FieldState.current] 中：[update] 把界面输入以 [Secret] 持有，提交时经
 * `SecretSerializer` 编码；未修改时 [toSubmission] 不写该字段（服务端保留原值）。[baseline] 是
 * 服务端返回的原始对象，可能包含密码字段的原值；它只作为合并提交与差异比较的起点，密码控件的
 * [FieldState]、服务端新基线与差异面板都不读取该值。
 */
public class FormState private constructor(
    public val baseline: JsonObject,
    public val fields: List<FormField>,
    private val states: Map<FieldPath, FieldState>,
    private val passwordEdits: Map<FieldPath, PasswordEdit>,
    private val rawTexts: Map<FieldPath, String>,
    private val serverBaselines: Map<FieldPath, JsonElement?>,
    public val topErrors: List<String>,
) {
    private val fieldsByPath: Map<FieldPath, FormField> = fields.associateBy { field -> field.path }

    /** 由基线与字段描述建立表单；本地校验随之执行。 */
    public constructor(
        baseline: JsonObject,
        fields: List<FormField>,
    ) : this(
        baseline = baseline,
        fields = fields,
        states = validatedStates(baseline = baseline, fields = fields, initial = initialStates(baseline, fields)),
        passwordEdits = emptyMap(),
        rawTexts = rawTextsOf(baseline = baseline, fields = fields),
        serverBaselines = emptyMap(),
        topErrors = emptyList(),
    )

    /** 按路径取字段状态；路径不在表单中时为 null。 */
    public fun fieldState(path: FieldPath): FieldState? = states[path]

    /** 按路径取当前值；密码控件为 null。 */
    public fun currentValue(path: FieldPath): JsonElement? = states[path]?.current

    /** 原始 JSON 控件当前展示的文本。 */
    public fun rawText(path: FieldPath): String = rawTexts[path].orEmpty()

    /** 字段相对基线是否修改；密码控件按是否收到输入判断。 */
    public fun isModified(path: FieldPath): Boolean = passwordEdits.containsKey(path) || states[path]?.modified == true

    /**
     * 是否有本地校验错误。
     *
     * [includeAdvanced] 为 false 时忽略高级字段的错误：高级设置关闭时这些字段不在页面上，
     * 隐藏字段的错误不应阻塞保存。
     */
    public fun hasLocalErrors(includeAdvanced: Boolean = true): Boolean =
        states.entries.any { (path, state) ->
            state.localError != null && (includeAdvanced || fieldsByPath[path]?.advanced != true)
        }

    /** 修改一个字段；未知路径按编程错误抛出。 */
    public fun update(
        path: FieldPath,
        value: JsonElement,
    ): FormState {
        val field: FormField =
            fieldsByPath[path]
                ?: throw IllegalArgumentException("表单中没有这个字段路径：$path")
        if (field.control == FormControl.Password) {
            val nextStates: Map<FieldPath, FieldState> =
                states + (path to (states.getValue(path).copy(serverError = null, localError = null)))
            val text: String = value.textValue()
            val edit: PasswordEdit = if (text.isEmpty()) PasswordEdit.Cleared else PasswordEdit.Changed(Secret.of(text))
            return copy(passwordEdits = passwordEdits + (path to edit), states = nextStates)
        }
        return applyValue(field = field, value = value, nextStates = states, nextRawTexts = rawTexts)
    }

    /**
     * 把服务端 422 的字段错误定位到字段；定位不到的放进 [topErrors]。
     *
     * [sectionRoot] 是提交体所在的分区根键：服务端错误位置相对请求体，而表单路径从分区根开始，
     * 因此先补上根键再匹配。补根键后仍匹配不到的条目在 [topErrors] 中带上分区名，明确标注无法定位。
     */
    public fun applyServerErrors(
        errors: List<FieldError>,
        sectionRoot: String? = null,
    ): FormState {
        var nextStates: Map<FieldPath, FieldState> = states
        val unmatched: MutableList<String> = mutableListOf()
        errors.forEach { error ->
            val segments: List<String> =
                error.location
                    .dropWhile { segment -> segment == BODY_SEGMENT }
                    .let { location ->
                        if (sectionRoot != null && location.firstOrNull() != sectionRoot) {
                            listOf(sectionRoot) + location
                        } else {
                            location
                        }
                    }
            val path: FieldPath? = segments.takeIf { it.isNotEmpty() }?.let { FieldPath(it) }
            val field: FormField? = path?.let { fieldsByPath[it] }
            if (field == null) {
                unmatched += if (sectionRoot == null) error.message else "$sectionRoot：${error.message}"
            } else {
                nextStates = nextStates + (path to nextStates.getValue(path).copy(serverError = error.message))
            }
        }
        return copy(states = nextStates, topErrors = topErrors + unmatched)
    }

    /** 修改过的字段路径，按字段定义顺序。 */
    public fun modifiedPaths(): List<FieldPath> = fields.map { field -> field.path }.filter(::isModified)

    /** 提交用的对象：从基线出发只替换修改过的路径。 */
    public fun toSubmission(): JsonObject {
        var submission: JsonObject = baseline
        modifiedPaths().forEach { path ->
            val passwordValue: JsonElement? = passwordEdits[path]?.toJsonElement()
            val value: JsonElement? = passwordValue ?: states[path]?.current
            if (value != null) {
                submission = writeValue(objectValue = submission, segments = path.segments, value = value)
            }
        }
        return submission
    }

    /**
     * 用重新读取的基线更新表单（docs/ARCHITECTURE.md §11.8 第 4 条）。
     *
     * 未修改字段的当前值与基线都取新值；已修改字段保留当前值，新基线放进 [FieldDiff.server]。
     */
    public fun rebase(newBaseline: JsonObject): FormState {
        var nextStates: Map<FieldPath, FieldState> = states
        var nextRawTexts: Map<FieldPath, String> = rawTexts
        var nextServerBaselines: Map<FieldPath, JsonElement?> = serverBaselines
        fields.forEach { field ->
            val path: FieldPath = field.path
            if (field.control == FormControl.Password) {
                return@forEach
            }
            val newValue: JsonElement? = valueAt(newBaseline, path.segments)
            if (isModified(path)) {
                nextServerBaselines = nextServerBaselines + (path to newValue)
                return@forEach
            }
            nextStates = nextStates + (path to nextStates.getValue(path).copy(current = newValue, baseline = newValue))
            if (field.control == FormControl.RawJson) {
                nextRawTexts = nextRawTexts + (path to (newValue?.toString() ?: ""))
            }
        }
        return copy(
            baseline = newBaseline,
            states = validatedStates(baseline = newBaseline, fields = fields, initial = nextStates),
            rawTexts = nextRawTexts,
            serverBaselines = nextServerBaselines,
        )
    }

    /** 差异面板的内容：每个修改过的字段一项。 */
    public fun diffEntries(): List<FieldDiff> =
        fields
            .filter { field -> isModified(field.path) }
            .map { field ->
                val state: FieldState = states.getValue(field.path)
                FieldDiff(
                    path = field.path,
                    label = field.label,
                    baseline = state.baseline,
                    current = if (field.control == FormControl.Password) null else state.current,
                    server = serverBaselines[field.path],
                    secret = field.control == FormControl.Password,
                )
            }

    /**
     * 用草稿的值恢复字段（docs/ARCHITECTURE.md §11.6 第 7 条）。
     *
     * 草稿里不认识的路径跳过；密码字段的值不恢复（草稿不保存密码）。
     */
    public fun restoreDraft(values: Map<String, JsonElement>): FormState {
        var nextStates: Map<FieldPath, FieldState> = states
        var nextRawTexts: Map<FieldPath, String> = rawTexts
        values.forEach { (key, element) ->
            val path: FieldPath =
                try {
                    FieldPath.parse(key)
                } catch (_: IllegalArgumentException) {
                    return@forEach
                }
            val field: FormField = fieldsByPath[path] ?: return@forEach
            if (field.control == FormControl.Password) {
                return@forEach
            }
            nextStates = nextStates + (path to nextStates.getValue(path).copy(current = element, serverError = null))
            if (field.control == FormControl.RawJson) {
                nextRawTexts = nextRawTexts + (path to element.toString())
            }
        }
        return copy(
            states = validatedStates(baseline = baseline, fields = fields, initial = nextStates),
            rawTexts = nextRawTexts,
        )
    }

    private fun applyValue(
        field: FormField,
        value: JsonElement,
        nextStates: Map<FieldPath, FieldState>,
        nextRawTexts: Map<FieldPath, String>,
    ): FormState {
        val path: FieldPath = field.path
        val current: FieldState = nextStates.getValue(path)
        return when (field.control) {
            FormControl.RawJson -> {
                val text: String = value.textValue()
                val parsed: JsonElement? =
                    try {
                        ContractJson.parseToJsonElement(text)
                    } catch (error: SerializationException) {
                        val reason: String = jsonReason(error)
                        return copy(
                            states =
                                nextStates +
                                    (
                                        path to
                                            current.copy(
                                                localError =
                                                    FormError.InvalidJson(
                                                        reason = reason,
                                                        offset = jsonErrorOffset(text, error.message),
                                                    ),
                                                serverError = null,
                                            )
                                    ),
                            rawTexts = nextRawTexts + (path to text),
                        )
                    }
                copy(
                    states = nextStates + (path to current.copy(current = parsed, localError = null, serverError = null)),
                    rawTexts = nextRawTexts + (path to text),
                ).validated()
            }

            is FormControl.Number -> {
                val text: String = value.textValue().trim()
                val normalized: JsonElement? =
                    if (text.isEmpty()) {
                        null
                    } else if (field.control.integer) {
                        text.toIntOrNull()?.let { number -> JsonPrimitive(number) }
                    } else {
                        text.toDoubleOrNull()?.let { number -> JsonPrimitive(number) }
                    }
                val error: FormError? = if (text.isNotEmpty() && normalized == null) FormError.InvalidNumber(text) else null
                copy(
                    states =
                        nextStates + (
                            path to current.copy(current = normalized, localError = error, serverError = null)
                        ),
                ).let { state -> if (error == null) state.validated() else state }
            }

            FormControl.Switch -> {
                val normalized: JsonElement = JsonPrimitive(value.booleanValue())
                copy(
                    states = nextStates + (path to current.copy(current = normalized, localError = null, serverError = null)),
                ).validated()
            }

            FormControl.CommaList -> {
                // 提交形状由 schema 类型决定：`str` 字段提交逗号分隔的字符串，数组字段提交字符串数组。
                val normalized: JsonElement =
                    if (field.schemaType == STRING_SCHEMA_TYPE) {
                        JsonPrimitive(value.textValue().trim())
                    } else {
                        JsonArray(commaListOf(value.textValue()).map { item -> JsonPrimitive(item) })
                    }
                copy(
                    states = nextStates + (path to current.copy(current = normalized, localError = null, serverError = null)),
                ).validated()
            }

            FormControl.Select,
            FormControl.DiscreteSlider,
            -> {
                // 选项的值类型同样由 schema 类型决定：布尔枚举提交布尔值，数字枚举提交数字。
                val normalized: JsonElement = typedOptionValue(field = field, text = value.textValue())
                copy(
                    states = nextStates + (path to current.copy(current = normalized, localError = null, serverError = null)),
                ).validated()
            }

            FormControl.Tags -> {
                val normalized: JsonElement = JsonArray(value.stringList().map { item -> JsonPrimitive(item) })
                copy(
                    states = nextStates + (path to current.copy(current = normalized, localError = null, serverError = null)),
                ).validated()
            }

            else -> {
                copy(
                    states = nextStates + (path to current.copy(current = value, localError = null, serverError = null)),
                ).validated()
            }
        }
    }

    private fun validated(): FormState = copy(states = validatedStates(baseline = baseline, fields = fields, initial = states))

    private fun copy(
        baseline: JsonObject = this.baseline,
        states: Map<FieldPath, FieldState> = this.states,
        passwordEdits: Map<FieldPath, PasswordEdit> = this.passwordEdits,
        rawTexts: Map<FieldPath, String> = this.rawTexts,
        serverBaselines: Map<FieldPath, JsonElement?> = this.serverBaselines,
        topErrors: List<String> = this.topErrors,
    ): FormState = FormState(baseline, fields, states, passwordEdits, rawTexts, serverBaselines, topErrors)

    private companion object {
        private const val BODY_SEGMENT: String = "body"
    }
}

private fun initialStates(
    baseline: JsonObject,
    fields: List<FormField>,
): Map<FieldPath, FieldState> =
    fields.associate { field ->
        field.path to
            if (field.control == FormControl.Password) {
                FieldState(editable = !field.readOnly)
            } else {
                val value: JsonElement? = valueAt(baseline, field.path.segments)
                FieldState(current = value, baseline = value, editable = !field.readOnly)
            }
    }

private fun rawTextsOf(
    baseline: JsonObject,
    fields: List<FormField>,
): Map<FieldPath, String> =
    fields
        .filter { field -> field.control == FormControl.RawJson }
        .associate { field -> field.path to (valueAt(baseline, field.path.segments)?.toString() ?: "") }

private fun validatedStates(
    baseline: JsonObject,
    fields: List<FormField>,
    initial: Map<FieldPath, FieldState>,
): Map<FieldPath, FieldState> =
    fields.associate { field ->
        val state: FieldState = initial.getValue(field.path)
        field.path to state.copy(localError = validate(field = field, state = state))
    }

private fun validate(
    field: FormField,
    state: FieldState,
): FormError? {
    if (field.control == FormControl.Password) {
        return null
    }
    val value: JsonElement? = state.current
    if (isBlank(value)) {
        return if (field.required) FormError.Required else null
    }
    if (value is JsonNull) {
        return if (field.required) FormError.Required else null
    }
    val primitive: JsonPrimitive? = value as? JsonPrimitive
    val text: String = primitive?.content.orEmpty()
    when (field.format) {
        FieldFormat.TalkTime -> {
            if (!TALK_TIME_PATTERN.matches(text)) {
                return FormError.TalkTimeFormat
            }
        }

        FieldFormat.Plain -> {}
    }
    val number: Double? = primitive?.doubleOrNull
    if (field.control is FormControl.Number && field.control.integer && number != null && number % 1.0 != 0.0) {
        return FormError.NotInteger
    }
    if (number != null) {
        field.minValue?.let { minimum -> if (number < minimum) return FormError.BelowMinimum(minimum) }
        field.maxValue?.let { maximum -> if (number > maximum) return FormError.AboveMaximum(maximum) }
        field.step?.let { step ->
            if (step > 0.0) {
                val ratio: Double = number / step
                if (kotlin.math.abs(ratio - kotlin.math.round(ratio)) > 1e-9) {
                    return FormError.NotMultiple(step)
                }
            }
        }
    }
    if (field.control == FormControl.Select && field.options.isNotEmpty()) {
        val allowed: List<String> = field.options.map { option -> option.id }
        if (text !in allowed) {
            return FormError.NotInOptions(allowed)
        }
    }
    return null
}

private fun isBlank(value: JsonElement?): Boolean =
    when (value) {
        null -> true
        is JsonNull -> true
        is JsonPrimitive -> value.isString && value.content.isEmpty()
        is JsonArray -> value.isEmpty()
        is JsonObject -> value.isEmpty()
    }

private const val TALK_TIME_PATTERN_TEXT: String = """^(\*|\d{2}:\d{2}-\d{2}:\d{2})?${'$'}"""

private val TALK_TIME_PATTERN: Regex = Regex(TALK_TIME_PATTERN_TEXT)

private fun commaListOf(text: String): List<String> = text.split(',').map { item -> item.trim() }.filter { item -> item.isNotEmpty() }

/** 选择类控件的取值按 schema 类型转换：布尔枚举、整数枚举与数字枚举提交对应的 JSON 类型。 */
private fun typedOptionValue(
    field: FormField,
    text: String,
): JsonElement =
    when (field.schemaType) {
        BOOLEAN_SCHEMA_TYPE -> JsonPrimitive(text.trim().lowercase() == "true")
        INTEGER_SCHEMA_TYPE -> text.trim().toIntOrNull()?.let { number -> JsonPrimitive(number) } ?: JsonPrimitive(text)
        NUMBER_SCHEMA_TYPE -> text.trim().toDoubleOrNull()?.let { number -> JsonPrimitive(number) } ?: JsonPrimitive(text)
        else -> JsonPrimitive(text)
    }

private const val STRING_SCHEMA_TYPE: String = "string"
private const val BOOLEAN_SCHEMA_TYPE: String = "boolean"
private const val INTEGER_SCHEMA_TYPE: String = "integer"
private const val NUMBER_SCHEMA_TYPE: String = "number"

/** 保留位置信息，去掉 kotlinx.serialization 消息末尾附带的原文。 */
private fun jsonReason(error: SerializationException): String =
    error.message
        .orEmpty()
        .substringBefore("JSON input:")
        .trim()
        .ifEmpty { "JSON 格式错误" }

/**
 * 从解析失败的消息推出字符下标，供代码编辑器标出位置。
 *
 * 消息里没有位置信息或推算结果越界时返回 -1。
 */
internal fun jsonErrorOffset(
    text: String,
    message: String?,
): Int {
    val raw: String = message.orEmpty()
    OFFSET_PATTERN.find(raw)?.let { match ->
        val offset: Int = match.groupValues[1].toIntOrNull() ?: return@let
        return offset.coerceIn(0, maxOf(text.length - 1, 0))
    }
    LINE_COLUMN_PATTERN.find(raw)?.let { match ->
        val line: Int = match.groupValues[1].toIntOrNull() ?: return@let
        val column: Int = match.groupValues[2].toIntOrNull() ?: return@let
        var index: Int = 0
        var remaining: Int = line - 1
        while (remaining > 0 && index < text.length) {
            if (text[index] == '\n') {
                remaining -= 1
            }
            index += 1
        }
        return (index + (column - 1).coerceAtLeast(0)).coerceIn(0, maxOf(text.length - 1, 0))
    }
    return -1
}

private val OFFSET_PATTERN: Regex = Regex("""offset (\d+)""")

private val LINE_COLUMN_PATTERN: Regex = Regex("""line (\d+), column (\d+)""")

/** 按路径取嵌套值；路径不存在时为 null。 */
internal fun valueAt(
    baseline: JsonObject,
    segments: List<String>,
): JsonElement? {
    var current: JsonElement = baseline
    segments.forEach { segment ->
        val objectValue: JsonObject = current as? JsonObject ?: return null
        current = objectValue[segment] ?: return null
    }
    return current
}

/** 把值写进对象副本的路径位置；中间层缺失时建立空对象。 */
internal fun writeValue(
    objectValue: JsonObject,
    segments: List<String>,
    value: JsonElement,
): JsonObject {
    val head: String = segments.first()
    if (segments.size == 1) {
        return JsonObject(objectValue + (head to value))
    }
    val child: JsonObject = objectValue[head] as? JsonObject ?: JsonObject(emptyMap())
    return JsonObject(objectValue + (head to writeValue(objectValue = child, segments = segments.drop(1), value = value)))
}

/** 密码控件的输入：修改后的值以 [Secret] 持有，空输入表示清空。 */
private sealed interface PasswordEdit {
    /** 已输入的新值。 */
    data class Changed(
        val secret: Secret,
    ) : PasswordEdit

    /** 清空该字段。 */
    data object Cleared : PasswordEdit
}

/** 提交时把密码输入编码成 JSON 字符串；原值只在编码这一刻出现，不进入表单状态。 */
private fun PasswordEdit.toJsonElement(): JsonElement =
    when (this) {
        is PasswordEdit.Changed -> ContractJson.encodeToJsonElement(SecretSerializer, secret)
        PasswordEdit.Cleared -> JsonPrimitive("")
    }

package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedBar
import io.github.chinokou.maipanel.core.designsystem.component.MaiSegmentedOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.rememberMaiPulseAlpha
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.maiFieldOutline
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.R
import io.github.chinokou.maipanel.core.form.model.jsonErrorOffset
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeEditor
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val MODE_PAIRS: String = "pairs"
private const val MODE_JSON: String = "json"

private val PRETTY_JSON: Json =
    Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

/** JSON 对象解析结果。 */
internal sealed interface JsonObjectParseResult {
    /** 解析得到合法 JSON 对象。 */
    data class Valid(
        val value: JsonObject,
    ) : JsonObjectParseResult

    /** 语法错误，附带原因与字符偏移。 */
    data class SyntaxError(
        val reason: String,
        val offset: Int,
    ) : JsonObjectParseResult

    /** 合法 JSON，但顶层不是对象。 */
    data object NotObject : JsonObjectParseResult
}

/**
 * 双模对象参数编辑器：支持「键值」逐行编辑与「JSON」纯源码编辑实时切换。
 *
 * 当对象包含布尔、数字、数组或嵌套对象时默认打开 JSON 模式，且在键值模式下保留非字符串值的原始
 * 类型不被覆盖；JSON 模式采用下沉屏幕材质包裹语法高亮编辑器，语法非法时标红边框并定位错误字符。
 *
 * @param value 当前对象值。
 * @param onChange 对象值变更回调。
 * @param modifier 修饰符。
 * @param editable 是否允许编辑。
 * @param errorText 外部表单校验或服务端错误文案。
 * @param errorPulse 是否启用错误边框脉冲提示。
 * @param onRawValidityChange JSON 源码解析是否合法的回调。
 * @param stateKey 本地模式与草稿隔离键。
 */
@Composable
public fun MaiKeyValueJsonEditor(
    value: JsonObject,
    onChange: (JsonObject) -> Unit,
    modifier: Modifier = Modifier,
    editable: Boolean = true,
    errorText: String? = null,
    errorPulse: Boolean = false,
    onRawValidityChange: ((Boolean) -> Unit)? = null,
    stateKey: String = "key_value_json",
) {
    val initialMode: String = remember(stateKey) { if (containsComplexJsonValues(value)) MODE_JSON else MODE_PAIRS }
    var mode: String by rememberSaveable(stateKey) { mutableStateOf(initialMode) }
    var jsonErrorText: String? by remember(stateKey) { mutableStateOf(null) }
    var jsonErrorOffset: Int? by remember(stateKey) { mutableStateOf(null) }
    val rawTextState: TextFieldState = remember(stateKey) { TextFieldState(formatPrettyJsonObject(value)) }
    var lastEmittedJson: JsonObject by remember(stateKey) { mutableStateOf(value) }
    val latestOnChange: (JsonObject) -> Unit by rememberUpdatedState(onChange)
    val latestOnRawValidityChange: ((Boolean) -> Unit)? by rememberUpdatedState(onRawValidityChange)

    val notObjectMessage: String = stringResource(R.string.form_key_value_json_object_required)
    val invalidJsonTemplate: String = stringResource(R.string.form_error_json, "%s")

    // 外部值变化（如刷新、重置、键值模式写入）同步到 JSON 文本缓冲。
    LaunchedEffect(value) {
        if (value != lastEmittedJson) {
            lastEmittedJson = value
            val formatted: String = formatPrettyJsonObject(value)
            if (rawTextState.text.toString() != formatted) {
                rawTextState.setTextAndPlaceCursorAtEnd(formatted)
            }
            jsonErrorText = null
            jsonErrorOffset = null
            latestOnRawValidityChange?.invoke(true)
        }
    }

    LaunchedEffect(mode, rawTextState) {
        if (mode != MODE_JSON) {
            jsonErrorText = null
            jsonErrorOffset = null
            latestOnRawValidityChange?.invoke(true)
            return@LaunchedEffect
        }
        snapshotFlow { rawTextState.text.toString() }.collect { text ->
            when (val parsed: JsonObjectParseResult = parseJsonObjectStrict(text)) {
                is JsonObjectParseResult.Valid -> {
                    jsonErrorText = null
                    jsonErrorOffset = null
                    latestOnRawValidityChange?.invoke(true)
                    if (parsed.value != lastEmittedJson) {
                        lastEmittedJson = parsed.value
                        latestOnChange(parsed.value)
                    }
                }

                JsonObjectParseResult.NotObject -> {
                    jsonErrorText = notObjectMessage
                    jsonErrorOffset = 0
                    latestOnRawValidityChange?.invoke(false)
                }

                is JsonObjectParseResult.SyntaxError -> {
                    jsonErrorText = invalidJsonTemplate.replace("%s", parsed.reason)
                    jsonErrorOffset = parsed.offset.takeIf { it >= 0 }
                    latestOnRawValidityChange?.invoke(false)
                }
            }
        }
    }

    val pairsLabel: String = stringResource(R.string.form_key_value_mode_pairs)
    val jsonLabel: String = stringResource(R.string.form_key_value_mode_json)
    val modeOptions: List<MaiSegmentedOption> =
        remember(pairsLabel, jsonLabel) {
            listOf(
                MaiSegmentedOption(id = MODE_PAIRS, label = pairsLabel),
                MaiSegmentedOption(id = MODE_JSON, label = jsonLabel),
            )
        }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiSegmentedBar(
                options = modeOptions,
                selectedId = mode,
                onSelect = { nextMode ->
                    if (nextMode == MODE_JSON && mode != MODE_JSON) {
                        val formatted: String = formatPrettyJsonObject(value)
                        if (rawTextState.text.toString() != formatted) {
                            rawTextState.setTextAndPlaceCursorAtEnd(formatted)
                        }
                        jsonErrorText = null
                        jsonErrorOffset = null
                        mode = MODE_JSON
                    } else if (nextMode == MODE_PAIRS && mode != MODE_PAIRS) {
                        // 有语法错误时切回键值模式以当前已生效的合法对象继续编辑并清除错误态。
                        jsonErrorText = null
                        jsonErrorOffset = null
                        latestOnRawValidityChange?.invoke(true)
                        mode = MODE_PAIRS
                    }
                },
                compact = true,
                modifier = Modifier.weight(1f),
            )
            if (mode == MODE_JSON && editable) {
                MaiButton(
                    text = stringResource(R.string.form_key_value_format_json),
                    onClick = {
                        val parsed: JsonObjectParseResult = parseJsonObjectStrict(rawTextState.text.toString())
                        if (parsed is JsonObjectParseResult.Valid) {
                            rawTextState.setTextAndPlaceCursorAtEnd(formatPrettyJsonObject(parsed.value))
                            jsonErrorText = null
                            jsonErrorOffset = null
                        }
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    enabled = jsonErrorText == null,
                )
            }
        }

        if (mode == MODE_JSON) {
            val activeError: String? = jsonErrorText ?: errorText
            val isError: Boolean = !activeError.isNullOrBlank()
            val reduceMotion: Boolean = rememberReduceMotionEnabled()
            val pulseAlpha: Float = rememberMaiPulseAlpha(active = (errorPulse || isError) && !reduceMotion)
            val outlineModifier: Modifier =
                when {
                    errorPulse && isError -> {
                        Modifier.border(
                            width = 2.dp,
                            color = MaiColor.danger.copy(alpha = pulseAlpha),
                            shape = MaiShape.field,
                        )
                    }

                    isError -> {
                        Modifier.maiFieldOutline(MaiColor.danger)
                    }

                    else -> {
                        Modifier
                    }
                }
            MaiSurface(
                kind = MaiSurfaceKind.Screen,
                shape = MaiShape.field,
                modifier = Modifier.fillMaxWidth().then(outlineModifier),
                contentPadding = PaddingValues(MaiSpacing.field),
            ) {
                MaiCodeEditor(
                    state = rawTextState,
                    language = CodeLanguage.Json,
                    readOnly = !editable,
                    errorOffset = jsonErrorOffset,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp),
                )
            }
            if (isError) {
                MaiText(
                    text = activeError.orEmpty(),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.DangerText,
                    modifier =
                        Modifier
                            .padding(start = MaiSpacing.inline)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        } else {
            KeyValuePairsListBody(
                value = value,
                editable = editable,
                stateKey = stateKey,
                onChange = { updated ->
                    lastEmittedJson = updated
                    onChange(updated)
                },
            )
            if (!errorText.isNullOrBlank()) {
                MaiText(
                    text = errorText,
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.DangerText,
                    modifier =
                        Modifier
                            .padding(start = MaiSpacing.inline)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

@Composable
private fun KeyValuePairsListBody(
    value: JsonObject,
    editable: Boolean,
    stateKey: String,
    onChange: (JsonObject) -> Unit,
) {
    var revision: Int by remember(stateKey) { mutableIntStateOf(0) }
    val rows: MutableList<Pair<String, JsonElement>> =
        remember(stateKey, value, revision) {
            value.entries.map { (key, element) -> key to element }.toMutableList()
        }

    fun emit() {
        revision += 1
        onChange(JsonObject(rows.associate { (key, element) -> key to element }))
    }

    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        if (rows.isEmpty()) {
            MaiRecessedCard {
                MaiText(
                    text = stringResource(R.string.form_key_value_empty),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        } else {
            rows.forEachIndexed { index, (key, element) ->
                val isStringValue: Boolean = element is JsonPrimitive && element.isString
                MaiRecessedCard(
                    contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            MaiTextField(
                                value = key,
                                onValueChange = { nextKey ->
                                    rows[index] = nextKey to rows[index].second
                                    emit()
                                },
                                label = stringResource(R.string.form_key_value_key),
                                labelPlacement = MaiFieldLabelPlacement.Above,
                                enabled = editable,
                                modifier = Modifier.weight(1f),
                            )
                            if (editable) {
                                MaiCompactActionButton(
                                    icon = MaiIcons.Action.delete,
                                    contentDescription = stringResource(R.string.form_key_value_remove),
                                    tint = MaiColor.dangerText,
                                    onClick = {
                                        rows.removeAt(index)
                                        emit()
                                    },
                                )
                            }
                        }
                        if (isStringValue) {
                            MaiTextField(
                                value = element.content,
                                onValueChange = { nextVal ->
                                    rows[index] = rows[index].first to JsonPrimitive(nextVal)
                                    emit()
                                },
                                label = stringResource(R.string.form_key_value_value),
                                labelPlacement = MaiFieldLabelPlacement.Above,
                                enabled = editable,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                MaiText(
                                    text = element.toString(),
                                    role = MaiTextRole.Code,
                                    tone = MaiTextTone.Content,
                                )
                                MaiText(
                                    text = stringResource(R.string.form_key_value_non_string_hint),
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (editable) {
            MaiButton(
                text = stringResource(R.string.form_key_value_add),
                onClick = {
                    rows += "" to JsonPrimitive("")
                    emit()
                },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
            )
        }
    }
}

/** 将 JSON 对象格式化为带缩进的多行 JSON 文本；空对象返回 `{}`。 */
internal fun formatPrettyJsonObject(obj: JsonObject): String =
    if (obj.isEmpty()) {
        "{}"
    } else {
        PRETTY_JSON.encodeToString(JsonObject.serializer(), obj)
    }

/** 判断 JSON 对象是否包含数字、布尔、数组、空值或嵌套对象等非字符串值。 */
internal fun containsComplexJsonValues(obj: JsonObject): Boolean =
    obj.values.any { element -> element !is JsonPrimitive || !element.isString }

/** 严格解析 JSON 对象文本；全空白视作空对象，语法错误与非对象类型返回明确错误。 */
internal fun parseJsonObjectStrict(text: String): JsonObjectParseResult {
    if (text.isBlank()) {
        return JsonObjectParseResult.Valid(JsonObject(emptyMap()))
    }
    val parsed: JsonElement =
        try {
            ContractJson.parseToJsonElement(text)
        } catch (error: SerializationException) {
            val reason: String =
                error.message
                    .orEmpty()
                    .substringBefore("JSON input:")
                    .trim()
                    .ifEmpty { "JSON 格式错误" }
            return JsonObjectParseResult.SyntaxError(
                reason = reason,
                offset = jsonErrorOffset(text, error.message),
            )
        }
    val obj: JsonObject = parsed as? JsonObject ?: return JsonObjectParseResult.NotObject
    return JsonObjectParseResult.Valid(obj)
}

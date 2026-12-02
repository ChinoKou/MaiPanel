package io.github.chinokou.maipanel.core.form.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineIconButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.chunkSummaryGridRows
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.form.R
import io.github.chinokou.maipanel.core.form.model.FormFieldView
import io.github.chinokou.maipanel.core.form.model.stringList
import io.github.chinokou.maipanel.core.ui.editor.CodeLanguage
import io.github.chinokou.maipanel.core.ui.editor.MaiCodeEditor
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * 双列字符串列表编辑器（docs/ARCHITECTURE.md §11.8）。
 *
 * 采用可折叠外框承载摘要与双列列表，展开发现条目网格、轻巧移除操作与添加栏，可选切换
 * JSON 代码编辑；既可直接挂载给专用设置项，也作为表单内 `FormControl.Tags` 的默认呈现场。
 *
 * @param view 表单字段视图。
 * @param errorText 字段级校验或服务端错误提示。
 * @param onChange 值更新回调。
 * @param modifier 修饰符。
 * @param focusEnhanced 是否处于定位或异常聚焦高亮。
 * @param allowRawMode 是否在展开内容中提供原始 JSON 数组代码切换。
 * @param defaultExpanded 初始是否处于展开状态。
 */
@Composable
public fun MaiStringListEditor(
    view: FormFieldView,
    errorText: String?,
    onChange: (JsonElement) -> Unit,
    modifier: Modifier = Modifier,
    focusEnhanced: Boolean = LocalFormFieldFocusEnhanced.current,
    allowRawMode: Boolean = true,
    defaultExpanded: Boolean = false,
) {
    val field = view.field
    val items: List<String> = view.state.current.stringList()
    val description: String? = distinctDescription(field)
    val editable: Boolean = view.state.editable

    var expanded: Boolean by remember(field.path) { mutableStateOf(defaultExpanded) }
    var isRawMode: Boolean by remember(field.path) { mutableStateOf(false) }
    var rawError: String? by remember(field.path) { mutableStateOf(null) }
    val invalidArrayMessage: String = stringResource(R.string.form_tags_raw_invalid_array)
    val rawTextState: TextFieldState =
        remember(field.path) {
            val initialRaw: String =
                view.state.current
                    ?.takeUnless { element -> element is JsonNull }
                    ?.toString()
                    ?.ifBlank { "[]" }
                    ?: "[]"
            TextFieldState(initialRaw)
        }

    fun emitList(updated: List<String>) {
        onChange(JsonArray(updated.map { value -> JsonPrimitive(value) }))
    }

    MaiExpandableField(
        title = field.label,
        subtitle = description,
        infoDetails = listOfNotNull(description),
        expanded = expanded,
        onToggleExpanded = { expanded = !expanded },
        enabled = true,
        modified = view.modified,
        advanced = field.advanced,
        focusEnhanced = focusEnhanced,
        errorText = errorText,
        modifier = modifier,
        contentSpacing = MaiSpacing.inline,
        trailingSummary = {
            MaiText(
                text =
                    if (items.isEmpty()) {
                        stringResource(R.string.form_field_not_set)
                    } else {
                        stringResource(R.string.form_object_count, items.size)
                    },
                role = MaiTextRole.Caption,
                tone = if (items.isEmpty()) MaiTextTone.Secondary else MaiTextTone.AccentText,
            )
        },
    ) {
        if (allowRawMode && editable) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                MaiButton(
                    text =
                        stringResource(
                            if (isRawMode) R.string.form_string_list_mode_list else R.string.form_string_list_mode_raw,
                        ),
                    onClick = {
                        if (!isRawMode) {
                            rawTextState.setTextAndPlaceCursorAtEnd(formatStringListJson(items))
                            rawError = null
                            isRawMode = true
                        } else {
                            val parsed: List<String>? = parseStringArrayJson(rawTextState.text.toString())
                            if (parsed == null) {
                                rawError = invalidArrayMessage
                            } else {
                                emitList(parsed)
                                rawError = null
                                isRawMode = false
                            }
                        }
                    },
                    style = MaiButtonStyle.Text,
                    size = MaiButtonSize.Small,
                )
            }
        }

        if (isRawMode && allowRawMode) {
            MaiCodeEditor(
                state = rawTextState,
                language = CodeLanguage.Json,
                readOnly = !editable,
                modifier = Modifier.fillMaxWidth().heightIn(min = RAW_EDITOR_MIN_HEIGHT, max = RAW_EDITOR_MAX_HEIGHT),
            )
            rawError?.let { message ->
                MaiText(text = message, role = MaiTextRole.Caption, tone = MaiTextTone.DangerText)
            }
            if (editable) {
                MaiButton(
                    text = stringResource(R.string.form_string_list_apply_raw),
                    onClick = {
                        val parsed: List<String>? = parseStringArrayJson(rawTextState.text.toString())
                        if (parsed == null) {
                            rawError = invalidArrayMessage
                        } else {
                            rawError = null
                            emitList(parsed)
                        }
                    },
                    style = MaiButtonStyle.Secondary,
                    size = MaiButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            StringListGridBody(
                fieldLabel = field.label,
                items = items,
                editable = editable,
                onItemsChange = ::emitList,
                draftResetKey = field.path,
            )
        }
    }
}

/** 双列列表正文与添加栏，供折叠列表和弹窗复用。 */
@Composable
internal fun StringListGridBody(
    fieldLabel: String,
    items: List<String>,
    editable: Boolean,
    onItemsChange: (List<String>) -> Unit,
    draftResetKey: Any,
    modifier: Modifier = Modifier,
) {
    var draftInput: String by remember(draftResetKey) { mutableStateOf("") }

    fun commitAdd() {
        val candidate: String = draftInput.trim()
        if (candidate.isNotEmpty() && candidate !in items) {
            onItemsChange(items + candidate)
        }
        draftInput = ""
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = MaiSpacing.inline),
                contentAlignment = Alignment.Center,
            ) {
                MaiText(
                    text = stringResource(R.string.form_object_empty, fieldLabel),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        } else {
            val rows: List<List<IndexedValue<String>>> =
                chunkSummaryGridRows(items = items.withIndex().toList(), columns = STRING_LIST_COLUMNS)
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { indexedEntry ->
                            StringListGridItem(
                                text = indexedEntry.value,
                                editable = editable,
                                onRemove = {
                                    onItemsChange(items.filterIndexed { index, _ -> index != indexedEntry.index })
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        repeat(STRING_LIST_COLUMNS - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (editable) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiTextField(
                    value = draftInput,
                    onValueChange = { text -> draftInput = text },
                    label = stringResource(R.string.form_string_list_input_label),
                    modifier = Modifier.weight(1f),
                    enabled = editable,
                )
                MaiIconButton(
                    icon = MaiIcons.Action.add,
                    contentDescription = stringResource(R.string.form_string_list_add),
                    onClick = ::commitAdd,
                    size = MaiButtonSize.Medium,
                    enabled = draftInput.trim().isNotEmpty(),
                )
            }
        }
    }
}

/** 双列网格内单个条目卡片与轻巧行内移除触发器。 */
@Composable
private fun StringListGridItem(
    text: String,
    editable: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = if (tokens.texture == null) ITEM_BORDER_WIDTH_FLAT else tokens.depth.lineWidth
    Box(
        modifier = modifier.heightIn(min = MaiSize.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ITEM_VISUAL_MIN_HEIGHT)
                    .background(color = MaiColor.surface, shape = MaiShape.field)
                    .border(
                        width = borderWidth,
                        color = MaiColor.border.copy(alpha = if (tokens.texture == null) ITEM_BORDER_ALPHA_FLAT else 1f),
                        shape = MaiShape.field,
                    ).padding(
                        start = MaiSpacing.field,
                        end = if (editable) ITEM_END_PADDING_EDITABLE else MaiSpacing.field,
                        top = ITEM_VERTICAL_PADDING,
                        bottom = ITEM_VERTICAL_PADDING,
                    ).semantics { },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2),
        ) {
            MaiText(
                text = text,
                role = MaiTextRole.Body,
                maxLines = ITEM_TEXT_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (editable) {
                MaiInlineIconButton(
                    icon = MaiIcons.Navigation.close,
                    contentDescription = stringResource(R.string.form_string_list_remove, text),
                    onClick = onRemove,
                    visualSize = ITEM_REMOVE_VISUAL_SIZE,
                    iconSize = ITEM_REMOVE_ICON_SIZE,
                )
            }
        }
    }
}

internal fun formatStringListJson(items: List<String>): String =
    if (items.isEmpty()) {
        "[]"
    } else {
        "[\n" +
            items.joinToString(separator = ",\n") { entry ->
                "  \"${entry.replace("\\", "\\\\").replace("\"", "\\\"")}\""
            } + "\n]"
    }

private const val STRING_LIST_COLUMNS: Int = 2
private const val ITEM_TEXT_MAX_LINES: Int = 2
private const val ITEM_BORDER_ALPHA_FLAT: Float = 0.45f
private val ITEM_BORDER_WIDTH_FLAT: Dp = 1.dp
private val ITEM_VISUAL_MIN_HEIGHT: Dp = 36.dp
private val ITEM_END_PADDING_EDITABLE: Dp = 6.dp
private val ITEM_VERTICAL_PADDING: Dp = 5.dp
private val ITEM_REMOVE_VISUAL_SIZE: Dp = 20.dp
private val ITEM_REMOVE_ICON_SIZE: Dp = 12.dp
private val RAW_EDITOR_MIN_HEIGHT: Dp = 120.dp
private val RAW_EDITOR_MAX_HEIGHT: Dp = 220.dp

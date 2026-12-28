package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.insertTextAtCursor
import androidx.compose.ui.semantics.isEditable
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.mascot.rememberReduceMotionEnabled
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.material.maiFieldOutline
import io.github.chinokou.maipanel.core.designsystem.material.maiInsetOutline
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/** 输入框标签的位置。 */
public enum class MaiFieldLabelPlacement {
    /** 标签在输入框内部，随屏幕材质一起显示。 */
    Inside,

    /** 标签在输入框上方。 */
    Above,
}

/**
 * 输入框的外框：标签、输入内容与辅助文字。
 *
 * 载体是自绘的下沉屏幕材质（docs/ARCHITECTURE.md §11.4 第 3 条）：去掉 `OutlinedTextField` 的
 * 双层描边，只保留一圈描边。整块区域承载输入框语义（[fieldSemantics]），点击整块区域把焦点交给
 * 输入框，触摸目标不小于 48dp。错误与聚焦状态共用 [maiFieldOutline] 这一个描边入口，几何与线宽只有
 * 一份实现。[labelPlacement] 为 [MaiFieldLabelPlacement.Above] 时标签放到输入框上方，输入框只保留
 * 输入内容与右侧附加控件。
 *
 * @param label 标签。
 * @param support 辅助文字或错误文字。
 * @param isError 是否显示错误描边。
 * @param isWarning 是否显示警告描边；错误优先。
 * @param enabled 是否可用。
 * @param labelPlacement 标签位置。
 * @param modifier 修饰符，应用在整块区域上。
 * @param semanticsModifier 输入框语义。
 * @param focusRequester 输入框的焦点请求器。
 * @param trailing 输入框右侧的附加控件。
 * @param input 输入框。
 */
@Composable
internal fun MaiFieldFrame(
    label: String,
    support: String?,
    isError: Boolean,
    enabled: Boolean,
    labelPlacement: MaiFieldLabelPlacement,
    modifier: Modifier,
    semanticsModifier: Modifier,
    focusRequester: FocusRequester,
    showLabel: Boolean = true,
    isWarning: Boolean = false,
    errorPulse: Boolean = false,
    onFocusChange: ((Boolean) -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    input: @Composable () -> Unit,
) {
    var focused: Boolean by remember { mutableStateOf(false) }
    val reduceMotion: Boolean = rememberReduceMotionEnabled()
    val pulseAlpha: Float = rememberMaiPulseAlpha(active = errorPulse && !reduceMotion)
    val outlineColor: Color? =
        when {
            errorPulse -> MaiColor.danger.copy(alpha = pulseAlpha)
            isError -> MaiColor.danger
            isWarning -> MaiColor.warning
            focused -> MaiColor.accent
            else -> null
        }
    val outlineModifier: Modifier =
        if (errorPulse) {
            Modifier.maiInsetOutline(
                width = FIELD_ERROR_PULSE_BORDER_WIDTH,
                color = MaiColor.danger.copy(alpha = pulseAlpha),
                shape = MaiShape.field,
            )
        } else {
            Modifier.maiFieldOutline(outlineColor)
        }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .onFocusChanged { state ->
                    val nextFocused: Boolean = state.hasFocus
                    if (focused != nextFocused) {
                        focused = nextFocused
                        onFocusChange?.invoke(nextFocused)
                    }
                }.then(semanticsModifier),
    ) {
        if (showLabel && labelPlacement == MaiFieldLabelPlacement.Above && label.isNotEmpty()) {
            MaiText(
                text = label,
                role = MaiTextRole.Caption,
                tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                modifier = Modifier.padding(start = MaiSpacing.card, bottom = MaiSpacing.inline / 2),
            )
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .pointerInput(enabled) {
                        if (enabled) {
                            detectTapGestures { focusRequester.requestFocus() }
                        }
                    },
            contentAlignment = Alignment.CenterStart,
        ) {
            MaiSurfaceStyled(
                kind = MaiSurfaceKind.Screen,
                shape = MaiShape.field,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(outlineModifier)
                        .heightIn(
                            min =
                                if (labelPlacement == MaiFieldLabelPlacement.Above) {
                                    FIELD_ABOVE_MIN_HEIGHT
                                } else {
                                    FIELD_INSIDE_MIN_HEIGHT
                                },
                        ),
                contentPadding =
                    PaddingValues(
                        start = MaiSpacing.card,
                        end = fieldEndPadding(trailing != null),
                        top = FIELD_VERTICAL_PADDING,
                        bottom = FIELD_VERTICAL_PADDING,
                    ),
                interactive = false,
                contentAlignment = Alignment.CenterStart,
                screenContentPaddingOverride = PaddingValues(0.dp),
            ) {
                Column {
                    if (showLabel && labelPlacement == MaiFieldLabelPlacement.Inside && label.isNotEmpty()) {
                        MaiText(
                            text = label,
                            role = MaiTextRole.Caption,
                            tone = if (enabled) MaiTextTone.Secondary else MaiTextTone.Disabled,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) { input() }
                    }
                }
            }
            if (trailing != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = MaiSpacing.inline),
                ) {
                    trailing()
                }
            }
        }
        if (support != null) {
            MaiText(
                text = support,
                role = MaiTextRole.Caption,
                tone =
                    when {
                        isError -> MaiTextTone.DangerText
                        isWarning -> MaiTextTone.WarningText
                        else -> MaiTextTone.Secondary
                    },
                modifier =
                    Modifier
                        .padding(start = MaiSpacing.card, top = MaiSpacing.inline / 2)
                        .then(
                            if (isError) {
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            } else {
                                Modifier
                            },
                        ),
            )
        }
    }
}

/**
 * 有尾随控件时内容右侧留出的空间。
 *
 * 尾随控件叠加在输入框右侧内侧，不参与输入框的高度；这里为它和右边的文字留出位置，避免文字被遮住。
 */
@Composable
private fun fieldEndPadding(hasTrailing: Boolean): Dp =
    if (hasTrailing) {
        MaiSpacing.card + MaiSize.touchTarget + MaiSpacing.inline
    } else {
        MaiSpacing.card
    }

/**
 * 在输入状态的光标位置插入文字。
 *
 * 有选区时替换选区，没有选区时插在光标处，插入后光标落在新文字之后。
 *
 * @param inserted 要插入的文字。
 */
internal fun TextFieldState.insertTextAtCursorPosition(inserted: String) {
    edit {
        val start: Int = selection.start.coerceIn(0, length)
        val end: Int = selection.end.coerceIn(start, length)
        replace(start, end, inserted)
        selection = TextRange(start + inserted.length)
    }
}

/**
 * 输入框的语义：内容描述、当前文字与编辑动作。
 *
 * 输入框本体用 `clearAndSetSemantics` 清空语义，全部输入语义集中在这一处：读屏软件读到一个
 * 可编辑节点，测试与无障碍服务经 [setText] / [insertTextAtCursor] 写入，焦点经 [requestFocus]
 * 交给输入框。
 */
internal fun Modifier.fieldSemantics(
    label: String,
    enabled: Boolean,
    focusRequester: FocusRequester,
    shownText: String,
    onSetText: (String) -> Unit,
    onInsertText: (String) -> Unit,
): Modifier =
    semantics {
        contentDescription = label
        inputText = AnnotatedString(shownText)
        editableText = AnnotatedString(shownText)
        if (enabled) {
            isEditable = true
            setText { text ->
                onSetText(text.text)
                true
            }
            insertTextAtCursor { text ->
                onInsertText(text.text)
                true
            }
            requestFocus {
                focusRequester.requestFocus()
                true
            }
        }
    }

/**
 * 文本输入：标签、辅助文字、警告文字与错误文字。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化回调。
 * @param label 标签。
 * @param modifier 修饰符，应用在整块区域上。
 * @param helperText 辅助文字。
 * @param warningText 警告文字；非空且没有错误时显示警告状态。
 * @param errorText 错误文字；非空时显示错误状态。
 * @param placeholder 输入框为空时的灰色示例文字。
 * @param enabled 是否可用。
 * @param keyboardOptions 键盘选项。
 * @param labelPlacement 标签位置。
 * @param minLines 最少显示行数；多行文本用它给出建议高度。
 * @param maxLines 最多显示行数；多行文本传 `Int.MAX_VALUE` 表示不限制。
 */
@Composable
public fun MaiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    warningText: String? = null,
    errorText: String? = null,
    errorPulse: Boolean = false,
    onFocusChange: ((Boolean) -> Unit)? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    labelPlacement: MaiFieldLabelPlacement = MaiFieldLabelPlacement.Inside,
    showLabel: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
) {
    MaiTextFieldControlled(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        helperText = helperText,
        warningText = warningText,
        errorText = errorText,
        errorPulse = errorPulse,
        onFocusChange = onFocusChange,
        placeholder = placeholder,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        labelPlacement = labelPlacement,
        showLabel = showLabel,
        minLines = minLines,
        maxLines = maxLines,
        inputTransformation = null,
    )
}

private class TextFieldValueSync(
    var lastDispatchedText: String,
)

@Composable
private fun MaiTextFieldControlled(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    helperText: String?,
    warningText: String?,
    errorText: String?,
    errorPulse: Boolean,
    onFocusChange: ((Boolean) -> Unit)?,
    placeholder: String?,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    labelPlacement: MaiFieldLabelPlacement,
    showLabel: Boolean,
    minLines: Int,
    maxLines: Int,
    inputTransformation: InputTransformation?,
) {
    val state: TextFieldState = rememberTextFieldState(initialText = value)
    val syncState: TextFieldValueSync = remember { TextFieldValueSync(lastDispatchedText = value) }
    val latestOnValueChange: (String) -> Unit by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        syncState.lastDispatchedText = value
        if (state.text.toString() != value) {
            val cursor: Int = state.selection.start.coerceIn(0, value.length)
            state.edit {
                replace(0, length, value)
                selection = TextRange(cursor)
            }
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { currentText ->
                if (currentText != syncState.lastDispatchedText) {
                    syncState.lastDispatchedText = currentText
                    latestOnValueChange(currentText)
                }
            }
    }

    MaiTextFieldStateContent(
        state = state,
        label = label,
        modifier = modifier,
        helperText = helperText,
        warningText = warningText,
        errorText = errorText,
        errorPulse = errorPulse,
        onFocusChange = onFocusChange,
        placeholder = placeholder,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        labelPlacement = labelPlacement,
        showLabel = showLabel,
        minLines = minLines,
        maxLines = maxLines,
        inputTransformation = inputTransformation,
        onSetTextOverride = { text ->
            state.setTextAndPlaceCursorAtEnd(text)
            syncState.lastDispatchedText = text
            latestOnValueChange(text)
        },
        onInsertTextOverride = { inserted ->
            state.insertTextAtCursorPosition(inserted)
            val updated: String = state.text.toString()
            syncState.lastDispatchedText = updated
            latestOnValueChange(updated)
        },
    )
}

@Composable
private fun MaiTextFieldStateContent(
    state: TextFieldState,
    label: String,
    modifier: Modifier,
    helperText: String?,
    warningText: String?,
    errorText: String?,
    errorPulse: Boolean,
    onFocusChange: ((Boolean) -> Unit)?,
    placeholder: String?,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    labelPlacement: MaiFieldLabelPlacement,
    showLabel: Boolean,
    minLines: Int,
    maxLines: Int,
    inputTransformation: InputTransformation?,
    onSetTextOverride: ((String) -> Unit)? = null,
    onInsertTextOverride: ((String) -> Unit)? = null,
) {
    val support: String? = errorText ?: warningText ?: helperText
    val focusRequester = remember { FocusRequester() }

    MaiFieldFrame(
        label = label,
        support = support,
        isError = errorText != null || errorPulse,
        isWarning = errorText == null && !errorPulse && warningText != null,
        errorPulse = errorPulse,
        onFocusChange = onFocusChange,
        enabled = enabled,
        labelPlacement = labelPlacement,
        showLabel = showLabel,
        modifier = modifier,
        semanticsModifier =
            Modifier.fieldSemantics(
                label = label,
                enabled = enabled,
                focusRequester = focusRequester,
                shownText = state.text.toString(),
                onSetText = onSetTextOverride ?: { text -> state.setTextAndPlaceCursorAtEnd(text) },
                onInsertText = onInsertTextOverride ?: { inserted -> state.insertTextAtCursorPosition(inserted) },
            ),
        focusRequester = focusRequester,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (state.text.isEmpty() && placeholder != null) {
                BasicText(
                    text = placeholder,
                    modifier = Modifier.clearAndSetSemantics {},
                    style = MaiTypography.input.copy(color = MaiColor.contentDisabled),
                    maxLines = 1,
                )
            }
            BasicTextField(
                state = state,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).clearAndSetSemantics {},
                enabled = enabled,
                inputTransformation = inputTransformation,
                textStyle = MaiTypography.input.copy(color = if (enabled) MaiColor.screenText else MaiColor.contentDisabled),
                keyboardOptions = keyboardOptions,
                cursorBrush = SolidColor(MaiColor.accent),
                lineLimits =
                    if (minLines <= 1 && maxLines <= 1) {
                        TextFieldLineLimits.SingleLine
                    } else {
                        TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = maxLines)
                    },
            )
        }
    }
}

/**
 * 文本输入，使用 [TextFieldState] 保存编辑状态。
 *
 * @param state 输入状态。
 * @param label 标签。
 * @param modifier 修饰符，应用在整块区域上。
 * @param helperText 辅助文字。
 * @param warningText 警告文字；非空且没有错误时显示警告状态。
 * @param errorText 错误文字。
 * @param errorPulse 是否启用错误边框脉冲提示。
 * @param onFocusChange 焦点变化回调。
 * @param placeholder 输入框为空时的灰色示例文字。
 * @param enabled 是否可用。
 * @param keyboardOptions 键盘选项。
 * @param labelPlacement 标签位置。
 * @param showLabel 是否渲染标签文本。
 * @param minLines 最少显示行数。
 * @param maxLines 最多显示行数。
 */
@Composable
public fun MaiTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    warningText: String? = null,
    errorText: String? = null,
    errorPulse: Boolean = false,
    onFocusChange: ((Boolean) -> Unit)? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    labelPlacement: MaiFieldLabelPlacement = MaiFieldLabelPlacement.Inside,
    showLabel: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = 1,
) {
    MaiTextFieldStateContent(
        state = state,
        label = label,
        modifier = modifier,
        helperText = helperText,
        warningText = warningText,
        errorText = errorText,
        errorPulse = errorPulse,
        onFocusChange = onFocusChange,
        placeholder = placeholder,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        labelPlacement = labelPlacement,
        showLabel = showLabel,
        minLines = minLines,
        maxLines = maxLines,
        inputTransformation = null,
    )
}

/**
 * 过滤数字输入字符串：只保留首位单个正负号、ASCII 数字，以及当 [allowDecimal] 为 true 时的首个小数点。
 */
internal fun filterNumberInput(
    input: String,
    allowDecimal: Boolean,
): String {
    val builder = StringBuilder(input.length)
    var hasDecimal = false
    for (character in input) {
        when {
            character in '0'..'9' -> {
                builder.append(character)
            }

            (character == '+' || character == '-') && builder.isEmpty() -> {
                builder.append(character)
            }

            allowDecimal && character == '.' && !hasDecimal -> {
                hasDecimal = true
                builder.append(character)
            }
        }
    }
    return builder.toString()
}

@Composable
private fun rememberNumberInputTransformation(allowDecimal: Boolean): InputTransformation =
    remember(allowDecimal) {
        InputTransformation {
            val current: String = asCharSequence().toString()
            val filtered: String = filterNumberInput(input = current, allowDecimal = allowDecimal)
            if (filtered != current) {
                val cursor: Int = selection.start.coerceIn(0, filtered.length)
                replace(0, length, filtered)
                selection = TextRange(cursor)
            }
        }
    }

/**
 * 数字输入：只接受数字、首位正负号与单个小数点（[allowDecimal] 为 true 时）。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化回调，调用方收到的值已经过滤。
 * @param label 标签。
 * @param modifier 修饰符。
 * @param helperText 辅助文字。
 * @param errorText 错误文字。
 * @param enabled 是否可用。
 * @param allowDecimal 是否允许小数点；整数输入应为 false。
 */
@Composable
public fun MaiNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    allowDecimal: Boolean = false,
) {
    val numberFilter: InputTransformation = rememberNumberInputTransformation(allowDecimal = allowDecimal)
    MaiTextFieldControlled(
        value = value,
        onValueChange = { input -> onValueChange(filterNumberInput(input = input, allowDecimal = allowDecimal)) },
        label = label,
        modifier = modifier,
        helperText = helperText,
        warningText = null,
        errorText = errorText,
        errorPulse = false,
        onFocusChange = null,
        placeholder = null,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
            ),
        labelPlacement = MaiFieldLabelPlacement.Inside,
        showLabel = true,
        minLines = 1,
        maxLines = 1,
        inputTransformation = numberFilter,
    )
}

/**
 * 数字输入（[TextFieldState] 版本）：只接受数字、首位正负号与单个小数点（[allowDecimal] 为 true 时）。
 */
@Composable
public fun MaiNumberField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    allowDecimal: Boolean = false,
    placeholder: String? = null,
    labelPlacement: MaiFieldLabelPlacement = MaiFieldLabelPlacement.Inside,
) {
    val numberFilter: InputTransformation = rememberNumberInputTransformation(allowDecimal = allowDecimal)
    MaiTextFieldStateContent(
        state = state,
        label = label,
        modifier = modifier,
        helperText = helperText,
        warningText = null,
        errorText = errorText,
        errorPulse = false,
        onFocusChange = null,
        placeholder = placeholder,
        enabled = enabled,
        keyboardOptions =
            KeyboardOptions(
                keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
            ),
        labelPlacement = labelPlacement,
        showLabel = true,
        minLines = 1,
        maxLines = 1,
        inputTransformation = numberFilter,
    )
}

/**
 * 密码输入。
 *
 * 使用 [BasicSecureTextField]：隐藏状态下语义里只有等长的遮挡文字，并提供一个经 `TextFieldState`
 * 写入的 SetText 动作，读屏软件不依赖明文也能输入（docs/ARCHITECTURE.md §9.2）；显示切换后
 * 语义恢复为原文。
 *
 * @param state 输入状态。
 * @param label 标签。
 * @param modifier 修饰符，应用在整块区域上。
 * @param enabled 是否可用。
 * @param errorText 错误文字。
 * @param labelPlacement 标签位置。
 * @param revealable 是否提供显示切换；为 false 时始终遮挡，不显示眼睛图标。
 * @param placeholder 输入框为空时的灰色示例文字。
 */
@Composable
public fun MaiSecretField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    errorText: String? = null,
    errorPulse: Boolean = false,
    labelPlacement: MaiFieldLabelPlacement = MaiFieldLabelPlacement.Inside,
    revealable: Boolean = true,
    placeholder: String? = null,
) {
    var visible: Boolean by rememberSaveable { mutableStateOf(false) }
    MaiSecretFieldContent(
        state = state,
        label = label,
        modifier = modifier,
        enabled = enabled,
        errorText = errorText,
        errorPulse = errorPulse,
        visible = visible && revealable,
        onToggleVisibility = { visible = !visible },
        labelPlacement = labelPlacement,
        revealable = revealable,
        placeholder = placeholder,
    )
}

/** 密码输入的显示状态由调用方给出，预览与测试用它覆盖遮挡与显示两种情况。 */
@Composable
internal fun MaiSecretFieldContent(
    state: TextFieldState,
    label: String,
    modifier: Modifier,
    enabled: Boolean,
    errorText: String?,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    errorPulse: Boolean = false,
    labelPlacement: MaiFieldLabelPlacement = MaiFieldLabelPlacement.Inside,
    revealable: Boolean = true,
    placeholder: String? = null,
) {
    val focusRequester = remember { FocusRequester() }
    // BasicSecureTextField 只在显示层遮挡，语义层仍带原文。隐藏时语义里换成等长遮挡文字，
    // 并提供读取 TextFieldState 的 SetText 动作，合并与未合并语义树都不出现明文。
    val exposedText: String =
        if (visible) {
            state.text.toString()
        } else {
            "•".repeat(state.text.length)
        }
    MaiFieldFrame(
        label = label,
        support = errorText,
        isError = errorText != null || errorPulse,
        errorPulse = errorPulse,
        enabled = enabled,
        labelPlacement = labelPlacement,
        modifier = modifier,
        semanticsModifier =
            Modifier.fieldSemantics(
                label = label,
                enabled = enabled,
                focusRequester = focusRequester,
                shownText = exposedText,
                onSetText = { text -> state.setTextAndPlaceCursorAtEnd(text) },
                onInsertText = { inserted -> state.insertTextAtCursorPosition(inserted) },
            ),
        focusRequester = focusRequester,
        trailing =
            if (revealable) {
                {
                    SecretRevealToggle(
                        visible = visible,
                        enabled = enabled,
                        label =
                            stringResource(
                                if (visible) R.string.mai_secret_hide else R.string.mai_secret_show,
                            ),
                        onClick = onToggleVisibility,
                    )
                }
            } else {
                null
            },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (state.text.isEmpty() && placeholder != null) {
                BasicText(
                    text = placeholder,
                    modifier = Modifier.clearAndSetSemantics {},
                    style = MaiTypography.input.copy(color = MaiColor.contentDisabled),
                    maxLines = 1,
                )
            }
            BasicSecureTextField(
                state = state,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).clearAndSetSemantics {},
                enabled = enabled,
                textStyle = MaiTypography.input.copy(color = if (enabled) MaiColor.screenText else MaiColor.contentDisabled),
                cursorBrush = SolidColor(MaiColor.accent),
                textObfuscationMode =
                    if (visible) {
                        TextObfuscationMode.Visible
                    } else {
                        TextObfuscationMode.RevealLastTyped
                    },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
        }
    }
}

/** 令牌的显示切换：普通图标加 48dp 触摸目标，不使用键帽外形。 */
@Composable
private fun SecretRevealToggle(
    visible: Boolean,
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .size(MaiSize.controlSmall)
                .clip(MaiShape.field)
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                ).semantics { contentDescription = label }
                .testTag(MaiTestTags.SECRET_TOGGLE),
        contentAlignment = Alignment.Center,
    ) {
        MaiIcon(
            ref = if (visible) MaiIcons.Action.hide else MaiIcons.Action.show,
            contentDescription = null,
            tint = if (enabled) MaiColor.screenTextSecondary else MaiColor.contentDisabled,
        )
    }
}

/**
 * 紧凑单行内联搜索框（[TextFieldState] 版本）：适用于抽屉筛选、下拉面板搜索与源码查找。
 *
 * 外观维持 38dp 单行高度，尾部清空区域占满整高避免与文本光标区互相遮挡。
 *
 * @param state 输入状态。
 * @param placeholder 空态提示文字。
 * @param modifier 修饰符。
 * @param leadingIcon 左侧引导图标，默认为搜索图标；传 null 时不显示图标。
 * @param enabled 是否可编辑。
 * @param isError 是否显示错误描边（如正则语法错误）。
 * @param imeAction 输入法键盘动作，默认 [ImeAction.Search]。
 * @param clearContentDescription 清空按钮的无障碍描述。
 * @param onClear 清空回调；为空时直接清空 [state]。
 * @param onSubmit 键盘动作回调。
 */
@Composable
public fun MaiInlineSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: MaiIconRef? = MaiIcons.Action.search,
    enabled: Boolean = true,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Search,
    clearContentDescription: String = stringResource(R.string.mai_search_clear),
    onClear: (() -> Unit)? = null,
    onSubmit: (() -> Unit)? = null,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = if (tokens.texture == null) 1.dp else tokens.depth.lineWidth
    val interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
    val focused: Boolean by interactionSource.collectIsFocusedAsState()
    val borderColor =
        when {
            isError -> MaiColor.danger
            focused -> MaiColor.accent
            else -> MaiColor.border.copy(alpha = 0.65f)
        }
    val showClear: Boolean = state.text.isNotEmpty() && enabled
    BasicTextField(
        state = state,
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaiTypography.body.copy(color = if (enabled) MaiColor.screenText else MaiColor.contentDisabled),
        cursorBrush = SolidColor(MaiColor.accent),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        onKeyboardAction = onSubmit?.let { callback -> { callback() } },
        interactionSource = interactionSource,
        modifier = modifier.fillMaxWidth(),
        decorator = { innerTextField ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = INLINE_SEARCH_HEIGHT)
                        .clip(MaiShape.field)
                        .background(MaiColor.screen)
                        .border(width = borderWidth, color = borderColor, shape = MaiShape.field)
                        .padding(
                            start = INLINE_SEARCH_HORIZONTAL_PADDING,
                            end = if (showClear) INLINE_SEARCH_CLEAR_END_PADDING else INLINE_SEARCH_HORIZONTAL_PADDING,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(INLINE_SEARCH_GAP),
            ) {
                if (leadingIcon != null) {
                    MaiIcon(
                        ref = leadingIcon,
                        contentDescription = null,
                        tint =
                            when {
                                !enabled -> MaiColor.contentDisabled
                                isError -> MaiColor.dangerText
                                focused -> MaiColor.accentText
                                else -> MaiColor.screenTextSecondary
                            },
                        modifier = Modifier.size(INLINE_SEARCH_LEADING_ICON_SIZE),
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        MaiText(
                            text = placeholder,
                            role = MaiTextRole.Caption,
                            tone = if (enabled) MaiTextTone.ScreenSecondary else MaiTextTone.Disabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (showClear) {
                    Box(
                        modifier =
                            Modifier
                                .height(INLINE_SEARCH_HEIGHT)
                                .width(INLINE_SEARCH_CLEAR_WIDTH)
                                .clip(MaiShape.field)
                                .clickable(
                                    role = Role.Button,
                                    onClick = {
                                        if (onClear != null) {
                                            onClear()
                                        } else {
                                            state.clearText()
                                        }
                                    },
                                ).semantics { contentDescription = clearContentDescription },
                        contentAlignment = Alignment.Center,
                    ) {
                        MaiIcon(
                            ref = MaiIcons.Navigation.close,
                            contentDescription = null,
                            tint = MaiColor.screenTextSecondary,
                            modifier = Modifier.size(INLINE_SEARCH_CLEAR_ICON_SIZE),
                        )
                    }
                }
            }
        },
    )
}

/**
 * 紧凑单行内联搜索框（受控值版本）：适用于外部统一管理查询词字符串的筛选栏与工具条。
 */
@Composable
public fun MaiInlineSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: MaiIconRef? = MaiIcons.Action.search,
    enabled: Boolean = true,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Search,
    clearContentDescription: String = stringResource(R.string.mai_search_clear),
    onSubmit: (() -> Unit)? = null,
) {
    val state: TextFieldState = rememberTextFieldState(initialText = value)
    val syncState: TextFieldValueSync = remember { TextFieldValueSync(lastDispatchedText = value) }
    val latestOnValueChange: (String) -> Unit by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        syncState.lastDispatchedText = value
        if (state.text.toString() != value) {
            val cursor: Int = state.selection.start.coerceIn(0, value.length)
            state.edit {
                replace(0, length, value)
                selection = TextRange(cursor)
            }
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { currentText ->
                if (currentText != syncState.lastDispatchedText) {
                    syncState.lastDispatchedText = currentText
                    latestOnValueChange(currentText)
                }
            }
    }

    MaiInlineSearchField(
        state = state,
        placeholder = placeholder,
        modifier = modifier,
        leadingIcon = leadingIcon,
        enabled = enabled,
        isError = isError,
        imeAction = imeAction,
        clearContentDescription = clearContentDescription,
        onClear = {
            state.clearText()
            syncState.lastDispatchedText = ""
            latestOnValueChange("")
        },
        onSubmit = onSubmit,
    )
}

@MaiPreviews
@Composable
private fun MaiTextFieldPreview() {
    val state: TextFieldState = remember { TextFieldState("备注") }
    MaiPreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiTextField(value = "默认内容", onValueChange = {}, label = "名称")
            MaiTextField(
                value = "example.invalid",
                onValueChange = {},
                label = "地址",
                helperText = "包含协议与端口",
            )
            MaiTextField(
                value = "错误内容",
                onValueChange = {},
                label = "端口",
                errorText = "端口必须是 1 到 65535 之间的整数",
            )
            MaiTextField(state = state, label = "备注")
            MaiNumberField(value = "-42", onValueChange = {}, label = "偏移量")
            MaiSecretField(state = remember { TextFieldState("hunter2") }, label = "访问令牌")
        }
    }
}

@MaiPreviews
@Composable
private fun MaiTextFieldLongTextPreview() {
    MaiPreviewSurface {
        Column(modifier = Modifier.padding(MaiSpacing.page)) {
            MaiTextField(
                value = "这是一段用于检查长文本换行与截断的较长的输入内容，包含中文与标点符号。",
                onValueChange = {},
                label = "提示词",
                helperText = "支持多行文本",
            )
        }
    }
}

/** 密码输入的遮挡状态。 */
@MaiPreviews
@Composable
private fun MaiSecretFieldHiddenPreview() {
    MaiPreviewSurface {
        MaiSecretFieldContent(
            state = remember { TextFieldState("hunter2") },
            label = "访问令牌",
            modifier = Modifier,
            enabled = true,
            errorText = null,
            visible = false,
            onToggleVisibility = {},
        )
    }
}

/** 密码输入的显示状态。 */
@MaiPreviews
@Composable
private fun MaiSecretFieldVisiblePreview() {
    MaiPreviewSurface {
        MaiSecretFieldContent(
            state = remember { TextFieldState("hunter2") },
            label = "访问令牌",
            modifier = Modifier,
            enabled = true,
            errorText = "令牌格式不正确",
            visible = true,
            onToggleVisibility = {},
        )
    }
}

private val FIELD_ABOVE_MIN_HEIGHT: Dp = 38.dp
private val FIELD_INSIDE_MIN_HEIGHT: Dp = 44.dp
private val FIELD_VERTICAL_PADDING: Dp = 5.dp
private val FIELD_ERROR_PULSE_BORDER_WIDTH: Dp = 1.75.dp
private val INLINE_SEARCH_HEIGHT: Dp = 38.dp
private val INLINE_SEARCH_HORIZONTAL_PADDING: Dp = 10.dp
private val INLINE_SEARCH_GAP: Dp = 6.dp
private val INLINE_SEARCH_LEADING_ICON_SIZE: Dp = 15.dp
private val INLINE_SEARCH_CLEAR_END_PADDING: Dp = 2.dp
private val INLINE_SEARCH_CLEAR_WIDTH: Dp = 32.dp
private val INLINE_SEARCH_CLEAR_ICON_SIZE: Dp = 14.dp

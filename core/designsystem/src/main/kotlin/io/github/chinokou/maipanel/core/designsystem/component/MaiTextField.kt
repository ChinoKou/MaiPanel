package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.inputText
import androidx.compose.ui.semantics.isEditable
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setText
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 输入框下方的辅助或错误文字。
 *
 * 错误文字是动态出现的提示，用 live region 让读屏软件播报（docs/ARCHITECTURE.md §11.9 第 4 条）。
 */
@Composable
internal fun MaiSupportText(
    text: String,
    live: Boolean,
) {
    MaiText(
        text = text,
        role = MaiTextRole.Caption,
        modifier = if (live) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
    )
}

/**
 * 文本输入：标签、辅助文字与错误文字。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化回调。
 * @param label 标签。
 * @param modifier 修饰符。
 * @param helperText 辅助文字。
 * @param errorText 错误文字；非空时显示错误状态。
 * @param enabled 是否可用。
 * @param keyboardOptions 键盘选项。
 */
@Composable
public fun MaiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val support: String? = errorText ?: helperText
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        enabled = enabled,
        label = { MaiText(text = label, role = MaiTextRole.Caption) },
        isError = errorText != null,
        supportingText =
            if (support == null) {
                null
            } else {
                { MaiSupportText(text = support, live = errorText != null) }
            },
        keyboardOptions = keyboardOptions,
        shape = MaiShape.field,
    )
}

/**
 * 文本输入，使用 [TextFieldState] 保存编辑状态。
 *
 * @param state 输入状态。
 * @param label 标签。
 * @param modifier 修饰符。
 * @param helperText 辅助文字。
 * @param errorText 错误文字。
 * @param enabled 是否可用。
 */
@Composable
public fun MaiTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
) {
    val support: String? = errorText ?: helperText
    OutlinedTextField(
        state = state,
        modifier = modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        enabled = enabled,
        label = { MaiText(text = label, role = MaiTextRole.Caption) },
        isError = errorText != null,
        supportingText =
            if (support == null) {
                null
            } else {
                { MaiSupportText(text = support, live = errorText != null) }
            },
        shape = MaiShape.field,
    )
}

/**
 * 数字输入：只接受数字、正负号与小数点（[allowDecimal] 为 true 时）。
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
    MaiTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(
                input.filter { character ->
                    character.isDigit() || character == '+' || character == '-' || (allowDecimal && character == '.')
                },
            )
        },
        label = label,
        modifier = modifier,
        helperText = helperText,
        errorText = errorText,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

/**
 * 密码输入。
 *
 * 使用 [SecureTextField]：隐藏状态下语义里只有等长的遮挡文字，并提供一个经 `TextFieldState`
 * 写入的 SetText 动作，读屏软件不依赖明文也能输入（docs/ARCHITECTURE.md §9.2）；显示切换后
 * 语义恢复为原文。
 *
 * @param state 输入状态。
 * @param label 标签。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 * @param errorText 错误文字。
 */
@Composable
public fun MaiSecretField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    errorText: String? = null,
) {
    var visible: Boolean by rememberSaveable { mutableStateOf(false) }
    MaiSecretFieldContent(
        state = state,
        label = label,
        modifier = modifier,
        enabled = enabled,
        errorText = errorText,
        visible = visible,
        onToggleVisibility = { visible = !visible },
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
) {
    val toggleLabel: String =
        stringResource(if (visible) R.string.mai_secret_hide else R.string.mai_secret_show)
    // SecureTextField 只在显示层遮挡，语义层仍带原文。隐藏时在同一节点的语义里换成等长遮挡文字，
    // 并提供读取 TextFieldState 的 SetText 动作，合并与未合并语义树都不出现明文。
    val exposedText: String =
        if (visible) {
            state.text.toString()
        } else {
            "•".repeat(state.text.length)
        }
    val obfuscatedSemantics: Modifier =
        if (visible) {
            Modifier
        } else {
            Modifier.semantics {
                contentDescription = label
                inputText = AnnotatedString(exposedText)
                editableText = AnnotatedString(exposedText)
                if (enabled) {
                    isEditable = true
                    setText { text ->
                        state.setTextAndPlaceCursorAtEnd(text.text)
                        true
                    }
                }
            }
        }
    SecureTextField(
        state = state,
        modifier =
            modifier
                .then(obfuscatedSemantics)
                .fillMaxWidth()
                .minimumInteractiveComponentSize(),
        enabled = enabled,
        label = { MaiText(text = label, role = MaiTextRole.Caption) },
        isError = errorText != null,
        supportingText =
            if (errorText == null) {
                null
            } else {
                { MaiSupportText(text = errorText, live = true) }
            },
        textObfuscationMode =
            if (visible) {
                TextObfuscationMode.Visible
            } else {
                TextObfuscationMode.RevealLastTyped
            },
        trailingIcon = {
            MaiIconButton(
                icon = MaiIcons.Action.edit,
                contentDescription = toggleLabel,
                onClick = onToggleVisibility,
                modifier = Modifier.testTag(MaiTestTags.SECRET_TOGGLE),
            )
        },
        shape = MaiShape.field,
    )
}

@MaiPreviews
@Composable
private fun MaiTextFieldPreview() {
    val state: TextFieldState = rememberTextFieldState(initialText = "实例名称")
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
            MaiSecretField(state = rememberTextFieldState(initialText = "hunter2"), label = "访问令牌")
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
            state = rememberTextFieldState(initialText = "hunter2"),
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
            state = rememberTextFieldState(initialText = "hunter2"),
            label = "访问令牌",
            modifier = Modifier,
            enabled = true,
            errorText = "令牌格式不正确",
            visible = true,
            onToggleVisibility = {},
        )
    }
}

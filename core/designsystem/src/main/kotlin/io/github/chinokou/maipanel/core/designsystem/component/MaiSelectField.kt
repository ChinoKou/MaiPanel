package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 下拉选择的一个选项。
 *
 * @param id 选项标识，回调返回它。
 * @param label 显示文字。
 * @param description 可选的说明。
 * @param enabled 是否可选。
 */
public data class MaiSelectOption(
    public val id: String,
    public val label: String,
    public val description: String? = null,
    public val enabled: Boolean = true,
)

/**
 * 下拉选择：只读输入框显示当前选项，展开后列出全部选项（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * `ExposedDropdownMenuBox` 的实验 API 准入只在组件内部，调用方不写 `@OptIn`。
 *
 * @param options 可选项。
 * @param selectedId 当前选项标识；为空时不显示选中项。
 * @param onSelect 选择回调。
 * @param label 标签。
 * @param modifier 修饰符；应用于输入框节点，调用方的标记、尺寸与权重修饰符都落在这里。
 * @param errorText 错误文字；非空时显示错误状态。
 * @param enabled 是否可用。
 * @param stateDescription 当前值的状态描述；非空时由读屏软件在控件上读出。
 */
@OptIn(ExperimentalMaterial3Api::class) // ExposedDropdownMenuBox 在 Material3 1.4.0 是实验 API。
@Composable
public fun MaiSelectField(
    options: List<MaiSelectOption>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
    stateDescription: String? = null,
) {
    val selectedLabel: String = options.firstOrNull { option -> option.id == selectedId }?.label.orEmpty()
    val description: String? = stateDescription
    var expanded: Boolean by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { requested -> expanded = requested },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            modifier =
                modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .then(
                        if (description == null) {
                            Modifier
                        } else {
                            Modifier.semantics { this.stateDescription = description }
                        },
                    ),
            enabled = enabled,
            readOnly = true,
            label = { MaiText(text = label, role = MaiTextRole.Caption) },
            isError = errorText != null,
            supportingText =
                if (errorText == null) {
                    null
                } else {
                    { MaiSupportText(text = errorText, live = true) }
                },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled)
            },
            shape = MaiShape.field,
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                            MaiText(text = option.label, role = MaiTextRole.Body)
                            option.description?.let { description ->
                                MaiText(
                                    text = description,
                                    role = MaiTextRole.Caption,
                                    tone = MaiTextTone.Secondary,
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option.id)
                    },
                    enabled = option.enabled,
                )
            }
        }
    }
}

@MaiPreviews
@Composable
private fun MaiSelectFieldPreview() {
    val options: List<MaiSelectOption> =
        remember {
            listOf(
                MaiSelectOption(id = "openai", label = "OpenAI", description = "兼容 OpenAI 接口"),
                MaiSelectOption(id = "gemini", label = "Gemini", description = "Google Gemini 接口"),
                MaiSelectOption(id = "custom", label = "自定义", enabled = false),
            )
        }
    MaiPreviewSurface {
        Column(
            modifier = Modifier.padding(MaiSpacing.page),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
        ) {
            MaiSelectField(
                options = options,
                selectedId = "openai",
                onSelect = {},
                label = "客户端类型",
            )
            MaiSelectField(
                options = options,
                selectedId = "gemini",
                onSelect = {},
                label = "接口协议",
                errorText = "该选项不可用于当前提供商",
            )
            MaiSelectField(
                options = options,
                selectedId = null,
                onSelect = {},
                label = "未选择",
                enabled = false,
            )
        }
    }
}

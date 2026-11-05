package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 标签列表：芯片列表与添加输入框（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 每个芯片带内容描述，删除操作经 [MaiIconButton] 提供，触摸目标不小于 48dp；输入框与添加按钮
 * 共同提交新值，空值与重复值不添加。
 *
 * @param values 当前标签。
 * @param onValuesChange 标签变化回调。
 * @param label 标签集合的名称。
 * @param modifier 修饰符。
 * @param errorText 错误文字；非空时显示错误状态。
 * @param enabled 是否可用。
 */
@Composable
public fun MaiTagsField(
    values: List<String>,
    onValuesChange: (List<String>) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
) {
    var input: String by remember { mutableStateOf("") }
    val addValue: () -> Unit = {
        val candidate: String = input.trim()
        if (candidate.isNotEmpty() && candidate !in values) {
            onValuesChange(values + candidate)
        }
        input = ""
    }
    Column(modifier = modifier.fillMaxWidth()) {
        if (values.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                values.forEach { value ->
                    TagChip(
                        value = value,
                        enabled = enabled,
                        onRemove = { onValuesChange(values - value) },
                    )
                }
            }
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MaiTextField(
                value = input,
                onValueChange = { text -> input = text },
                label = label,
                modifier = Modifier.weight(1f),
                errorText = errorText,
                enabled = enabled,
            )
            Spacer(modifier = Modifier.width(MaiSpacing.inline))
            MaiIconButton(
                icon = MaiIcons.Action.add,
                contentDescription = stringResource(R.string.mai_tags_add),
                onClick = addValue,
                enabled = enabled,
            )
        }
    }
}

/** 单个标签芯片：文字与删除操作。 */
@Composable
private fun TagChip(
    value: String,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val borderWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    Row(
        modifier =
            Modifier
                .background(color = MaiColor.surface, shape = MaiShape.pill)
                .border(width = borderWidth, color = MaiColor.border, shape = MaiShape.pill)
                .padding(start = MaiSpacing.inline, end = MaiSpacing.inline / 2)
                .semantics(mergeDescendants = true) { contentDescription = value },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaiText(text = value, role = MaiTextRole.Body)
        MaiIconButton(
            icon = MaiIcons.Navigation.close,
            contentDescription = stringResource(R.string.mai_tags_remove, value),
            onClick = onRemove,
            enabled = enabled,
        )
    }
}

@MaiPreviews
@Composable
private fun MaiTagsFieldPreview() {
    var values: List<String> by remember { mutableStateOf(listOf("maibot", "chat", "生产环境")) }
    MaiPreviewSurface {
        MaiTagsField(
            values = values,
            onValuesChange = { updated -> values = updated },
            label = "关键词",
        )
        MaiTagsField(
            values = listOf("配置错误"),
            onValuesChange = {},
            label = "错误示例",
            errorText = "标签不能为空",
            enabled = false,
        )
    }
}

package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.R
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole

/**
 * 标签列表：芯片列表与添加输入框（docs/ARCHITECTURE.md §11.4 第 3 条）。
 *
 * 每个芯片带内容描述，移除图标通过轻巧行内按钮保留 48dp 无障碍触摸热区且保持胶囊视觉紧凑；
 * 输入框与添加按钮共同提交新值，空值与重复值不添加。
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
            Spacer(modifier = Modifier.height(MaiSpacing.inline / 2))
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
                size = MaiButtonSize.Medium,
                enabled = enabled,
            )
        }
    }
}

/** 单个标签芯片：文字与轻巧行内删除按钮。 */
@Composable
private fun TagChip(
    value: String,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val tokens = LocalMaiThemeTokens.current
    val borderWidth: Dp = if (tokens.texture == null) 1.dp else tokens.depth.lineWidth
    Box(
        modifier = Modifier.heightIn(min = MaiSize.touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .background(color = MaiColor.surface, shape = MaiShape.pill)
                    .border(
                        width = borderWidth,
                        color = MaiColor.border.copy(alpha = if (tokens.texture == null) CHIP_BORDER_ALPHA else 1f),
                        shape = MaiShape.pill,
                    ).padding(
                        start = CHIP_START_PADDING,
                        end = CHIP_END_PADDING,
                        top = CHIP_VERTICAL_PADDING,
                        bottom = CHIP_VERTICAL_PADDING,
                    ).semantics { contentDescription = value },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CHIP_CONTENT_GAP),
        ) {
            MaiText(text = value, role = MaiTextRole.Body, maxLines = 1)
            MaiInlineIconButton(
                icon = MaiIcons.Navigation.close,
                contentDescription = stringResource(R.string.mai_tags_remove, value),
                onClick = onRemove,
                enabled = enabled,
                visualSize = CHIP_REMOVE_VISUAL_SIZE,
                iconSize = CHIP_REMOVE_ICON_SIZE,
            )
        }
    }
}

private const val CHIP_BORDER_ALPHA: Float = 0.55f
private val CHIP_START_PADDING: Dp = 10.dp
private val CHIP_END_PADDING: Dp = 5.dp
private val CHIP_VERTICAL_PADDING: Dp = 4.dp
private val CHIP_CONTENT_GAP: Dp = 6.dp
private val CHIP_REMOVE_VISUAL_SIZE: Dp = 20.dp
private val CHIP_REMOVE_ICON_SIZE: Dp = 12.dp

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

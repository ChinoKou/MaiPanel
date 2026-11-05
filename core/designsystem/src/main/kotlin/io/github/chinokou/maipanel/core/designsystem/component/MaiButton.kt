package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/** 按钮的三种样式。 */
public enum class MaiButtonStyle {
    /** 主要操作。 */
    Primary,

    /** 次要操作。 */
    Secondary,

    /** 文字按钮，用于低强调操作。 */
    Text,
}

/**
 * 按钮。
 *
 * 触摸目标不小于 48dp；加载中禁用点击并显示进度指示；点击语义由 Material3 的按钮提供。
 *
 * @param text 按钮文字。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param style 按钮样式。
 * @param enabled 是否可用。
 * @param loading 是否处于加载状态。
 */
@Composable
public fun MaiButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: MaiButtonStyle = MaiButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    // 48dp 触摸目标放在可点击的 Material3 按钮自身：minimumInteractiveComponentSize() 负责触摸扩展，
    // heightIn 保证可点击节点的布局高度，调用方的标记（含 testTag）与尺寸修饰符都排在它们之后。
    val actionModifier: Modifier =
        Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = MaiSize.touchTarget)
            .then(modifier)
    val active: Boolean = enabled && !loading
    when (style) {
        MaiButtonStyle.Primary -> {
            Button(onClick = onClick, modifier = actionModifier, enabled = active) {
                MaiButtonLabel(text = text, loading = loading)
            }
        }

        MaiButtonStyle.Secondary -> {
            OutlinedButton(onClick = onClick, modifier = actionModifier, enabled = active) {
                MaiButtonLabel(text = text, loading = loading)
            }
        }

        MaiButtonStyle.Text -> {
            TextButton(onClick = onClick, modifier = actionModifier, enabled = active) {
                MaiButtonLabel(text = text, loading = loading)
            }
        }
    }
}

/**
 * 图标按钮。
 *
 * @param icon 图标。
 * @param contentDescription 内容描述，必填。
 * @param onClick 点击回调。
 * @param modifier 修饰符。
 * @param enabled 是否可用。
 */
@Composable
public fun MaiIconButton(
    icon: MaiIconRef,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        modifier =
            Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = MaiSize.touchTarget)
                .then(modifier),
        enabled = enabled,
    ) {
        MaiIcon(ref = icon, contentDescription = contentDescription)
    }
}

@Composable
private fun MaiButtonLabel(
    text: String,
    loading: Boolean,
) {
    if (!loading) {
        Text(text = text)
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(MaiComponentMetrics.buttonProgressSize),
            color = MaiColor.content,
            strokeWidth = MaiComponentMetrics.buttonProgressStroke,
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
        Text(text = text)
    }
}

@MaiPreviews
@Composable
private fun MaiButtonPreview() {
    MaiPreviewSurface {
        MaiButton(text = "保存", onClick = {})
        MaiButton(text = "取消", onClick = {}, style = MaiButtonStyle.Secondary)
        MaiButton(text = "查看详情", onClick = {}, style = MaiButtonStyle.Text)
        MaiButton(text = "保存中", onClick = {}, loading = true)
        MaiButton(text = "不可用", onClick = {}, enabled = false)
    }
}

@MaiPreviews
@Composable
private fun MaiIconButtonPreview() {
    MaiPreviewSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiIconButton(icon = MaiIcons.Action.add, contentDescription = "添加", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.edit, contentDescription = "编辑", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.delete, contentDescription = "删除", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.refresh, contentDescription = "刷新", onClick = {})
            MaiIconButton(icon = MaiIcons.Action.save, contentDescription = "保存", onClick = {}, enabled = false)
        }
    }
}

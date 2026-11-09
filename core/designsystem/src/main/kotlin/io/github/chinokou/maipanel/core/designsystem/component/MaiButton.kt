package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceStyled
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSize
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/** 按钮的四种样式。 */
public enum class MaiButtonStyle {
    /** 主要操作：主操作底色。 */
    Primary,

    /** 次要操作：键帽底色。 */
    Secondary,

    /** 文字按钮，用于低强调操作。 */
    Text,

    /** 危险操作：危险底色，用于不可撤销的确认。 */
    Danger,
}

/**
 * 按钮（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 主要、次要与危险样式自绘键帽：底座厚度取自 token，按下时底座收到按下厚度、内容下移；文字样式
 * 取排版令牌。触摸目标不小于 48dp；加载中禁用点击并显示进度指示。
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
    val active: Boolean = enabled && !loading
    val actionModifier: Modifier = modifier.minimumInteractiveComponentSize().heightIn(min = MaiSize.touchTarget)
    if (style == MaiButtonStyle.Text) {
        val textColor: Color = if (active) MaiColor.accentText else MaiColor.contentDisabled
        Row(
            modifier =
                actionModifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = LocalIndication.current,
                        enabled = active,
                        role = Role.Button,
                        onClick = onClick,
                    ).padding(horizontal = MaiSpacing.inline, vertical = MaiSpacing.field),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ButtonLabel(text = text, color = textColor, loading = loading)
        }
        return
    }
    val tokens = LocalMaiThemeTokens.current
    val fill: Color =
        when (style) {
            MaiButtonStyle.Primary -> MaiColor.primaryAction
            MaiButtonStyle.Secondary -> MaiColor.keycap
            MaiButtonStyle.Danger -> MaiColor.danger
            MaiButtonStyle.Text -> tokens.color.keycap
        }
    val side: Color =
        when (style) {
            MaiButtonStyle.Primary -> MaiColor.primaryActionSide
            MaiButtonStyle.Secondary -> MaiColor.keycapSide
            MaiButtonStyle.Danger -> MaiColor.dangerSide
            MaiButtonStyle.Text -> tokens.color.keycapSide
        }
    val onFill: Color =
        when (style) {
            MaiButtonStyle.Primary -> MaiColor.onPrimaryAction
            MaiButtonStyle.Secondary -> MaiColor.content
            MaiButtonStyle.Danger -> MaiColor.onDanger
            MaiButtonStyle.Text -> MaiColor.content
        }
    MaiSurfaceStyled(
        kind = MaiSurfaceKind.Keycap,
        modifier = actionModifier,
        onClick = onClick,
        enabled = active,
        interactive = true,
        fillColor = if (active) fill else fill.copy(alpha = DISABLED_ALPHA),
        sideColor = if (active) side else side.copy(alpha = DISABLED_ALPHA),
        contentPadding = PaddingValues(horizontal = MaiSpacing.card, vertical = MaiSpacing.inline),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            ButtonLabel(
                text = text,
                color = if (active) onFill else MaiColor.contentDisabled,
                loading = loading,
            )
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
    MaiSurfaceStyled(
        kind = MaiSurfaceKind.Keycap,
        modifier = modifier.minimumInteractiveComponentSize().heightIn(min = MaiSize.touchTarget),
        onClick = onClick,
        enabled = enabled,
        interactive = true,
        contentPadding = PaddingValues(MaiSpacing.field),
        contentAlignment = Alignment.Center,
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = contentDescription,
            tint = if (enabled) MaiColor.content else MaiColor.contentDisabled,
        )
    }
}

@Composable
private fun ButtonLabel(
    text: String,
    color: Color,
    loading: Boolean,
) {
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(MaiComponentMetrics.buttonProgressSize),
            color = color,
            strokeWidth = MaiComponentMetrics.buttonProgressStroke,
        )
        Spacer(modifier = Modifier.width(MaiSpacing.inline))
    }
    Text(
        text = text,
        style = MaiTypography.label.copy(color = color),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 不可用按钮的底色不透明度。 */
private const val DISABLED_ALPHA: Float = 0.38f

@MaiPreviews
@Composable
private fun MaiButtonPreview() {
    MaiPreviewSurface {
        MaiButton(text = "保存", onClick = {})
        MaiButton(text = "取消", onClick = {}, style = MaiButtonStyle.Secondary)
        MaiButton(text = "删除", onClick = {}, style = MaiButtonStyle.Danger)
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

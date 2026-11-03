package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.designsystem.token.MaiTypography

/** 文字的颜色取向，对应设计令牌的语义角色。 */
public enum class MaiTextTone {
    /** 主要文字。 */
    Content,

    /** 辅助文字。 */
    Secondary,

    /** 不可用文字。 */
    Disabled,

    /** 危险与错误文字。 */
    Danger,
}

/**
 * 文本。
 *
 * 样式取自 [MaiTypography] 的角色；颜色取自 [MaiColor] 的语义角色，调用方无法传入字面颜色。
 *
 * @param text 文字内容。
 * @param modifier 修饰符。
 * @param role 文字角色。
 * @param tone 颜色取向。
 * @param maxLines 最大行数。
 * @param overflow 截断方式。
 */
@Composable
public fun MaiText(
    text: String,
    modifier: Modifier = Modifier,
    role: MaiTextRole = MaiTextRole.Body,
    tone: MaiTextTone = MaiTextTone.Content,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Text(
        text = text,
        modifier = modifier,
        color = tone.color(),
        maxLines = maxLines,
        overflow = overflow,
        style = MaiTypography.style(role),
    )
}

/** 图标；纯装饰时 [contentDescription] 传 null，描述由可点击的父级给出。 */
@Composable
public fun MaiIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaiColor.content,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

@Composable
private fun MaiTextTone.color(): Color =
    when (this) {
        MaiTextTone.Content -> MaiColor.content
        MaiTextTone.Secondary -> MaiColor.contentSecondary
        MaiTextTone.Disabled -> MaiColor.contentDisabled
        MaiTextTone.Danger -> MaiColor.danger
    }

@MaiPreviews
@Composable
private fun MaiTextPreview() {
    MaiPreviewSurface {
        MaiText(text = "标题样式", role = MaiTextRole.Title)
        MaiText(text = "副标题样式", role = MaiTextRole.Subtitle)
        MaiText(text = "正文样式，用于说明一段较长的内容。", role = MaiTextRole.Body)
        MaiText(text = "辅助说明", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        MaiText(text = "1,234,567", role = MaiTextRole.Number)
        MaiText(text = "{\"status\":\"ok\"}", role = MaiTextRole.Code)
        MaiText(text = "不可用文字", tone = MaiTextTone.Disabled)
        MaiText(text = "危险文字", tone = MaiTextTone.Danger)
        MaiText(
            text = "这是一段非常长的文字，用于检查在窄窗口中换行与截断的表现，应当限制在指定的行数内。",
            maxLines = 2,
        )
    }
}

@MaiPreviews
@Composable
private fun MaiIconPreview() {
    MaiPreviewSurface {
        MaiIcon(imageVector = MaiIcons.Status.success, contentDescription = "成功")
        MaiIcon(imageVector = MaiIcons.Status.warning, contentDescription = "警告")
        MaiIcon(imageVector = MaiIcons.Status.error, contentDescription = "错误")
        MaiIcon(imageVector = MaiIcons.Status.info, contentDescription = "信息")
    }
}

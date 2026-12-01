package io.github.chinokou.maipanel.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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

    /** 强调色上的文字。 */
    OnAccent,

    /** 主操作按钮上的文字。 */
    OnPrimaryAction,

    /** 危险底色上的文字。 */
    OnDanger,

    /** 强调色作为文字使用。 */
    AccentText,

    /** 危险状态作为文字使用。 */
    DangerText,

    /** 成功状态作为文字使用。 */
    SuccessText,

    /** 警告状态作为文字使用。 */
    WarningText,

    /** 信息状态作为文字使用。 */
    InfoText,

    /** 下沉屏幕材质内的主文字。 */
    ScreenContent,

    /** 下沉屏幕材质内的次要文字。 */
    ScreenSecondary,

    /** 示波屏材质内的文字。 */
    ScopeContent,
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
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        color = tone.color(),
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        style = MaiTypography.style(role),
    )
}

/**
 * 富文本（支持内联链接与局部样式）；基础文字角色与默认颜色仍由设计令牌给出。
 */
@Composable
public fun MaiText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    role: MaiTextRole = MaiTextRole.Body,
    tone: MaiTextTone = MaiTextTone.Content,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        color = tone.color(),
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
        style = MaiTypography.style(role),
    )
}

@Composable
internal fun MaiColoredText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    role: MaiTextRole = MaiTextRole.Body,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        style = MaiTypography.style(role),
    )
}

@Composable
private fun MaiTextTone.color(): Color =
    when (this) {
        MaiTextTone.Content -> MaiColor.content
        MaiTextTone.Secondary -> MaiColor.contentSecondary
        MaiTextTone.Disabled -> MaiColor.contentDisabled
        MaiTextTone.Danger -> MaiColor.dangerText
        MaiTextTone.OnAccent -> MaiColor.onAccent
        MaiTextTone.OnPrimaryAction -> MaiColor.onPrimaryAction
        MaiTextTone.OnDanger -> MaiColor.onDanger
        MaiTextTone.AccentText -> MaiColor.accentText
        MaiTextTone.DangerText -> MaiColor.dangerText
        MaiTextTone.SuccessText -> MaiColor.successText
        MaiTextTone.WarningText -> MaiColor.warningText
        MaiTextTone.InfoText -> MaiColor.infoText
        MaiTextTone.ScreenContent -> MaiColor.screenText
        MaiTextTone.ScreenSecondary -> MaiColor.screenTextSecondary
        MaiTextTone.ScopeContent -> MaiColor.scopeText
    }

@MaiPreviews
@Composable
private fun MaiTextPreview() {
    MaiPreviewSurface {
        MaiText(text = "大标题样式", role = MaiTextRole.Display)
        MaiText(text = "标题样式", role = MaiTextRole.Title)
        MaiText(text = "副标题样式", role = MaiTextRole.Subtitle)
        MaiText(text = "正文样式，用于说明一段较长的内容。", role = MaiTextRole.Body)
        MaiText(text = "辅助说明", role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        MaiText(text = "按钮标签", role = MaiTextRole.Label)
        MaiText(text = "1,234,567", role = MaiTextRole.Number)
        MaiText(text = "12:34:56", role = MaiTextRole.Numeric)
        MaiText(text = "{\"status\":\"ok\"}", role = MaiTextRole.Code)
        MaiText(text = "不可用文字", tone = MaiTextTone.Disabled)
        MaiText(text = "危险文字", tone = MaiTextTone.DangerText)
        MaiText(
            text = "这是一段非常长的文字，用于检查在窄窗口中换行与截断的表现，应当限制在指定的行数内。",
            maxLines = 2,
        )
    }
}

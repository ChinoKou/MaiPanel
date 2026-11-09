package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle

/**
 * 文字样式令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 十个样式取 [MaiTypeTokens]：`display` 用于大标题，`title` 用于页面与卡片标题，`subtitle`
 * 用于分组标题，`body` 是正文，`input` 用于输入控件、比正文略大，`caption` 是辅助说明，`label`
 * 用于按钮与标签，`number` 是正文尺寸的等宽数字，`numeric` 是大号展示数字，`code` 使用等宽字体。
 */
public object MaiTypography {
    /** 页面大标题。 */
    public val display: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.display

    /** 页面与卡片标题。 */
    public val title: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.title

    /** 分组与小节标题。 */
    public val subtitle: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.subtitle

    /** 正文。 */
    public val body: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.body

    /** 输入控件的文字。 */
    public val input: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.input

    /** 辅助说明。 */
    public val caption: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.caption

    /** 按钮、标签与导航文字。 */
    public val label: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.label

    /** 数字：等宽数字，位数逐列固定，便于比较。 */
    public val number: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.number

    /** 大号展示数字：首页指标与运行时长。 */
    public val numeric: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.numeric

    /** 代码与原始数据：等宽字体。 */
    public val code: TextStyle
        @Composable get() = LocalMaiThemeTokens.current.type.code

    /** 按角色取文字样式。 */
    @Composable
    public fun style(role: MaiTextRole): TextStyle =
        when (role) {
            MaiTextRole.Display -> display
            MaiTextRole.Title -> title
            MaiTextRole.Subtitle -> subtitle
            MaiTextRole.Body -> body
            MaiTextRole.Caption -> caption
            MaiTextRole.Label -> label
            MaiTextRole.Number -> number
            MaiTextRole.Numeric -> numeric
            MaiTextRole.Code -> code
        }
}

/** 文字令牌的角色，供组件按语义选择样式。 */
public enum class MaiTextRole {
    Display,
    Title,
    Subtitle,
    Body,
    Caption,
    Label,
    Number,
    Numeric,
    Code,
}

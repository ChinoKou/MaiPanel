package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

/**
 * 文字样式令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 角色映射到 Material3 的 15 个标准角色：`title` 取 `titleLarge`，`subtitle` 取 `titleMedium`，
 * `body` 取 `bodyMedium`，`caption` 取 `labelSmall`。`number` 使用等宽数字，`code` 使用平台等宽字体。
 */
public object MaiTypography {
    /** 页面与卡片标题。 */
    public val title: TextStyle
        @Composable get() = MaterialTheme.typography.titleLarge

    /** 分组与小节标题。 */
    public val subtitle: TextStyle
        @Composable get() = MaterialTheme.typography.titleMedium

    /** 正文。 */
    public val body: TextStyle
        @Composable get() = MaterialTheme.typography.bodyMedium

    /** 辅助说明。 */
    public val caption: TextStyle
        @Composable get() = MaterialTheme.typography.labelSmall

    /** 数字：等宽数字，位数逐列固定，便于比较。 */
    public val number: TextStyle
        @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

    /** 代码与原始数据：平台等宽字体。 */
    public val code: TextStyle
        @Composable get() = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)

    /** 按角色取文字样式。 */
    @Composable
    public fun style(role: MaiTextRole): TextStyle =
        when (role) {
            MaiTextRole.Title -> title
            MaiTextRole.Subtitle -> subtitle
            MaiTextRole.Body -> body
            MaiTextRole.Caption -> caption
            MaiTextRole.Number -> number
            MaiTextRole.Code -> code
        }
}

/** 文字令牌的角色，供组件按语义选择样式。 */
public enum class MaiTextRole {
    Title,
    Subtitle,
    Body,
    Caption,
    Number,
    Code,
}

internal val maiMaterialTypography: Typography = Typography()

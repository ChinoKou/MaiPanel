package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.chinokou.maipanel.core.designsystem.theme.LocalMaiExtendedColors

/**
 * 界面颜色令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 前八个角色取 `MaterialTheme.colorScheme` 的对应角色；状态四色与六个领域色来自主题提供的
 * 扩展颜色，因此动态色彩与对比度方案切换时一起变化。界面代码只引用这里的角色，不写字面颜色。
 */
public object MaiColor {
    /** 页面底色。 */
    public val background: Color
        @Composable get() = MaterialTheme.colorScheme.background

    /** 卡片、面板等承载面上内容的底色。 */
    public val surface: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceContainer

    /** 次级承载面的底色，用于输入框与列表行的容器。 */
    public val surfaceVariant: Color
        @Composable get() = MaterialTheme.colorScheme.surfaceVariant

    /** 主要文字与图标。 */
    public val content: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface

    /** 辅助文字与说明。 */
    public val contentSecondary: Color
        @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

    /** 不可用状态的文字与图标。 */
    public val contentDisabled: Color
        @Composable get() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    /** 描边：输入框、卡片边界。 */
    public val border: Color
        @Composable get() = MaterialTheme.colorScheme.outline

    /** 分隔线。 */
    public val divider: Color
        @Composable get() = MaterialTheme.colorScheme.outlineVariant

    /** 成功状态色。 */
    public val success: Color
        @Composable get() = LocalMaiExtendedColors.current.success

    /** 警告状态色。 */
    public val warning: Color
        @Composable get() = LocalMaiExtendedColors.current.warning

    /** 危险与破坏性状态色。 */
    public val danger: Color
        @Composable get() = LocalMaiExtendedColors.current.danger

    /** 信息提示色。 */
    public val info: Color
        @Composable get() = LocalMaiExtendedColors.current.info

    /**
     * 六个领域的识别色，顺序固定为：连接、聊天、记忆、插件、监控、统计。
     *
     * 领域色只用于分类标记与图形元素，含义始终由文字与图标给出。
     */
    public val domains: List<Color>
        @Composable get() = LocalMaiExtendedColors.current.domains
}

/**
 * 主题提供的一组扩展颜色：状态四色与六个领域色。
 *
 * 这些角色不在 Material3 的 [androidx.compose.material3.ColorScheme] 内，由主题按对比度方案选取。
 */
public data class MaiExtendedColors(
    public val success: Color,
    public val warning: Color,
    public val danger: Color,
    public val info: Color,
    public val domains: List<Color>,
)

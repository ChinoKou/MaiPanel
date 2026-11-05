package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 界面颜色令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 全部角色取自 [LocalMaiThemeTokens]，主题切换与对比度方案切换时一起变化。界面代码只引用这里的
 * 角色，不写字面颜色。
 */
public object MaiColor {
    /** 页面底色。 */
    public val background: Color
        @Composable get() = LocalMaiThemeTokens.current.color.background

    /** 卡片、面板等承载面上内容的底色。 */
    public val surface: Color
        @Composable get() = LocalMaiThemeTokens.current.color.surface

    /** 下沉承载面的底色，用于输入框与列表行的容器；新代码使用这个名字。 */
    public val surfaceSunken: Color
        @Composable get() = LocalMaiThemeTokens.current.color.surfaceSunken

    /** [surfaceSunken] 的旧名，保留给既有调用点。 */
    public val surfaceVariant: Color
        @Composable get() = LocalMaiThemeTokens.current.color.surfaceSunken

    /** 主要文字与图标。 */
    public val content: Color
        @Composable get() = LocalMaiThemeTokens.current.color.content

    /** 辅助文字与说明。 */
    public val contentSecondary: Color
        @Composable get() = LocalMaiThemeTokens.current.color.contentSecondary

    /** 不可用状态的文字与图标。 */
    public val contentDisabled: Color
        @Composable get() = LocalMaiThemeTokens.current.color.contentDisabled

    /** 描边：输入框、卡片边界。 */
    public val border: Color
        @Composable get() = LocalMaiThemeTokens.current.color.border

    /** 分隔线。 */
    public val divider: Color
        @Composable get() = LocalMaiThemeTokens.current.color.divider

    /** 强调色：选中、焦点与指示。 */
    public val accent: Color
        @Composable get() = LocalMaiThemeTokens.current.color.accent

    /** 强调色上的文字与图标。 */
    public val onAccent: Color
        @Composable get() = LocalMaiThemeTokens.current.color.onAccent

    /** 强调色作为文字使用时的前景色。 */
    public val accentText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.accentText

    /** 选中指示。 */
    public val selectionIndicator: Color
        @Composable get() = LocalMaiThemeTokens.current.color.selectionIndicator

    /** 页面主操作按钮的底色。 */
    public val primaryAction: Color
        @Composable get() = LocalMaiThemeTokens.current.color.primaryAction

    /** 页面主操作按钮上的文字。 */
    public val onPrimaryAction: Color
        @Composable get() = LocalMaiThemeTokens.current.color.onPrimaryAction

    /** 危险与破坏性状态色，只作底色与指示灯。 */
    public val danger: Color
        @Composable get() = LocalMaiThemeTokens.current.color.danger

    /** 危险底色上的文字。 */
    public val onDanger: Color
        @Composable get() = LocalMaiThemeTokens.current.color.onDanger

    /** 危险状态作为文字使用时的前景色。 */
    public val dangerText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.dangerText

    /** 焦点轮廓。 */
    public val focusRing: Color
        @Composable get() = LocalMaiThemeTokens.current.color.focusRing

    /** 成功状态色。 */
    public val success: Color
        @Composable get() = LocalMaiThemeTokens.current.color.success

    /** 成功状态作为文字使用时的前景色。 */
    public val successText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.successText

    /** 警告状态色。 */
    public val warning: Color
        @Composable get() = LocalMaiThemeTokens.current.color.warning

    /** 警告状态作为文字使用时的前景色。 */
    public val warningText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.warningText

    /** 信息提示色。 */
    public val info: Color
        @Composable get() = LocalMaiThemeTokens.current.color.info

    /** 信息提示作为文字使用时的前景色。 */
    public val infoText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.infoText

    /** 键帽底色。 */
    public val keycap: Color
        @Composable get() = LocalMaiThemeTokens.current.color.keycap

    /** 键帽底座与侧面。 */
    public val keycapSide: Color
        @Composable get() = LocalMaiThemeTokens.current.color.keycapSide

    /** 键帽顶面高光。 */
    public val keycapHighlight: Color
        @Composable get() = LocalMaiThemeTokens.current.color.keycapHighlight

    /** 键帽悬停状态。 */
    public val keycapHover: Color
        @Composable get() = LocalMaiThemeTokens.current.color.keycapHover

    /** 强调键帽的底座。 */
    public val accentSide: Color
        @Composable get() = LocalMaiThemeTokens.current.color.accentSide

    /** 主操作键帽的底座。 */
    public val primaryActionSide: Color
        @Composable get() = LocalMaiThemeTokens.current.color.primaryActionSide

    /** 危险键帽的底座。 */
    public val dangerSide: Color
        @Composable get() = LocalMaiThemeTokens.current.color.dangerSide

    /** 下沉屏幕的底色。 */
    public val screen: Color
        @Composable get() = LocalMaiThemeTokens.current.color.screen

    /** 下沉屏幕上的文字。 */
    public val screenText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.screenText

    /** 下沉屏幕上的次要文字。 */
    public val screenTextSecondary: Color
        @Composable get() = LocalMaiThemeTokens.current.color.screenTextSecondary

    /** 示波屏的底色。 */
    public val scope: Color
        @Composable get() = LocalMaiThemeTokens.current.color.scope

    /** 示波屏上的文字。 */
    public val scopeText: Color
        @Composable get() = LocalMaiThemeTokens.current.color.scopeText

    /** 示波屏的网格线。 */
    public val scopeGrid: Color
        @Composable get() = LocalMaiThemeTokens.current.color.scopeGrid

    /** 下沉与嵌入处的投影。 */
    public val drop: Color
        @Composable get() = LocalMaiThemeTokens.current.color.drop

    /** 浮层的投影。 */
    public val floatShadow: Color
        @Composable get() = LocalMaiThemeTokens.current.color.floatShadow

    /** 内斜面的亮边。 */
    public val bevelBright: Color
        @Composable get() = LocalMaiThemeTokens.current.color.bevelBright

    /** 内斜面的暗边。 */
    public val bevelDark: Color
        @Composable get() = LocalMaiThemeTokens.current.color.bevelDark

    /**
     * 六个领域的识别色，顺序固定为：连接、聊天、记忆、插件、监控、统计。
     *
     * 领域色只用于分类标记与图形元素，含义始终由文字与图标给出。
     */
    public val domains: List<Color>
        @Composable get() = LocalMaiThemeTokens.current.color.domains
}

/**
 * 主题提供的一组扩展颜色：状态四色与六个领域色。
 *
 * 这些角色不在 Material3 的 `ColorScheme` 内，由主题按对比度方案选取。
 */
public data class MaiExtendedColors(
    public val success: Color,
    public val warning: Color,
    public val danger: Color,
    public val info: Color,
    public val domains: List<Color>,
)

package io.github.chinokou.maipanel.core.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * 大屏面板的外观（docs/ARCHITECTURE.md §10.3）。
 *
 * 底部面板在宽窗口改由右侧面板承载，面板的底色、遮罩色与圆角取自应用主题；没有提供时用 Material 主题的
 * 表面色与默认圆角。
 *
 * @param containerColor 面板底色。
 * @param scrimColor 面板之外遮罩的底色。
 * @param shape 面板圆角。
 * @param contentPadding 面板内容的内边距。
 */
public data class SidePanelAppearance(
    public val containerColor: Color,
    public val scrimColor: Color,
    public val shape: Shape,
    public val contentPadding: PaddingValues = PaddingValues(),
)

/** 当前主题下的大屏面板外观；为空时用 Material 主题的默认值。 */
public val LocalSidePanelAppearance: ProvidableCompositionLocal<SidePanelAppearance?> = staticCompositionLocalOf { null }

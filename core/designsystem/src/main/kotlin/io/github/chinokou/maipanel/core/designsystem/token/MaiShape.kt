package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind

/**
 * 形状令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 四档圆角取 [MaiDepthTokens] 的四个角值，`pill` 由 `pillPercent` 派生。承载面的形状由
 * [surface] 按种类给出：机壳是直角，面板取卡片圆角，屏幕、示波屏与键帽取字段圆角。
 */
public object MaiShape {
    /** 卡片。 */
    public val card: Shape
        @Composable get() = RoundedCornerShape(LocalMaiThemeTokens.current.depth.cornerMedium)

    /** 输入框与字段。 */
    public val field: Shape
        @Composable get() = RoundedCornerShape(LocalMaiThemeTokens.current.depth.cornerSmall)

    /** 状态标签与筛选芯片。 */
    public val pill: Shape
        @Composable get() = RoundedCornerShape(percent = LocalMaiThemeTokens.current.depth.pillPercent)

    /** 底部面板。 */
    public val sheet: Shape
        @Composable get() = RoundedCornerShape(LocalMaiThemeTokens.current.depth.cornerExtraLarge)

    /** 对话框。 */
    public val dialog: Shape
        @Composable get() = RoundedCornerShape(LocalMaiThemeTokens.current.depth.cornerExtraLarge)

    /** 承载面的形状（docs/ARCHITECTURE.md §11.4 第 2 条）。 */
    @Composable
    public fun surface(kind: MaiSurfaceKind): Shape =
        when (kind) {
            MaiSurfaceKind.Shell -> RectangleShape
            MaiSurfaceKind.Panel -> card
            MaiSurfaceKind.Screen -> field
            MaiSurfaceKind.Scope -> field
            MaiSurfaceKind.Keycap -> field
        }
}

/** 由 token 派生 Material3 的 `Shapes`；组件自己取 [MaiShape]，这里只供 Material 组件的默认值。 */
internal fun maiMaterialShapes(depth: MaiDepthTokens): Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(depth.cornerSmall),
        small = RoundedCornerShape(depth.cornerSmall),
        medium = RoundedCornerShape(depth.cornerMedium),
        large = RoundedCornerShape(depth.cornerLarge),
        extraLarge = RoundedCornerShape(depth.cornerExtraLarge),
    )

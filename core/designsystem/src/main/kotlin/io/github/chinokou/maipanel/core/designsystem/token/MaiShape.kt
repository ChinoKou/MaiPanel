package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * 形状令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 角色取自 Material3 的 `Shapes`，`pill` 为胶囊形状。
 */
public object MaiShape {
    /** 卡片。 */
    public val card: Shape
        @Composable get() = MaterialTheme.shapes.medium

    /** 输入框与字段。 */
    public val field: Shape
        @Composable get() = MaterialTheme.shapes.small

    /** 状态标签与筛选芯片。 */
    public val pill: Shape
        @Composable get() = RoundedCornerShape(percent = 50)

    /** 底部面板。 */
    public val sheet: Shape
        @Composable get() = MaterialTheme.shapes.extraLarge

    /** 对话框。 */
    public val dialog: Shape
        @Composable get() = MaterialTheme.shapes.extraLarge
}

internal val maiMaterialShapes: Shapes =
    Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

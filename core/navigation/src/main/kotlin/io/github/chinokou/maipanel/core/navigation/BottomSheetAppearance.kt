package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * 导航底部面板的外观（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 由外壳按主题 token 构造并向下提供；[BottomSheetSceneStrategy] 把它交给 `ModalBottomSheet`。
 * 页面内的 `MaiBottomSheet` 组件不读取本外观，两者不嵌套。
 *
 * @param shape 面板形状。
 * @param containerColor 面板容器色。
 * @param scrimColor 遮罩颜色。
 * @param dragHandle 拖拽条；为空时使用 Material3 的默认手柄。
 */
public data class BottomSheetAppearance(
    public val shape: Shape,
    public val containerColor: Color,
    public val scrimColor: Color,
    public val dragHandle: (@Composable () -> Unit)? = null,
)

/**
 * 当前外壳提供的导航底部面板外观。
 *
 * 默认值为空，此时场景策略使用 Material3 的默认外观；外壳在组合内提供按主题 token 构造的取值。
 */
public val LocalBottomSheetAppearance: ProvidableCompositionLocal<BottomSheetAppearance?> =
    staticCompositionLocalOf { null }

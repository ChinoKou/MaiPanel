package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.window.core.layout.WindowSizeClass
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing

/** 窗口宽度类别（docs/ARCHITECTURE.md §11.3 第 2 条）。 */
public enum class MaiWidthClass {
    /** 宽度小于 600dp。 */
    Compact,

    /** 宽度不小于 600dp 且小于 840dp。 */
    Medium,

    /** 宽度不小于 840dp。 */
    Expanded,
}

/** 页面与外壳共用的窗口类别。 */
public data class MaiWindowClass(
    public val width: MaiWidthClass,
    public val compactHeight: Boolean,
)

/**
 * 由 V2 断点判定当前窗口类别。
 *
 * 只用 V2：`currentWindowAdaptiveInfo()` 的 V1 断点会得到不同类别。
 */
@Composable
public fun currentMaiWindowClass(): MaiWindowClass {
    val sizeClass: WindowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val width: MaiWidthClass =
        when {
            sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND) -> MaiWidthClass.Expanded
            sizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) -> MaiWidthClass.Medium
            else -> MaiWidthClass.Compact
        }
    val compactHeight: Boolean =
        !sizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    return MaiWindowClass(width = width, compactHeight = compactHeight)
}

/** 顶部留白：高度为 compact 时取最小值，主要操作保持可见（docs/ARCHITECTURE.md §11.3 第 2 条）。 */
internal val MaiWindowClass.pageVerticalPadding: Dp
    @Composable get() = if (compactHeight) MaiSpacing.inline else MaiSpacing.page

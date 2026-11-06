package io.github.chinokou.maipanel.core.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 全局搜索的入口（docs/ARCHITECTURE.md §10.2）。
 *
 * 覆盖层与候选来源由应用外壳持有；首页顶部行只调用 [open]，不接触搜索实现。
 */
public interface GlobalSearchController {
    /** 打开全局搜索覆盖层。 */
    public fun open()
}

/**
 * 当前组合的全局搜索入口。
 *
 * 应用外壳提供实现；读取默认值属于装配缺陷，抛出 `IllegalStateException`。
 */
public val LocalGlobalSearch: ProvidableCompositionLocal<GlobalSearchController> =
    staticCompositionLocalOf {
        throw IllegalStateException("应用外壳必须提供 GlobalSearchController（docs/ARCHITECTURE.md §10.2）")
    }

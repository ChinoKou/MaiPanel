package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 导航器（docs/ARCHITECTURE.md §10.3）。
 *
 * 只在条目内容的 composable 中经 [LocalMaiNavigator] 读取：`entryProvider` 的 DSL 在外壳组合中
 * 构造，早于 LocalMaiNavigator 的提供。
 */
public interface MaiNavigator {
    /** 向当前顶层 back stack 前进；收到顶层 key 时转为切换顶层。 */
    public fun navigate(key: Destination)

    /** 切换到顶层目的地；[topLevel] 不在列表中时抛出 `IllegalArgumentException`。 */
    public fun select(topLevel: Destination)

    /** 返回一步；无法返回时返回 false。 */
    public fun goBack(): Boolean

    /** 是否还能返回。 */
    public fun canGoBack(): Boolean
}

/**
 * 当前组合的导航器。
 *
 * 外壳在 `Ready` 状态提供 [TopLevelNavigation]，其他状态提供 [SimpleNavigation]；
 * 读取默认值属于装配缺陷，抛出 `IllegalStateException`。
 */
public val LocalMaiNavigator: ProvidableCompositionLocal<MaiNavigator> =
    staticCompositionLocalOf {
        throw IllegalStateException("应用外壳必须提供 MaiNavigator（docs/ARCHITECTURE.md §10.3）")
    }

/**
 * 从任意顶层打开能力区域：先切到目录顶层，再进入区域页。
 *
 * 概览的固定入口与外壳抽屉用同一条路径，区域页进入功能目录顶层的 back stack。
 */
public fun MaiNavigator.openArea(
    catalog: Destination,
    entry: Destination,
) {
    select(catalog)
    navigate(entry)
}

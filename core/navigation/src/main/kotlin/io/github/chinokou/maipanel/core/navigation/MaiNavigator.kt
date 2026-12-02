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

    /** 回到当前顶层的根页面；已经在根页面时不做任何事。 */
    public fun popToStart()

    /**
     * [key] 是否是当前清单中的顶层目的地。
     *
     * 页面用它在"顶层"与"普通页面"两种形态之间选择返回按钮：顶层的根页面没有返回。
     */
    public fun isTopLevel(key: Destination): Boolean

    /**
     * 尝试执行离开当前界面的宿主动作（例如退出登录）；若当前活跃页面开启了离场守卫，则先触发确认再执行 [action]。
     */
    public fun requestLeave(action: () -> Unit)

    /** 清除已消费的顶层应用启动参数。 */
    public fun clearLaunchArgs(appId: String)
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

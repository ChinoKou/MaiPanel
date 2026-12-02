package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.ViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

/**
 * 单条 back stack 的导航器（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 顶层只有一个；[select] 只接受这个 key，[goBack] 在只剩起始 key 时返回 false。
 * 非 `Ready` 状态的应用外壳以它为 `LocalMaiNavigator` 提供。
 */
public class SimpleNavigation
    internal constructor(
        internal val profileKey: String,
        private val start: Destination,
        internal val backStack: NavBackStack<NavKey>,
    ) : MaiNavigator,
        NavigationLeaveHost {
        private val leaveGuards: LeaveGuardRegistry = LeaveGuardRegistry()

        /** 当前目的地，供外壳确认活动场景。 */
        public val currentEntry: Destination?
            get() = backStack.lastOrNull() as Destination?

        /** 当前最近一个非浮层内容页面，供外壳在弹出底部面板或对话框时保持底层页面顶栏与菜单状态。 */
        public val currentContentEntry: Destination?
            get() = activeContentEntry()

        private fun activeContentEntry(): Destination? =
            backStack.lastOrNull { entry -> entry !is OverlayDestination } as? Destination ?: currentEntry

        override fun registerLeaveGuard(
            key: Destination,
            onRequestLeave: (proceed: () -> Unit) -> Unit,
        ): AutoCloseable = leaveGuards.register(key = key, onRequestLeave = onRequestLeave)

        override fun leaveBack(): Boolean = goBack()

        override fun requestLeave(action: () -> Unit) {
            leaveGuards.runOrIntercept(activeKey = activeContentEntry(), action = action)
        }

        override fun navigate(key: Destination) {
            if (key !is OverlayDestination &&
                leaveGuards.interceptIfNeeded(activeKey = activeContentEntry()) { navigate(key) }
            ) {
                return
            }
            backStack.add(key)
        }

        override fun select(topLevel: Destination) {
            require(topLevel == start) { "单条 back stack 只有一个顶层目的地（docs/ARCHITECTURE.md §10.3）" }
        }

        override fun goBack(): Boolean {
            if (backStack.size <= 1) {
                return false
            }
            if (leaveGuards.interceptIfNeeded(activeKey = currentEntry) { goBack() }) {
                return true
            }
            backStack.removeLastOrNull()
            return true
        }

        override fun canGoBack(): Boolean = backStack.size > 1

        override fun popToStart() {
            if (backStack.size <= 1) {
                return
            }
            if (leaveGuards.interceptIfNeeded(activeKey = activeContentEntry()) { popToStart() }) {
                return
            }
            while (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }

        override fun isTopLevel(key: Destination): Boolean = key == start

        override fun clearLaunchArgs(appId: String): Unit = Unit
    }

/**
 * 取得单条 back stack 的导航器。
 *
 * @param profileKey 实例档案 id，参与保存键：切换实例时 back stack 重建。
 * @param start 起始目的地。
 */
@Composable
public fun rememberSimpleNavigation(
    profileKey: String,
    start: Destination,
): SimpleNavigation {
    val backStack: NavBackStack<NavKey> =
        key(profileKey, APP_NAVIGATION_SCHEMA) {
            rememberNavBackStack(start)
        }
    return remember(profileKey, start) {
        SimpleNavigation(profileKey = profileKey, start = start, backStack = backStack)
    }
}

/**
 * 交给 `NavDisplay(entries = ...)` 的条目，含保存状态的装饰器。
 *
 * @param entryProvider 条目构建函数。
 */
@Composable
public fun SimpleNavigation.navEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
    val wrappedProvider: (NavKey) -> NavEntry<NavKey> =
        rememberWrappedEntryProvider(leaveHost = this, entryProvider = entryProvider)
    return key(profileKey) {
        rememberDecoratedNavEntries(
            backStack = backStack,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator<NavKey>()),
            entryProvider = wrappedProvider,
        )
    }
}

/**
 * 交给 `NavDisplay(entries = ...)` 的条目，另加会话作用域的 ViewModelStore 装饰器。
 *
 * @param entryProvider 条目构建函数。
 * @param viewModelStoreOwner 会话作用域的 ViewModelStore 持有者。
 * @param viewModelScopeKey 会话 id 的字符串值；改变时清除条目级 ViewModel。
 */
@Composable
public fun SimpleNavigation.decoratedEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
    viewModelStoreOwner: ViewModelStoreOwner,
    viewModelScopeKey: String,
): List<NavEntry<NavKey>> {
    val wrappedProvider: (NavKey) -> NavEntry<NavKey> =
        rememberWrappedEntryProvider(leaveHost = this, entryProvider = entryProvider)
    return key(profileKey) {
        val saveableStateDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>()
        val viewModelDecorator: ViewModelStoreNavEntryDecorator<NavKey> =
            key(viewModelScopeKey) {
                rememberViewModelStoreNavEntryDecorator<NavKey>(viewModelStoreOwner = viewModelStoreOwner)
            }
        rememberDecoratedNavEntries(
            backStack = backStack,
            entryDecorators = listOf(saveableStateDecorator, viewModelDecorator),
            entryProvider = wrappedProvider,
        )
    }
}

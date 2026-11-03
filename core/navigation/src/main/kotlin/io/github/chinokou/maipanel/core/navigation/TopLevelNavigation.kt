package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.ViewModelStoreNavEntryDecorator
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer

/**
 * 多顶层的导航器（docs/ARCHITECTURE.md §10.3 第 3、5 条）。
 *
 * 每个顶层目的地一个 back stack，只经 [rememberTopLevelNavigation] 创建。
 * 每次切换实例时 [profileKey] 改变，全部 back stack 与当前顶层重建。
 */
public class TopLevelNavigation
    internal constructor(
        internal val profileKey: String,
        internal val start: Destination,
        public val topLevels: List<Destination>,
        internal val backStacks: Map<Destination, NavBackStack<NavKey>>,
        private val currentTopLevel: MutableState<Destination>,
    ) : MaiNavigator {
        /** 当前顶层目的地。 */
        public val current: Destination
            get() = currentTopLevel.value

        /** 当前顶层 back stack 的最后一项。 */
        public val currentEntry: Destination?
            get() = backStacks.getValue(current).lastOrNull() as Destination?

        override fun navigate(key: Destination) {
            if (topLevels.contains(key)) {
                select(key)
                return
            }
            backStacks.getValue(current).add(key)
        }

        override fun select(topLevel: Destination) {
            require(topLevels.contains(topLevel)) {
                "顶层目的地列表中没有 $topLevel（docs/ARCHITECTURE.md §10.3）"
            }
            currentTopLevel.value = topLevel
        }

        override fun goBack(): Boolean {
            val backStack: NavBackStack<NavKey> = backStacks.getValue(current)
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
                return true
            }
            // 跨顶层返回不交给系统：非起始顶层只剩起始 key 时切回起始顶层。
            if (current != start) {
                select(start)
                return true
            }
            return false
        }

        override fun canGoBack(): Boolean = backStacks.getValue(current).size > 1 || current != start
    }

/**
 * 取得多顶层导航器。
 *
 * 每个顶层 back stack 在 `key(profileKey, 顶层)` 内创建：切换实例时全部重建。
 *
 * @param profileKey 实例档案 id。
 * @param start 起始顶层目的地，必须是 [topLevels] 中的一项。
 * @param topLevels 全部顶层目的地。
 */
@Composable
public fun rememberTopLevelNavigation(
    profileKey: String,
    start: Destination,
    topLevels: List<Destination>,
): TopLevelNavigation {
    require(topLevels.contains(start)) { "起始目的地必须出现在顶层目的地列表中（docs/ARCHITECTURE.md §10.3）" }
    val currentTopLevel: MutableState<Destination> =
        key(profileKey) {
            rememberSerializable(stateSerializer = NavKeySerializer<Destination>()) {
                mutableStateOf(start)
            }
        }
    val backStacks: Map<Destination, NavBackStack<NavKey>> =
        topLevels.associateWith { topLevel ->
            key(profileKey, topLevel) {
                rememberNavBackStack(topLevel)
            }
        }
    return remember(profileKey, start, topLevels) {
        TopLevelNavigation(
            profileKey = profileKey,
            start = start,
            topLevels = topLevels,
            backStacks = backStacks,
            currentTopLevel = currentTopLevel,
        )
    }
}

/**
 * 交给 `NavDisplay(entries = ...)` 的条目（docs/ARCHITECTURE.md §10.3 第 3、5 条）。
 *
 * 每个顶层 back stack 各建一组装饰器，只把起始顶层与当前顶层的条目交给 `NavDisplay`，
 * 其余顶层的状态仍然保留。只有 ViewModel 装饰器放在 `key(viewModelScopeKey)` 内：
 * 换会话清除 ViewModel，保存状态与 back stack 不随会话变化。
 *
 * @param entryProvider 条目构建函数。
 * @param viewModelStoreOwner 会话作用域的 ViewModelStore 持有者。
 * @param viewModelScopeKey 会话 id 的字符串值。
 */
@Composable
public fun TopLevelNavigation.decoratedEntries(
    entryProvider: (NavKey) -> NavEntry<NavKey>,
    viewModelStoreOwner: ViewModelStoreOwner,
    viewModelScopeKey: String,
): List<NavEntry<NavKey>> {
    val decoratedByTopLevel: Map<Destination, List<NavEntry<NavKey>>> =
        backStacks.mapValues { (topLevel, backStack) ->
            key(profileKey, topLevel) {
                val saveableStateDecorator = rememberSaveableStateHolderNavEntryDecorator<NavKey>()
                val viewModelDecorator: ViewModelStoreNavEntryDecorator<NavKey> =
                    key(viewModelScopeKey) {
                        rememberViewModelStoreNavEntryDecorator<NavKey>(viewModelStoreOwner = viewModelStoreOwner)
                    }
                rememberDecoratedNavEntries(
                    backStack = backStack,
                    entryDecorators = listOf(saveableStateDecorator, viewModelDecorator),
                    entryProvider = entryProvider,
                )
            }
        }
    val inUse: List<Destination> = if (current == start) listOf(start) else listOf(start, current)
    return inUse.flatMap { topLevel -> decoratedByTopLevel.getValue(topLevel) }
}

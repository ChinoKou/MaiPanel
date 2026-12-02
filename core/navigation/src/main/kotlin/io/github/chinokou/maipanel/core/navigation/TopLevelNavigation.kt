package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.snapshots.SnapshotStateMap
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
import io.github.chinokou.maipanel.core.navigation.apps.AppDestination

/**
 * 多顶层的导航器（docs/ARCHITECTURE.md §10.3 第 3、5 条）。
 *
 * 每个顶层目的地一个 back stack，只经 [rememberTopLevelNavigation] 创建。
 * 每次切换实例时 [profileKey] 改变，全部 back stack 与当前顶层重建。
 *
 * 顶层清单来自底栏挂载（首页固定在最前），清单变化时条目随之增删；同一个 key 不能同时出现在两份
 * 返回记录里，挂载时由 [rememberTopLevelNavigation] 把它从其他顶层的返回记录中移除。
 *
 * 保存的当前顶层可能来自旧版本（例如已取消的概览或功能目录顶层）：[current] 读取时按
 * [topLevels] 校验，不在清单中的保存值以起始顶层代替，修复后的值由组合用 `SideEffect` 写回。
 */
public class TopLevelNavigation
    internal constructor(
        internal val profileKey: String,
        internal val start: Destination,
        public val topLevels: List<Destination>,
        internal val backStacks: Map<Destination, NavBackStack<NavKey>>,
        private val savedTopLevel: MutableState<Destination>,
    ) : MaiNavigator,
        NavigationLeaveHost {
        /** 正在收起动画中的底部面板；同一面板在收起完成前忽略新的打开请求。 */
        private val closingOverlays: MutableSet<Destination> = mutableSetOf()

        /** 离场守卫注册表：切换顶层、返回或打开非浮层页面前询问当前活跃条目。 */
        private val leaveGuards: LeaveGuardRegistry = LeaveGuardRegistry()

        /** 已挂载顶层应用在收到带参跳转或通知时暂存的最新启动参数。 */
        private val topLevelLaunchArgs: SnapshotStateMap<String, Map<String, String>> = mutableStateMapOf()

        /** 读取顶层应用当前收到的最新启动参数；无参数时为空表。 */
        public fun launchArgsFor(appId: String): Map<String, String> = topLevelLaunchArgs[appId].orEmpty()

        /** 清除已消费的顶层应用启动参数。 */
        override fun clearLaunchArgs(appId: String) {
            topLevelLaunchArgs.remove(appId)
        }

        private fun matchingTopLevelApp(key: Destination): AppDestination? {
            if (key !is AppDestination) return null
            return topLevels.firstOrNull { root -> root is AppDestination && root.appId == key.appId } as? AppDestination
        }

        /** 当前顶层目的地；保存值不在 [topLevels] 中时是 [start]。 */
        public val current: Destination
            get() = savedTopLevel.value.takeIf { saved -> topLevels.contains(saved) } ?: start

        /** 当前顶层 back stack 的最后一项。 */
        public val currentEntry: Destination?
            get() = backStacks.getValue(current).lastOrNull() as Destination?

        /** 当前顶层最近一个非浮层内容页面，供外壳在弹出底部面板或对话框时保持底层页面顶栏与菜单状态。 */
        public val currentContentEntry: Destination?
            get() = activeContentEntry()

        private fun activeContentEntry(): Destination? =
            backStacks[current]?.lastOrNull { entry -> entry !is OverlayDestination } as? Destination ?: currentEntry

        override fun registerLeaveGuard(
            key: Destination,
            onRequestLeave: (proceed: () -> Unit) -> Unit,
        ): AutoCloseable = leaveGuards.register(key = key, onRequestLeave = onRequestLeave)

        override fun leaveBack(): Boolean = goBack()

        override fun requestLeave(action: () -> Unit) {
            leaveGuards.runOrIntercept(activeKey = activeContentEntry(), action = action)
        }

        override fun navigate(key: Destination) {
            val topLevelApp: AppDestination? = matchingTopLevelApp(key)
            if (topLevelApp != null) {
                val incomingArgs: Map<String, String> = (key as AppDestination).args
                if (incomingArgs.isNotEmpty()) {
                    topLevelLaunchArgs[topLevelApp.appId] = incomingArgs
                }
                if (topLevelApp == current) {
                    popToStart()
                } else {
                    select(topLevelApp)
                }
                return
            }
            if (topLevels.contains(key)) {
                if (key == current) {
                    popToStart()
                } else {
                    select(key)
                }
                return
            }
            val backStack: NavBackStack<NavKey> = backStacks.getValue(current)
            if (backStack.lastOrNull() == key) {
                return
            }
            if (key is BottomSheetDestination && (key in backStack || key in closingOverlays)) {
                return
            }
            if (key !is OverlayDestination &&
                leaveGuards.interceptIfNeeded(activeKey = activeContentEntry()) { navigate(key) }
            ) {
                return
            }
            backStack.add(key)
        }

        override fun select(topLevel: Destination) {
            require(topLevels.contains(topLevel)) {
                "顶层目的地列表中没有 $topLevel（docs/ARCHITECTURE.md §10.3）"
            }
            if (topLevel == current) {
                return
            }
            if (leaveGuards.interceptIfNeeded(activeKey = activeContentEntry()) { select(topLevel) }) {
                return
            }
            savedTopLevel.value = topLevel
        }

        /**
         * 切换到 [destination] 并显示它的入口页面（docs/ARCHITECTURE.md §10.2）。
         *
         * 侧导航的每一行是一个位置：点击后先清掉这条返回记录上的其他页面，再切换过去，之前打开的页面
         * 不再挡住入口。未挂载的目的地没有顶层返回记录，按普通页面压入当前顶层。
         *
         * 只有正在渲染的顶层记录里的底部面板需要登记"收起中"：它的场景会离开组合并清除登记。其他顶层
         * 记录没有被渲染，条目从未进入组合，登记之后不会有场景离开组合来清除。
         *
         * @param destination 目标位置。
         */
        public fun selectRoot(destination: Destination) {
            val matchedTopLevelApp: AppDestination? = matchingTopLevelApp(destination)
            val resolvedRoot: Destination = matchedTopLevelApp ?: destination
            if (matchedTopLevelApp != null && destination is AppDestination && destination.args.isNotEmpty()) {
                topLevelLaunchArgs[matchedTopLevelApp.appId] = destination.args
            }
            if (!topLevels.contains(resolvedRoot)) {
                navigate(destination)
                return
            }
            val backStack: NavBackStack<NavKey> = backStacks.getValue(resolvedRoot)
            if (resolvedRoot == current && backStack.size <= 1) {
                return
            }
            if (leaveGuards.interceptIfNeeded(activeKey = activeContentEntry()) { selectRoot(destination) }) {
                return
            }
            val rendered: Boolean = resolvedRoot == current
            while (backStack.size > 1) {
                val removed: NavKey? = backStack.lastOrNull()
                if (rendered) {
                    markClosing(removed)
                }
                backStack.removeLastOrNull()
            }
            savedTopLevel.value = resolvedRoot
        }

        override fun goBack(): Boolean {
            val backStack: NavBackStack<NavKey> = backStacks.getValue(current)
            if (backStack.size > 1) {
                val top: Destination? = backStack.lastOrNull() as? Destination
                if (leaveGuards.interceptIfNeeded(activeKey = top) { goBack() }) {
                    return true
                }
                markClosing(backStack.lastOrNull())
                backStack.removeLastOrNull()
                return true
            }
            // 跨顶层返回不交给系统：非起始顶层只剩起始 key 时切回起始顶层。
            if (current != start) {
                val top: Destination? = currentEntry
                if (leaveGuards.interceptIfNeeded(activeKey = top) { goBack() }) {
                    return true
                }
                savedTopLevel.value = start
                return true
            }
            return false
        }

        override fun canGoBack(): Boolean = backStacks.getValue(current).size > 1 || current != start

        override fun popToStart() {
            val backStack: NavBackStack<NavKey> = backStacks.getValue(current)
            if (backStack.size <= 1) {
                return
            }
            if (leaveGuards.interceptIfNeeded(activeKey = activeContentEntry()) { popToStart() }) {
                return
            }
            while (backStack.size > 1) {
                markClosing(backStack.lastOrNull())
                backStack.removeLastOrNull()
            }
        }

        override fun isTopLevel(key: Destination): Boolean = topLevels.contains(key)

        /**
         * [key] 是否是渲染中的顶层根页面。
         *
         * 浮层条目压在同一条返回记录里，但它们不改变下方页面的身份：记录里只有 [key] 本身与浮层条目时
         * 仍算根页面。普通二级页面出现在记录里时不算根页面（docs/ARCHITECTURE.md §10.2）。
         */
        public fun isTopLevelRoot(key: Destination): Boolean {
            if (!topLevels.contains(key)) {
                return false
            }
            val backStack: NavBackStack<NavKey> = backStacks[key] ?: return false
            return backStack.drop(1).none { entry -> entry !is OverlayDestination }
        }

        /**
         * 底部面板场景离开组合后的通知。
         *
         * 记录中的面板条目在收起动画开始时就已移除，动画结束、场景离开组合后才收到这里的清除；下一次
         * 打开请求从这时起生效。
         */
        public fun onOverlaySceneRemoved(key: Destination) {
            closingOverlays -= key
        }

        /** 记录刚被移除的底部面板条目；其他条目不影响打开请求。 */
        private fun markClosing(removed: NavKey?) {
            if (removed is BottomSheetDestination) {
                closingOverlays += removed
            }
        }

        /** 自动诊断保存当前导航位置；不改变任何目的地。 */
        public fun snapshot(): TopLevelNavigationSnapshot =
            TopLevelNavigationSnapshot(
                selected = current,
                entries = backStacks.mapValues { (_, entries) -> entries.map { entry -> entry as Destination } },
            )

        /** 诊断结束恢复保存的导航，顶层清单变化属于本次恢复的不变量破坏。 */
        public fun restore(snapshot: TopLevelNavigationSnapshot) {
            check(snapshot.entries.keys == backStacks.keys)
            snapshot.entries.forEach { (topLevel, savedEntries) ->
                val entries = backStacks.getValue(topLevel)
                if (entries.toList() != savedEntries) {
                    entries.clear()
                    entries.addAll(savedEntries)
                }
            }
            savedTopLevel.value = snapshot.selected
        }
    }

/** 保存同一实例内的全部顶层页面与当前选择，不包含业务输入。 */
public data class TopLevelNavigationSnapshot(
    public val selected: Destination,
    public val entries: Map<Destination, List<Destination>>,
)

/**
 * 取得多顶层导航器。
 *
 * 每个顶层 back stack 在 `key(profileKey, 顶层)` 内创建：切换实例时全部重建。保存的当前顶层不在
 * [topLevels] 中时使用 [start]，并用 `SideEffect` 写回，恢复校验只在这里实现一次。
 *
 * 顶层清单变化时，新增的顶层若已经作为普通页面出现在其他顶层的返回记录中，把它们的同 key 条目移除：
 * 同一个 key 不能同时出现在两份返回记录里（`decoratedEntries` 同时交出起始顶层与当前顶层，重复的
 * 场景 key 会冲突）。移除顶层不清理其他记录，这类页面继续作为普通页面存在。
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
    val savedTopLevel: MutableState<Destination> =
        key(profileKey, APP_NAVIGATION_SCHEMA) {
            rememberSerializable(stateSerializer = NavKeySerializer<Destination>()) {
                mutableStateOf(start)
            }
        }
    val backStacks: Map<Destination, NavBackStack<NavKey>> =
        topLevels.associateWith { topLevel ->
            key(profileKey, topLevel, APP_NAVIGATION_SCHEMA) {
                rememberNavBackStack(topLevel)
            }
        }
    val previousTopLevels: MutableState<List<Destination>> =
        key(profileKey) {
            remember { mutableStateOf(topLevels) }
        }
    val navigation: TopLevelNavigation =
        remember(profileKey, start, topLevels) {
            TopLevelNavigation(
                profileKey = profileKey,
                start = start,
                topLevels = topLevels,
                backStacks = backStacks,
                savedTopLevel = savedTopLevel,
            )
        }
    val effective: Destination = navigation.current
    SideEffect {
        removeDuplicatedTopLevelEntries(backStacks = backStacks, topLevels = topLevels, previous = previousTopLevels.value)
        previousTopLevels.value = topLevels
        if (savedTopLevel.value != effective) {
            savedTopLevel.value = effective
        }
    }
    return navigation
}

/**
 * 把新增为顶层的 key 从其他顶层的返回记录中移除（docs/ARCHITECTURE.md §10.3 第 3 条）。
 *
 * 新增顶层自己的返回记录只含它的入口，不做处理；[previous] 与 [topLevels] 的差集就是本次新增的顶层。
 */
private fun removeDuplicatedTopLevelEntries(
    backStacks: Map<Destination, NavBackStack<NavKey>>,
    topLevels: List<Destination>,
    previous: List<Destination>,
) {
    val added: Set<Destination> = topLevels.toSet() - previous.toSet()
    if (added.isEmpty()) {
        return
    }
    backStacks.forEach { (topLevel, backStack) ->
        if (topLevel in added) {
            return@forEach
        }
        val duplicated: List<NavKey> = backStack.filter { entry -> entry in added }
        duplicated.forEach { entry -> backStack.remove(entry) }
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
    val wrappedProvider: (NavKey) -> NavEntry<NavKey> =
        rememberWrappedEntryProvider(leaveHost = this, entryProvider = entryProvider)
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
                    entryProvider = wrappedProvider,
                )
            }
        }
    val inUse: List<Destination> = if (current == start) listOf(start) else listOf(start, current)
    return inUse.flatMap { topLevel -> decoratedByTopLevel.getValue(topLevel) }
}

package io.github.chinokou.maipanel.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey

/**
 * 导航条目的离场守卫宿主（docs/ARCHITECTURE.md §10.3）。
 *
 * 条目内容通过 [NavigationLeaveEffect] 注册守卫；当导航器收到离开当前页的请求时，
 * 先由当前活跃条目的守卫决定继续执行还是暂停并向用户确认。
 */
public interface NavigationLeaveHost {
    /**
     * 为 [key] 登记离场守卫，返回值用于在不再拦截或页面退出组合时注销。
     */
    public fun registerLeaveGuard(
        key: Destination,
        onRequestLeave: (proceed: () -> Unit) -> Unit,
    ): AutoCloseable

    /** 触发一次与返回等价的导航离场尝试。 */
    public fun leaveBack(): Boolean
}

/** 当前导航容器提供的离场守卫宿主；预览与无宿主测试环境下为空。 */
public val LocalNavigationLeaveHost: ProvidableCompositionLocal<NavigationLeaveHost?> = staticCompositionLocalOf { null }

/** 当前正在渲染的导航条目目的地；预览与无宿主测试环境下为空。 */
public val LocalNavigationDestination: ProvidableCompositionLocal<Destination?> = staticCompositionLocalOf { null }

/** 宿主页面所在窗口的生命周期所有者，与单个导航条目的过渡生命周期区分（docs/ARCHITECTURE.md §11.6 第 7 条）。 */
public val LocalHostLifecycleOwner: ProvidableCompositionLocal<LifecycleOwner?> = staticCompositionLocalOf { null }

/**
 * 离场守卫表：按目的地标识登记回调，并在执行 `proceed` 期间临时放行当前页面以避免重复拦截。
 */
internal class LeaveGuardRegistry {
    private class Registration(
        val token: Long,
        val onRequestLeave: (proceed: () -> Unit) -> Unit,
    )

    private var nextToken: Long = 0L
    private val guards: MutableMap<Destination, Registration> = mutableMapOf()
    private var bypassingDestination: Destination? = null

    fun register(
        key: Destination,
        onRequestLeave: (proceed: () -> Unit) -> Unit,
    ): AutoCloseable {
        val token: Long = ++nextToken
        guards[key] = Registration(token = token, onRequestLeave = onRequestLeave)
        return AutoCloseable {
            if (guards[key]?.token == token) {
                guards.remove(key)
            }
        }
    }

    /**
     * 若 [activeKey] 已登记守卫且未处于本次确认放行中，则挂起 [proceedAction] 并回调页面，返回 `true`。
     */
    fun interceptIfNeeded(
        activeKey: Destination?,
        proceedAction: () -> Unit,
    ): Boolean {
        val key: Destination = activeKey ?: return false
        if (bypassingDestination == key) {
            return false
        }
        val registration: Registration = guards[key] ?: return false
        val proceed: () -> Unit = {
            val previous: Destination? = bypassingDestination
            bypassingDestination = key
            try {
                proceedAction()
            } finally {
                bypassingDestination = previous
            }
        }
        registration.onRequestLeave(proceed)
        return true
    }

    /** 未被守卫拦截时直接执行 [action]，否则交给守卫并在确认后执行。 */
    fun runOrIntercept(
        activeKey: Destination?,
        action: () -> Unit,
    ) {
        if (!interceptIfNeeded(activeKey = activeKey, proceedAction = action)) {
            action()
        }
    }
}

/** 包装导航条目以提供动态读取的 [LocalNavigationLeaveHost]、[LocalNavigationDestination] 与 [LocalHostLifecycleOwner]。 */
@Composable
internal fun rememberWrappedEntryProvider(
    leaveHost: NavigationLeaveHost,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): (NavKey) -> NavEntry<NavKey> {
    val hostState: State<NavigationLeaveHost> = rememberUpdatedState(leaveHost)
    val lifecycleOwnerState: State<LifecycleOwner> =
        rememberUpdatedState(LocalHostLifecycleOwner.current ?: LocalLifecycleOwner.current)
    val providerState: State<(NavKey) -> NavEntry<NavKey>> = rememberUpdatedState(entryProvider)
    return remember {
        { key ->
            val base: NavEntry<NavKey> = providerState.value(key)
            val destination: Destination? = key as? Destination
            if (destination == null) {
                base
            } else {
                NavEntry(
                    key = key,
                    contentKey = base.contentKey,
                    metadata = base.metadata,
                ) {
                    CompositionLocalProvider(
                        LocalNavigationLeaveHost provides hostState.value,
                        LocalNavigationDestination provides destination,
                        LocalHostLifecycleOwner provides lifecycleOwnerState.value,
                    ) {
                        base.Content()
                    }
                }
            }
        }
    }
}

/**
 * 为当前页面接入统一的离场与系统返回守卫（docs/ARCHITECTURE.md §10.3）。
 *
 * 当 [enabled] 为 `true` 时：
 * 1. 向 [LocalNavigationLeaveHost] 登记守卫，拦截顶层切换、返回、打开其他应用、菜单及全局搜索跳转与退出动作；
 * 2. 启用 [BackHandler]，系统返回同样触发 [onRequestLeave]。
 *
 * 页面应在用户确认放弃修改并清理草稿后调用传入 `onRequestLeave` 的 `proceed` 完成原定离开目标。
 *
 * @param enabled 当前是否存在需要拦截离场的未保存或提交状态。
 * @param onRequestLeave 触发离场确认时的回调，参数 `proceed` 用于执行原本被拦截的导航目标。
 */
@Composable
public fun NavigationLeaveEffect(
    enabled: Boolean,
    onRequestLeave: (proceed: () -> Unit) -> Unit,
) {
    val leaveHost: NavigationLeaveHost? = LocalNavigationLeaveHost.current
    val destination: Destination? = LocalNavigationDestination.current
    val latestOnRequestLeave: (proceed: () -> Unit) -> Unit by rememberUpdatedState(onRequestLeave)

    DisposableEffect(leaveHost, destination, enabled) {
        val registration: AutoCloseable? =
            if (enabled && leaveHost != null && destination != null) {
                leaveHost.registerLeaveGuard(destination) { proceed -> latestOnRequestLeave(proceed) }
            } else {
                null
            }
        onDispose { registration?.close() }
    }

    BackHandler(enabled = enabled) {
        if (leaveHost != null && destination != null) {
            leaveHost.leaveBack()
        } else {
            latestOnRequestLeave {}
        }
    }
}

/**
 * 监听宿主窗口进入后台事件（`Lifecycle.Event.ON_PAUSE`），不随页面切换或过渡触发（docs/ARCHITECTURE.md §11.6 第 7 条）。
 */
@Composable
public fun AppBackgroundEffect(
    enabled: Boolean = true,
    onBackground: () -> Unit,
) {
    val hostLifecycleOwner: LifecycleOwner = LocalHostLifecycleOwner.current ?: LocalLifecycleOwner.current
    val latestOnBackground: () -> Unit by rememberUpdatedState(onBackground)

    DisposableEffect(hostLifecycleOwner, enabled) {
        if (!enabled) {
            onDispose {}
        } else {
            val observer =
                LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_PAUSE) {
                        latestOnBackground()
                    }
                }
            hostLifecycleOwner.lifecycle.addObserver(observer)
            onDispose { hostLifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }
}

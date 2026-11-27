package io.github.chinokou.maipanel.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 顶层根场景底部导航栏显隐协调控制器（docs/ARCHITECTURE.md §10.2）。
 *
 * 挂载在底栏的顶层应用深入内部二级子页时，经 [ShellBottomBarEffect] 请求暂时收起底部导航栏，
 * 退出二级子页或离开页面时释放令牌自动恢复。
 */
public interface ShellBottomBarController {
    /** 登记一条底栏隐藏请求，返回释放句柄。 */
    public fun acquireHidden(): AutoCloseable
}

/** 当前导航场景提供的底栏显隐控制器；预览、宽屏与非根场景环境下为空。 */
public val LocalShellBottomBarController: ProvidableCompositionLocal<ShellBottomBarController?> =
    staticCompositionLocalOf { null }

/**
 * 单个顶层导航场景的底栏隐藏状态托管对象。
 *
 * 采用唯一令牌计数管理多处并发隐藏请求，避免页内转场过渡期间的释放顺序互相覆盖。
 */
@Stable
public class ShellBottomBarVisibilityState : ShellBottomBarController {
    private var nextToken: Long = 0L
    private val activeTokens: LinkedHashSet<Long> = LinkedHashSet()

    /** 当前是否应隐藏宿主底部导航栏。 */
    public var isHidden: Boolean by mutableStateOf(false)
        private set

    override fun acquireHidden(): AutoCloseable {
        val token: Long = ++nextToken
        activeTokens += token
        isHidden = true
        return AutoCloseable {
            if (activeTokens.remove(token)) {
                isHidden = activeTokens.isNotEmpty()
            }
        }
    }
}

/**
 * 在 [hidden] 为 `true` 期间请求当前顶层场景收起宿主底部导航栏，条件恢复或离开组合树时自动释放。
 */
@Composable
public fun ShellBottomBarEffect(hidden: Boolean) {
    val controller: ShellBottomBarController? = LocalShellBottomBarController.current
    DisposableEffect(controller, hidden) {
        val handle: AutoCloseable? = if (hidden) controller?.acquireHidden() else null
        onDispose { handle?.close() }
    }
}

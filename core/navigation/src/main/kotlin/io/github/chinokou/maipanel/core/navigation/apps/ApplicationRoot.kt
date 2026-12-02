package io.github.chinokou.maipanel.core.navigation.apps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import kotlinx.serialization.Serializable

/**
 * 可由能力注册表独立启动、固定到底栏或从通知拉起的应用根目的地契约（docs/ARCHITECTURE.md §10.2）。
 *
 * 各功能模块直接通过 [AppDestination] 与 [panelApplication] 声明自己的应用标识与界面内容，
 * 不再为每个应用在 `core:navigation` 单独增设 `.kt` 文件。
 */
public interface ApplicationRoot : Destination

/**
 * 全部应用模块共用的统一导航目的地，由宿主按 [appId] 分发给对应 [PanelApplication]。
 *
 * [args] 用于跨应用跳转或点击通知时向目标应用传递初始定位参数（如会话 ID、推理记录阶段与 stem），
 * 宿主在组合中经 [LocalAppLaunchArgs] 暴露给目标页面。
 */
@Serializable
public data class AppDestination(
    public val appId: String,
    public val args: Map<String, String> = emptyMap(),
) : ApplicationRoot

/** 跨应用跳转与通知直达约定的参数键常量。 */
public object AppLaunchKeys {
    public const val TAB_ID: String = "tabId"
    public const val SESSION_ID: String = "sessionId"
    public const val STAGE: String = "stage"
    public const val STEM: String = "stem"
    public const val PANEL: String = "panel"
    public const val PAGE_ID: String = "pageId"
    public const val BLOCK_ID: String = "blockId"
    public const val TASK_NAME: String = "taskName"
    public const val LAUNCH_TOKEN: String = "launchToken"
    public const val RETURN_TO_APP: String = "returnToApp"
    public const val RETURN_SESSION_ID: String = "returnSessionId"
    public const val RETURN_TAB_ID: String = "returnTabId"
}

/** 由应用宿主为当前渲染的 [AppDestination] 注入的启动参数；无参数时为空表。 */
public val LocalAppLaunchArgs: ProvidableCompositionLocal<Map<String, String>> =
    compositionLocalOf { emptyMap() }

/**
 * 一次性消费由宿主经 [LocalAppLaunchArgs] 注入的应用启动参数。
 *
 * 按稳定参数签名去重，防止旋转重建或普通路由重组合时重复触发 [onConsume]；消费后自动调用
 * [MaiNavigator.clearLaunchArgs] 清理顶层暂存参数，并在参数清空后复位去重签名以支持后续同参跳转。
 */
@Composable
public fun ConsumeAppLaunchArgsEffect(
    appId: String,
    onConsume: (Map<String, String>) -> Unit,
) {
    val navigator: MaiNavigator = LocalMaiNavigator.current
    val launchArgs: Map<String, String> = LocalAppLaunchArgs.current
    val latestOnConsume: (Map<String, String>) -> Unit by rememberUpdatedState(onConsume)
    val signature: String = remember(launchArgs) { launchArgsSignature(launchArgs) }
    var consumedSignature: String by rememberSaveable(appId) { mutableStateOf("") }

    LaunchedEffect(signature) {
        if (signature.isEmpty()) {
            consumedSignature = ""
        } else if (signature != consumedSignature) {
            consumedSignature = signature
            latestOnConsume(launchArgs)
            navigator.clearLaunchArgs(appId)
        }
    }
}

internal fun launchArgsSignature(args: Map<String, String>): String =
    if (args.isEmpty()) {
        ""
    } else {
        args.entries
            .sortedBy { entry -> entry.key }
            .joinToString(separator = "|") { (key, value) ->
                "${key.length}:$key=${value.length}:$value"
            }
    }

/** 统一通知目标打开处理器；由应用外壳提供，负责同实例直达与跨实例切换确认。 */
public fun interface NotificationTargetHandler {
    public fun open(target: ApplicationNotificationTarget)
}

/** 由应用外壳注入的通知目标打开器，供通知中心与横幅复用同一套跨实例切换与登录恢复逻辑。 */
public val LocalNotificationTargetHandler: ProvidableCompositionLocal<NotificationTargetHandler?> =
    compositionLocalOf { null }

/** 将同实例应用通知解析为导航目的地并透传启动参数；跨实例通知返回 `null`，交由外壳弹窗引导切换实例。 */
public fun Collection<ModuleDescriptor>.resolveNotification(
    target: ApplicationNotificationTarget,
    currentProfileId: String,
): Destination? {
    val descriptor: ModuleDescriptor = singleOrNull { module -> module.id == target.appId } ?: return null
    if (target.profileId != currentProfileId) {
        return null
    }
    val entry: ApplicationRoot = descriptor.entry
    return if (entry is AppDestination && target.args.isNotEmpty()) {
        entry.copy(args = target.args)
    } else {
        entry
    }
}

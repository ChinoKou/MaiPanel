package io.github.chinokou.maipanel.core.navigation.apps

import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.settings.LocalStorage
import kotlinx.serialization.Serializable

/**
 * 可由能力注册表独立启动、固定到底栏或从通知拉起的应用根目的地契约（docs/ARCHITECTURE.md §10.2）。
 *
 * 各功能模块直接通过 [AppDestination] 与 [panelApplication] 声明自己的应用标识与界面内容，
 * 不再为每个应用在 `core:navigation` 单独增设 `.kt` 文件。
 */
public interface ApplicationRoot : Destination {
    public fun notificationDestination(
        sourceProfileId: String,
        currentProfileId: String,
    ): Destination? = takeIf { sourceProfileId == currentProfileId }

    public fun storageDestination(profileId: String?): Destination? = null
}

/**
 * 全部应用模块共用的统一导航目的地，由宿主按 [appId] 分发给对应 [PanelApplication]。
 *
 * 当模块缺失（例如裁剪构建或 KSP 丢失）而导航栈或通知仍指向旧标识时，宿主渲染兜底不可用页而不崩溃。
 */
@Serializable
public data class AppDestination(
    public val appId: String,
) : ApplicationRoot

/** 将应用通知携带的目标解析为导航目的地；同实例直达应用，跨实例且登记存储域时跳转到统一存储详情。 */
public fun Collection<ModuleDescriptor>.resolveNotification(
    target: ApplicationNotificationTarget,
    currentProfileId: String,
): Destination? {
    val descriptor: ModuleDescriptor = singleOrNull { module -> module.id == target.appId } ?: return null
    if (target.profileId == currentProfileId) {
        return descriptor.entry
    }
    descriptor.storageDomainId?.let { domainId ->
        return LocalStorage(profileId = target.profileId, domainId = domainId)
    }
    return descriptor.entry.notificationDestination(target.profileId, currentProfileId)
}

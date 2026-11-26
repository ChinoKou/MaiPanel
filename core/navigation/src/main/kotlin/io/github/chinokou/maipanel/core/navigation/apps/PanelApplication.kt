package io.github.chinokou.maipanel.core.navigation.apps

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.EntryMetadata
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination

/**
 * 面板中可插拔应用的统一注册单元（docs/ARCHITECTURE.md §10.2）。
 *
 * 功能模块只需在自己的 Hilt Module 中调用 [panelApplication] 声明标识、元数据与页面内容，
 * 宿主会自动将其纳入首页、搜索、底栏定制以及统一 `AppDestination` 路由分发，无需改动 `core:navigation`。
 */
public class PanelApplication(
    public val descriptor: ModuleDescriptor,
    public val content: @Composable (onBack: (() -> Unit)?) -> Unit,
) {
    /** 兼容单应用独立注册场景的导航安装器；宿主生产装配使用统一分发器，避免重复 Key 覆盖。 */
    public val installer: EntryInstaller =
        EntryInstaller { scope ->
            scope.destination<AppDestination>(metadata = EntryMetadata.None) { key ->
                if (key.appId == descriptor.id) {
                    val navigator: MaiNavigator = LocalMaiNavigator.current
                    val onBack: (() -> Unit)? = if (navigator.isTopLevel(key)) null else ({ navigator.goBack() })
                    content(onBack)
                }
            }
        }
}

/** 构造已具名描述符对应的应用注册项。 */
public fun panelApplication(
    descriptor: ModuleDescriptor,
    content: @Composable (onBack: (() -> Unit)?) -> Unit,
): PanelApplication = PanelApplication(descriptor = descriptor, content = content)

/** 声明并构造可插拔应用注册项，自动绑定 `AppDestination(id)`，零侵入接入导航外壳。 */
public fun panelApplication(
    id: String,
    group: AreaGroup,
    @StringRes title: Int,
    @StringRes shortTitle: Int,
    icon: MaiIconRef,
    @ArrayRes keywords: Int = 0,
    defaultOrder: Int = Int.MAX_VALUE,
    defaultHomeVisible: Boolean = true,
    mountable: Boolean = true,
    defaultNavPinned: Boolean = false,
    storageDomainId: String? = null,
    content: @Composable (onBack: (() -> Unit)?) -> Unit,
): PanelApplication =
    PanelApplication(
        descriptor =
            ModuleDescriptor(
                id = id,
                group = group,
                title = title,
                shortTitle = shortTitle,
                icon = icon,
                keywords = keywords,
                entry = AppDestination(id),
                defaultOrder = defaultOrder,
                defaultHomeVisible = defaultHomeVisible,
                mountable = mountable,
                defaultNavPinned = defaultNavPinned,
                storageDomainId = storageDomainId,
            ),
        content = content,
    )

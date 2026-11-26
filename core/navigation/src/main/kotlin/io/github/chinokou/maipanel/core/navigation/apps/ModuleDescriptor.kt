package io.github.chinokou.maipanel.core.navigation.apps

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef

/**
 * 一个接入首页、搜索或底栏导航的能力模块描述（docs/ARCHITECTURE.md §10.2）。
 *
 * @param id 稳定标识，与设置文件、底栏挂载共用；发布后不改。
 * @param group 首页呈现分区的归类。
 * @param title 模块名称，用于首页卡片、概览与搜索；建议不超过十个字。
 * @param shortTitle 导航栏等紧凑位置的短标题。
 * @param icon 模块图标；图标矢量由 `core:designsystem` 按标识查找。
 * @param keywords 同义词字符串数组资源，只供首页搜索匹配；未指定时传 0。
 * @param entry 点击模块打开的目的地，通常为 `AppDestination(id)`。
 * @param defaultOrder 未自定义排序时的默认顺序权重，越小越靠前。
 * @param defaultHomeVisible 尚未自定义首页布局时是否展示在首页应用区。
 * @param mountable 是否允许用户固定到底部导航栏。
 * @param defaultNavPinned 尚未自定义底栏清单时是否默认固定在底部导航栏。
 * @param storageDomainId 关联的本机持久化存储域标识（若该应用注册了独立持久化域），供跨实例通知直达存储详情。
 */
public data class ModuleDescriptor(
    public val id: String,
    public val group: AreaGroup,
    @param:StringRes public val title: Int,
    @param:StringRes public val shortTitle: Int,
    public val icon: MaiIconRef,
    @param:ArrayRes public val keywords: Int,
    public val entry: ApplicationRoot,
    public val defaultOrder: Int = Int.MAX_VALUE,
    public val defaultHomeVisible: Boolean = true,
    public val mountable: Boolean = true,
    public val defaultNavPinned: Boolean = true,
    public val storageDomainId: String? = null,
)

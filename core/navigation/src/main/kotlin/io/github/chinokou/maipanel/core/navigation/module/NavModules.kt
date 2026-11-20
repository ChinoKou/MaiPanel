package io.github.chinokou.maipanel.core.navigation.module

/**
 * 底栏挂载的模块数量上限，不含首页（docs/ARCHITECTURE.md §10.2）。
 *
 * 首页固定在最前，加上挂载的模块一共不超过五项。
 */
public const val NAV_MODULE_LIMIT: Int = 4

/**
 * 底栏挂载的读取校验（docs/ARCHITECTURE.md §10.2）。
 *
 * 没有自定义过挂载（[customized] 为 false）时挂载全部可挂载且默认固定在导航栏的模块，优先按 [AppDefaultOrder] 排列，
 * 其余按分组顺序与标题排列，最多 [NAV_MODULE_LIMIT] 项。自定义之后按给定顺序保留已登记、可挂载且不重复
 * 的模块；未登记的标识被丢弃，不可挂载的模块不能加入底栏。设置文件里的原始标识由调用方在下次写入时清除。
 *
 * @param moduleIds 设置文件里的挂载顺序。
 * @param modules 全部模块描述。
 * @param customized 设置里的挂载清单是否由用户自定义过。
 */
public fun resolveNavModules(
    moduleIds: List<String>,
    modules: List<ModuleDescriptor>,
    customized: Boolean,
): List<ModuleDescriptor> {
    if (!customized) {
        val fallback: Comparator<ModuleDescriptor> =
            compareBy<ModuleDescriptor> { module -> module.group.ordinal }.thenBy { module -> module.title }
        return AppDefaultOrder
            .sortModules(
                modules = modules.filter { module -> module.mountable && module.defaultNavPinned },
                fallbackComparator = fallback,
            ).take(NAV_MODULE_LIMIT)
    }
    val seen: MutableSet<String> = mutableSetOf()
    val byId: Map<String, ModuleDescriptor> = modules.associateBy { module -> module.id }
    return moduleIds
        .mapNotNull { id -> byId[id] }
        .filter { module -> module.mountable && seen.add(module.id) }
        .take(NAV_MODULE_LIMIT)
}

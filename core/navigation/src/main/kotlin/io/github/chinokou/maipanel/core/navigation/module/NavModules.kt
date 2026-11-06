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
 * 按给定顺序保留已登记、可挂载且不重复的模块，最多 [NAV_MODULE_LIMIT] 项；未登记的标识被丢弃，
 * 不可挂载的模块不能加入底栏。设置文件里的原始标识由调用方在下次写入时清除。
 *
 * @param moduleIds 设置文件里的挂载顺序。
 * @param modules 全部模块描述。
 */
public fun resolveNavModules(
    moduleIds: List<String>,
    modules: List<ModuleDescriptor>,
): List<ModuleDescriptor> {
    val byId: Map<String, ModuleDescriptor> = modules.associateBy { module -> module.id }
    val seen: MutableSet<String> = mutableSetOf()
    return moduleIds
        .mapNotNull { id -> byId[id] }
        .filter { module -> module.mountable && seen.add(module.id) }
        .take(NAV_MODULE_LIMIT)
}

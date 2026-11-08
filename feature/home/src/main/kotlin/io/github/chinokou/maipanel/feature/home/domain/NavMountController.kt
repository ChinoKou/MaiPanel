package io.github.chinokou.maipanel.feature.home.domain

import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.navigation.module.NAV_MODULE_LIMIT
import io.github.chinokou.maipanel.core.navigation.module.resolveNavModules
import javax.inject.Inject
import javax.inject.Singleton

/** 底栏挂载的结果（docs/ARCHITECTURE.md §10.2）。 */
internal sealed interface NavMountResult {
    /** 已加入底栏。 */
    data object Mounted : NavMountResult

    /** 底栏已满，没有写入。 */
    data object LimitReached : NavMountResult

    /** 模块未登记或不可挂载，没有写入。 */
    data object NotMountable : NavMountResult

    /** 模块已在底栏中，没有写入。 */
    data object Duplicate : NavMountResult
}

/**
 * 底栏挂载与卸载（docs/ARCHITECTURE.md §10.2）。
 *
 * 挂载与卸载只改设置里的挂载清单，写入经 [HomeLayoutRepository] 串行执行；挂载结果在写入完成后才
 * 返回，超限、不可挂载与重复都不写入。清单的读取校验在布局仓库里，卸载不要求模块仍然登记。
 *
 * @param layoutRepository 布局与设置的写入点。
 * @param moduleDescriptors 全部模块描述。
 */
@Singleton
internal class NavMountController
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
        moduleDescriptors: Set<@JvmSuppressWildcards ModuleDescriptor>,
    ) {
        private val modules: List<ModuleDescriptor> = moduleDescriptors.toList()

        /**
         * 把一个模块加入底栏。
         *
         * @param id 模块的稳定标识。
         */
        suspend fun mount(id: String): NavMountResult =
            layoutRepository.updateWithResult { layout ->
                val mounted: List<String> = layout.navModuleIds
                when {
                    resolveNavModules(moduleIds = listOf(id), modules = modules, customized = true).isEmpty() -> {
                        HomeLayoutUpdate(layout = layout, result = NavMountResult.NotMountable)
                    }

                    id in mounted -> {
                        HomeLayoutUpdate(layout = layout, result = NavMountResult.Duplicate)
                    }

                    mounted.size >= NAV_MODULE_LIMIT -> {
                        HomeLayoutUpdate(layout = layout, result = NavMountResult.LimitReached)
                    }

                    else -> {
                        HomeLayoutUpdate(
                            layout = layout.copy(navModuleIds = mounted + id, navModulesCustomized = true),
                            result = NavMountResult.Mounted,
                        )
                    }
                }
            }

        /**
         * 把一个模块移出底栏；模块不在底栏时不做任何事。
         *
         * @param id 模块的稳定标识。
         */
        suspend fun unmount(id: String) {
            layoutRepository.update { layout ->
                if (id in layout.navModuleIds) {
                    layout.copy(navModuleIds = layout.navModuleIds - id, navModulesCustomized = true)
                } else {
                    layout
                }
            }
        }
    }

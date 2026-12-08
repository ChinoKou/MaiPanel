package io.github.chinokou.maipanel.core.navigation.apps

/**
 * 首页与底栏能力模块的默认排列规则（docs/ARCHITECTURE.md §10.2）。
 *
 * 优先采用模块在自身描述符里声明的 [ModuleDescriptor.defaultOrder]，对未显式指定顺序的模块
 * 兼容既定基准标识排序，随后使用调用方提供的 [fallbackComparator] 保持稳定。新增功能模块
 * 只需填写自身 `defaultOrder`，无需回到此文件追加依赖或条目。
 */
public object AppDefaultOrder {
    public val orderedIds: List<String> =
        listOf(
            "maibot-settings",
            "model-config",
            "chat",
            "logs",
            "reasoning",
            "learning",
            "memory",
        )

    private val rankById: Map<String, Int> =
        orderedIds.withIndex().associate { (index, id) -> id to index }

    public fun rankOf(module: ModuleDescriptor): Int =
        if (module.defaultOrder != Int.MAX_VALUE) {
            module.defaultOrder
        } else {
            rankById[module.id] ?: Int.MAX_VALUE
        }

    public fun rankOf(id: String): Int = rankById[id] ?: Int.MAX_VALUE

    public fun sortModules(
        modules: Collection<ModuleDescriptor>,
        fallbackComparator: Comparator<ModuleDescriptor> = compareBy { module -> module.id },
    ): List<ModuleDescriptor> {
        val seen: MutableSet<String> = mutableSetOf()
        return modules
            .filter { module -> seen.add(module.id) }
            .sortedWith(
                compareBy<ModuleDescriptor> { module -> rankOf(module) }
                    .then(fallbackComparator),
            )
    }
}

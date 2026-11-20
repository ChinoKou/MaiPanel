package io.github.chinokou.maipanel.core.navigation.module

/**
 * 全部应用的统一默认展示顺序（docs/ARCHITECTURE.md §10.2）。
 *
 * 全部应用页列表、未自定义时的首页抽屉顺序以及默认导航栏固定顺序均由此表驱动；
 * 后续接入新应用时，只需按期望顺序将对应的 [ModuleDescriptor.id] 加入 [orderedIds]。
 */
public object AppDefaultOrder {
    /**
     * 默认应用顺序清单；列表前部的标识在各入口优先显示，未列入的新应用随后按后备比较器排列。
     */
    public val orderedIds: List<String> =
        listOf(
            "maibot-settings",
            "model-config",
            "logs",
        )

    private val rankById: Map<String, Int> =
        orderedIds.withIndex().associate { (index, id) -> id to index }

    /** 返回 [moduleId] 在统一默认顺序中的位置索引；未登记项返回 [Int.MAX_VALUE]。 */
    public fun rankOf(moduleId: String): Int = rankById[moduleId] ?: Int.MAX_VALUE

    /** 按 [orderedIds] 优先去重并排序，再以 [fallbackComparator] 排列未列入默认清单的模块。 */
    public fun sortModules(
        modules: List<ModuleDescriptor>,
        fallbackComparator: Comparator<ModuleDescriptor>,
    ): List<ModuleDescriptor> {
        val seen: MutableSet<String> = mutableSetOf()
        return modules
            .filter { module -> seen.add(module.id) }
            .sortedWith(
                compareBy<ModuleDescriptor> { module -> rankOf(module.id) }
                    .then(fallbackComparator),
            )
    }
}

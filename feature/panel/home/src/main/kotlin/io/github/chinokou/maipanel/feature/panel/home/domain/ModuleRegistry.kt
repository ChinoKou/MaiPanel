package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor

/**
 * 模块描述集合的校验（docs/ARCHITECTURE.md §10.2）。
 *
 * 注入的集合没有顺序，`id` 重复不构成编译错误；启动时校验在测试与调试构建里暴露重复与缺字段。
 */
internal object ModuleRegistry {
    /**
     * 校验模块集合：标识非空且唯一，标题、简称与关键词资源都有取值。
     *
     * @param modules 注入的模块集合。
     */
    fun validate(modules: List<ModuleDescriptor>) {
        val duplicates: List<String> =
            modules
                .groupBy { module -> module.id }
                .filterValues { group -> group.size > 1 }
                .keys
                .sorted()
        require(duplicates.isEmpty()) { "模块 id 重复：$duplicates" }
        modules.forEach { module ->
            require(module.id.isNotBlank()) { "模块 id 不能为空" }
            require(module.title != 0) { "模块 ${module.id} 缺少标题资源" }
            require(module.shortTitle != 0) { "模块 ${module.id} 缺少简称资源" }
            require(module.keywords != 0) { "模块 ${module.id} 缺少关键词资源" }
        }
    }
}

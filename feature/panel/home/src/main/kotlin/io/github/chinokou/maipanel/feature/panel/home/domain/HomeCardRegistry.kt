package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.ui.home.HomeCard

/**
 * 首页卡片集合的校验（docs/ARCHITECTURE.md §11.2）。
 *
 * 卡片在 Hilt multibinding 中汇总，标识与默认顺序重复不构成编译错误；首页布局仓库构造时校验，
 * 装配缺陷在应用启动阶段直接暴露。
 */
internal object HomeCardRegistry {
    /**
     * 校验卡片集合：标识非空且唯一，默认顺序不重复，标题资源有取值。
     *
     * @param cards 注入的卡片集合。
     */
    fun validate(cards: List<HomeCard>) {
        val duplicates: List<String> =
            cards
                .groupBy { card -> card.id }
                .filterValues { group -> group.size > 1 }
                .keys
                .sorted()
        require(duplicates.isEmpty()) { "首页卡片 id 重复：$duplicates" }
        val duplicatedOrders: List<Int> =
            cards
                .groupBy { card -> card.defaultOrder }
                .filterValues { group -> group.size > 1 }
                .keys
                .sorted()
        require(duplicatedOrders.isEmpty()) { "首页卡片默认顺序重复：$duplicatedOrders" }
        cards.forEach { card ->
            require(card.id.isNotBlank()) { "首页卡片 id 不能为空" }
            require(card.title != 0) { "首页卡片 ${card.id} 缺少标题资源" }
        }
    }
}

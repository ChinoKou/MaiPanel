package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import io.github.chinokou.maipanel.core.ui.home.HomeCard

/**
 * 编辑小组件面板的状态。
 *
 * 已添加的小组件按当前顺序列出，可添加的小组件按仓库顺序列出；面板只使用标题与操作，不渲染小组件内容。
 *
 * @param visibleCards 已添加的小组件。
 * @param hiddenCards 可添加的小组件。
 */
internal data class HomeCardsUiState(
    val visibleCards: List<HomeCard> = emptyList(),
    val hiddenCards: List<HomeCard> = emptyList(),
)

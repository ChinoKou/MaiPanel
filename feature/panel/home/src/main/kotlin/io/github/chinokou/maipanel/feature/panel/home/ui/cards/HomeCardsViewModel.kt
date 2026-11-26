package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayout
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.moveItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 编辑小组件面板的 ViewModel（docs/ARCHITECTURE.md §11.2、§10.2）。
 *
 * 添加、移除与上下移动都经 [HomeLayoutRepository] 的串行写入路径立即生效，没有保存与取消草稿；写入
 * 失败时异常向上抛出。
 *
 * @param layoutRepository 布局与设置的写入点。
 */
@HiltViewModel
internal class HomeCardsViewModel
    @Inject
    constructor(
        private val layoutRepository: HomeLayoutRepository,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<HomeCardsUiState> = MutableStateFlow(HomeCardsUiState())

        /** 面板状态。 */
        val state: StateFlow<HomeCardsUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                layoutRepository.layout.collect { layout: HomeLayout -> applyLayout(layout) }
            }
        }

        /** 添加一个隐藏的小组件；添到已添加列表的末尾。 */
        fun addCard(cardId: String) {
            viewModelScope.launch {
                layoutRepository.update { layout ->
                    val card: HomeCard = layout.hiddenCards.firstOrNull { candidate -> candidate.id == cardId } ?: return@update layout
                    layout.copy(
                        cards = layout.cards + card,
                        hiddenCards = layout.hiddenCards.filterNot { candidate -> candidate.id == cardId },
                    )
                }
            }
        }

        /** 移除一个已添加的小组件。 */
        fun removeCard(cardId: String) {
            viewModelScope.launch {
                layoutRepository.update { layout ->
                    val card: HomeCard = layout.cards.firstOrNull { candidate -> candidate.id == cardId } ?: return@update layout
                    layout.copy(
                        cards = layout.cards.filterNot { candidate -> candidate.id == cardId },
                        hiddenCards = layout.hiddenCards + card,
                    )
                }
            }
        }

        /** 按拖拽后的完整标识顺序重排已添加的小组件并立即持久化。 */
        fun reorderCards(orderedIds: List<String>) {
            val current: List<HomeCard> = mutableState.value.visibleCards
            if (current.size <= 1) return
            val byId: Map<String, HomeCard> = current.associateBy { card -> card.id }
            val reordered: List<HomeCard> =
                buildList {
                    orderedIds.distinct().forEach { id -> byId[id]?.let(::add) }
                    current.forEach { card ->
                        if (card.id !in orderedIds) add(card)
                    }
                }
            if (reordered.map { it.id } == current.map { it.id }) return
            viewModelScope.launch {
                layoutRepository.update { layout -> layout.copy(cards = reordered) }
            }
        }

        /** 上移一个已添加的小组件。 */
        fun moveCardUp(cardId: String) {
            moveCard(cardId = cardId, up = true)
        }

        /** 下移一个已添加的小组件。 */
        fun moveCardDown(cardId: String) {
            moveCard(cardId = cardId, up = false)
        }

        private fun moveCard(
            cardId: String,
            up: Boolean,
        ) {
            val current: List<HomeCard> = mutableState.value.visibleCards
            val index: Int = current.indexOfFirst { card -> card.id == cardId }
            if (index < 0) {
                return
            }
            val target: Int = if (up) index - 1 else index + 1
            val moved: List<HomeCard> = moveItem(current, from = index, to = target)
            if (moved === current) {
                return
            }
            viewModelScope.launch {
                layoutRepository.update { layout -> layout.copy(cards = moved) }
            }
        }

        private fun applyLayout(layout: HomeLayout) {
            mutableState.update { state ->
                state.copy(
                    visibleCards = layout.cards,
                    hiddenCards = layout.hiddenCards,
                )
            }
        }
    }

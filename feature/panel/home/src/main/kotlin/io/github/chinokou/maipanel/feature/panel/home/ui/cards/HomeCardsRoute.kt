package io.github.chinokou.maipanel.feature.panel.home.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 编辑小组件面板的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onDone 关闭面板；只关闭，不写入额外状态。
 * @param modifier 修饰符。
 * @param viewModel 面板状态。
 */
@Composable
internal fun HomeCardsRoute(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeCardsViewModel = hiltViewModel(),
) {
    val state: HomeCardsUiState by viewModel.state.collectAsStateWithLifecycle()
    HomeCardsSheet(
        state = state,
        callbacks =
            HomeCardsCallbacks(
                onDone = onDone,
                onAddCard = viewModel::addCard,
                onRemoveCard = viewModel::removeCard,
                onMoveCardUp = viewModel::moveCardUp,
                onMoveCardDown = viewModel::moveCardDown,
                onReorderCards = viewModel::reorderCards,
            ),
        modifier = modifier,
    )
}

package io.github.chinokou.maipanel.feature.connection.ui.profiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** 实例列表页的 Route：取得 ViewModel 并收集状态（docs/ARCHITECTURE.md §11.1 第 1 条）。 */
@Composable
internal fun ProfileListRoute(
    onAddProfile: () -> Unit,
    onEditProfile: (String) -> Unit,
    viewModel: ProfileListViewModel = hiltViewModel(),
) {
    val state: ProfileListUiState by viewModel.state.collectAsStateWithLifecycle()
    ProfileListScreen(
        state = state,
        onAddProfile = onAddProfile,
        onEditProfile = onEditProfile,
        onSelectProfile = viewModel::selectProfile,
        onRequestDelete = viewModel::requestDelete,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissDelete = viewModel::dismissDelete,
        onDismissFeedback = viewModel::dismissFeedback,
    )
}

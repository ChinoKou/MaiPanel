package io.github.chinokou.maipanel.feature.connection.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination

/**
 * 实例编辑页的 Route（docs/ARCHITECTURE.md §11.1 第 1 条）。
 *
 * ViewModel 按条目作用域创建，并以 assisted factory 接收目的地：同一个 `ProfileEditor` key 的两次进入
 * 得到不同实例，不同实例 id 各自独立。
 */
@Composable
internal fun ProfileEditorRoute(
    destination: ConnectionDestination.ProfileEditor,
    onDone: () -> Unit,
    viewModel: ProfileEditorViewModel =
        hiltViewModel<ProfileEditorViewModel, ProfileEditorViewModel.Factory>(
            key = destination.profileId,
            creationCallback = { factory: ProfileEditorViewModel.Factory -> factory.create(destination) },
        ),
) {
    val state: ProfileEditorUiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) {
        if (state.finished) {
            viewModel.consumeFinished()
            onDone()
        }
    }
    ProfileEditorScreen(
        state = state,
        onAddressChange = viewModel::onAddressChange,
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onTest = viewModel::testConnection,
        onSave = viewModel::save,
        onDiscard = onDone,
        onDelete = viewModel::requestDelete,
        onConfirmCleartext = viewModel::confirmCleartext,
        onDismissCleartext = viewModel::dismissCleartext,
        onConfirmCertificate = viewModel::confirmCertificate,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissDelete = viewModel::dismissDelete,
        onDismissFeedback = viewModel::dismissFeedback,
    )
}

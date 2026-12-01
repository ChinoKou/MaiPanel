package io.github.chinokou.maipanel.feature.panel.connection.ui.profiles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.LocalShellLogoutHandler
import io.github.chinokou.maipanel.core.navigation.ShellLogoutHandler

/** 实例管理页的 Route：取得 ViewModel 并收集状态（docs/ARCHITECTURE.md §11.1 第 1 条）。 */
@Composable
internal fun ProfileListRoute(
    onBack: () -> Unit,
    onEditProfile: (String) -> Unit,
    viewModel: ProfileListViewModel = hiltViewModel(),
) {
    val state: ProfileListUiState by viewModel.state.collectAsStateWithLifecycle()
    val shellLogoutHandler: ShellLogoutHandler? = LocalShellLogoutHandler.current
    ProfileListScreen(
        state = state,
        onBack = onBack,
        onEditProfile = onEditProfile,
        onSelectProfile = viewModel::selectProfile,
        onLogout = { shellLogoutHandler?.logout() ?: viewModel.logout() },
        onDismissFeedback = viewModel::dismissFeedback,
    )
}

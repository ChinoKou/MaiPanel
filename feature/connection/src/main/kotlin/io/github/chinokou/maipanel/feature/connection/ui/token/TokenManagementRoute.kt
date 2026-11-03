package io.github.chinokou.maipanel.feature.connection.ui.token

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.security.Secret

/** 访问令牌管理页的 Route（docs/ARCHITECTURE.md §11.1 第 1 条）。 */
@Composable
internal fun TokenManagementRoute(
    onBack: () -> Unit,
    viewModel: TokenManagementViewModel = hiltViewModel(),
) {
    val state: TokenManagementUiState by viewModel.state.collectAsStateWithLifecycle()
    val credential: Secret? by viewModel.issuedCredential.collectAsStateWithLifecycle()
    TokenManagementScreen(
        state = state,
        issuedCredential = credential,
        onNewTokenEdited = viewModel::onNewTokenEdited,
        onChangeToken = viewModel::changeToken,
        onRegenerateToken = viewModel::regenerateToken,
        onResetTokenChange = viewModel::onResetTokenChange,
        onResetSetup = viewModel::resetSetup,
        onCredentialSaved = viewModel::onCredentialSaved,
        onDismissFeedback = viewModel::dismissFeedback,
        onBack = onBack,
    )
}

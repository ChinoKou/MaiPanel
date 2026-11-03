package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.security.Secret

/** 登录页的 Route：取得 ViewModel 并收集状态（docs/ARCHITECTURE.md §11.1 第 1 条）。 */
@Composable
internal fun LoginRoute(viewModel: LoginViewModel = hiltViewModel()) {
    val state: LoginUiState by viewModel.state.collectAsStateWithLifecycle()
    LoginScreen(
        state = state,
        onSubmit = { secret: Secret -> viewModel.submit(secret) },
        onRetry = viewModel::retry,
        onDismissFeedback = viewModel::dismissFeedback,
    )
}

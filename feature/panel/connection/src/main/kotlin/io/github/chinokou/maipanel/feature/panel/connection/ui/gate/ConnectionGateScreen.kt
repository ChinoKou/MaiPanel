package io.github.chinokou.maipanel.feature.panel.connection.ui.gate

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginCallbacks
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginScreen
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginUiState

/**
 * 连接根页（docs/ARCHITECTURE.md §10.1）。
 *
 * 未连接时显示一级实例登录页，首次配置未完成时显示配置向导；页面无状态便于预览与测试。
 */
@Composable
internal fun ConnectionGateScreen(
    state: LoginUiState,
    createTokenState: TextFieldState,
    editTokenState: TextFieldState,
    callbacks: LoginCallbacks,
    setupRequiredContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.setupRequired) {
        setupRequiredContent()
    } else {
        LoginScreen(
            state = state,
            createTokenState = createTokenState,
            editTokenState = editTokenState,
            callbacks = callbacks,
            modifier = modifier,
        )
    }
}

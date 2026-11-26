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
 * 未连接时显示登录页，首次配置未完成时显示配置向导；页面本身无状态，便于测试与预览直接传入 UiState。
 *
 * @param state 登录页状态。
 * @param tokenState 令牌输入状态。
 * @param callbacks 登录页交互回调。
 * @param setupRequiredContent 首次配置向导的内容。
 * @param modifier 修饰符。
 */
@Composable
internal fun ConnectionGateScreen(
    state: LoginUiState,
    tokenState: TextFieldState,
    callbacks: LoginCallbacks,
    setupRequiredContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.setupRequired) {
        setupRequiredContent()
    } else {
        LoginScreen(
            state = state,
            tokenState = tokenState,
            callbacks = callbacks,
            modifier = modifier,
        )
    }
}

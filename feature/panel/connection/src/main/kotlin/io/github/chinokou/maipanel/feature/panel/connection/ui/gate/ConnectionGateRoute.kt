package io.github.chinokou.maipanel.feature.panel.connection.ui.gate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.LocalNetworkPermission
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginCallbacks
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginUiState
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginViewModel
import io.github.chinokou.maipanel.feature.panel.connection.ui.setup.SetupWizardRoute

/**
 * 连接根页的 Route（docs/ARCHITECTURE.md §10.1、§6.7 第 1 条）。
 *
 * 登录页同时承担首次连接与需要登录两种状态；首次配置未完成时由 Screen 换成配置向导。本地网络授权用
 * 系统对话框请求，结果返回后重新握手；授权结果由下一次握手读取。历史连接由导航浮层承载，选择结果经
 * 选择通道交回登录页。
 *
 * @param onOpenHistory 打开历史连接面板。
 * @param viewModel 登录页的 ViewModel。
 */
@Composable
internal fun ConnectionGateRoute(
    onOpenHistory: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state: LoginUiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.refreshSavedToken()
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.retryHandshake()
        }
    ConnectionGateScreen(
        state = state,
        tokenState = viewModel.tokenState,
        callbacks =
            LoginCallbacks(
                onOpenHistory = onOpenHistory,
                onDisplayNameChange = viewModel::onDisplayNameChange,
                onAddressChange = viewModel::onAddressChange,
                onAutoLoginChange = viewModel::onAutoLoginChange,
                onRememberTokenChange = viewModel::onRememberTokenChange,
                onConnect = viewModel::connect,
                onShowCertificate = viewModel::loadCertificate,
                onConfirmCertificate = viewModel::confirmCertificate,
                onDismissCertificate = viewModel::dismissCertificate,
                onRequestLocalNetworkPermission = {
                    permissionLauncher.launch(LocalNetworkPermission.NAME)
                },
                onDismissNotice = viewModel::dismissNotice,
                onDismissFeedback = viewModel::dismissFeedback,
            ),
        setupRequiredContent = { SetupWizardRoute() },
    )
}

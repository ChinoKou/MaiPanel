package io.github.chinokou.maipanel.feature.connection.ui.gate

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.LocalNetworkPermission
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginRoute
import io.github.chinokou.maipanel.feature.connection.ui.setup.SetupWizardRoute

/**
 * 连接状态页的 Route（docs/ARCHITECTURE.md §10.1、§6.7 第 1 条）。
 *
 * 本地网络授权用系统对话框请求：结果返回后重新握手，授权结果由 `LocalNetworkGate` 的下一次判定读取。
 * 登录页与首次配置向导以槽交给 Screen，页面因此保持无状态。
 *
 * @param onOpenProfileEditor 打开实例编辑页；参数为 null 表示新建。
 * @param onOpenProfileList 打开实例列表。
 * @param onOpenProfileSwitcher 打开实例切换面板。
 */
@Composable
internal fun ConnectionGateRoute(
    onOpenProfileEditor: (String?) -> Unit,
    onOpenProfileList: () -> Unit,
    onOpenProfileSwitcher: () -> Unit,
    viewModel: ConnectionGateViewModel = hiltViewModel(),
) {
    val state: ConnectionGateUiState by viewModel.state.collectAsStateWithLifecycle()
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.onLocalNetworkPermissionResult()
        }
    ConnectionGateScreen(
        state = state,
        onRetry = viewModel::retry,
        onRequestLocalNetworkPermission = {
            permissionLauncher.launch(LocalNetworkPermission.NAME)
        },
        onOpenProfileEditor = onOpenProfileEditor,
        onOpenProfileList = onOpenProfileList,
        onOpenProfileSwitcher = onOpenProfileSwitcher,
        loginContent = { LoginRoute() },
        setupRequiredContent = { SetupWizardRoute() },
    )
}

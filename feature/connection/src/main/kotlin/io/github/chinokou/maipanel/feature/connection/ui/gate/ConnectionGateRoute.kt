package io.github.chinokou.maipanel.feature.connection.ui.gate

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.feature.connection.ui.login.LoginRoute
import io.github.chinokou.maipanel.feature.connection.ui.status.SetupRequiredStatusScreen

/**
 * 连接状态页的 Route（docs/ARCHITECTURE.md §10.1、§6.7 第 1 条）。
 *
 * 本地网络授权用系统对话框请求：结果返回后重新握手，授权结果由 `LocalNetworkGate` 的下一次判定读取。
 * 登录页与首次配置的占位说明以槽交给 Screen，页面因此保持无状态。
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
            permissionLauncher.launch(ACCESS_LOCAL_NETWORK_PERMISSION)
        },
        onOpenProfileEditor = onOpenProfileEditor,
        onOpenProfileList = onOpenProfileList,
        onOpenProfileSwitcher = onOpenProfileSwitcher,
        loginContent = { LoginRoute() },
        setupRequiredContent = { SetupRequiredStatusScreen(onRetry = viewModel::retry) },
    )
}

/**
 * Android 17 引入的本地网络权限名。
 *
 * 权限常量以字符串形式内联进调用方；低版本系统上 `LocalNetworkGate` 判定为 `Allowed`，不会进入请求分支。
 */
@Suppress("InlinedApi")
private val ACCESS_LOCAL_NETWORK_PERMISSION: String = Manifest.permission.ACCESS_LOCAL_NETWORK

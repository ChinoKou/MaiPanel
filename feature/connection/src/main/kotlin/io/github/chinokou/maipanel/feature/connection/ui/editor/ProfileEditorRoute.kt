package io.github.chinokou.maipanel.feature.connection.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceController
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceState
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.LocalConnectionMaintenance
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.MaintenanceAction
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.MaintenanceFeedback
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 实例编辑页的 Route（docs/ARCHITECTURE.md §11.1 第 1 条、§6.3 第 5 条）。
 *
 * ViewModel 按条目作用域创建，并以 assisted factory 接收目的地：同一个 `ProfileEditor` key 的两次进入
 * 得到不同实例，不同实例 id 各自独立。服务器维护动作交给应用内容根的稳定维护控制器执行，结果按它的
 * 状态显示；reset 成功后回到连接根页面，由会话状态显示配置向导。
 *
 * @param destination 目的地。
 * @param onDone 页面完成或放弃后的返回。
 * @param onEnterSetupWizard reset 成功后回到连接根页面。
 */
@Composable
internal fun ProfileEditorRoute(
    destination: ConnectionDestination.ProfileEditor,
    onDone: () -> Unit,
    onEnterSetupWizard: () -> Unit,
    viewModel: ProfileEditorViewModel =
        hiltViewModel<ProfileEditorViewModel, ProfileEditorViewModel.Factory>(
            key = destination.profileId,
            creationCallback = { factory: ProfileEditorViewModel.Factory -> factory.create(destination) },
        ),
) {
    val state: ProfileEditorUiState by viewModel.state.collectAsStateWithLifecycle()
    val maintenance: ConnectionMaintenanceController? = LocalConnectionMaintenance.current
    val maintenanceFlow: Flow<ConnectionMaintenanceState?> =
        remember(maintenance) {
            maintenance?.state?.map { current -> current as ConnectionMaintenanceState? } ?: flowOf(null)
        }
    val maintenanceState: ConnectionMaintenanceState? by maintenanceFlow.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    val target: ProfileId? = destination.profileId?.let { value -> ProfileId(value) }
    LaunchedEffect(state.finished) {
        if (state.finished) {
            viewModel.consumeFinished()
            onDone()
        }
    }
    LaunchedEffect(maintenanceState?.feedback) {
        val feedback: MaintenanceFeedback = maintenanceState?.feedback ?: return@LaunchedEffect
        if (feedback is MaintenanceFeedback.Succeeded && feedback.action == MaintenanceAction.ResetSetup) {
            onEnterSetupWizard()
        }
    }
    ProfileEditorScreen(
        state = state.copy(maintenance = maintenanceState),
        callbacks =
            MaintenanceCallbacks(
                onUpdateServerToken = { secret ->
                    if (maintenance != null && target != null) {
                        scope.launch { maintenance.updateServerToken(target, secret) }
                    }
                },
                onRegenerateServerToken = {
                    if (maintenance != null && target != null) {
                        scope.launch { maintenance.regenerateServerToken(target) }
                    }
                },
                onResetSetupWizard = {
                    if (maintenance != null && target != null) {
                        scope.launch { maintenance.resetSetupWizard(target) }
                    }
                },
                onRetryLocalSave = {
                    if (maintenance != null) {
                        scope.launch { maintenance.retryLocalSave() }
                    }
                },
                onReconnect = {
                    if (maintenance != null) {
                        scope.launch { maintenance.reconnect() }
                    }
                },
                onDismiss = { maintenance?.dismiss() },
                onContinueWizard = onEnterSetupWizard,
            ),
        onAddressChange = viewModel::onAddressChange,
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onTest = viewModel::testConnection,
        onSave = viewModel::save,
        onDiscard = onDone,
        onRetryCredentialSave = viewModel::retryCredentialSave,
        onDelete = viewModel::requestDelete,
        onConfirmCleartext = viewModel::confirmCleartext,
        onDismissCleartext = viewModel::dismissCleartext,
        onConfirmCertificate = viewModel::confirmCertificate,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissDelete = viewModel::dismissDelete,
        onDismissFeedback = viewModel::dismissFeedback,
    )
}

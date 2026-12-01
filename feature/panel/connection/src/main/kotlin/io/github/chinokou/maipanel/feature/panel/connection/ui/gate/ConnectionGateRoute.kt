package io.github.chinokou.maipanel.feature.panel.connection.ui.gate

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.platform.LocalNetworkPermission
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginCallbacks
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginUiState
import io.github.chinokou.maipanel.feature.panel.connection.ui.login.LoginViewModel
import io.github.chinokou.maipanel.feature.panel.connection.ui.setup.SetupWizardRoute

/**
 * 连接根页的 Route（docs/ARCHITECTURE.md §10.1、§6.7 第 1 条）。
 */
@Composable
internal fun ConnectionGateRoute(viewModel: LoginViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state: LoginUiState by viewModel.state.collectAsStateWithLifecycle()
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.retryHandshake()
        }
    val bridgeLocalNetworkPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.confirmPairing()
        }
    ConnectionGateScreen(
        state = state,
        createTokenState = viewModel.createTokenState,
        editTokenState = viewModel.editTokenState,
        callbacks =
            LoginCallbacks(
                onOpenCreateDialog = viewModel::openCreateDialog,
                onDismissCreateDialog = viewModel::dismissCreateDialog,
                onCreateModeChange = viewModel::onCreateModeChange,
                onCreateDisplayNameChange = viewModel::onCreateDisplayNameChange,
                onCreateAddressChange = viewModel::onCreateAddressChange,
                onCreateAddressFocusLost = viewModel::onCreateAddressFocusLost,
                onCreateBridgeDisplayNameChange = viewModel::onCreateBridgeDisplayNameChange,
                onSaveNewDirect = viewModel::saveNewDirect,
                onCompleteBridgePairing = viewModel::completeBridgePairing,
                onToggleExpandProfile = viewModel::toggleExpandProfile,
                onCollapseExpandedProfile = viewModel::collapseExpandedEditor,
                onEditDisplayNameChange = viewModel::onEditDisplayNameChange,
                onEditAddressChange = viewModel::onEditAddressChange,
                onEditAddressFocusLost = viewModel::onEditAddressFocusLost,
                onEditTokenChanged = viewModel::onEditTokenChanged,
                onSaveExpandedProfile = { loginAfterSave -> viewModel.saveExpandedProfile(loginAfterSave) },
                onLoginProfile = viewModel::loginProfile,
                onCancelLogin = viewModel::cancelLogin,
                onSetAutoLoginProfile = viewModel::setAutoLoginProfile,
                onReorderOtherInstances = viewModel::reorderOtherInstances,
                onMoveOutOfAutoLogin = viewModel::moveOutOfAutoLogin,
                onToggleSelectionMode = viewModel::toggleSelectionMode,
                onToggleSelectProfile = viewModel::toggleSelectProfile,
                onRequestBatchDelete = viewModel::requestBatchDelete,
                onRequestDeleteProfile = viewModel::requestDeleteProfile,
                onConfirmDeleteProfiles = viewModel::confirmDeleteProfiles,
                onDismissDeleteProfiles = viewModel::dismissDeleteProfiles,
                onShowCertificate = viewModel::loadCertificate,
                onConfirmCertificate = viewModel::confirmCertificate,
                onDismissCertificate = viewModel::dismissCertificate,
                onRequestLocalNetworkPermission = {
                    permissionLauncher.launch(LocalNetworkPermission.NAME)
                },
                onDismissNotice = viewModel::dismissNotice,
                onDismissFeedback = viewModel::dismissFeedback,
                onOpenScanner = viewModel::openScanner,
                onDismissScanner = viewModel::dismissScanner,
                onQrScanned = viewModel::onQrScanned,
                onPairingCodeInputChange = viewModel::onPairingCodeInputChange,
                onParsePairingCode = viewModel::parsePairingCodeInput,
                onPastePairingCode = viewModel::pastePairingCode,
                onConfirmPairing = {
                    val needsLocalNetworkPermission: Boolean =
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
                            context.checkSelfPermission(LocalNetworkPermission.NAME) != PackageManager.PERMISSION_GRANTED
                    if (needsLocalNetworkPermission) {
                        bridgeLocalNetworkPermissionLauncher.launch(LocalNetworkPermission.NAME)
                    } else {
                        viewModel.confirmPairing()
                    }
                },
                onClearPendingPairing = viewModel::clearPendingPairing,
                onCancelBridgePairing = viewModel::cancelBridgePairing,
            ),
        setupRequiredContent = { SetupWizardRoute() },
    )
}

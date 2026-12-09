package io.github.chinokou.maipanel.feature.panel.settings.ui.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateUiSnapshot
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.SettingsUiState
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.SettingsViewModel

/**
 * 关于页的 Route（docs/ARCHITECTURE.md §11.1）。
 */
@Composable
internal fun AboutRoute(
    onBack: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDeveloperTools: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: AboutUpdateViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    val updateSnapshot: AppUpdateUiSnapshot by updateViewModel.updateSnapshot.collectAsStateWithLifecycle()
    AboutScreen(
        versionText = state.versionText,
        coreRangeText = state.coreRangeText,
        onBack = onBack,
        onOpenLicense = onOpenLicense,
        onOpenDeveloperTools = onOpenDeveloperTools,
        checkingUpdate = updateSnapshot.checking,
        updateUpToDate = updateSnapshot.lastResult is AppUpdateCheckResult.UpToDate,
        updateFailedMessage = (updateSnapshot.lastResult as? AppUpdateCheckResult.Failed)?.message,
        onCheckUpdate = updateViewModel::checkForUpdates,
        modifier = modifier,
    )
}

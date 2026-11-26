package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 设置页的 Route（docs/ARCHITECTURE.md §11.1）。
 */
@Composable
internal fun SettingsRoute(
    onBack: () -> Unit,
    onNavigate: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) {
        viewModel.refreshStorageSummary()
    }
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        callbacks = SettingsCallbacks(onNavigate = onNavigate),
        onBack = onBack,
        modifier = modifier,
    )
}

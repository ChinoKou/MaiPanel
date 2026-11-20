package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController

/**
 * 实时连接与后台保活设置页的 Route（docs/ARCHITECTURE.md §11.1）。
 */
@Composable
internal fun RealtimeSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    val keepAliveController = LocalBackgroundKeepAliveController.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        keepAliveController.refreshReadiness()
    }
    RealtimeSettingsScreen(
        state = state,
        callbacks =
            RealtimeSettingsCallbacks(
                onSetBackgroundKeepAlive = viewModel::setRealtimeBackgroundKeepAlive,
                onSetLogsOutsideReceiving = viewModel::setLogsKeepReceivingOutsidePage,
                onSetLogsErrorNotification = viewModel::setLogsErrorNotificationEnabled,
                onSetLogsReplayCount = viewModel::setLogsReplayCount,
                onSetLogsRetentionDays = viewModel::setLogsRetentionDays,
                onSetLogsRetentionMaxCount = viewModel::setLogsRetentionMaxCount,
            ),
        onBack = onBack,
        modifier = modifier,
    )
}

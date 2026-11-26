package io.github.chinokou.maipanel.feature.panel.home.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.home.notifications.NotificationCenterTab
import kotlinx.coroutines.launch

/**
 * 通知中心页面的 Route（docs/ARCHITECTURE.md §11.1、§12）。
 */
@Composable
internal fun NotificationsRoute(
    onBack: () -> Unit,
    onOpenNotice: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit = {},
    initialTab: NotificationCenterTab = NotificationCenterTab.Inbox,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state: NotificationsUiState by viewModel.state.collectAsStateWithLifecycle()
    val navigator: MaiNavigator = LocalMaiNavigator.current
    val scope = rememberCoroutineScope()
    NotificationsScreen(
        state = state,
        initialTab = initialTab,
        callbacks =
            NotificationsCallbacks(
                onBack = onBack,
                onOpenNotice = onOpenNotice,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onRetry = viewModel::refresh,
                onMarkInboxRead = viewModel::markInboxRead,
                onMarkAllInboxRead = viewModel::markAllInboxRead,
                onDeleteInboxEntry = viewModel::deleteInboxEntry,
                onClearReadInbox = viewModel::clearReadInbox,
                onNavigateInboxEntry = { entryId ->
                    scope.launch {
                        val dest = viewModel.resolveInboxDestination(entryId)
                        if (dest != null) {
                            navigator.navigate(dest)
                        }
                    }
                },
            ),
        modifier = modifier,
    )
}

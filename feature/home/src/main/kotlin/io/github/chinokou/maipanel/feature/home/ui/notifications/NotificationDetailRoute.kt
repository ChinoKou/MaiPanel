package io.github.chinokou.maipanel.feature.home.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.expert.rawDataPrefill

/**
 * 通知详情的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param noticeId 通知标识。
 * @param onBack 返回通知页；确认更新提示成功后也返回。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun NotificationDetailRoute(
    noticeId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(noticeId) { viewModel.setNoticeId(noticeId) }
    val state: NotificationDetailUiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.acknowledgeSucceeded) {
        if (state.acknowledgeSucceeded) {
            viewModel.onAcknowledgeHandled()
            onBack()
        }
    }
    val navigator: MaiNavigator = LocalMaiNavigator.current
    NotificationDetailScreen(
        state = state,
        callbacks =
            NotificationDetailCallbacks(
                onBack = onBack,
                onAcknowledge = viewModel::acknowledge,
                onDismissAcknowledge = viewModel::dismissAcknowledge,
                onRetry = viewModel::refresh,
                onViewRawData = { request ->
                    navigator.navigate(rawDataPrefill(method = request.method, pathTemplate = request.pathTemplate))
                },
            ),
        modifier = modifier,
    )
}

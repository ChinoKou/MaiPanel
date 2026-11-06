package io.github.chinokou.maipanel.feature.home.ui.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.expert.rawDataPrefill

/**
 * 通知页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回首页。
 * @param onOpenNotice 打开通知详情。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun NotificationsRoute(
    onBack: () -> Unit,
    onOpenNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state: NotificationsUiState by viewModel.state.collectAsStateWithLifecycle()
    val navigator: MaiNavigator = LocalMaiNavigator.current
    NotificationsScreen(
        state = state,
        callbacks =
            NotificationsCallbacks(
                onBack = onBack,
                onOpenNotice = onOpenNotice,
                onRetry = viewModel::refresh,
                onViewRawData = { request ->
                    navigator.navigate(rawDataPrefill(method = request.method, pathTemplate = request.pathTemplate))
                },
            ),
        modifier = modifier,
    )
}

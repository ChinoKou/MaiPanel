package io.github.chinokou.maipanel.feature.overview.ui.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 概览的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 实例状态的轮询在页面处于 `STARTED` 时收集：进入前台立即读取一次，之后每 30 秒读取一次；
 * 离开前台时收集取消、轮询停止。打开固定入口由外壳把区域页放进功能目录的 back stack。
 *
 * @param onOpenArea 打开一个能力区域。
 * @param onOpenRawData 用失败请求的方法与路径模板打开专家模式的请求编辑器。
 * @param modifier 修饰符。
 */
@Composable
internal fun OverviewRoute(
    onOpenArea: (Destination) -> Unit,
    onOpenRawData: (RequestSummary) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state: OverviewUiState by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.statusUpdates().collect { }
        }
    }
    OverviewScreen(
        state = state,
        callbacks =
            OverviewCallbacks(
                onRefresh = viewModel::refresh,
                onRefreshUpdateNotice = viewModel::refreshUpdateNotice,
                onOpenNews = viewModel::openNews,
                onOpenUpdateNotice = viewModel::openUpdateNotice,
                onOpenPinnedPicker = viewModel::openPinnedAreaPicker,
                onTogglePinned = viewModel::togglePinned,
                onAcknowledge = viewModel::acknowledgeNotice,
                onDismissAcknowledge = viewModel::dismissAcknowledge,
                onSheetExpandedChange = viewModel::setSheetExpanded,
                onDismissSheet = viewModel::dismissSheet,
                onOpenArea = onOpenArea,
                onLinkResult = viewModel::onLinkResult,
                onDismissLinkFeedback = viewModel::dismissLinkFeedback,
                onViewRawData = onOpenRawData,
            ),
        modifier = modifier,
    )
}

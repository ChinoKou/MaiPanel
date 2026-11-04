package io.github.chinokou.maipanel.feature.expert.ui.editor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.navigation.expert.RequestPrefill
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry

/**
 * 请求编辑器的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 预填在页面进入时写入 ViewModel；状态就绪前显示加载状态，避免编辑器用空内容初始化。从目录或左栏
 * 打开另一个端点前清空当前响应体（最多 8 MiB），避免逐次打开端点时旧响应随条目累积；配置变化导致的
 * 组合重建不清空响应，ViewModel 在重建后继续提供响应。
 *
 * @param prefill 预填内容。
 * @param onOpenEndpoint 从目录窗格打开另一个端点。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun RequestEditorRoute(
    prefill: RequestPrefill?,
    onOpenEndpoint: (EndpointCatalogEntry) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RequestEditorViewModel = hiltViewModel(),
) {
    LaunchedEffect(prefill) { viewModel.initialize(prefill) }
    val state: RequestEditorUiState by viewModel.state.collectAsStateWithLifecycle()
    if (!state.initialized) {
        MaiLoadingState(modifier = modifier)
        return
    }
    RequestEditorScreen(
        state = state,
        onOpenEndpoint = { entry ->
            viewModel.clearResponse()
            onOpenEndpoint(entry)
        },
        callbacks =
            RequestEditorCallbacks(
                onPathParameterChange = viewModel::updatePathParameter,
                onQueryParameterChange = viewModel::updateQueryParameter,
                onAddQueryParameter = viewModel::addQueryParameter,
                onRemoveQueryParameter = viewModel::removeQueryParameter,
                onExecute = viewModel::execute,
                onSelectView = viewModel::selectView,
            ),
        modifier = modifier,
    )
}

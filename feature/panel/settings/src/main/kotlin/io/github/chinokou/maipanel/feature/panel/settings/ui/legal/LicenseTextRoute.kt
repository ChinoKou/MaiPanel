package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 许可全文页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param textAsset 授权文本在 assets 中的路径。
 * @param onBack 返回许可页。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun LicenseTextRoute(
    textAsset: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicenseTextViewModel = hiltViewModel(),
) {
    LaunchedEffect(textAsset) { viewModel.load(textAsset) }
    val state: LicenseTextUiState by viewModel.state.collectAsStateWithLifecycle()
    LicenseTextScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

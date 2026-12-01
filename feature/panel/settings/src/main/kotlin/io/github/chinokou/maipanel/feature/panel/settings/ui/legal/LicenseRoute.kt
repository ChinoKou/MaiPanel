package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 开源许可页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回关于页。
 * @param onOpenLibrary 打开对应条目的许可详情与全文。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun LicenseRoute(
    onBack: () -> Unit,
    onOpenLibrary: (libraryId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicenseViewModel = hiltViewModel(),
) {
    val state: LicensePageUiState by viewModel.state.collectAsStateWithLifecycle()
    LicenseScreen(
        state = state,
        onBack = onBack,
        onOpenLibrary = onOpenLibrary,
        modifier = modifier,
    )
}

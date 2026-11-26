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
 * @param onOpenLicenseText 打开一份授权全文。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun LicenseRoute(
    onBack: () -> Unit,
    onOpenLicenseText: (textAsset: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicenseViewModel = hiltViewModel(),
) {
    val state: LicensePageUiState by viewModel.state.collectAsStateWithLifecycle()
    LicenseScreen(
        state = state,
        onBack = onBack,
        onOpenLicenseText = onOpenLicenseText,
        modifier = modifier,
    )
}

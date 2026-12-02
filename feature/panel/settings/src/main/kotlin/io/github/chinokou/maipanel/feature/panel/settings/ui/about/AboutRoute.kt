package io.github.chinokou.maipanel.feature.panel.settings.ui.about

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.SettingsUiState
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.SettingsViewModel

/**
 * 关于页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回设置页。
 * @param onOpenLicense 打开开源许可页。
 * @param modifier 修饰符。
 * @param viewModel 与设置页相同的数据来源，提供应用版本与 Core 版本范围。
 */
@Composable
internal fun AboutRoute(
    onBack: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDeveloperTools: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    AboutScreen(
        versionText = state.versionText,
        coreRangeText = state.coreRangeText,
        onBack = onBack,
        onOpenLicense = onOpenLicense,
        onOpenDeveloperTools = onOpenDeveloperTools,
        modifier = modifier,
    )
}

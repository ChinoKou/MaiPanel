package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 外观页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回设置页。
 * @param modifier 修饰符。
 * @param viewModel 设置与关于共用的状态来源。
 */
@Composable
internal fun AppearanceSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    AppearanceSettingsScreen(
        state = state,
        callbacks =
            AppearanceSettingsCallbacks(
                onThemeModeChange = viewModel::setThemeMode,
                onThemeStyleChange = viewModel::setThemeStyle,
                onDynamicColorChange = viewModel::setDynamicColor,
            ),
        onBack = onBack,
        modifier = modifier,
    )
}

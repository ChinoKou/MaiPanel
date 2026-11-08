package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 设置页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 页面只负责应用级入口，外观、语言与应用锁的交互由各自的页面承担。
 *
 * @param onBack 返回首页。
 * @param onNavigate 打开一个目的地。
 * @param modifier 修饰符。
 * @param viewModel 设置与关于共用的状态来源。
 */
@Composable
internal fun SettingsRoute(
    onBack: () -> Unit,
    onNavigate: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state: SettingsUiState by viewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        callbacks = SettingsCallbacks(onNavigate = onNavigate),
        onBack = onBack,
        modifier = modifier,
    )
}

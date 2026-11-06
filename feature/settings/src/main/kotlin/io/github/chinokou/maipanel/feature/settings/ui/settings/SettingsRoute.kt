package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 设置页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * 页面每次回到前台都重新探测设备解锁能力，系统设置里新增或移除锁屏后开关的可用性与原因随之更新。
 *
 * @param onBack 返回首页。
 * @param onNavigate 打开一个目的地；实例管理与关于由页面经它进入。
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
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshLockAvailability() }
    SettingsScreen(
        state = state,
        callbacks =
            SettingsCallbacks(
                onThemeModeChange = viewModel::setThemeMode,
                onThemeStyleChange = viewModel::setThemeStyle,
                onDynamicColorChange = viewModel::setDynamicColor,
                onLocaleChange = viewModel::setLanguage,
                onEnableLock = viewModel::enableLock,
                onDisableLock = viewModel::disableLock,
                onLockTimeoutChange = viewModel::setAppLockTimeout,
                onNavigate = onNavigate,
            ),
        onBack = onBack,
        modifier = modifier,
    )
}

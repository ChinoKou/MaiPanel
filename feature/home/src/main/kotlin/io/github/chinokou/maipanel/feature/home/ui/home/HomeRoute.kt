package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * 首页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onOpenSettings 打开设置页。
 * @param onOpenNotifications 打开通知页。
 * @param onOpenModule 打开一个模块的入口页。
 * @param onOpenCatalog 打开"全部模块"页。
 * @param onOpenCardSettings 打开"全部模块"页的卡片分段。
 * @param onOpenProfileSwitcher 打开实例切换的底部面板。
 * @param onOpenSearch 打开全局搜索。
 * @param modifier 修饰符。
 * @param viewModel 首页状态。
 */
@Composable
internal fun HomeRoute(
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenModule: (Destination) -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenCardSettings: () -> Unit,
    onOpenProfileSwitcher: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state: HomeUiState by viewModel.state.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        callbacks =
            HomeCallbacks(
                onOpenSettings = onOpenSettings,
                onOpenSearch = onOpenSearch,
                onOpenNotifications = onOpenNotifications,
                onOpenModule = onOpenModule,
                onOpenCatalog = onOpenCatalog,
                onOpenCardSettings = onOpenCardSettings,
                onOpenProfileSwitcher = onOpenProfileSwitcher,
                onStartEdit = viewModel::startEditing,
                onCancelEdit = viewModel::cancelEditing,
                onCompleteEdit = viewModel::completeEditing,
                onMoveModule = viewModel::moveModule,
                onMoveModuleUp = viewModel::moveModuleUp,
                onMoveModuleDown = viewModel::moveModuleDown,
                onToggleModuleHidden = viewModel::toggleModuleHidden,
                onHiddenPanelExpandedChange = viewModel::setHiddenPanelExpanded,
            ),
        modifier = modifier,
    )
}

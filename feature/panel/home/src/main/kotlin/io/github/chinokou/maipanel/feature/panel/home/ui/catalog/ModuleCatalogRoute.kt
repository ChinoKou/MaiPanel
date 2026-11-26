package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.Destination

/**
 * "全部应用"页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回上一页。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun ModuleCatalogRoute(
    onBack: () -> Unit,
    onOpen: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ModuleCatalogViewModel = hiltViewModel(),
) {
    val state: ModuleCatalogUiState by viewModel.state.collectAsStateWithLifecycle()
    ModuleCatalogScreen(
        state = state,
        callbacks =
            ModuleCatalogCallbacks(
                onBack = onBack,
                onOpen = { app -> onOpen(app.entry) },
                onSave = viewModel::saveChanges,
                onDiscard = viewModel::discardChanges,
                onMoveDrawerModuleUp = viewModel::moveDrawerModuleUp,
                onMoveDrawerModuleDown = viewModel::moveDrawerModuleDown,
                onReorderDrawerModules = viewModel::reorderDrawerModules,
                onSetModuleVisible = viewModel::setModuleVisible,
                onMountNavModule = viewModel::mountNavModule,
                onUnmountNavModule = viewModel::unmountNavModule,
                onMoveNavModuleUp = viewModel::moveNavModuleUp,
                onMoveNavModuleDown = viewModel::moveNavModuleDown,
                onReorderNavModules = viewModel::reorderNavModules,
                onDismissNavMessage = viewModel::dismissNavMessage,
            ),
        modifier = modifier,
    )
}

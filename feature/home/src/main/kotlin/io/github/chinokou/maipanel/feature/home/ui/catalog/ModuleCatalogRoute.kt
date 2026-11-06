package io.github.chinokou.maipanel.feature.home.ui.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalogSection
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns

/**
 * "全部模块"页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onBack 返回首页。
 * @param onBackToHome 回到首页顶层的根页面；"编辑"把导航拉回首页后进入编辑态。
 * @param section 打开时定位到的分段。
 * @param modifier 修饰符。
 * @param viewModel 页面状态。
 */
@Composable
internal fun ModuleCatalogRoute(
    onBack: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
    section: ModuleCatalogSection = ModuleCatalogSection.Drawer,
    viewModel: ModuleCatalogViewModel = hiltViewModel(),
) {
    val state: ModuleCatalogUiState by viewModel.state.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val fontScale: Float = LocalDensity.current.fontScale
    val columns: Int = homeGridColumns(widthDp = configuration.screenWidthDp, fontScale = fontScale)
    ModuleCatalogScreen(
        state = state,
        columns = columns,
        callbacks =
            ModuleCatalogCallbacks(
                onBack = onBack,
                onOpenHomeEdit = {
                    viewModel.requestHomeEdit()
                    onBackToHome()
                },
                onSaveDrawerOrder = viewModel::saveDrawerOrder,
                onCancelDrawerOrder = viewModel::cancelDrawerOrder,
                onMoveDrawerModuleUp = viewModel::moveDrawerModuleUp,
                onMoveDrawerModuleDown = viewModel::moveDrawerModuleDown,
                onSetModuleVisible = viewModel::setModuleVisible,
                onMoveCardUp = { cardId -> viewModel.moveCard(cardId = cardId, up = true) },
                onMoveCardDown = { cardId -> viewModel.moveCard(cardId = cardId, up = false) },
                onSetCardVisible = viewModel::setCardVisible,
                onMountNavModule = viewModel::mountNavModule,
                onUnmountNavModule = viewModel::unmountNavModule,
                onMoveNavModuleUp = viewModel::moveNavModuleUp,
                onMoveNavModuleDown = viewModel::moveNavModuleDown,
                onSaveNavOrder = viewModel::saveNavOrder,
                onCancelNavOrder = viewModel::cancelNavOrder,
                onDismissNavMessage = viewModel::dismissNavMessage,
            ),
        modifier = modifier,
        initialSection = section,
    )
}

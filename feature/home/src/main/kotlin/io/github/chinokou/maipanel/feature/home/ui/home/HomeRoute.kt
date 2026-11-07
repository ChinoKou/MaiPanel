package io.github.chinokou.maipanel.feature.home.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkData

/**
 * 首页的 Route（docs/ARCHITECTURE.md §11.1）。
 *
 * @param onOpenSettings 打开设置页。
 * @param onOpenNotifications 打开通知页。
 * @param onOpenModule 打开一个应用的入口页。
 * @param onOpenCatalog 打开"全部应用"页。
 * @param onOpenCards 打开编辑小组件面板。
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
    onOpenCards: () -> Unit,
    onOpenProfileSwitcher: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state: HomeUiState by viewModel.state.collectAsStateWithLifecycle()
    BenchmarkData(
        "home",
        "home",
        state.layoutReady && state.updateNoticeReady,
        mapOf("cardCount" to state.cards.size.toString(), "moduleCount" to state.moduleOrder.size.toString(), "input" to "live-production"),
        if (state.updateNoticeFailed) "首页更新提示读取失败" else null,
    )
    HomeScreen(
        state = state,
        callbacks =
            HomeCallbacks(
                onOpenSettings = onOpenSettings,
                onOpenSearch = onOpenSearch,
                onOpenNotifications = onOpenNotifications,
                onOpenModule = onOpenModule,
                onOpenCatalog = onOpenCatalog,
                onOpenCards = onOpenCards,
                onOpenProfileSwitcher = onOpenProfileSwitcher,
            ),
        modifier = modifier,
    )
}

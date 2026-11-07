package io.github.chinokou.maipanel.feature.home.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.core.ui.home.homeGridColumns
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogCallbacks
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogScreen
import io.github.chinokou.maipanel.feature.home.ui.catalog.ModuleCatalogUiState

/** 宽窗口导航的目录入口使用生产 Screen，固定内容不写入用户布局。 */
internal class CatalogBenchmarkWorkload(
    modules: Set<ModuleDescriptor>,
) : BenchmarkWorkload {
    private val modules: List<ModuleDescriptor> =
        modules.filter { module -> module.id in setOf("chat", "journal") }.sortedBy { module -> module.id }
    override val id: String = "catalog"
    override val contentMetadata: Map<String, String> = mapOf("moduleCount" to modules.size.toString())

    @Composable
    override fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    ) {
        ModuleCatalogScreen(
            state = ModuleCatalogUiState(drawerModules = modules, navModules = modules),
            columns = homeGridColumns(LocalConfiguration.current.screenWidthDp, LocalDensity.current.fontScale),
            callbacks =
                ModuleCatalogCallbacks(
                    onBack = onBack,
                    onSaveDrawerOrder = {},
                    onCancelDrawerOrder = {},
                    onMoveDrawerModuleUp = {},
                    onMoveDrawerModuleDown = {},
                    onSetModuleVisible = { _, _ -> },
                    onMountNavModule = {},
                    onUnmountNavModule = {},
                    onMoveNavModuleUp = {},
                    onMoveNavModuleDown = {},
                    onSaveNavOrder = {},
                    onCancelNavOrder = {},
                    onDismissNavMessage = {},
                ),
        )
    }
}

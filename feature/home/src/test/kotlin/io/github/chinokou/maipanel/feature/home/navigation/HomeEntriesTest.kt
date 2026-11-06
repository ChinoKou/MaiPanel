package io.github.chinokou.maipanel.feature.home.navigation

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.navigation.home.HomeCards
import io.github.chinokou.maipanel.core.navigation.home.ModuleCatalog
import io.github.chinokou.maipanel.feature.home.di.HomeModule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/**
 * 首页相关条目的注册（docs/ARCHITECTURE.md §10.3 第 2、3 条）。
 *
 * 直接调用 `HomeModule.entries()` 取得安装器：编辑小组件面板带浮层 metadata，全部应用页是普通条目。
 * 条目内容需要应用级 Hilt 绑定，页面行为由 `HomeScreenTest`、`ModuleCatalogTest` 与 `HomeCardsSheetTest` 覆盖。
 */
@RunWith(AndroidJUnit4::class)
class HomeEntriesTest {
    private val provider: (NavKey) -> NavEntry<NavKey> =
        entryProvider<NavKey> {
            HomeModule.entries().install(this)
        }

    @Test
    fun widgetPanelIsRegisteredAsABottomSheetOverlay() {
        val entry: NavEntry<NavKey> = provider(HomeCards)

        assertTrue(entry.metadata.isNotEmpty(), "编辑小组件面板带底部浮层 metadata")
    }

    @Test
    fun allAppsPageIsRegisteredAsAnOrdinaryEntry() {
        val entry: NavEntry<NavKey> = provider(ModuleCatalog)

        assertTrue(entry.metadata.isEmpty(), "全部应用页是普通页面，不带窗格或浮层 metadata")
    }
}

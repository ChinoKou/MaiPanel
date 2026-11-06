package io.github.chinokou.maipanel.feature.home.ui.catalog

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.domain.HomeEditController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.home.testCards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** "全部模块"页的写入时机（docs/ARCHITECTURE.md §11.2）。 */
class ModuleCatalogViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private val optional: ModuleDescriptor =
        HomeTestModules.module(id = "optional", group = AreaGroup.Run, defaultHomeVisible = false)

    private val modules: List<ModuleDescriptor> = HomeTestModules.four + optional

    private val store: InMemoryPreferencesStore = InMemoryPreferencesStore()

    private val repository: HomeLayoutRepository =
        HomeLayoutRepository(
            preferencesStore = store,
            controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
            moduleDescriptors = modules.toSet(),
            homeCards = testCards.toSet(),
            dispatchers = DefaultAppDispatchers,
        )

    private val viewModel: ModuleCatalogViewModel =
        ModuleCatalogViewModel(layoutRepository = repository, editController = HomeEditController())

    @Test
    fun moduleVisibilityIsWrittenImmediately() =
        runBlocking {
            viewModel.awaitDrawer()
            val optionalHidden: List<String> =
                viewModel.state.value.hiddenModules
                    .map { module -> module.id }
            assertEquals(listOf("optional"), optionalHidden, "默认不显示在首页的模块进入隐藏列表")

            viewModel.setModuleVisible("system", visible = false)
            val hiddenPreferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { preferences -> "system" in preferences.hiddenModuleIds }
                }
            assertEquals(setOf("system"), hiddenPreferences.hiddenModuleIds)
        }

    @Test
    fun showingADefaultHiddenModuleAddsItToTheHomeOrder() =
        runBlocking {
            viewModel.awaitDrawer()

            viewModel.setModuleVisible("optional", visible = true)
            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> "optional" in current.homeModuleIds }
                }

            assertEquals(listOf("optional"), preferences.homeModuleIds)
            assertEquals(emptySet(), preferences.hiddenModuleIds)
            val drawer: List<String> =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    repository.layout.first { layout -> layout.drawerModules.any { it.id == "optional" } }
                }.drawerModules.map { module -> module.id }
            assertEquals("optional", drawer.first())
        }

    @Test
    fun cardOrderIsWrittenImmediately() =
        runBlocking {
            viewModel.awaitDrawer()

            viewModel.moveCard(cardId = "news", up = true)
            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> current.homeCardIds.firstOrNull() == "news" }
                }

            assertEquals(listOf("news", "status"), preferences.homeCardIds)
        }

    @Test
    fun cancelingDrawerDraftKeepsSavedOrder() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.moveDrawerModuleUp("plugins")

            assertNotNull(viewModel.state.value.draftOrder, "移动后建立草稿")
            viewModel.cancelDrawerOrder()

            assertNull(viewModel.state.value.draftOrder, "取消只丢弃草稿")
            assertEquals(AppPreferences(), store.preferences.first(), "取消不写入设置")
            assertEquals(
                listOf("monitor", "system", "config", "plugins"),
                viewModel.state.value.drawerModules
                    .map { module -> module.id },
                "取消后抽屉顺序保持保存值",
            )
        }

    @Test
    fun savingDrawerDraftWritesTheNewOrder() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.moveDrawerModuleUp("plugins")
            viewModel.saveDrawerOrder()

            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> current.homeModuleIds.isNotEmpty() }
                }

            assertEquals(listOf("monitor", "system", "plugins", "config"), preferences.homeModuleIds)
            assertNull(viewModel.state.value.draftOrder)
        }

    private suspend fun ModuleCatalogViewModel.awaitDrawer() {
        withTimeout(WAIT_TIMEOUT_MILLIS) {
            state.first { current -> current.drawerModules.isNotEmpty() }
        }
    }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 5_000L
    }
}

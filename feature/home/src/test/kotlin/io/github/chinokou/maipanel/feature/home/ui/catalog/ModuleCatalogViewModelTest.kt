package io.github.chinokou.maipanel.feature.home.ui.catalog

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.core.testing.MainDispatcherRule
import io.github.chinokou.maipanel.feature.home.HomeTestModules
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeEditController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.home.domain.NavMountController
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

/** "全部模块"页的写入时机（docs/ARCHITECTURE.md §11.2、§10.2）。 */
class ModuleCatalogViewModelTest {
    @get:Rule
    val mainDispatcherRule: MainDispatcherRule = MainDispatcherRule()

    private val optional: ModuleDescriptor =
        HomeTestModules.module(id = "optional", group = AreaGroup.Run, defaultHomeVisible = false)

    private val agent: ModuleDescriptor = HomeTestModules.module(id = "agent", group = AreaGroup.Interact)

    private val modules: List<ModuleDescriptor> = HomeTestModules.four + optional

    private val store: InMemoryPreferencesStore = InMemoryPreferencesStore()

    private val repository: HomeLayoutRepository = newRepository(store)

    private val viewModel: ModuleCatalogViewModel =
        ModuleCatalogViewModel(
            layoutRepository = repository,
            navMountController = NavMountController(layoutRepository = repository, moduleDescriptors = modules.toSet()),
            editController = HomeEditController(),
        )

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
            assertEquals(
                setOf("optional", "system"),
                hiddenPreferences.hiddenModuleIds,
                "写入的是隐藏集合，默认隐藏的模块也在其中",
            )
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

            assertEquals(
                listOf("monitor", "system", "config", "plugins", "optional"),
                preferences.homeModuleIds,
                "写入的是显示后的抽屉顺序",
            )
            assertEquals(emptySet(), preferences.hiddenModuleIds)
            val drawer: List<String> =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    repository.layout.first { layout -> layout.drawerModules.any { it.id == "optional" } }
                }.drawerModules.map { module -> module.id }
            assertEquals("optional", drawer.last())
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

    @Test
    fun mountingANavModuleIsWrittenImmediately() =
        runBlocking {
            viewModel.awaitDrawer()

            viewModel.mountNavModule("system")
            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> "system" in current.navModuleIds }
                }

            assertEquals(listOf("system"), preferences.navModuleIds)
            assertNull(viewModel.state.value.navMessage, "挂载成功不显示提示")
        }

    @Test
    fun unmountingANavModuleIsWrittenImmediately() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.mountNavModule("system")
            withTimeout(WAIT_TIMEOUT_MILLIS) {
                store.preferences.first { current -> "system" in current.navModuleIds }
            }

            viewModel.unmountNavModule("system")
            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> "system" !in current.navModuleIds }
                }

            assertEquals(emptyList(), preferences.navModuleIds)
        }

    @Test
    fun mountingBeyondTheLimitShowsAMessage() =
        runBlocking {
            val full: List<String> = listOf("system", "monitor", "config", "plugins")
            val fullModules: List<ModuleDescriptor> = modules + agent
            val fullStore: InMemoryPreferencesStore = InMemoryPreferencesStore(AppPreferences(navModuleIds = full))
            val fullRepository: HomeLayoutRepository = newRepository(store = fullStore, moduleList = fullModules)
            val fullViewModel: ModuleCatalogViewModel =
                ModuleCatalogViewModel(
                    layoutRepository = fullRepository,
                    navMountController =
                        NavMountController(layoutRepository = fullRepository, moduleDescriptors = fullModules.toSet()),
                    editController = HomeEditController(),
                )
            fullViewModel.awaitDrawer()

            fullViewModel.mountNavModule("agent")

            withTimeout(WAIT_TIMEOUT_MILLIS) {
                fullViewModel.state.first { current -> current.navMessage != null }
            }
            assertEquals(R.string.home_catalog_nav_limit, fullViewModel.state.value.navMessage)
            assertEquals(full, fullStore.preferences.first().navModuleIds, "超限挂载不写入")

            fullViewModel.dismissNavMessage()
            assertNull(fullViewModel.state.value.navMessage, "提示可以关闭")
        }

    @Test
    fun cancelingNavDraftKeepsSavedOrder() =
        runBlocking {
            val navStore: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = listOf("system", "monitor")))
            val navRepository: HomeLayoutRepository = newRepository(navStore)
            val navViewModel: ModuleCatalogViewModel =
                ModuleCatalogViewModel(
                    layoutRepository = navRepository,
                    navMountController = NavMountController(layoutRepository = navRepository, moduleDescriptors = modules.toSet()),
                    editController = HomeEditController(),
                )
            navViewModel.awaitDrawer()
            navViewModel.awaitNav(listOf("system", "monitor"))

            navViewModel.moveNavModuleUp("monitor")
            assertNotNull(navViewModel.state.value.draftNavOrder, "移动后建立底栏草稿")
            navViewModel.cancelNavOrder()

            assertNull(navViewModel.state.value.draftNavOrder, "取消只丢弃草稿")
            assertEquals(listOf("system", "monitor"), navStore.preferences.first().navModuleIds, "取消不写入设置")
        }

    @Test
    fun savingNavDraftWritesTheNewOrder() =
        runBlocking {
            val navStore: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = listOf("system", "monitor")))
            val navRepository: HomeLayoutRepository = newRepository(navStore)
            val navViewModel: ModuleCatalogViewModel =
                ModuleCatalogViewModel(
                    layoutRepository = navRepository,
                    navMountController = NavMountController(layoutRepository = navRepository, moduleDescriptors = modules.toSet()),
                    editController = HomeEditController(),
                )
            navViewModel.awaitDrawer()
            navViewModel.awaitNav(listOf("system", "monitor"))

            navViewModel.moveNavModuleUp("monitor")
            navViewModel.saveNavOrder()

            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    navStore.preferences.first { current -> current.navModuleIds == listOf("monitor", "system") }
                }
            assertEquals(listOf("monitor", "system"), preferences.navModuleIds)
            assertNull(navViewModel.state.value.draftNavOrder)
        }

    private fun newRepository(
        store: InMemoryPreferencesStore,
        moduleList: List<ModuleDescriptor> = modules,
    ): HomeLayoutRepository =
        HomeLayoutRepository(
            preferencesStore = store,
            controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
            moduleDescriptors = moduleList.toSet(),
            homeCards = testCards.toSet(),
            dispatchers = DefaultAppDispatchers,
        )

    private suspend fun ModuleCatalogViewModel.awaitDrawer() {
        withTimeout(WAIT_TIMEOUT_MILLIS) {
            state.first { current -> current.drawerModules.isNotEmpty() }
        }
    }

    private suspend fun ModuleCatalogViewModel.awaitNav(expected: List<String>) {
        withTimeout(WAIT_TIMEOUT_MILLIS) {
            state.first { current -> current.navModules.map { module -> module.id } == expected }
        }
    }

    private companion object {
        private const val WAIT_TIMEOUT_MILLIS: Long = 5_000L
    }
}

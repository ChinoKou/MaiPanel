package io.github.chinokou.maipanel.feature.panel.home.ui.catalog

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutRepository
import io.github.chinokou.maipanel.feature.panel.home.testCards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** "全部应用"共享草稿与统一保存的 ViewModel 测试。 */
class ModuleCatalogViewModelTest {
    private val store: InMemoryPreferencesStore =
        InMemoryPreferencesStore(AppPreferences(navModulesCustomized = true))

    private val optional: ModuleDescriptor =
        HomeTestModules.module(id = "optional", group = AreaGroup.Configure, defaultHomeVisible = false, mountable = false)

    private val agent: ModuleDescriptor = HomeTestModules.module(id = "agent", group = AreaGroup.Interact)

    private val modules: List<ModuleDescriptor> = HomeTestModules.four + optional

    private val repository: HomeLayoutRepository = newRepository(store)

    private val viewModel: ModuleCatalogViewModel = ModuleCatalogViewModel(layoutRepository = repository)

    @Test
    fun visibilityChangesStayInSharedDraftUntilSaved() =
        runBlocking {
            viewModel.awaitDrawer()
            val optionalHidden: List<String> =
                viewModel.state.value.hiddenModules
                    .map { it.id }
            assertEquals(listOf("optional"), optionalHidden)

            viewModel.setModuleVisible("system", visible = false)
            assertTrue(viewModel.state.value.hasUnsavedChanges)
            assertFalse(
                viewModel.state.value.effectiveDrawerModules
                    .any { it.id == "system" },
            )
            assertTrue(
                viewModel.state.value.effectiveHiddenModules
                    .any { it.id == "system" },
            )
            assertEquals(emptySet(), store.preferences.first().hiddenModuleIds, "未保存前不写入存储")

            viewModel.saveChanges()
            val preferences: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> "system" in current.hiddenModuleIds }
                }
            assertEquals(setOf("optional", "system"), preferences.hiddenModuleIds)
            assertFalse(viewModel.state.value.hasUnsavedChanges)
            assertEquals(CatalogSaveState.Saved, viewModel.state.value.saveState)
        }

    @Test
    fun showingHiddenModuleAndReorderingAndNavPinShareSingleDraftAndSaveAtomically() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.awaitNav(emptyList())

            viewModel.setModuleVisible("optional", visible = true)
            viewModel.moveDrawerModuleUp("optional")
            viewModel.mountNavModule("system")
            viewModel.mountNavModule("monitor")
            viewModel.moveNavModuleUp("monitor")

            val state: ModuleCatalogUiState = viewModel.state.value
            assertTrue(state.hasUnsavedChanges)
            assertEquals(
                listOf("monitor", "system", "config", "optional", "plugins"),
                state.effectiveDrawerModules.map { it.id },
            )
            assertEquals(listOf("monitor", "system"), state.effectiveNavModules.map { it.id })
            assertEquals(AppPreferences(navModulesCustomized = true), store.preferences.first(), "统一保存前不写入任何一项")

            viewModel.saveChanges()
            val saved: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    store.preferences.first { current -> current.navModuleIds == listOf("monitor", "system") }
                }
            assertEquals(listOf("monitor", "system", "config", "optional", "plugins"), saved.homeModuleIds)
            assertEquals(emptySet(), saved.hiddenModuleIds)
            assertEquals(listOf("monitor", "system"), saved.navModuleIds)
            assertFalse(viewModel.state.value.hasUnsavedChanges)
        }

    @Test
    fun discardingDraftDropsAllUncommittedChangesAcrossTabs() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.awaitNav(emptyList())
            viewModel.setModuleVisible("system", visible = false)
            viewModel.moveDrawerModuleUp("plugins")
            viewModel.mountNavModule("config")

            assertNotNull(viewModel.state.value.draft)
            viewModel.discardChanges()

            assertNull(viewModel.state.value.draft)
            assertFalse(viewModel.state.value.hasUnsavedChanges)
            assertEquals(
                listOf("monitor", "system", "config", "plugins"),
                viewModel.state.value.effectiveDrawerModules
                    .map { it.id },
            )
            assertEquals(
                emptyList(),
                viewModel.state.value.effectiveNavModules
                    .map { it.id },
            )
            assertEquals(AppPreferences(navModulesCustomized = true), store.preferences.first())
        }

    @Test
    fun mountingBeyondLimitShowsDismissibleMessageWithoutDirtyingDraft() =
        runBlocking {
            val full: List<String> = listOf("system", "monitor", "config", "plugins")
            val fullModules: List<ModuleDescriptor> = modules + agent
            val fullStore = InMemoryPreferencesStore(AppPreferences(navModuleIds = full, navModulesCustomized = true))
            val fullRepository = newRepository(store = fullStore, moduleList = fullModules)
            val fullViewModel = ModuleCatalogViewModel(layoutRepository = fullRepository)
            fullViewModel.awaitDrawer()

            fullViewModel.mountNavModule("agent")
            assertEquals(R.string.home_catalog_nav_limit, fullViewModel.state.value.navMessage)
            assertFalse(fullViewModel.state.value.hasUnsavedChanges)
            assertEquals(full, fullStore.preferences.first().navModuleIds)

            fullViewModel.dismissNavMessage()
            assertNull(fullViewModel.state.value.navMessage)
        }

    @Test
    fun mountingUnmountableModuleShowsMessageWithoutDirtyingDraft() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.mountNavModule("optional")
            assertEquals(R.string.home_catalog_nav_not_mountable, viewModel.state.value.navMessage)
            assertFalse(viewModel.state.value.hasUnsavedChanges)
        }

    @Test
    fun unmountingInDraftRemovesFromEffectiveNavUntilSaved() =
        runBlocking {
            val navStore =
                InMemoryPreferencesStore(
                    AppPreferences(navModuleIds = listOf("system", "monitor"), navModulesCustomized = true),
                )
            val navViewModel = ModuleCatalogViewModel(layoutRepository = newRepository(navStore))
            navViewModel.awaitDrawer()
            navViewModel.awaitNav(listOf("system", "monitor"))

            navViewModel.unmountNavModule("system")
            assertTrue(navViewModel.state.value.hasUnsavedChanges)
            assertEquals(
                listOf("monitor"),
                navViewModel.state.value.effectiveNavModules
                    .map { it.id },
            )
            assertEquals(listOf("system", "monitor"), navStore.preferences.first().navModuleIds)

            navViewModel.saveChanges()
            val saved: AppPreferences =
                withTimeout(WAIT_TIMEOUT_MILLIS) {
                    navStore.preferences.first { current -> current.navModuleIds == listOf("monitor") }
                }
            assertEquals(listOf("monitor"), saved.navModuleIds)
        }

    @Test
    fun reorderingDrawerAndNavModulesRestoresSyncedStateWhenReverted() =
        runBlocking {
            val navStore =
                InMemoryPreferencesStore(
                    AppPreferences(navModuleIds = listOf("system", "monitor", "config"), navModulesCustomized = true),
                )
            val customViewModel = ModuleCatalogViewModel(layoutRepository = newRepository(navStore))
            customViewModel.awaitDrawer()
            customViewModel.awaitNav(listOf("system", "monitor", "config"))

            val originalDrawer = listOf("monitor", "system", "config", "plugins")
            val targetDrawer = listOf("plugins", "config", "system", "monitor")
            customViewModel.reorderDrawerModules(targetDrawer)
            assertTrue(customViewModel.state.value.hasUnsavedChanges)

            customViewModel.reorderNavModules(listOf("config", "system", "monitor"))
            assertEquals(
                listOf("config", "system", "monitor"),
                customViewModel.state.value.effectiveNavModules
                    .map { it.id },
            )

            customViewModel.reorderDrawerModules(originalDrawer)
            assertTrue(customViewModel.state.value.hasUnsavedChanges, "导航仍有未还原改动")

            customViewModel.reorderNavModules(listOf("system", "monitor", "config"))
            assertFalse(customViewModel.state.value.hasUnsavedChanges, "全部还原后自动清除脏状态")
            assertNull(customViewModel.state.value.draft)
        }

    @Test
    fun invalidReorderIdsDoNotMutateDraft() =
        runBlocking {
            viewModel.awaitDrawer()
            viewModel.reorderDrawerModules(listOf("monitor", "system", "unknown"))
            assertFalse(viewModel.state.value.hasUnsavedChanges)

            viewModel.reorderDrawerModules(listOf("monitor", "monitor", "config", "plugins"))
            assertFalse(viewModel.state.value.hasUnsavedChanges)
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

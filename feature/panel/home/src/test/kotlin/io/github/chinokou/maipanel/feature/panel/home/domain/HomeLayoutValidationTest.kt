package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.testCards
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals

/**
 * 底栏挂载清单的读取与写入（docs/ARCHITECTURE.md §10.2）。
 *
 * 读取时丢弃未登记、不可挂载、重复与超过上限的标识；下一次写入时清除它们。校验在布局仓库层执行，
 * `core:data` 不认识模块注册表。
 */
class HomeLayoutValidationTest {
    private val optional: ModuleDescriptor =
        HomeTestModules.module(id = "optional", group = AreaGroup.Configure, mountable = false)

    private val modules: List<ModuleDescriptor> = HomeTestModules.four + optional

    private val controller: HomeLayoutController =
        HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT)

    private fun resolvedNavModules(
        navModuleIds: List<String>,
        registry: List<ModuleDescriptor> = modules,
    ): List<String> =
        controller
            .resolve(
                AppPreferences(navModuleIds = navModuleIds, navModulesCustomized = true),
                registry,
                emptyList(),
            ).navModuleIds

    @Test
    fun storedUnregisteredIdentifiersAreIgnored() {
        assertEquals(listOf("system"), resolvedNavModules(listOf("missing", "system")))
    }

    @Test
    fun storedModulesThatCannotBeMountedAreIgnored() {
        assertEquals(listOf("system"), resolvedNavModules(listOf("optional", "system")))
    }

    @Test
    fun storedDuplicatesAreDropped() {
        assertEquals(listOf("system", "monitor"), resolvedNavModules(listOf("system", "monitor", "system")))
    }

    @Test
    fun storedEntriesBeyondTheLimitAreIgnored() {
        val registry: List<ModuleDescriptor> =
            (1..6).map { index -> HomeTestModules.module(id = "module-$index", group = AreaGroup.Run) }
        val ids: List<String> = registry.map { module -> module.id }

        assertEquals(ids.take(4), resolvedNavModules(ids, registry))
    }

    @Test
    fun theNextWriteClearsInvalidIdentifiers() =
        runBlocking {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences(
                        homeModuleIds = listOf("missing", "system"),
                        hiddenModuleIds = setOf("missing"),
                        navModuleIds = listOf("missing", "optional", "system", "system"),
                        navModulesCustomized = true,
                    ),
                )
            val repository: HomeLayoutRepository =
                HomeLayoutRepository(
                    preferencesStore = store,
                    controller = controller,
                    moduleDescriptors = modules.toSet(),
                    homeCards = testCards.toSet(),
                    dispatchers = DefaultAppDispatchers,
                )

            repository.update { layout -> layout.copy(drawerModules = layout.drawerModules.reversed()) }

            val written: AppPreferences = store.preferences.first()
            assertEquals(listOf("system"), written.navModuleIds, "写入时清除未登记、不可挂载与重复的底栏标识")
            assertEquals(
                listOf("plugins", "optional", "config", "monitor", "system"),
                written.homeModuleIds,
                "写入的是修改后的抽屉顺序",
            )
            assertEquals(emptySet(), written.hiddenModuleIds)
        }

    @Test
    fun invalidIdentifiersAreIgnoredWithoutAWrite() {
        val preferences: AppPreferences =
            AppPreferences(navModuleIds = listOf("missing", "system"), navModulesCustomized = true)

        val layout: HomeLayout = controller.resolve(preferences, modules, emptyList())

        assertEquals(listOf("system"), layout.navModuleIds, "读取时只忽略，不改写文件")
        assertEquals(listOf("missing", "system"), preferences.navModuleIds, "没有写入时设置保持原样")
    }
}

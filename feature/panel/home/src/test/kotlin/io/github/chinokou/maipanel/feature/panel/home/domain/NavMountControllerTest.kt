package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.panel.settings.AppPreferences
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.testCards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.io.IOException
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * 底栏挂载与卸载（docs/ARCHITECTURE.md §10.2）。
 *
 * 挂载与卸载写入设置；超限、不可挂载与重复都不写入；结果在写入完成后返回，写入失败时异常向上抛出。
 */
class NavMountControllerTest {
    private val optional: ModuleDescriptor =
        HomeTestModules.module(id = "optional", group = AreaGroup.Configure, mountable = false)

    private val agent: ModuleDescriptor = HomeTestModules.module(id = "agent", group = AreaGroup.Interact)

    private val modules: List<ModuleDescriptor> = HomeTestModules.four + optional + agent

    private fun newController(store: InMemoryPreferencesStore = InMemoryPreferencesStore()): NavMountController {
        val repository: HomeLayoutRepository =
            HomeLayoutRepository(
                preferencesStore = store,
                controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
                moduleDescriptors = modules.toSet(),
                homeCards = testCards.toSet(),
                dispatchers = DefaultAppDispatchers,
            )
        return NavMountController(layoutRepository = repository, moduleDescriptors = modules.toSet())
    }

    @Test
    fun mountingAddsTheModuleAndWritesTheSettings() =
        runBlocking {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = listOf("monitor"), navModulesCustomized = true))
            val controller: NavMountController = newController(store)

            assertEquals(NavMountResult.Mounted, controller.mount("system"))
            val preferences: AppPreferences = store.preferences.first()
            assertEquals(listOf("monitor", "system"), preferences.navModuleIds)
            assertEquals(true, preferences.navModulesCustomized, "挂载后挂载清单由用户自定义")
        }

    @Test
    fun mountingKeepsTheExistingOrder() =
        runBlocking {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = listOf("plugins"), navModulesCustomized = true))
            val controller: NavMountController = newController(store)

            controller.mount("system")
            controller.mount("monitor")

            assertEquals(listOf("plugins", "system", "monitor"), store.preferences.first().navModuleIds)
        }

    @Test
    fun unknownAndNotMountableModulesAreRejected() =
        runBlocking {
            val initial: AppPreferences = AppPreferences()
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore(initial)
            val controller: NavMountController = newController(store)

            assertEquals(NavMountResult.NotMountable, controller.mount("missing"))
            assertEquals(NavMountResult.NotMountable, controller.mount("optional"))
            assertEquals(initial, store.preferences.first(), "被拒绝的挂载不写入")
        }

    @Test
    fun mountingTheSameModuleTwiceIsRejected() =
        runBlocking {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = listOf("system"), navModulesCustomized = true))
            val controller: NavMountController = newController(store)

            assertEquals(NavMountResult.Duplicate, controller.mount("system"))
            assertEquals(listOf("system"), store.preferences.first().navModuleIds, "重复挂载不写入")
        }

    @Test
    fun mountingBeyondTheLimitIsRejected() =
        runBlocking {
            val full: List<String> = listOf("system", "monitor", "config", "plugins")
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = full, navModulesCustomized = true))
            val controller: NavMountController = newController(store)

            assertEquals(NavMountResult.LimitReached, controller.mount("agent"))
            assertEquals(full, store.preferences.first().navModuleIds, "超限挂载不写入")
        }

    @Test
    fun concurrentMountsKeepBothModules() =
        runBlocking {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(AppPreferences(navModuleIds = listOf("config", "plugins"), navModulesCustomized = true))
            val controller: NavMountController = newController(store)

            val results: List<NavMountResult> =
                coroutineScope {
                    val first = async(Dispatchers.Default) { controller.mount("system") }
                    val second = async(Dispatchers.Default) { controller.mount("monitor") }
                    listOf(first.await(), second.await())
                }

            assertEquals(setOf(NavMountResult.Mounted), results.toSet(), "两次挂载都成功")
            assertEquals(
                listOf("config", "monitor", "plugins", "system"),
                store.preferences
                    .first()
                    .navModuleIds
                    .sorted(),
            )
        }

    @Test
    fun writeFailurePropagatesAndKeepsTheSettings() =
        runBlocking {
            val initial: AppPreferences = AppPreferences(navModuleIds = emptyList(), navModulesCustomized = true)
            val store: InMemoryPreferencesStore = InMemoryPreferencesStore(initial, writeFailure = IOException("磁盘写入失败"))
            val controller: NavMountController = newController(store)

            assertFailsWith<IOException> { controller.mount("system") }
            assertEquals(initial, store.preferences.first(), "写入失败时设置不变")
        }

    @Test
    fun unmountingRemovesTheModuleAndKeepsTheRest() =
        runBlocking {
            val store: InMemoryPreferencesStore =
                InMemoryPreferencesStore(
                    AppPreferences(navModuleIds = listOf("system", "monitor"), navModulesCustomized = true),
                )
            val controller: NavMountController = newController(store)

            controller.unmount("system")
            assertEquals(listOf("monitor"), store.preferences.first().navModuleIds)

            controller.unmount("missing")
            assertEquals(listOf("monitor"), store.preferences.first().navModuleIds, "不在底栏的模块不做任何事")
        }
}

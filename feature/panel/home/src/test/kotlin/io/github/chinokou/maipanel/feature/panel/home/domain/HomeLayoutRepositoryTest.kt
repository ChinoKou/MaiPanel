package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.testing.InMemoryPreferencesStore
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import io.github.chinokou.maipanel.feature.panel.home.testCards
import org.junit.Test
import java.util.Locale
import kotlin.test.assertFailsWith

/** 首页布局仓库在构造时校验注册表（docs/ARCHITECTURE.md §10.2）。 */
class HomeLayoutRepositoryTest {
    @Test
    fun duplicateModuleIdentifierFailsAtConstruction() {
        val modules: List<ModuleDescriptor> =
            listOf(
                HomeTestModules.module(id = "system", group = AreaGroup.Run),
                HomeTestModules.module(
                    id = "system",
                    group = AreaGroup.Run,
                    title = android.R.string.copy,
                ),
            )

        assertFailsWith<IllegalArgumentException> { repository(modules) }
    }

    @Test
    fun missingModuleTitleFailsAtConstruction() {
        val modules: List<ModuleDescriptor> =
            listOf(
                HomeTestModules.module(
                    id = "broken",
                    group = AreaGroup.Run,
                    title = 0,
                ),
            )

        assertFailsWith<IllegalArgumentException> { repository(modules) }
    }

    private fun repository(modules: List<ModuleDescriptor>): HomeLayoutRepository =
        HomeLayoutRepository(
            preferencesStore = InMemoryPreferencesStore(),
            controller = HomeLayoutController(titleOf = { module -> module.id }, locale = Locale.ROOT),
            moduleDescriptors = modules.toSet(),
            homeCards = testCards.toSet(),
            dispatchers = DefaultAppDispatchers,
        )
}

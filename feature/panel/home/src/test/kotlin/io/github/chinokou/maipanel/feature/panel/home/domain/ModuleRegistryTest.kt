package io.github.chinokou.maipanel.feature.panel.home.domain

import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.feature.panel.home.HomeTestModules
import org.junit.Test
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 模块注册表的校验与默认排序（docs/ARCHITECTURE.md §10.2）。 */
class ModuleRegistryTest {
    @Test
    fun validCollectionPasses() {
        ModuleRegistry.validate(HomeTestModules.four)
    }

    @Test
    fun duplicateIdentifiersAreListed() {
        val duplicated =
            listOf(
                HomeTestModules.system,
                HomeTestModules.system,
                HomeTestModules.plugins,
                HomeTestModules.plugins,
            )

        val failure: IllegalArgumentException = assertFailsWith { ModuleRegistry.validate(duplicated) }

        assertTrue(failure.message.orEmpty().contains("plugins"), "重复项应列在异常信息里")
        assertTrue(failure.message.orEmpty().contains("system"), "重复项应列在异常信息里")
    }

    @Test
    fun missingTitleResourceFails() {
        val incomplete = HomeTestModules.module(id = "no-title", group = AreaGroup.Run, title = 0, shortTitle = 1, keywords = 1)

        val failure: IllegalArgumentException = assertFailsWith { ModuleRegistry.validate(listOf(incomplete)) }

        assertTrue(failure.message.orEmpty().contains("no-title"))
    }

    @Test
    fun defaultOrderIsStableForShuffledCollections() {
        val controller: HomeLayoutController =
            HomeLayoutController(
                titleOf = { module -> module.id },
                locale = Locale.ROOT,
            )
        val shuffled = listOf(HomeTestModules.plugins, HomeTestModules.system, HomeTestModules.monitor, HomeTestModules.config)
        val reordered = listOf(HomeTestModules.config, HomeTestModules.monitor, HomeTestModules.system, HomeTestModules.plugins)

        assertEquals(
            controller.defaultOrder(shuffled).map { module -> module.id },
            controller.defaultOrder(reordered).map { module -> module.id },
        )
        assertEquals(
            listOf("monitor", "system", "config", "plugins"),
            controller.defaultOrder(shuffled).map { module -> module.id },
        )
    }
}

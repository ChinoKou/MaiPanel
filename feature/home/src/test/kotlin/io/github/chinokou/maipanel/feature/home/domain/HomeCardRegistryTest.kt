package io.github.chinokou.maipanel.feature.home.domain

import io.github.chinokou.maipanel.core.ui.home.HomeCardSpan
import io.github.chinokou.maipanel.feature.home.testCard
import org.junit.Test
import kotlin.test.assertFailsWith

/** 首页卡片注册表的校验（docs/ARCHITECTURE.md §11.2）。 */
class HomeCardRegistryTest {
    @Test
    fun validCardsPass() {
        HomeCardRegistry.validate(
            listOf(
                testCard(id = "status", order = 1),
                testCard(id = "news", order = 2, span = HomeCardSpan.Full),
            ),
        )
    }

    @Test
    fun duplicateIdentifierFails() {
        val duplicate = listOf(testCard(id = "status", order = 1), testCard(id = "status", order = 2))

        assertFailsWith<IllegalArgumentException> { HomeCardRegistry.validate(duplicate) }
    }

    @Test
    fun duplicateDefaultOrderFails() {
        val duplicate = listOf(testCard(id = "status", order = 1), testCard(id = "news", order = 1))

        assertFailsWith<IllegalArgumentException> { HomeCardRegistry.validate(duplicate) }
    }

    @Test
    fun missingTitleResourceFails() {
        val missing = listOf(testCard(id = "status", order = 1, title = 0))

        assertFailsWith<IllegalArgumentException> { HomeCardRegistry.validate(missing) }
    }
}

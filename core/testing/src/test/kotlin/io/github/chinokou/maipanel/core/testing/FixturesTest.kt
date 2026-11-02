package io.github.chinokou.maipanel.core.testing

import org.junit.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** [Fixtures] 的读取用例（docs/ARCHITECTURE.md §13 第 2 条）。 */
class FixturesTest {
    @Test
    fun readsFixture() {
        val text: String = Fixtures.read("auth", "health-ok")

        assertTrue(text.isNotEmpty())
        assertTrue(text.contains("MaiBot WebUI"))
    }

    @Test
    fun missingFixtureFails() {
        val failure: IllegalArgumentException =
            assertFailsWith<IllegalArgumentException> { Fixtures.read("auth", "does-not-exist") }

        assertTrue(failure.message.orEmpty().contains("/fixtures/auth/does-not-exist.json"))
    }
}

package io.github.chinokou.maipanel.core.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** [ShellBottomBarVisibilityState] 的并发令牌与幂等释放行为测试。 */
class ShellBottomBarVisibilityStateTest {
    @Test
    fun `acquiring and releasing single handle toggles visibility`() {
        val state = ShellBottomBarVisibilityState()
        assertFalse(state.isHidden)

        val handle: AutoCloseable = state.acquireHidden()
        assertTrue(state.isHidden)

        handle.close()
        assertFalse(state.isHidden)
    }

    @Test
    fun `concurrent handles stay hidden until all active tokens close`() {
        val state = ShellBottomBarVisibilityState()
        val first: AutoCloseable = state.acquireHidden()
        val second: AutoCloseable = state.acquireHidden()
        assertTrue(state.isHidden)

        first.close()
        assertTrue(state.isHidden)

        first.close()
        assertTrue(state.isHidden)

        second.close()
        assertFalse(state.isHidden)
    }
}

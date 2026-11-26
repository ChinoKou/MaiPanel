package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 编辑域切换守卫（docs/ARCHITECTURE.md §11.8）。 */
class ScopeSwitchGuardTest {
    @Test
    fun requestsWithoutDirtyExecuteImmediately() {
        val guard = ScopeSwitchGuard()
        var executed: Int = 0
        guard.request(dirty = false, blocked = false) { executed += 1 }
        assertEquals(1, executed)
        assertFalse(guard.awaitingConfirmation)
    }

    @Test
    fun dirtyRequestWaitsForConfirmation() {
        val guard = ScopeSwitchGuard()
        var executed: Int = 0
        guard.request(dirty = true, blocked = false) { executed += 1 }
        assertEquals(0, executed)
        assertTrue(guard.awaitingConfirmation)
    }

    @Test
    fun confirmExecutesPendingActionOnce() {
        val guard = ScopeSwitchGuard()
        var executed: Int = 0
        guard.request(dirty = true, blocked = false) { executed += 1 }
        assertTrue(guard.confirm())
        assertFalse(guard.confirm())
        assertEquals(1, executed)
        assertFalse(guard.awaitingConfirmation)
    }

    @Test
    fun cancelKeepsModificationsAndDropsAction() {
        val guard = ScopeSwitchGuard()
        var executed: Int = 0
        guard.request(dirty = true, blocked = false) { executed += 1 }
        guard.cancel()
        assertFalse(guard.confirm())
        assertEquals(0, executed)
        assertFalse(guard.awaitingConfirmation)
    }

    @Test
    fun laterRequestReplacesPendingAction() {
        val guard = ScopeSwitchGuard()
        val executed = mutableListOf<String>()
        guard.request(dirty = true, blocked = false) { executed.add("first") }
        guard.request(dirty = true, blocked = false) { executed.add("second") }
        guard.confirm()
        assertEquals(listOf("second"), executed)
    }

    @Test
    fun blockedRequestWaitsForSubmitAndRunsOnce() {
        val guard = ScopeSwitchGuard()
        var executed: Int = 0
        guard.request(dirty = true, blocked = true) { executed += 1 }
        assertEquals(0, executed)
        assertFalse(guard.awaitingConfirmation)
        val queued: () -> Unit = guard.onSubmitFinished() ?: error("没有排队的切换动作")
        queued.invoke()
        assertEquals(1, executed)
        assertNull(guard.onSubmitFinished())
    }

    @Test
    fun clearDropsBothQueuedAndPendingActions() {
        val guard = ScopeSwitchGuard()
        var executed: Int = 0
        guard.request(dirty = true, blocked = false) { executed += 1 }
        guard.request(dirty = true, blocked = true) { executed += 1 }
        guard.clear()
        assertFalse(guard.confirm())
        assertNull(guard.onSubmitFinished())
        assertEquals(0, executed)
    }
}

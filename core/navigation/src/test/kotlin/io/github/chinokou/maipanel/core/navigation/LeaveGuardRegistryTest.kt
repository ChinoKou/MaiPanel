package io.github.chinokou.maipanel.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 导航离场守卫表（docs/ARCHITECTURE.md §10.3）。
 */
class LeaveGuardRegistryTest {
    @Test
    fun interceptsActiveDestinationAndRunsProceedOnConfirm() {
        val registry = LeaveGuardRegistry()
        var pendingProceed: (() -> Unit)? = null
        var navigatedCount = 0

        registry.register(key = Home) { proceed ->
            pendingProceed = proceed
        }

        val intercepted: Boolean =
            registry.interceptIfNeeded(activeKey = Home) {
                navigatedCount += 1
            }

        assertTrue(intercepted)
        assertEquals(0, navigatedCount)

        // 用户确认放弃后通过 proceed 放行原定动作，不再被同一目的地二次拦截。
        checkNotNull(pendingProceed).invoke()
        assertEquals(1, navigatedCount)
    }

    @Test
    fun closingPreviousTokenDoesNotRemoveNewRegistration() {
        val registry = LeaveGuardRegistry()
        val firstHandle: AutoCloseable = registry.register(key = Home) { error("旧登记不应再触发") }
        var secondCalled = false
        registry.register(key = Home) { proceed ->
            secondCalled = true
            proceed()
        }

        firstHandle.close()

        var ran = false
        val intercepted: Boolean = registry.interceptIfNeeded(activeKey = Home) { ran = true }

        assertTrue(intercepted)
        assertTrue(secondCalled)
        assertTrue(ran)
    }

    @Test
    fun bypassAppliesOnlyDuringProceedInvocation() {
        val registry = LeaveGuardRegistry()
        var triggerCount = 0

        registry.register(key = Catalog) { proceed ->
            triggerCount += 1
            if (triggerCount == 1) {
                proceed()
            }
        }

        var navigated = 0
        assertTrue(registry.interceptIfNeeded(activeKey = Catalog) { navigated += 1 })
        assertEquals(1, navigated)
        assertEquals(1, triggerCount)

        // proceed 执行结束后恢复守卫保护。
        assertTrue(registry.interceptIfNeeded(activeKey = Catalog) { navigated += 1 })
        assertEquals(1, navigated)
        assertEquals(2, triggerCount)
    }

    @Test
    fun unregisteredDestinationIsNotIntercepted() {
        val registry = LeaveGuardRegistry()
        var navigated = false

        val intercepted: Boolean =
            registry.interceptIfNeeded(activeKey = Detail("1")) {
                navigated = true
            }

        assertFalse(intercepted)
        assertFalse(navigated)

        registry.runOrIntercept(activeKey = Detail("1")) {
            navigated = true
        }
        assertTrue(navigated)
    }

    @Test
    fun runOrInterceptSuspendsRegisteredDestinationUntilProceed() {
        val registry = LeaveGuardRegistry()
        var pendingProceed: (() -> Unit)? = null
        var loggedOut = false

        registry.register(key = SettingsTop) { proceed ->
            pendingProceed = proceed
        }

        registry.runOrIntercept(activeKey = SettingsTop) {
            loggedOut = true
        }
        assertFalse(loggedOut)

        checkNotNull(pendingProceed).invoke()
        assertTrue(loggedOut)
    }

    private data object Home : Destination

    private data object Catalog : Destination

    private data object SettingsTop : Destination

    private data class Detail(
        val id: String,
    ) : Destination
}

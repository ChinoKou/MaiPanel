package io.github.chinokou.maipanel.core.navigation.apps

import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.platform.ApplicationNotificationTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 验证默认应用顺序（chat 排在 logs 之前）以及同实例/跨实例通知解析语义。 */
class AppDestinationArgsAndOrderTest {
    @Test
    fun defaultNavOrderPlacesChatSecondAndLogsThirdAfterHome() {
        val modules: List<ModuleDescriptor> =
            listOf(
                descriptor(id = "maibot-settings", order = 0, pinned = false),
                descriptor(id = "model-config", order = 1, pinned = false),
                descriptor(id = "chat", order = 2, pinned = true, storageDomain = "app_chat"),
                descriptor(id = "logs", order = 3, pinned = true, storageDomain = "app_logs"),
                descriptor(id = "reasoning", order = 4, pinned = false, storageDomain = null),
            )

        val sortedAll: List<String> = AppDefaultOrder.sortModules(modules).map { it.id }
        assertEquals(listOf("maibot-settings", "model-config", "chat", "logs", "reasoning"), sortedAll)

        val navPinned: List<String> =
            resolveNavModules(moduleIds = emptyList(), modules = modules, customized = false).map { it.id }
        assertEquals(listOf("chat", "logs"), navPinned)
    }

    @Test
    fun resolveNotificationPropagatesArgsForSameProfileAndDefersCrossProfileToShell() {
        val modules: List<ModuleDescriptor> =
            listOf(
                descriptor(id = "chat", order = 2, pinned = true, storageDomain = "app_chat"),
                descriptor(id = "reasoning", order = 4, pinned = false, storageDomain = null),
            )
        val sameProfileTarget =
            ApplicationNotificationTarget(
                appId = "chat",
                profileId = "p1",
                args = mapOf(AppLaunchKeys.SESSION_ID to "s-1", AppLaunchKeys.PANEL to "subagent"),
            )
        val resolvedSame = modules.resolveNotification(sameProfileTarget, currentProfileId = "p1")
        assertEquals(
            AppDestination(
                appId = "chat",
                args = mapOf(AppLaunchKeys.SESSION_ID to "s-1", AppLaunchKeys.PANEL to "subagent"),
            ),
            resolvedSame,
        )

        val resolvedCross = modules.resolveNotification(sameProfileTarget, currentProfileId = "p2")
        assertNull(resolvedCross)
    }

    @Test
    fun launchArgsSignatureIsOrderIndependentAndCollisionFree() {
        assertEquals("", launchArgsSignature(emptyMap()))
        assertEquals(
            launchArgsSignature(mapOf("b" to "2", "a" to "1")),
            launchArgsSignature(mapOf("a" to "1", "b" to "2")),
        )
        assertNotEquals(
            launchArgsSignature(mapOf("a" to "1|b=2")),
            launchArgsSignature(mapOf("a" to "1", "b" to "2")),
        )
        assertNotEquals(
            launchArgsSignature(mapOf("a=1" to "2")),
            launchArgsSignature(mapOf("a" to "1=2")),
        )
    }

    private fun descriptor(
        id: String,
        order: Int,
        pinned: Boolean,
        storageDomain: String? = null,
    ): ModuleDescriptor =
        ModuleDescriptor(
            id = id,
            group = AreaGroup.Run,
            title = 1,
            shortTitle = 1,
            icon = MaiIconRef("chat"),
            keywords = 0,
            entry = AppDestination(id),
            defaultOrder = order,
            defaultNavPinned = pinned,
            storageDomainId = storageDomain,
        )
}

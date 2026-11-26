package io.github.chinokou.maipanel.core.navigation.apps

import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 底栏挂载清单的读取校验（docs/ARCHITECTURE.md §10.2）。 */
class NavModulesTest {
    @Test
    fun routesNotificationsByApplicationAndSourceInstance() {
        val logApp = logs.copy(entry = AppDestination("logs"), storageDomainId = "logs")
        val apps = listOf(chat, logApp)
        val target =
            io.github.chinokou.maipanel.core.common.platform
                .ApplicationNotificationTarget(logApp.id, "instance-a")
        assertEquals(logApp.entry, apps.resolveNotification(target, "instance-a"))
        assertEquals(
            io.github.chinokou.maipanel.core.navigation.settings
                .LocalStorage(profileId = "instance-a", domainId = "logs"),
            apps.resolveNotification(target, "instance-b"),
        )
        assertEquals(chat.entry, apps.resolveNotification(target.copy(appId = chat.id), "instance-a"))
        assertEquals(null, apps.resolveNotification(target.copy(appId = chat.id), "instance-b"))
        assertEquals(null, apps.resolveNotification(target.copy(appId = "unknown"), "instance-a"))
    }

    @Test
    fun keepsRegisteredMountableModulesInTheGivenOrder() {
        val modules: List<ModuleDescriptor> = listOf(chat, logs, unmountable)

        val resolved: List<String> =
            resolveNavModules(moduleIds = listOf("logs", "chat"), modules = modules, customized = true).map { it.id }

        assertEquals(listOf("logs", "chat"), resolved)
    }

    @Test
    fun dropsUnknownIdentifiersAndModulesThatCannotBeMounted() {
        val modules: List<ModuleDescriptor> = listOf(chat, logs, unmountable)

        val resolved: List<String> =
            resolveNavModules(
                moduleIds = listOf("missing", "chat", "unmountable", "logs"),
                modules = modules,
                customized = true,
            ).map { it.id }

        assertEquals(listOf("chat", "logs"), resolved)
    }

    @Test
    fun mountsEveryDefaultPinnedMountableModuleWhenNotCustomized() {
        val unpinned: ModuleDescriptor = module(id = "unpinned", defaultNavPinned = false)
        val modules: List<ModuleDescriptor> = listOf(chat, unmountable, unpinned, logs)

        val resolved: List<String> =
            resolveNavModules(moduleIds = emptyList(), modules = modules, customized = false).map { it.id }

        assertEquals(listOf("logs", "chat"), resolved)
    }

    @Test
    fun allowsManuallyPinningDefaultUnpinnedModulesWhenCustomized() {
        val unpinned: ModuleDescriptor = module(id = "unpinned", defaultNavPinned = false)
        val modules: List<ModuleDescriptor> = listOf(unpinned, logs)

        val resolved: List<String> =
            resolveNavModules(moduleIds = listOf("unpinned", "logs"), modules = modules, customized = true).map { it.id }

        assertEquals(listOf("unpinned", "logs"), resolved)
    }

    @Test
    fun dropsDuplicatesAndKeepsTheFirstOccurrence() {
        val modules: List<ModuleDescriptor> = listOf(chat, logs)

        val resolved: List<String> =
            resolveNavModules(moduleIds = listOf("chat", "logs", "chat"), modules = modules, customized = true).map { it.id }

        assertEquals(listOf("chat", "logs"), resolved)
    }

    @Test
    fun limitsTheMountedModules() {
        val modules: List<ModuleDescriptor> = (1..6).map { index -> module(id = "module-$index") }
        val ids: List<String> = modules.map { module -> module.id }

        val resolved: List<String> = resolveNavModules(moduleIds = ids, modules = modules, customized = true).map { it.id }

        assertEquals(NAV_MODULE_LIMIT, resolved.size)
        assertEquals(ids.take(NAV_MODULE_LIMIT), resolved)
    }

    @Test
    fun emptyCustomListResolvesToNoModules() {
        val resolved: List<ModuleDescriptor> =
            resolveNavModules(moduleIds = emptyList(), modules = listOf(chat), customized = true)

        assertTrue(resolved.isEmpty())
    }

    @Test
    fun uncustomizedOrderFollowsAppDefaultOrderBeforeGroupAndTitle() {
        val model = module(id = "model-config")
        val bot = module(id = "maibot-settings")
        val reversed: List<ModuleDescriptor> = listOf(chat, model, bot, logs)

        val resolved: List<String> =
            resolveNavModules(moduleIds = emptyList(), modules = reversed, customized = false).map { it.id }

        assertEquals(listOf("maibot-settings", "model-config", "logs", "chat"), resolved)
    }

    private fun module(
        id: String,
        mountable: Boolean = true,
        defaultNavPinned: Boolean = true,
    ): ModuleDescriptor =
        ModuleDescriptor(
            id = id,
            group = AreaGroup.Interact,
            title = TEST_TITLE,
            shortTitle = TEST_SHORT_TITLE,
            icon = MaiIconRef("chat"),
            keywords = TEST_KEYWORDS,
            entry = TestNavModule(id = id),
            mountable = mountable,
            defaultNavPinned = defaultNavPinned,
        )

    private val chat: ModuleDescriptor = module(id = "chat")

    private val logs: ModuleDescriptor = module(id = "logs")

    /** 不可挂载的模块：没有独立页面的模块以此表示。 */
    private val unmountable: ModuleDescriptor = module(id = "unmountable", mountable = false)

    private companion object {
        /** 测试只比较标识与顺序，资源 id 取非零的占位值。 */
        private const val TEST_TITLE: Int = 1

        private const val TEST_SHORT_TITLE: Int = 2

        private const val TEST_KEYWORDS: Int = 3
    }
}

/** 测试用的模块入口。 */
@Serializable
private data class TestNavModule(
    val id: String,
) : ApplicationRoot

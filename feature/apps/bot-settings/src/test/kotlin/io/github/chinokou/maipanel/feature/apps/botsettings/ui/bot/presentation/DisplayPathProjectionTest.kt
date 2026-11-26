package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 修改路径到页面脏集合的投影；每个页签各有一份页面树（docs/ARCHITECTURE.md §11.8）。 */
class DisplayPathProjectionTest {
    private val chatTree: PageTree = requireNotNull(testCatalog.tab("common.chat")).tree
    private val allTree: PageTree = requireNotNull(testCatalog.tab("all.sections")).tree
    private val chatIndex = PathIndex(chatTree.allPages())
    private val allIndex = PathIndex(allTree.allPages())

    @Test
    fun replyTimingLightsOnlyItsSubpageInAllTab() {
        val dirty: Set<String> = allIndex.dirtyPageIds(mapOf("chat" to listOf(path("chat.reply_timing.talk_value"))))
        assertEquals(setOf("chat.reply_timing"), dirty)
    }

    @Test
    fun replyStyleLightsOnlyItsSubpageInAllTab() {
        val dirty: Set<String> = allIndex.dirtyPageIds(mapOf("chat" to listOf(path("chat.reply_style.group_chat_prompt"))))
        assertEquals(setOf("chat.reply_style"), dirty)
    }

    @Test
    fun chatRootFieldLightsChatRootPageInAllTab() {
        val dirty: Set<String> = allIndex.dirtyPageIds(mapOf("chat" to listOf(path("chat.max_context_size"))))
        assertEquals(setOf("chat.root"), dirty)
    }

    @Test
    fun composedTabProjectsEveryPathToItsSinglePage() {
        listOf(
            "chat.reply_timing.talk_value",
            "chat.max_context_size",
            "chat.reply_style.group_chat_prompt",
        ).forEach { value ->
            assertEquals("chat", chatIndex.pageIdOf(path(value)))
        }
        assertEquals(
            setOf("chat"),
            chatIndex.dirtyPageIds(
                mapOf(
                    "chat" to
                        listOf(
                            path("chat.reply_timing.talk_value"),
                            path("chat.max_context_size"),
                        ),
                ),
            ),
        )
    }

    @Test
    fun samePageIdProjectsWithinEachTabTree() {
        assertEquals("chat", chatIndex.pageIdOf(path("chat.reply_timing.talk_value")))
        assertEquals("chat.reply_timing", allIndex.pageIdOf(path("chat.reply_timing.talk_value")))
        assertEquals("chat", chatIndex.pageIdOf(path("chat.max_context_size")))
        assertEquals("chat.root", allIndex.pageIdOf(path("chat.max_context_size")))
    }

    @Test
    fun groupSectionChangeLightsItsOwnPage() {
        assertEquals(
            setOf("agent"),
            allIndex.dirtyPageIds(mapOf("agent" to listOf(path("agent.connection")))),
        )
        assertEquals(
            setOf("plugin_runtime"),
            allIndex.dirtyPageIds(mapOf("plugin_runtime" to listOf(path("plugin_runtime.enabled")))),
        )
    }

    @Test
    fun unknownSectionHasNoPage() {
        assertEquals(emptySet<String>(), allIndex.dirtyPageIds(mapOf("mcp" to listOf(path("mcp.enable")))))
    }

    @Test
    fun modifiedPathsOnPageFiltersByWriteScope() {
        val allChatRoot: DisplayPage = requireNotNull(allTree.page("chat.root"))
        val composedChat: DisplayPage = chatTree.pages.single()
        val paths: List<FieldPath> =
            listOf(
                path("chat.reply_timing.talk_value"),
                path("chat.max_context_size"),
                path("chat.reply_style.chat_prompts"),
            )
        assertEquals(listOf(path("chat.max_context_size")), allIndex.modifiedPathsOn(allChatRoot, paths))
        assertEquals("组合页的写出范围覆盖整个分区", paths, chatIndex.modifiedPathsOn(composedChat, paths))
    }

    @Test
    fun branchNodesHaveNoFieldsOrWriteScopes() {
        allTree.allPages().filter { page -> page.kind == DisplayPageKind.Branch }.forEach { branch ->
            assertTrue("分支节点不应有写出范围：${branch.id}", branch.writeScopes.isEmpty())
            assertTrue("分支节点不应渲染字段：${branch.id}", branch.fields.isEmpty())
            assertTrue("分支节点必须有子项：${branch.id}", branch.children.isNotEmpty())
        }
    }

    private fun path(value: String): FieldPath = FieldPath.parse(value)
}

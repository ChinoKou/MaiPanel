package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testCatalog
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 页面树的结构、标题、面包屑与主页面查询（docs/ARCHITECTURE.md §11.8）。 */
class PageTreeTest {
    private val allTree: PageTree = requireNotNull(testCatalog.tab(ALL_SECTIONS_TAB_ID)).tree
    private val chatTree: PageTree = requireNotNull(testCatalog.tab("common.chat")).tree
    private val identityTree: PageTree = requireNotNull(testCatalog.tab("common.identity")).tree

    @Test
    fun pageTreeExposesDepthFirstPages() {
        assertEquals(15, allTree.pages.size)
        assertEquals("bot.root", allTree.page("bot.root")?.id)
        assertEquals("身份与人格", allTree.page("personality")?.label)
        assertEquals(DisplayPageKind.GroupPage, allTree.page("personality")?.kind)
        assertEquals("personality", allTree.page("personality")?.primarySection)
    }

    @Test
    fun primaryPageOfSectionIsItsRootPage() {
        assertEquals("chat.root", allTree.primaryPageOf("chat")?.id)
        assertEquals("chat", chatTree.primaryPageOf("chat")?.id)
        assertEquals("agent", allTree.primaryPageOf("agent")?.id)
        assertEquals("identity", identityTree.primaryPageOf("personality")?.id)
    }

    @Test
    fun sectionOrderFollowsNavigationOrder() {
        val order: List<String> = allTree.sectionOrder()
        assertEquals("bot", order.first())
        assertTrue(order.indexOf("bot") < order.indexOf("personality"))
        assertTrue(order.indexOf("personality") < order.indexOf("chat"))
        assertTrue(order.indexOf("chat") < order.indexOf("capabilities"))
        assertTrue(order.indexOf("log") < order.indexOf("debug"))
        assertTrue(order.indexOf("debug") < order.indexOf("telemetry"))
        assertEquals(order.distinct(), order)
    }

    @Test
    fun breadcrumbIncludesBranchAndRootPage() {
        assertEquals(listOf("聊天", "聊天设置"), allTree.pathTo("chat.root").map { page -> page.label })
        assertEquals(listOf("调试", "其他", "遥测配置类"), allTree.pathTo("telemetry").map { page -> page.label })
        assertEquals(listOf("identity"), identityTree.pathTo("identity").map { page -> page.id })
        assertEquals(listOf("chat"), chatTree.pathTo("chat").map { page -> page.id })
    }

    @Test
    fun ancestorIdsOnlyContainParents() {
        assertEquals(setOf("log", "debug"), allTree.ancestorIds("telemetry"))
        assertEquals(emptySet<String>(), identityTree.ancestorIds("identity"))
        assertEquals(setOf("chat"), allTree.ancestorIds("chat.reply_timing"))
    }

    @Test
    fun firstEditablePageSkipsBranches() {
        assertEquals("bot.root", allTree.firstEditablePage()?.id)
        assertEquals("chat", chatTree.firstEditablePage()?.id)
        assertEquals("identity", identityTree.firstEditablePage()?.id)
    }

    @Test
    fun pageIdsAreUniqueInsideOneTree() {
        listOf(allTree, chatTree, identityTree).forEach { tree ->
            val ids: List<String> = tree.allPages().map { page -> page.id }
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    @Test
    fun composedTabsHaveOneFixedPageWithoutFieldsOrChildren() {
        val trees: List<PageTree> =
            listOf("common.identity", "common.chat", "common.memory", "common.messages").map { tabId ->
                requireNotNull(testCatalog.tab(tabId)).tree
            }
        trees.forEach { tree ->
            assertEquals(1, tree.pages.size)
            val page: DisplayPage = tree.pages.single()
            assertEquals(DisplayPageKind.SpecialPage, page.kind)
            assertTrue("组合页没有字段列表", page.fields.isEmpty())
            assertTrue("组合页没有子页", page.children.isEmpty())
            assertTrue("组合页承载声明分区的写出范围", page.writeScopes.isNotEmpty())
        }
    }

    @Test
    fun treeDoesNotKnowSectionsOutsideItsTab() {
        assertTrue(testSchema().nested.containsKey("visual"))
        assertEquals(null, chatTree.page("visual"))
    }

    @Test
    fun branchNodesCarryNavigationOnly() {
        allTree.allPages().filter { page -> page.kind == DisplayPageKind.Branch }.forEach { branch ->
            assertTrue("分支节点不应有写出范围：${branch.id}", branch.writeScopes.isEmpty())
            assertTrue("分支节点不应渲染字段：${branch.id}", branch.fields.isEmpty())
        }
    }
}

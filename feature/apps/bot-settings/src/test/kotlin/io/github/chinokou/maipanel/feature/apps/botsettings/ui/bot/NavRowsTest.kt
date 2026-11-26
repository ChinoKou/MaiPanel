package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ADVANCED_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.COMMON_GROUP_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.OVERVIEW_ROW_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 导航行模型的生成规则（docs/ARCHITECTURE.md §11.8）。 */
class NavRowsTest {
    private val catalog = testCatalog

    @Test
    fun overviewInitialRowsShowOverviewAndGroups() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav = NavigationState(),
                badges = NavigationBadges(),
            )
        assertEquals(
            listOf(
                OVERVIEW_ROW_ID,
                "group:common",
                "group:all",
                "group:advanced",
            ),
            rows.map { row -> row.id },
        )
        val overview: NavRow = rows.first()
        assertEquals(NavRowKind.Overview, overview.kind)
        assertEquals(SettingsLabel.Fixed(FixedLabel.Overview), overview.label)
        assertEquals(0, overview.depth)
        assertTrue("概览一级行初始选中", overview.selected)
        assertFalse(overview.hasChildren)
        assertFalse("概览行没有展开箭头", navRowShowsExpandIcon(overview))
        assertTrue("概览选中时显示选中底色", navRowShowsSelection(overview))
        assertTrue("概览选中时显示对勾", navRowShowsCheck(overview))
        assertFalse("概览行不显示图标", navRowShowsIcon(overview))
        assertNull(overview.icon)
        assertEquals(
            "组行使用固定组文案",
            listOf<SettingsLabel>(
                SettingsLabel.Fixed(FixedLabel.CommonSettings),
                SettingsLabel.Fixed(FixedLabel.AllSettings),
                SettingsLabel.Fixed(FixedLabel.AdvancedSettings),
            ),
            rows.drop(1).map { row -> row.label },
        )
        rows.drop(1).forEach { row ->
            assertEquals(NavRowKind.Group, row.kind)
            assertFalse("组行不显示选中底色", row.selected)
        }
    }

    @Test
    fun collapsedGroupsHideTheirTabs() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav = NavigationState(),
                badges = NavigationBadges(),
            )
        assertEquals(listOf(OVERVIEW_ROW_ID, "group:common", "group:all", "group:advanced"), rows.map { row -> row.id })
        assertTrue(rows.drop(1).all { row -> row.kind == NavRowKind.Group })
        assertTrue(rows.drop(1).none { row -> row.expanded })
    }

    @Test
    fun singleTabGroupWithPagesHidesTabRowAndShowsPagesFromTabLevel() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = "all",
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        selectedPageId = "bot.root",
                        expandedGroupId = "all",
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                        expandedPageIds = setOf("bot"),
                    ),
                badges = NavigationBadges(),
            )
        assertTrue("全部设置组不显示中间的页签行", rows.none { row -> row.id == "tab:all.sections" })
        assertTrue(rows.none { row -> row.kind == NavRowKind.Tab })
        val bot: NavRow = rows.single { row -> row.id == "page:all.sections/bot" }
        assertEquals(1, bot.depth)
        val botRoot: NavRow = rows.single { row -> row.id == "page:all.sections/bot.root" }
        assertEquals(2, botRoot.depth)
        assertTrue(botRoot.selected)
    }

    @Test
    fun singlePageTabWithoutPagesKeepsItsTabRow() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = ADVANCED_GROUP_ID,
                        currentTabId = SOURCE_TAB_ID,
                        expandedGroupId = ADVANCED_GROUP_ID,
                        expandedTabId = SOURCE_TAB_ID,
                    ),
                badges = NavigationBadges(),
            )
        val source: NavRow = rows.single { row -> row.id == "tab:advanced.source" }
        assertTrue(source.selected)
        assertFalse(source.hasChildren)
        assertTrue(rows.none { row -> row.id.startsWith("page:") })
        assertEquals(1, source.depth)
    }

    @Test
    fun multiPageTabExpansionControlsPageRows() {
        val collapsed: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = null,
                        currentTabId = null,
                        expandedGroupId = COMMON_GROUP_ID,
                        expandedTabId = null,
                    ),
                badges = NavigationBadges(),
            )
        assertTrue(collapsed.none { row -> row.id.startsWith("page:") })
        val identityTab: NavRow = collapsed.single { row -> row.id == "tab:common.identity" }
        assertFalse("单页页签没有子行", identityTab.hasChildren)
        assertFalse("单页页签没有展开图标", navRowShowsExpandIcon(identityTab))

        val allBlock: NavGroupBlock =
            navTree(catalog = catalog, nav = NavigationState(expandedGroupId = ALL_GROUP_ID), badges = NavigationBadges())
                .single { block -> block.row.groupId == ALL_GROUP_ID }
        val allTab: NavTabBlock = allBlock.tabs.single()
        assertTrue("全部设置组页签有页面行", allTab.row.hasChildren)
        assertTrue("单页签组隐藏页签行，页面行随组展开", allBlock.hidesTabRow)

        val expanded: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = ALL_GROUP_ID,
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        expandedGroupId = ALL_GROUP_ID,
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                    ),
                badges = NavigationBadges(),
            )
        assertTrue(expanded.any { row -> row.id == "page:all.sections/bot" })
        assertEquals(1, expanded.single { row -> row.id == "page:all.sections/bot" }.depth)
    }

    @Test
    fun pageRowExpandsBranchChildren() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = ALL_GROUP_ID,
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        selectedPageId = "message_receive",
                        expandedGroupId = ALL_GROUP_ID,
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                        expandedPageIds = setOf("message_receive"),
                    ),
                badges = NavigationBadges(),
            )
        val branch: NavRow = rows.single { row -> row.id == "page:all.sections/message_receive" }
        assertTrue(branch.hasChildren)
        assertTrue(branch.expanded)
        assertTrue(navRowShowsExpandIcon(branch))
        val child: NavRow = rows.single { row -> row.id == "page:all.sections/voice" }
        assertEquals(2, child.depth)
    }

    @Test
    fun singlePageTabsHidePageRows() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = COMMON_GROUP_ID,
                        currentTabId = "common.memory",
                        expandedGroupId = COMMON_GROUP_ID,
                        expandedTabId = "common.memory",
                    ),
                badges = NavigationBadges(),
            )
        assertTrue(rows.none { row -> row.id.startsWith("page:") })
        val memory: NavRow = rows.single { row -> row.id == "tab:common.memory" }
        assertTrue(memory.selected)
        assertFalse(memory.hasChildren)
        assertTrue("单页页签无箭头", !navRowShowsExpandIcon(memory))
        assertTrue("单页页签在自己这一行显示对勾", navRowShowsCheck(memory))
    }

    @Test
    fun iconsOnlyOnSecondVisualLevelRows() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = ALL_GROUP_ID,
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        selectedPageId = "bot.root",
                        expandedGroupId = ALL_GROUP_ID,
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                        expandedPageIds = setOf("bot"),
                    ),
                badges = NavigationBadges(),
            )
        rows.filter { row -> row.depth == 0 }.forEach { row ->
            assertFalse("组行不显示图标", navRowShowsIcon(row))
            assertNull("组行没有图标来源", row.icon)
        }
        val secondLevel: List<NavRow> = rows.filter { row -> row.depth == 1 }
        assertTrue(secondLevel.isNotEmpty())
        secondLevel.forEach { row ->
            assertTrue("视觉第二层的分区行显示图标", navRowShowsIcon(row))
            assertNotNull("分区行必须有图标来源", row.icon)
        }
        rows.filter { row -> row.depth >= 2 }.forEach { row ->
            assertFalse("更深的页面与分支子页不显示图标", navRowShowsIcon(row))
            assertNull("页面行与分支子页没有图标来源", row.icon)
        }
    }

    @Test
    fun tabIconsFollowDeclaredSectionOrExplicitSource() {
        val sidebarTabIds: List<String> =
            listOf(
                "common.identity",
                "common.chat",
                "common.memory",
                "common.messages",
                SHARED_GROUPS_TAB_ID,
                SOURCE_TAB_ID,
            )
        assertEquals(MaiIcons.BotSettings.identity, iconOfTab("common.identity"))
        assertEquals(MaiIcons.BotSettings.chat, iconOfTab("common.chat"))
        assertEquals(MaiIcons.BotSettings.memory, iconOfTab("common.memory"))
        assertEquals(MaiIcons.BotSettings.messages, iconOfTab("common.messages"))
        assertEquals(MaiIcons.BotSettings.sharedGroups, iconOfTab(SHARED_GROUPS_TAB_ID))
        assertEquals(MaiIcons.BotSettings.source, iconOfTab(SOURCE_TAB_ID))
        val allSectionsTabIcon: MaiIconRef = botTabIcon(requireNotNull(catalog.tab(ALL_SECTIONS_TAB_ID)))
        assertEquals(MaiIcons.BotSettings.allSections, allSectionsTabIcon)
        assertEquals(MaiIcons.BotSettings.allSections, botTabIconById(ALL_SECTIONS_TAB_ID))
        val allTabIcons: List<MaiIconRef?> = sidebarTabIds.map(::iconOfTab) + allSectionsTabIcon
        assertEquals("全部 7 个页签使用各自独立的图标", 7, allTabIcons.distinct().size)
    }

    @Test
    fun allSectionsDepthOneRowsShowSectionIcons() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = "all",
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        selectedPageId = "bot.root",
                        expandedGroupId = "all",
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                        expandedPageIds = setOf("bot"),
                    ),
                badges = NavigationBadges(),
            )
        assertTrue(rows.none { row -> row.kind == NavRowKind.Tab })
        val secondLevel: List<NavRow> = rows.filter { row -> row.depth == 1 }
        assertTrue(secondLevel.isNotEmpty())
        secondLevel.forEach { row ->
            assertTrue("全部设置组直接展开的分区行是视觉第二层，显示图标", navRowShowsIcon(row))
            assertNotNull("分区行必须有图标来源", row.icon)
        }
        assertEquals(MaiIcons.BotSettings.identity, rows.single { row -> row.id == "page:all.sections/bot" }.icon)
        assertEquals(MaiIcons.BotSettings.chat, rows.single { row -> row.id == "page:all.sections/chat" }.icon)
        assertEquals(MaiIcons.BotSettings.capabilities, rows.single { row -> row.id == "page:all.sections/capabilities" }.icon)
        assertEquals(
            "全部设置组展开的每个分区行拥有各自唯一的图标",
            secondLevel.size,
            secondLevel.map { row -> row.icon }.distinct().size,
        )
        rows.filter { row -> row.depth >= 2 }.forEach { row ->
            assertFalse("分区下的页面与分支子页不显示图标", navRowShowsIcon(row))
            assertNull("分区下的页面与分支子页没有图标来源", row.icon)
        }
    }

    @Test
    fun allDeclaredSectionsUseDistinctIcons() {
        val allSections: List<String> =
            listOf(
                "bot",
                "personality",
                "chat",
                "capabilities",
                "expression",
                "jargon",
                "emoji",
                "desktop_pet",
                "a_memorix",
                "visual",
                "message_receive",
                "voice",
                "keyword_reaction",
                "response_post_process",
                "chinese_typo",
                "response_splitter",
                "http",
                "webui",
                "plugin",
                "plugin_runtime",
                "log",
                "debug",
                "telemetry",
                "maim_message",
                "experimental",
                "agent",
                "computer",
                "files",
            )
        assertEquals("28 个已知设置分区各自使用独立的图标", allSections.size, allSections.map(::botSectionIcon).distinct().size)
    }

    @Test
    fun selectionOnlyOnCurrentTabAndPage() {
        val composedRows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = COMMON_GROUP_ID,
                        currentTabId = "common.identity",
                        selectedPageId = "identity",
                        expandedGroupId = COMMON_GROUP_ID,
                        expandedTabId = "common.identity",
                    ),
                badges = NavigationBadges(),
            )
        val group: NavRow = composedRows.single { row -> row.id == "group:common" }
        assertFalse(navRowShowsSelection(group))
        val identityTab: NavRow = composedRows.single { row -> row.id == "tab:common.identity" }
        assertTrue("单页页签选中时显示选中底色", navRowShowsSelection(identityTab))
        assertTrue("单页页签在自己这一行显示对勾", navRowShowsCheck(identityTab))
        assertTrue(composedRows.none { row -> row.id.startsWith("page:") })

        val allRows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = ALL_GROUP_ID,
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        selectedPageId = "bot.root",
                        expandedGroupId = ALL_GROUP_ID,
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                        expandedPageIds = setOf("bot"),
                    ),
                badges = NavigationBadges(),
            )
        val page: NavRow = allRows.single { row -> row.id == "page:all.sections/bot.root" }
        assertTrue(navRowShowsCheck(page))
        assertTrue(navRowShowsSelection(page))
        assertTrue(allRows.none { row -> row.kind == NavRowKind.Tab })
    }

    @Test
    fun badgesMarkTabAndDescendantPages() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = "all",
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        selectedPageId = "chat.reply_timing",
                        expandedGroupId = "all",
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                        expandedPageIds = setOf("chat"),
                    ),
                badges = NavigationBadges(dirtyTabId = ALL_SECTIONS_TAB_ID, dirtyPageIds = setOf("chat.reply_timing")),
            )
        assertTrue(rows.single { row -> row.id == "group:all" }.dirty)
        val chat: NavRow = rows.single { row -> row.id == "page:all.sections/chat" }
        assertTrue(chat.dirty)
        assertTrue(rows.single { row -> row.id == "page:all.sections/chat.reply_timing" }.dirty)
        assertFalse(rows.single { row -> row.id == "page:all.sections/chat.root" }.dirty)
        assertTrue(rows.single { row -> row.id == "page:all.sections/chat.reply_timing" }.selected)
    }

    @Test
    fun failedPagesMarkBranchNodes() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = "all",
                        currentTabId = ALL_SECTIONS_TAB_ID,
                        expandedGroupId = "all",
                        expandedTabId = ALL_SECTIONS_TAB_ID,
                    ),
                badges = NavigationBadges(failedTabId = ALL_SECTIONS_TAB_ID, failedPageIds = setOf("telemetry")),
            )
        assertTrue(rows.single { row -> row.id == "group:all" }.failed)
        assertTrue(rows.single { row -> row.id == "page:all.sections/log" }.failed)
        assertTrue(rows.none { row -> row.id == "page:all.sections/telemetry" })
    }

    @Test
    fun expandedGroupWithoutCurrentTabStillShowsItsTabs() {
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = null,
                        currentTabId = null,
                        expandedGroupId = ADVANCED_GROUP_ID,
                    ),
                badges = NavigationBadges(),
            )
        assertTrue(rows.any { row -> row.id == "tab:advanced.source" })
        assertTrue(rows.none { row -> row.id.startsWith("tab:common.") })
        assertTrue(rows.any { row -> row.id == "group:advanced" && row.expanded })
        assertTrue(rows.single { row -> row.id == OVERVIEW_ROW_ID }.selected)
    }

    private fun iconOfTab(tabId: String): MaiIconRef? {
        val groupId: String = requireNotNull(testCatalog.groupOfTab(tabId)) { "目录里没有页签：$tabId" }.id
        val rows: List<NavRow> =
            navRows(
                catalog = catalog,
                nav =
                    NavigationState(
                        currentGroupId = groupId,
                        currentTabId = tabId,
                        expandedGroupId = groupId,
                        expandedTabId = tabId,
                    ),
                badges = NavigationBadges(),
            )
        return rows.single { row -> row.id == "tab:$tabId" }.icon
    }
}

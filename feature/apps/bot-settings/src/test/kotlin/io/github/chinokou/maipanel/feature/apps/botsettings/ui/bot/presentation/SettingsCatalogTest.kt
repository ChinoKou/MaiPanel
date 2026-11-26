package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.core.form.schema.formFieldsOf
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testCatalog
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.testSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 组、页签与页面树的目录断言（docs/ARCHITECTURE.md §11.8）。 */
class SettingsCatalogTest {
    private val schema: ConfigSchemaDto = testSchema()
    private val catalog: SettingsCatalog = testCatalog

    @Test
    fun threeGroupsAndTheirTabs() {
        assertEquals(listOf(COMMON_GROUP_ID, ALL_GROUP_ID, ADVANCED_GROUP_ID), catalog.groups.map { group -> group.id })
        assertEquals(
            listOf(
                "common.identity",
                "common.chat",
                "common.memory",
                "common.messages",
                "common.shared-groups",
            ),
            catalog.groups
                .first()
                .tabs
                .map { tab -> tab.id },
        )
        assertEquals(listOf(ALL_SECTIONS_TAB_ID), catalog.groups[1].tabs.map { tab -> tab.id })
        assertEquals(listOf(SOURCE_TAB_ID), catalog.groups[2].tabs.map { tab -> tab.id })
        assertEquals(
            EditScopeKind.Source,
            catalog.groups[2]
                .tabs
                .single()
                .scopeKind,
        )
        assertEquals(
            listOf("common.identity", "common.chat", "common.memory", "common.messages", "common.shared-groups"),
            catalog
                .scopeTabs()
                .filter { tab ->
                    tab.id.startsWith("common.")
                }.map { tab -> tab.id },
        )
        assertEquals(7, catalog.tabs().size)
        assertEquals(null, catalog.tab("common.overview"))
    }

    @Test
    fun commonGroupUsesLongTabNamesAndNoOverviewTab() {
        val common: SettingsGroup = requireNotNull(catalog.group(COMMON_GROUP_ID))
        assertEquals(5, common.tabs.size)
        assertEquals(
            listOf(
                FixedLabel.Identity,
                FixedLabel.Chat,
                FixedLabel.Memory,
                FixedLabel.Messages,
                FixedLabel.SharedGroups,
            ),
            common.tabs.map { tab -> tab.label },
        )
        assertTrue(common.tabs.none { tab -> tab.id == "common.overview" })
        assertTrue(common.tabs.all { tab -> tab.scopeKind in EditScopeKind.entries })
    }

    @Test
    fun singlePageTabsHidePageRows() {
        assertTrue(tab("common.identity").singlePage)
        assertTrue(tab("common.chat").singlePage)
        assertTrue(tab("common.memory").singlePage)
        assertTrue(tab("common.messages").singlePage)
        assertTrue(tab("common.shared-groups").singlePage)
        assertTrue(tab("advanced.source").singlePage)
        assertTrue(tab(ALL_SECTIONS_TAB_ID).singlePage.not())
        assertTrue(tab(ALL_SECTIONS_TAB_ID).tree.pages.size > 1)
        assertTrue(testCatalog.group(ADVANCED_GROUP_ID)?.tabs?.size == 1)
        assertTrue(testCatalog.group(ALL_GROUP_ID)?.tabs?.size == 1)
    }

    @Test
    fun identityTabIsSingleComposedPage() {
        val identity: SettingsTab = tab("common.identity")
        assertEquals(EditScopeKind.Composed, identity.scopeKind)
        assertEquals(listOf("identity"), identity.tree.pages.map { page -> page.id })
        assertEquals(
            DisplayPageKind.SpecialPage,
            identity.tree.pages
                .single()
                .kind,
        )
        assertEquals(
            listOf(WriteScope(section = "bot"), WriteScope(section = "personality"), WriteScope(section = "chat")),
            identity.tree.pages
                .single()
                .writeScopes,
        )
        assertEquals(setOf("bot", "personality", "chat"), identity.sections)
        assertEquals(listOf("bot", "personality", "chat"), identity.tree.sectionOrder())
        assertEquals("昵称与别名", identity.sectionLabels["bot"])
    }

    @Test
    fun chatTabIsSingleComposedPage() {
        val chat: SettingsTab = tab("common.chat")
        assertEquals(EditScopeKind.Composed, chat.scopeKind)
        assertEquals(listOf("chat"), chat.tree.pages.map { page -> page.id })
        assertEquals(
            listOf(WriteScope(section = "chat")),
            chat.tree.pages
                .single()
                .writeScopes,
        )
        assertEquals(setOf("chat"), chat.sections)
    }

    @Test
    fun messagesTabIsSingleComposedPageWithSixWriteScopes() {
        val messages: SettingsTab = tab("common.messages")
        assertEquals(EditScopeKind.Composed, messages.scopeKind)
        assertEquals(listOf("messages"), messages.tree.pages.map { page -> page.id })
        val expectedSections: List<String> =
            listOf(
                "voice",
                "message_receive",
                "visual",
                "response_post_process",
                "response_splitter",
                "chinese_typo",
            )
        assertEquals(
            expectedSections,
            messages.tree.pages
                .single()
                .writeScopes
                .map { scope -> scope.section },
        )
        assertEquals(expectedSections, messages.tree.sectionOrder())
        assertEquals(expectedSections.toSet(), messages.sections)
    }

    @Test
    fun memoryTabExcludesSharedGroupFields() {
        val memory: SettingsTab = tab("common.memory")
        assertEquals(EditScopeKind.Composed, memory.scopeKind)
        assertEquals(listOf("memory"), memory.tree.pages.map { page -> page.id })
        assertTrue("记忆页签不再声明页签级隐藏字段", memory.rules.hiddenFields == SettingsCatalogRules.Default.hiddenFields)
        val excluded: Set<String> =
            ComposedPages.Memory.exclusions
                .map { exclusion -> exclusion.prefix.joinToString(separator = ".") }
                .toSet()
        assertTrue("expression.expression_groups" in excluded)
        assertTrue("jargon.jargon_groups" in excluded)
        assertTrue("a_memorix.shared_memory_groups" in excluded)
        val allFields: Set<String> =
            tab(ALL_SECTIONS_TAB_ID)
                .tree
                .allPages()
                .flatMap { page -> page.fields }
                .map { field -> field.path.toString() }
                .toSet()
        assertTrue("全部设置组应保留共享记忆组字段", "a_memorix.shared_memory_groups" in allFields)
    }

    @Test
    fun sharedGroupsAndSourceTabsUseFixedPages() {
        val shared: SettingsTab = tab("common.shared-groups")
        assertEquals(listOf(SHARED_GROUPS_PAGE_ID), shared.tree.pages.map { page -> page.id })
        assertEquals(
            DisplayPageKind.SpecialPage,
            shared.tree.pages
                .single()
                .kind,
        )
        assertEquals(3, shared.writeScopes.size)
        assertEquals(
            3,
            shared.tree.pages
                .single()
                .writeScopes.size,
        )
        val source: SettingsTab = tab("advanced.source")
        assertEquals(listOf(SOURCE_PAGE_ID), source.tree.pages.map { page -> page.id })
        assertEquals(
            DisplayPageKind.SpecialPage,
            source.tree.pages
                .single()
                .kind,
        )
        assertTrue(
            source.tree.pages
                .single()
                .writeScopes
                .isEmpty(),
        )
    }

    @Test
    fun allSectionsTabKeepsNestedStructureForAdvancedSections() {
        val all: SettingsTab = tab(ALL_SECTIONS_TAB_ID)
        val log = requireNotNull(all.tree.page("log"))
        assertEquals(DisplayPageKind.Branch, log.kind)
        assertEquals(listOf("调试", "其他"), log.children.map { page -> page.label })
        val debug = requireNotNull(all.tree.page("debug"))
        assertEquals(DisplayPageKind.Branch, debug.kind)
        assertEquals(
            listOf("其他", "遥测配置类", "maim_message配置类"),
            debug.children.map { page -> page.label },
        )
        val experimental = requireNotNull(all.tree.page("experimental"))
        assertEquals(DisplayPageKind.Branch, experimental.kind)
        assertEquals(
            listOf("实验性功能", "外接 Agent", "沙盒电脑"),
            experimental.children.map { page -> page.label },
        )
        val plugin = requireNotNull(all.tree.page("plugin"))
        assertEquals(DisplayPageKind.Branch, plugin.kind)
        assertEquals(listOf("插件", "运行时"), plugin.children.map { page -> page.label })
    }

    @Test
    fun allSectionsTabCoversEveryTopLevelSection() {
        val all: SettingsTab = tab(ALL_SECTIONS_TAB_ID)
        val topLevel: Set<String> =
            schema.nested
                .filterValues { section -> section.uiParent.isNullOrBlank() }
                .keys
                .toSet()
        assertEquals(15, all.sections.size)
        assertEquals(topLevel, all.sections)
        assertEquals(
            listOf(
                "bot",
                "chat",
                "capabilities",
                "expression",
                "desktop_pet",
                "a_memorix",
                "visual",
                "message_receive",
                "response_post_process",
                "http",
                "webui",
                "plugin",
                "log",
                "experimental",
                "files",
            ),
            all.tree.pages.map { page -> page.id },
        )
        assertTrue(all.tree.page("mcp") == null)
        val bot = requireNotNull(all.tree.page("bot"))
        assertEquals(DisplayPageKind.Branch, bot.kind)
        assertEquals(
            listOf("基础", "基础"),
            all.tree.pathTo("bot.root").map { page -> page.label },
        )
    }

    @Test
    fun everyVisibleFieldIsAssignedOncePerTab() {
        catalog.scopeTabs().filter { tab -> tab.scopeKind == EditScopeKind.Graphical }.forEach { tab ->
            val assigned: List<FieldPath> = tab.tree.allPages().flatMap { page -> page.fields.map { field -> field.path } }
            assertEquals("${tab.id} 有字段被多个页面渲染", assigned.size, assigned.toSet().size)
            val expected: Set<FieldPath> = visibleFields(tab)
            assertEquals("${tab.id} 有可见字段没有页面渲染：${expected - assigned.toSet()}", emptySet<FieldPath>(), expected - assigned.toSet())
            assertEquals("${tab.id} 渲染了不可见字段：${assigned.toSet() - expected}", emptySet<FieldPath>(), assigned.toSet() - expected)
            tab.tree.allPages().forEach { page ->
                assertTrue("分支节点不应有写出范围：${page.id}", page.kind != DisplayPageKind.Branch || page.writeScopes.isEmpty())
                page.fields.forEach { field ->
                    val section: String = field.path.segments.first()
                    val segments: List<String> = field.path.segments.drop(1)
                    assertTrue(
                        "${tab.id} 的页面 ${page.id} 渲染了写出范围之外的字段 ${field.path}",
                        page.writeScopes.any { scope -> scope.section == section && scope.covers(segments) },
                    )
                }
            }
        }
    }

    @Test
    fun everySectionAppearsInAllTabAndOneCommonTab() {
        val all: SettingsTab = tab(ALL_SECTIONS_TAB_ID)
        assertEquals(schema.nested.keys.toSet() - setOf("mcp"), all.tree.sectionOrder().toSet())
        val commonTabs: List<SettingsTab> = catalog.group(COMMON_GROUP_ID)?.tabs.orEmpty()
        assertEquals("常用组五个页签", 5, commonTabs.size)
        val composed: List<SettingsTab> = commonTabs.filter { tab -> tab.scopeKind == EditScopeKind.Composed }
        assertEquals("常用组四个组合页签", 4, composed.size)
        val advancedGraphical: List<SettingsTab> =
            catalog.group(ADVANCED_GROUP_ID)?.tabs.orEmpty().filter { tab ->
                tab.scopeKind ==
                    EditScopeKind.Graphical
            }
        assertEquals("高级组不含图形页签", emptyList<SettingsTab>(), advancedGraphical)
        schema.nested.keys
            .filterNot { section -> section == "chat" }
            .forEach { section ->
                assertTrue(
                    "分区 $section 在常用组的组合页签出现多次",
                    composed.count { tab -> section in tab.sections } <= 1,
                )
            }
        assertEquals(
            setOf("common.identity", "common.chat"),
            composed
                .filter { tab -> "chat" in tab.sections }
                .map { tab -> tab.id }
                .toSet(),
        )
        val sharedSections: Set<String> =
            requireNotNull(catalog.tab(SHARED_GROUPS_TAB_ID))
                .writeScopes
                .map { scope ->
                    scope.section
                }.toSet()
        assertEquals(setOf("expression", "jargon", "a_memorix"), sharedSections)
    }

    @Test
    fun ruleTablesReferenceExistingSchemaEntries() {
        val rules: SettingsCatalogRules = SettingsCatalogRules.Default
        rules.hiddenFields.forEach { path -> assertTrue("规则表字段路径不存在：$path", fieldExists(path)) }
        rules.hiddenSections.forEach { section -> assertTrue("规则表分区不存在：$section", schema.nested.containsKey(section)) }
        rules.sectionLabelOverrides.keys.forEach { section -> assertTrue("标题覆盖的分区不存在：$section", schema.nested.containsKey(section)) }
        rules.groups.flatMap { group -> group.tabs }.forEach { tabRule ->
            tabRule.sections.forEach { section -> assertTrue("页签 ${tabRule.id} 声明的分区不存在：$section", schema.nested.containsKey(section)) }
            tabRule.writeScopes.forEach { scope ->
                assertTrue("页签 ${tabRule.id} 的写出范围分区不存在：${scope.section}", schema.nested.containsKey(scope.section))
            }
            tabRule.hiddenFields.forEach { path -> assertTrue("页签 ${tabRule.id} 的隐藏字段不存在：$path", fieldExists(path)) }
        }
        assertNotNull(catalog.group(COMMON_GROUP_ID))
    }

    private fun tab(id: String): SettingsTab = requireNotNull(catalog.tab(id)) { "目录中没有页签：$id" }

    private fun visibleFields(tab: SettingsTab): Set<FieldPath> =
        tab.tree
            .sectionOrder()
            .flatMap { section ->
                val nested: ConfigSchemaDto = schema.nested[section] ?: return@flatMap emptyList()
                formFieldsOf(schema = nested, root = FieldPath(listOf(section))).map { formField -> formField.path }
            }.filterNot { path -> path in tab.rules.hiddenFields }
            .toSet()

    private fun fieldExists(path: FieldPath): Boolean {
        var current: ConfigSchemaDto = schema
        path.segments.forEachIndexed { index, segment ->
            val field: FieldSchemaDto = current.fields.firstOrNull { candidate -> candidate.name == segment } ?: return false
            if (index == path.segments.lastIndex) {
                return true
            }
            current = current.nested[field.name] ?: return false
        }
        return false
    }
}

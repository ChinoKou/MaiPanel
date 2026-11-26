package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.contract.config.ConfigSchemaDto
import io.github.chinokou.maipanel.core.contract.config.FieldSchemaDto
import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind

/**
 * 目录生成器（docs/ARCHITECTURE.md §11.8）。
 *
 * 输入 schema 与 [SettingsCatalogRules]，输出组、页签与每个页签的页面树。生成步骤：
 * 1. 组与页签由规则表固定声明，顺序按声明顺序；
 * 2. 每个页签把声明的顶层分区与它们的 `uiParent` 后代纳入，隐藏分区不参与；
 * 3. 有对象子页或子分区页的分区生成不可选的分支节点，子项顺序为根页面、`uiUseSubTabs` 子页、
 *    子分区页；没有子页的分区直接生成页面；
 * 4. 页签内只有一个顶层分区且它是分支节点时，把它的子项提升为页签的页面列表，页签行承担这一层标题；
 * 5. 每个可见字段按最长写出范围落在唯一页面上；
 * 6. 源文件与共享组页签各生成一个固定页面，不来自 schema。
 */
internal object SettingsCatalogBuilder {
    /** 由 schema 与规则生成目录。 */
    fun build(
        schema: ConfigSchemaDto,
        rules: SettingsCatalogRules = SettingsCatalogRules.Default,
    ): SettingsCatalog {
        val entries: List<SectionEntry> = entriesOf(schema)
        val groups: List<SettingsGroup> =
            rules.groups.map { groupRule ->
                SettingsGroup(
                    id = groupRule.id,
                    label = groupRule.label,
                    tabs = groupRule.tabs.map { tabRule -> buildTab(entries = entries, catalogRules = rules, tabRule = tabRule) },
                    collapsedByDefault = groupRule.collapsedByDefault,
                )
            }
        return SettingsCatalog(groups = groups)
    }

    private fun buildTab(
        entries: List<SectionEntry>,
        catalogRules: SettingsCatalogRules,
        tabRule: TabRule,
    ): SettingsTab {
        val displayRules: DisplayRules = displayRulesOf(catalogRules = catalogRules, tabRule = tabRule)
        val roots: Set<String> =
            when {
                tabRule.allSections -> {
                    entries.filter { entry -> entry.schema.uiParent.isNullOrBlank() }.map { entry -> entry.name }.toSet()
                }

                tabRule.scopeKind == EditScopeKind.Composed -> {
                    tabRule.writeScopes.map { scope -> scope.section }.toSet()
                }

                else -> {
                    tabRule.sections
                }
            }
        val included: List<SectionEntry> = includedSections(entries = entries, roots = roots, hiddenSections = displayRules.hiddenSections)
        val rootNames: List<String> =
            if (tabRule.allSections) {
                included
                    .filter { entry -> entry.schema.uiParent.isNullOrBlank() }
                    .sortedWith(sectionComparator(rules = displayRules))
                    .map { entry -> entry.name }
            } else {
                tabRule.sections.filter { name -> included.any { entry -> entry.name == name } }
            }
        val tree: PageTree =
            when (tabRule.scopeKind) {
                EditScopeKind.Source -> {
                    PageTree(pages = listOf(specialPage(id = SOURCE_PAGE_ID)))
                }

                EditScopeKind.SharedGroups -> {
                    PageTree(pages = listOf(specialPage(id = SHARED_GROUPS_PAGE_ID, writeScopes = tabRule.writeScopes)))
                }

                EditScopeKind.Composed -> {
                    val page: ComposedPageSpec = ComposedPages.ofTab(tabRule.id)
                    PageTree(pages = listOf(specialPage(id = page.pageId.value, writeScopes = tabRule.writeScopes)))
                }

                EditScopeKind.Graphical -> {
                    graphicalTree(entries = included, rootNames = rootNames, rules = displayRules)
                }
            }
        val sections: Set<String> =
            when {
                tabRule.allSections -> {
                    roots
                }

                tabRule.scopeKind == EditScopeKind.Composed -> {
                    tabRule.writeScopes.map { scope -> scope.section }.toSet()
                }

                else -> {
                    tabRule.sections
                }
            }
        return SettingsTab(
            id = tabRule.id,
            label = tabRule.label,
            scopeKind = tabRule.scopeKind,
            sections = sections,
            writeScopes = tabRule.writeScopes,
            rules = displayRules,
            tree = tree,
            sectionLabels = included.associate { entry -> entry.name to sectionLabel(entry = entry, rules = displayRules) },
        )
    }

    private fun displayRulesOf(
        catalogRules: SettingsCatalogRules,
        tabRule: TabRule,
    ): DisplayRules =
        DisplayRules(
            hiddenFields = catalogRules.hiddenFields + tabRule.hiddenFields,
            hiddenSections = catalogRules.hiddenSections,
            sectionLabelOverrides = catalogRules.sectionLabelOverrides + tabRule.sectionLabelOverrides,
            subpageLabelOverrides = catalogRules.subpageLabelOverrides,
            orderOverrides = catalogRules.orderOverrides,
        )

    private fun specialPage(
        id: String,
        writeScopes: List<WriteScope> = emptyList(),
    ): DisplayPage = DisplayPage(id = id, kind = DisplayPageKind.SpecialPage, writeScopes = writeScopes)

    /** 页签内的页面树；单根分支节点提升子项，避免页签与分支同名连续两级。 */
    private fun graphicalTree(
        entries: List<SectionEntry>,
        rootNames: List<String>,
        rules: DisplayRules,
    ): PageTree {
        val rootNodes: List<DisplayPage> =
            rootNames
                .mapNotNull { name -> entries.firstOrNull { entry -> entry.name == name } }
                .map { entry -> sectionNode(entry = entry, entries = entries, rules = rules, root = true) }
        val pages: List<DisplayPage> =
            if (rootNodes.size == 1 && rootNodes.single().kind == DisplayPageKind.Branch) {
                rootNodes.single().children
            } else {
                rootNodes
            }
        return assignFields(tree = PageTree(pages = pages), entries = entries, rules = rules)
    }

    /** 顶层页面的顺序：优先规则覆写与 `uiOrder`，同序按标题；全部组沿用原侧栏顺序。 */
    private fun sectionComparator(rules: DisplayRules): Comparator<SectionEntry> =
        compareBy<SectionEntry> { entry -> rules.orderOverrides[entry.name] ?: entry.schema.uiOrder ?: Int.MAX_VALUE }
            .thenBy { entry -> sectionLabel(entry = entry, rules = rules) }

    /**
     * 一个分区对应的节点。
     *
     * 有对象子页或子分区页时生成分支节点，子项按“根页面、对象子页、子分区页”的顺序排列；
     * 没有子页时直接生成页面。
     */
    private fun sectionNode(
        entry: SectionEntry,
        entries: List<SectionEntry>,
        rules: DisplayRules,
        root: Boolean,
    ): DisplayPage {
        val subpages: List<DisplayPage> =
            nestedSubpages(section = entry, rules = rules) +
                groupSectionNodes(parent = entry, entries = entries, rules = rules)
        if (subpages.isEmpty()) {
            return DisplayPage(
                id = entry.name,
                kind = if (root) DisplayPageKind.SectionPage else DisplayPageKind.GroupPage,
                label = if (root) rootLabel(entry = entry, rules = rules) else sectionLabel(entry = entry, rules = rules),
                writeScopes = listOf(WriteScope(section = entry.name)),
            )
        }
        val children: List<DisplayPage> =
            buildList {
                if (rootFieldsVisible(entry = entry, rules = rules)) {
                    add(rootPage(entry = entry, rules = rules))
                }
                addAll(subpages)
            }
        return DisplayPage(
            id = entry.name,
            kind = DisplayPageKind.Branch,
            label = branchLabel(entry = entry, rules = rules),
            children = children,
        )
    }

    /** 分区根页面：承载根字段。 */
    private fun rootPage(
        entry: SectionEntry,
        rules: DisplayRules,
    ): DisplayPage =
        DisplayPage(
            id = "${entry.name}.root",
            kind = DisplayPageKind.SectionPage,
            label = rootLabel(entry = entry, rules = rules),
            writeScopes = listOf(WriteScope(section = entry.name)),
        )

    /** `uiUseSubTabs` 的对象型嵌套条目生成子页面。 */
    private fun nestedSubpages(
        section: SectionEntry,
        rules: DisplayRules,
    ): List<DisplayPage> {
        if (section.schema.uiUseSubTabs != true) {
            return emptyList()
        }
        return section.schema.fields.mapNotNull { field ->
            if (field.hidden == true || field.type != OBJECT_TYPE) {
                return@mapNotNull null
            }
            val nested: ConfigSchemaDto = section.schema.nested[field.name] ?: return@mapNotNull null
            DisplayPage(
                id = "${section.name}.${field.name}",
                kind = DisplayPageKind.NestedSubpage,
                label = subpageLabel(section = section, field = field, nested = nested, rules = rules),
                writeScopes = listOf(WriteScope(section = section.name, path = listOf(field.name))),
            )
        }
    }

    /** `uiParent` 指向 [parent] 的分区生成子分区节点，父级链递归展开。 */
    private fun groupSectionNodes(
        parent: SectionEntry,
        entries: List<SectionEntry>,
        rules: DisplayRules,
    ): List<DisplayPage> =
        entries
            .filter { entry -> entry.schema.uiParent == parent.name }
            .map { entry -> sectionNode(entry = entry, entries = entries, rules = rules, root = false) }

    private fun rootLabel(
        entry: SectionEntry,
        rules: DisplayRules,
    ): String =
        rules.sectionLabelOverrides[entry.name]?.ifBlank { null }
            ?: entry.schema.uiRootSubLabel?.ifBlank { null }
            ?: entry.schema.uiSubLabel?.ifBlank { null }
            ?: entry.schema.uiLabel?.ifBlank { null }
            ?: classDocLabel(entry.schema)
            ?: entry.name

    private fun sectionLabel(
        entry: SectionEntry,
        rules: DisplayRules,
    ): String =
        rules.sectionLabelOverrides[entry.name]?.ifBlank { null }
            ?: entry.schema.uiSubLabel?.ifBlank { null }
            ?: entry.schema.uiLabel?.ifBlank { null }
            ?: classDocLabel(entry.schema)
            ?: entry.name

    /** 分支节点标题：分区标签，不用 `uiSubLabel` 与 `uiRootSubLabel`（它们属于根页面）。 */
    private fun branchLabel(
        entry: SectionEntry,
        rules: DisplayRules,
    ): String =
        rules.sectionLabelOverrides[entry.name]?.ifBlank { null }
            ?: entry.schema.uiLabel?.ifBlank { null }
            ?: classDocLabel(entry.schema)
            ?: entry.name

    private fun subpageLabel(
        section: SectionEntry,
        field: FieldSchemaDto,
        nested: ConfigSchemaDto,
        rules: DisplayRules,
    ): String =
        rules.subpageLabelOverrides["${section.name}.${field.name}"]?.ifBlank { null }
            ?: nested.uiSubLabel?.ifBlank { null }
            ?: nested.uiLabel?.ifBlank { null }
            ?: classDocLabel(nested)
            ?: field.name

    private fun classDocLabel(schema: ConfigSchemaDto): String? =
        schema.classDoc
            ?.trim()
            ?.trimEnd('。', '.', '；', ';')
            ?.ifBlank { null }

    /** 全部顶层分区，按 schema 中 `nested` 的顺序记录位置。 */
    private fun entriesOf(schema: ConfigSchemaDto): List<SectionEntry> =
        schema.nested.entries.mapIndexed { index, (name, nested) -> SectionEntry(name = name, schema = nested, index = index) }

    /**
     * 页签纳入的分区：先取声明的顶层分区，再沿 `uiParent` 递归带入后代；隐藏分区不参与。
     *
     * 返回顺序按 schema 顺序，供页面与提交单元保持稳定顺序。
     */
    private fun includedSections(
        entries: List<SectionEntry>,
        roots: Set<String>,
        hiddenSections: Set<String>,
    ): List<SectionEntry> {
        val included: MutableSet<String> = mutableSetOf()
        roots.filter { name -> name !in hiddenSections }.forEach { name -> included += name }
        var changed: Boolean = true
        while (changed) {
            changed = false
            entries.forEach { entry ->
                val parent: String? = entry.schema.uiParent?.ifBlank { null }
                if (parent != null && parent in included && entry.name !in included && entry.name !in hiddenSections) {
                    included += entry.name
                    changed = true
                }
            }
        }
        return entries.filter { entry -> entry.name in included }
    }

    /** 根页面是否有可见字段：排除了 `uiUseSubTabs` 对象子页范围内的字段。 */
    private fun rootFieldsVisible(
        entry: SectionEntry,
        rules: DisplayRules,
    ): Boolean {
        val subpageFieldNames: Set<String> = nestedSubpageFieldNames(entry)
        return leafPaths(schema = entry.schema, prefix = listOf(entry.name), rules = rules)
            .any { path -> path.segments.getOrNull(1) !in subpageFieldNames }
    }

    private fun nestedSubpageFieldNames(entry: SectionEntry): Set<String> {
        if (entry.schema.uiUseSubTabs != true) {
            return emptySet()
        }
        return entry.schema.fields
            .filter { field -> field.hidden != true && field.type == OBJECT_TYPE && entry.schema.nested.containsKey(field.name) }
            .map { field -> field.name }
            .toSet()
    }

    /** 每个可见字段按最长写出范围落到唯一页面。 */
    private fun assignFields(
        tree: PageTree,
        entries: List<SectionEntry>,
        rules: DisplayRules,
    ): PageTree {
        val index = PathIndex(pages = tree.allPages())
        val assignments: MutableMap<String, MutableList<DisplayField>> = mutableMapOf()
        entries.forEach { entry ->
            leafPaths(schema = entry.schema, prefix = listOf(entry.name), rules = rules).forEach { path ->
                val pageId: String = index.pageIdOf(path) ?: return@forEach
                assignments.getOrPut(pageId) { mutableListOf() } += DisplayField(path = path)
            }
        }
        return tree.copy(pages = tree.pages.map { page -> attachFields(page = page, assignments = assignments) })
    }

    private fun attachFields(
        page: DisplayPage,
        assignments: Map<String, List<DisplayField>>,
    ): DisplayPage =
        page.copy(
            fields = assignments[page.id].orEmpty(),
            children = page.children.map { child -> attachFields(page = child, assignments = assignments) },
        )

    /** 与 `core:form` 的字段展开一致：对象型嵌套条目展开成叶子字段，其余条目本身就是叶子。 */
    private fun leafPaths(
        schema: ConfigSchemaDto,
        prefix: List<String>,
        rules: DisplayRules,
    ): List<FieldPath> =
        schema.fields.flatMap { field ->
            if (field.hidden == true) {
                return@flatMap emptyList()
            }
            val path: List<String> = prefix + field.name
            val nested: ConfigSchemaDto? = schema.nested[field.name]
            if (field.type == OBJECT_TYPE && nested != null) {
                leafPaths(schema = nested, prefix = path, rules = rules)
            } else {
                val fieldPath = FieldPath(path)
                if (fieldPath in rules.hiddenFields) emptyList() else listOf(fieldPath)
            }
        }

    private data class SectionEntry(
        val name: String,
        val schema: ConfigSchemaDto,
        val index: Int,
    )

    private const val OBJECT_TYPE: String = "object"
}

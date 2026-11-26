package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.core.form.model.FieldPath
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind

/**
 * 组、页签与页签规则表（docs/ARCHITECTURE.md §11.8）。
 *
 * 组与页签的归属写在这里；页签内页面树由 schema 与合并后的 [DisplayRules] 生成。
 * 分区只在此处声明顶层成员，后代由 `uiParent` 递归带入。
 */
internal data class SettingsCatalogRules(
    val groups: List<GroupRule>,
    /** 所有页签共用的隐藏字段。 */
    val hiddenFields: Set<FieldPath> = emptySet(),
    /** 不进导航的分区。 */
    val hiddenSections: Set<String> = emptySet(),
    /** 所有页签共用的标题覆写。 */
    val sectionLabelOverrides: Map<String, String> = emptyMap(),
    /** 所有页签共用的二级页标题覆写。 */
    val subpageLabelOverrides: Map<String, String> = emptyMap(),
    /** 所有页签共用的页面顺序覆写。 */
    val orderOverrides: Map<String, Int> = emptyMap(),
) {
    companion object {
        /** 本轮规则：三个组、七个页签，平台字段全局隐藏，共享组三个字段只在共享组页签编辑。 */
        val Default: SettingsCatalogRules =
            SettingsCatalogRules(
                groups =
                    listOf(
                        group(
                            id = COMMON_GROUP_ID,
                            label = FixedLabel.CommonSettings,
                            tabs =
                                listOf(
                                    TabRule(
                                        id = "common.identity",
                                        label = FixedLabel.Identity,
                                        scopeKind = EditScopeKind.Composed,
                                        writeScopes = ComposedPages.Identity.writeScopes,
                                        sectionLabelOverrides = mapOf("bot" to "昵称与别名"),
                                    ),
                                    TabRule(
                                        id = "common.chat",
                                        label = FixedLabel.Chat,
                                        scopeKind = EditScopeKind.Composed,
                                        writeScopes = ComposedPages.Chat.writeScopes,
                                    ),
                                    TabRule(
                                        id = "common.memory",
                                        label = FixedLabel.Memory,
                                        scopeKind = EditScopeKind.Composed,
                                        writeScopes = ComposedPages.Memory.writeScopes,
                                    ),
                                    TabRule(
                                        id = "common.messages",
                                        label = FixedLabel.Messages,
                                        scopeKind = EditScopeKind.Composed,
                                        writeScopes = ComposedPages.Messages.writeScopes,
                                    ),
                                    TabRule(
                                        id = SHARED_GROUPS_TAB_ID,
                                        label = FixedLabel.SharedGroups,
                                        scopeKind = EditScopeKind.SharedGroups,
                                        writeScopes =
                                            listOf(
                                                WriteScope(section = "expression"),
                                                WriteScope(section = "jargon"),
                                                WriteScope(section = "a_memorix"),
                                            ),
                                    ),
                                ),
                        ),
                        group(
                            id = ALL_GROUP_ID,
                            label = FixedLabel.AllSettings,
                            tabs =
                                listOf(
                                    TabRule(
                                        id = ALL_SECTIONS_TAB_ID,
                                        label = FixedLabel.AllSections,
                                        allSections = true,
                                        scopeKind = EditScopeKind.Graphical,
                                    ),
                                ),
                        ),
                        group(
                            id = ADVANCED_GROUP_ID,
                            label = FixedLabel.AdvancedSettings,
                            tabs =
                                listOf(
                                    TabRule(
                                        id = SOURCE_TAB_ID,
                                        label = FixedLabel.Source,
                                        scopeKind = EditScopeKind.Source,
                                    ),
                                ),
                        ),
                    ),
                hiddenFields =
                    setOf(
                        fieldPath("bot.platform"),
                        fieldPath("bot.qq_account"),
                        fieldPath("bot.platforms"),
                        fieldPath("a_memorix.global_memory_sharing_enabled"),
                    ),
                hiddenSections = setOf("mcp"),
                sectionLabelOverrides = mapOf("personality" to "身份与人格"),
            )

        private fun group(
            id: String,
            label: FixedLabel,
            tabs: List<TabRule>,
            collapsedByDefault: Boolean = false,
        ): GroupRule = GroupRule(id = id, label = label, tabs = tabs, collapsedByDefault = collapsedByDefault)
    }
}

/** 一个组的声明。 */
internal data class GroupRule(
    val id: String,
    val label: FixedLabel,
    val tabs: List<TabRule>,
    /** 初始展开时是否收起。 */
    val collapsedByDefault: Boolean = false,
)

/** 一个页签的声明；[sections] 只列顶层分区，后代由 `uiParent` 递归带入。 */
internal data class TabRule(
    val id: String,
    val label: FixedLabel,
    val sections: Set<String> = emptySet(),
    /** 为 true 时收纳 schema 的全部顶层分区。 */
    val allSections: Boolean = false,
    val writeScopes: List<WriteScope> = emptyList(),
    /** 编辑域类型。 */
    val scopeKind: EditScopeKind,
    /** 只在本页签隐藏的字段。 */
    val hiddenFields: Set<FieldPath> = emptySet(),
    /** 只在本页签生效的标题覆写。 */
    val sectionLabelOverrides: Map<String, String> = emptyMap(),
)

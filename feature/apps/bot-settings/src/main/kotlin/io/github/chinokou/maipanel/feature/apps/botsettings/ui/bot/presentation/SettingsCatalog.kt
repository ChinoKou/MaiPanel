package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation

import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind

/** 常用组的标识。 */
internal const val COMMON_GROUP_ID: String = "common"

/** 全部组的标识。 */
internal const val ALL_GROUP_ID: String = "all"

/** 特殊组的标识。 */
internal const val ADVANCED_GROUP_ID: String = "advanced"

/** 概览一级行的标识；概览不构成编辑域，也不属于任何组。 */
internal const val OVERVIEW_ROW_ID: String = "overview"

/** 全部组页签的标识。 */
internal const val ALL_SECTIONS_TAB_ID: String = "all.sections"

/** 源文件编辑页签的标识。 */
internal const val SOURCE_TAB_ID: String = "advanced.source"

/** 共享组页签的标识。 */
internal const val SHARED_GROUPS_TAB_ID: String = "common.shared-groups"

/** 源文件编辑页面的标识。 */
internal const val SOURCE_PAGE_ID: String = "source"

/** 共享组页面的标识。 */
internal const val SHARED_GROUPS_PAGE_ID: String = "shared_groups"

/** 没有 schema 来源的固定文案键。 */
internal enum class FixedLabel {
    /** 常用组。 */
    CommonSettings,

    /** 全部组。 */
    AllSettings,

    /** 特殊组。 */
    AdvancedSettings,

    /** 概览一级行。 */
    Overview,

    /** 身份页签。 */
    Identity,

    /** 聊天页签。 */
    Chat,

    /** 记忆页签。 */
    Memory,

    /** 消息与显示页签。 */
    Messages,

    /** 共享组页签与页面。 */
    SharedGroups,

    /** 全部组的分区页签。 */
    AllSections,

    /** 源文件编辑页签与页面。 */
    Source,
}

/** 组与页签的文案来源：固定文案键或 schema 文本。 */
internal sealed interface SettingsLabel {
    /** schema 给出的页面标题。 */
    data class Schema(
        val text: String,
    ) : SettingsLabel

    /** 没有 schema 来源的固定文案。 */
    data class Fixed(
        val key: FixedLabel,
    ) : SettingsLabel
}

/**
 * 麦麦设置目录（docs/ARCHITECTURE.md §11.8）。
 *
 * 概览一级行加组 → 页签 → 页面三层静态结构，只由 schema 与 [SettingsCatalogRules] 生成，不含运行时状态。
 * 概览不构成编辑域，也不属于任何组；单页签组隐藏页签行，单页页签隐藏页面行。
 */
internal data class SettingsCatalog(
    val groups: List<SettingsGroup>,
) {
    /** 按标识找组。 */
    fun group(id: String): SettingsGroup? = groups.firstOrNull { group -> group.id == id }

    /** 全部页签。 */
    fun tabs(): List<SettingsTab> = groups.flatMap { group -> group.tabs }

    /** 按标识找页签。 */
    fun tab(id: String): SettingsTab? = tabs().firstOrNull { tab -> tab.id == id }

    /** 页签所属的组。 */
    fun groupOfTab(tabId: String): SettingsGroup? = groups.firstOrNull { group -> group.tabs.any { tab -> tab.id == tabId } }

    /** 构成编辑域的页签；概览不是页签。 */
    fun scopeTabs(): List<SettingsTab> = tabs()
}

/** 一个设置组。 */
internal data class SettingsGroup(
    val id: String,
    val label: FixedLabel,
    val tabs: List<SettingsTab>,
    /** 初始展开时是否收起；默认展开目录里的第一个组。 */
    val collapsedByDefault: Boolean = false,
)

/** 一个设置页签：图形、源文件、共享组与组合四种编辑域之一。 */
internal data class SettingsTab(
    val id: String,
    val label: FixedLabel,
    /** 编辑域类型。 */
    val scopeKind: EditScopeKind,
    /** 页签声明的顶层分区；后代由 `uiParent` 递归带入。 */
    val sections: Set<String>,
    val writeScopes: List<WriteScope> = emptyList(),
    val rules: DisplayRules = DisplayRules(),
    val tree: PageTree = PageTree(emptyList()),
    /** 分区标题，供概览的分区索引使用。 */
    val sectionLabels: Map<String, String> = emptyMap(),
) {
    /** 单页页签在导航里隐藏页面行。 */
    val singlePage: Boolean
        get() = tree.pages.size == 1
}

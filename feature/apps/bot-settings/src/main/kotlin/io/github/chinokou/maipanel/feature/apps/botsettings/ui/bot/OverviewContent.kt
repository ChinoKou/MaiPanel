package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel

/** 概览页签的内容：实时配置摘要、常用模块卡片、分区直达索引与跨组入口（docs/ARCHITECTURE.md §11.8）。 */
internal data class OverviewContent(
    val tabs: List<OverviewTabRow>,
    val sections: List<OverviewSectionRow>,
    val snapshot: OverviewSnapshot = OverviewSnapshot(),
    val allSectionsTarget: OverviewShortcutTarget? = null,
    val sourceTarget: OverviewShortcutTarget? = null,
) {
    /** 常用组直达分区的总数量。 */
    val totalSectionCount: Int
        get() = sections.size

    /** 常用组覆盖的可配置页数量。 */
    val totalPageCount: Int
        get() = tabs.sumOf { tab -> tab.pageCount }

    /** 常用组图形页签中的可见字段总数。 */
    val totalFieldCount: Int
        get() = tabs.sumOf { tab -> tab.fieldCount }
}

/** 概览里的一张常用模块摘要，携带下级页面的直达入口。 */
internal data class OverviewTabRow(
    val tabId: String,
    val label: FixedLabel,
    val sectionCount: Int,
    val pageCount: Int,
    val status: ScopeStatus,
    /** 跳转目标页；页签没有可编辑页面时为空。 */
    val targetPageId: String?,
    val fieldCount: Int = 0,
    val primarySection: String? = null,
    val description: String = "",
    val pages: List<OverviewPageShortcut> = emptyList(),
)

/** 模块卡片内嵌的一个子页直达按钮。 */
internal data class OverviewPageShortcut(
    val tabId: String,
    val pageId: String,
    val label: String,
    val sharedKind: SharedGroupKind? = null,
    val fieldCount: Int = 0,
)

/** 概览里的一行分区直达索引，直接指向对应分区的主页面。 */
internal data class OverviewSectionRow(
    val section: String,
    val label: String,
    val tabId: String,
    val targetPageId: String? = null,
    val sharedKind: SharedGroupKind? = null,
    val fieldCount: Int = 0,
    val description: String = "",
)

/** 全部组与源文件编辑等跨组快捷跳转目标。 */
internal data class OverviewShortcutTarget(
    val tabId: String,
    val pageId: String? = null,
    val sectionCount: Int = 0,
    val pageCount: Int = 0,
)

/** 概览只读配置快照的加载阶段。 */
internal enum class OverviewSnapshotState {
    /** 正在读取服务端主配置。 */
    Loading,

    /** 已从服务端主配置提取非敏感运行摘要。 */
    Ready,

    /** 本次读取失败或服务端暂无数据；目录索引与跳转继续可用。 */
    Unavailable,
}

/** 从服务端主配置提取的只读非敏感运行摘要；不包含凭证字段（docs/ARCHITECTURE.md §9.2）。 */
internal data class OverviewSnapshot(
    val loadState: OverviewSnapshotState = OverviewSnapshotState.Loading,
    val nickname: String = "",
    val aliasesPreview: List<String> = emptyList(),
    val aliasCount: Int = 0,
    val selectedProfile: String = "",
    val profileCount: Int = 0,
    val platformCount: Int = 0,
    val personaConfigured: Boolean = false,
    val behaviorStyleConfigured: Boolean = false,
    val replyStyleConfigured: Boolean = false,
    val groupPromptConfigured: Boolean = false,
    val privatePromptConfigured: Boolean = false,
    val chatPromptsCount: Int = 0,
    val replyAtEnabled: Boolean? = null,
    val mentionedReplyEnabled: Boolean? = null,
    val inevitableAtReplyEnabled: Boolean? = null,
    val talkValue: Double? = null,
    val maxContextSize: Int? = null,
    val maxPrivateContextSize: Int? = null,
    val messageDebounceMode: String = "",
    val privateMessageDebounceMode: String = "",
    val groupQuoteFrequency: String = "",
    val privateQuoteFrequency: String = "",
    val memoryEnabled: Boolean? = null,
    val personProfileEnabled: Boolean? = null,
    val heuristicRecallEnabled: Boolean? = null,
    val imageMemoryEnabled: Boolean? = null,
    val expressionGlobalUse: Boolean? = null,
    val expressionGlobalLearn: Boolean? = null,
    val expressionExtraRuleCount: Int = 0,
    val jargonGlobalUse: Boolean? = null,
    val jargonGlobalLearn: Boolean? = null,
    val jargonExtraRuleCount: Int = 0,
    val stealEmojiEnabled: Boolean? = null,
    val emojiContentFiltrationEnabled: Boolean? = null,
    val emojiNewSendLogicEnabled: Boolean? = null,
    val emojiMaxRegNum: Int? = null,
    val emojiDoReplaceEnabled: Boolean? = null,
    val emojiCleanupEnabled: Boolean? = null,
    val voiceAsrEnabled: Boolean? = null,
    val banWordsCount: Int = 0,
    val banRegexCount: Int = 0,
    val imageQuality: String = "",
    val handleOversizedImagesEnabled: Boolean? = null,
    val maxImageSizeMb: Double? = null,
    val oversizedImageHandleMethod: String = "",
    val imageCleanupEnabled: Boolean? = null,
    val postProcessEnabled: Boolean? = null,
    val splitterEnabled: Boolean? = null,
    val splitterMode: String = "",
    val splitterMaxLength: Int? = null,
    val splitterMaxSplitNum: Int? = null,
    val typoEnabled: Boolean? = null,
    val typoCorrectionQuoteEnabled: Boolean? = null,
    val expressionGroupCount: Int = 0,
    val jargonGroupCount: Int = 0,
    val memoryGroupCount: Int = 0,
) {
    /** 已填写的人格与表达项数量（核心人设、行为风格、表达风格共 3 项）。 */
    val configuredPersonaCount: Int
        get() = listOf(personaConfigured, behaviorStyleConfigured, replyStyleConfigured).count { configured -> configured }

    /** 三类共享组已配置的规则分组总数。 */
    val totalSharedGroupCount: Int
        get() = expressionGroupCount + jargonGroupCount + memoryGroupCount

    /** 常用组纳入统计的核心功能开关列表。 */
    private val coreSwitchStates: List<Boolean?>
        get() =
            listOf(
                memoryEnabled,
                personProfileEnabled,
                heuristicRecallEnabled,
                imageMemoryEnabled,
                replyAtEnabled,
                mentionedReplyEnabled,
                inevitableAtReplyEnabled,
                stealEmojiEnabled,
                voiceAsrEnabled,
                postProcessEnabled,
                splitterEnabled,
                typoEnabled,
            )

    /** 当前已开启的核心功能开关数量。 */
    val enabledCoreSwitchCount: Int
        get() = coreSwitchStates.count { enabled -> enabled == true }

    /** 概览面板追踪的核心功能开关总数。 */
    val totalCoreSwitchCount: Int
        get() = coreSwitchStates.size
}

/** 一个编辑域的显示状态；概览只读，未打开的页签显示未打开。 */
internal enum class ScopeStatus {
    /** 页签还没有打开过编辑域。 */
    NotOpened,

    /** 已打开且没有草稿与失败。 */
    Synced,

    /** 已打开且有未保存修改。 */
    Unsaved,

    /** 已打开且最近一次提交有失败。 */
    Failed,
}

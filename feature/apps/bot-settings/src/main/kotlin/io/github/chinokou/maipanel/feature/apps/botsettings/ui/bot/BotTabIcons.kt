package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.ALL_SECTIONS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SHARED_GROUPS_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SOURCE_TAB_ID
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsTab
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.scope.EditScopeKind

private const val IDENTITY_TAB_ID: String = "common.identity"
private const val CHAT_TAB_ID: String = "common.chat"
private const val MEMORY_TAB_ID: String = "common.memory"
private const val MESSAGES_TAB_ID: String = "common.messages"

/**
 * 侧栏视觉第二层行的图标（docs/ARCHITECTURE.md §11.8）。
 *
 * 图标只显示在视觉第二层：常用组与特殊组是页签行，按页签语义或首个分区推导；全部组
 * 隐藏页签行后，直接展开的分区行也属于这一层，按该行页面的主分区推导。组行与更深的页面、
 * 分支子页不显示图标。
 */
internal fun botTabIcon(tab: SettingsTab): MaiIconRef =
    when {
        tab.scopeKind == EditScopeKind.Source -> MaiIcons.BotSettings.source
        tab.scopeKind == EditScopeKind.SharedGroups -> MaiIcons.BotSettings.sharedGroups
        else -> botTabIconById(tabId = tab.id, primarySection = tab.sections.firstOrNull())
    }

/** 按页签标识或主分区推导模块图标，供侧栏与概览页共用。 */
internal fun botTabIconById(
    tabId: String,
    primarySection: String? = null,
): MaiIconRef =
    when (tabId) {
        IDENTITY_TAB_ID -> MaiIcons.BotSettings.identity
        CHAT_TAB_ID -> MaiIcons.BotSettings.chat
        MEMORY_TAB_ID -> MaiIcons.BotSettings.memory
        MESSAGES_TAB_ID -> MaiIcons.BotSettings.messages
        SHARED_GROUPS_TAB_ID -> MaiIcons.BotSettings.sharedGroups
        ALL_SECTIONS_TAB_ID -> MaiIcons.BotSettings.allSections
        SOURCE_TAB_ID -> MaiIcons.BotSettings.source
        else -> primarySection?.let(::botSectionIcon) ?: MaiIcons.BotSettings.module
    }

/** 概览页模块卡片子页快捷按钮的图标，按页面或共享组类型映射。 */
internal fun botShortcutIcon(
    pageId: String?,
    sharedKind: SharedGroupKind?,
): MaiIconRef? =
    when (sharedKind) {
        SharedGroupKind.Expression -> {
            MaiIcons.BotSettings.expression
        }

        SharedGroupKind.Jargon -> {
            MaiIcons.BotSettings.jargon
        }

        SharedGroupKind.Memory -> {
            MaiIcons.BotSettings.memory
        }

        null -> {
            when (pageId) {
                "bot.root" -> MaiIcons.BotSettings.identity
                "personality" -> MaiIcons.BotSettings.personality
                "chat.root" -> MaiIcons.BotSettings.chat
                "chat.reply_timing" -> MaiIcons.BotSettings.replyTiming
                "chat.reply_style" -> MaiIcons.BotSettings.replyStyle
                "expression" -> MaiIcons.BotSettings.expression
                "jargon" -> MaiIcons.BotSettings.jargon
                "emoji" -> MaiIcons.BotSettings.emoji
                "desktop_pet" -> MaiIcons.BotSettings.desktopPet
                "a_memorix" -> MaiIcons.BotSettings.memory
                "visual" -> MaiIcons.BotSettings.visual
                "message_receive" -> MaiIcons.BotSettings.messageReceive
                "voice" -> MaiIcons.BotSettings.voice
                "keyword_reaction" -> MaiIcons.BotSettings.keywordReaction
                "response_post_process.root" -> MaiIcons.BotSettings.responsePostProcess
                "chinese_typo" -> MaiIcons.BotSettings.chineseTypo
                "response_splitter" -> MaiIcons.BotSettings.responseSplitter
                else -> null
            }
        }
    }

/** 分区行的图标：按该行页面的主分区一一映射。 */
internal fun botSectionIcon(section: String): MaiIconRef =
    when (section) {
        "bot" -> MaiIcons.BotSettings.identity
        "personality" -> MaiIcons.BotSettings.personality
        "chat" -> MaiIcons.BotSettings.chat
        "capabilities" -> MaiIcons.BotSettings.capabilities
        "expression" -> MaiIcons.BotSettings.expression
        "jargon" -> MaiIcons.BotSettings.jargon
        "emoji" -> MaiIcons.BotSettings.emoji
        "desktop_pet" -> MaiIcons.BotSettings.desktopPet
        "a_memorix" -> MaiIcons.BotSettings.memory
        "visual" -> MaiIcons.BotSettings.visual
        "message_receive" -> MaiIcons.BotSettings.messageReceive
        "voice" -> MaiIcons.BotSettings.voice
        "keyword_reaction" -> MaiIcons.BotSettings.keywordReaction
        "response_post_process" -> MaiIcons.BotSettings.responsePostProcess
        "chinese_typo" -> MaiIcons.BotSettings.chineseTypo
        "response_splitter" -> MaiIcons.BotSettings.responseSplitter
        "http" -> MaiIcons.BotSettings.http
        "webui" -> MaiIcons.BotSettings.webui
        "plugin" -> MaiIcons.BotSettings.plugin
        "plugin_runtime" -> MaiIcons.BotSettings.pluginRuntime
        "log" -> MaiIcons.BotSettings.log
        "debug" -> MaiIcons.BotSettings.debug
        "telemetry" -> MaiIcons.BotSettings.telemetry
        "maim_message" -> MaiIcons.BotSettings.maimMessage
        "experimental" -> MaiIcons.BotSettings.experimental
        "agent" -> MaiIcons.BotSettings.agent
        "computer" -> MaiIcons.BotSettings.computer
        "files" -> MaiIcons.BotSettings.files
        else -> MaiIcons.BotSettings.module
    }

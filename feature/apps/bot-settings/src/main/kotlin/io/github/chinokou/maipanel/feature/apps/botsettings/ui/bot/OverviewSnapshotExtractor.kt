package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import io.github.chinokou.maipanel.feature.apps.botsettings.domain.SharedGroupKind
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sectionObjectOrEmpty
import io.github.chinokou.maipanel.feature.apps.botsettings.domain.sharedGroupsOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

private const val MAX_ALIAS_PREVIEW: Int = 3

/**
 * 从服务端主配置树提取概览页签展示所需的只读非敏感摘要。
 *
 * 只读取常用页签对应的公开配置摘要，不读取也保留不入状态的凭证分区（docs/ARCHITECTURE.md §9.2）。
 */
internal fun extractOverviewSnapshot(config: JsonObject): OverviewSnapshot {
    val bot: JsonObject = config.sectionObjectOrEmpty("bot")
    val personality: JsonObject = config.sectionObjectOrEmpty("personality")
    val chat: JsonObject = config.sectionObjectOrEmpty("chat")
    val replyTiming: JsonObject = chat.sectionObjectOrEmpty("reply_timing")
    val replyStyle: JsonObject = chat.sectionObjectOrEmpty("reply_style")
    val memory: JsonObject = config.sectionObjectOrEmpty("a_memorix")
    val memoryIntegration: JsonObject = memory.sectionObjectOrEmpty("integration")
    val memoryImage: JsonObject = memory.sectionObjectOrEmpty("image_memory")
    val memoryProfile: JsonObject = memory.sectionObjectOrEmpty("person_profile")
    val expression: JsonObject = config.sectionObjectOrEmpty("expression")
    val jargon: JsonObject = config.sectionObjectOrEmpty("jargon")
    val emoji: JsonObject = config.sectionObjectOrEmpty("emoji")
    val postProcess: JsonObject = config.sectionObjectOrEmpty("response_post_process")
    val voice: JsonObject = config.sectionObjectOrEmpty("voice")
    val visual: JsonObject = config.sectionObjectOrEmpty("visual")
    val typo: JsonObject = config.sectionObjectOrEmpty("chinese_typo")
    val splitter: JsonObject = config.sectionObjectOrEmpty("response_splitter")
    val messageReceive: JsonObject = config.sectionObjectOrEmpty("message_receive")

    val aliases: List<String> = bot.stringListField("alias_names")
    val configuredPlatforms: Int = bot.arraySizeField("platforms")
    val platformCount: Int =
        when {
            configuredPlatforms > 0 -> configuredPlatforms
            bot.stringField("platform").isNotEmpty() -> 1
            else -> 0
        }
    val expressionSummary: LearningRulesSummary? = expression.learningSummaryField()
    val jargonSummary: LearningRulesSummary? = jargon.learningSummaryField()

    return OverviewSnapshot(
        loadState = OverviewSnapshotState.Ready,
        nickname = bot.stringField("nickname"),
        aliasesPreview = aliases.take(MAX_ALIAS_PREVIEW),
        aliasCount = aliases.size,
        selectedProfile = personality.stringField("selected_profile"),
        profileCount = personality.arraySizeField("profiles"),
        platformCount = platformCount,
        personaConfigured =
            personality.stringField("personality").isNotEmpty() ||
                personality.stringField("personality_core").isNotEmpty(),
        behaviorStyleConfigured = personality.stringField("behavior_style").isNotEmpty(),
        replyStyleConfigured = personality.stringField("reply_style").isNotEmpty(),
        groupPromptConfigured = replyStyle.stringField("group_chat_prompt").isNotEmpty(),
        privatePromptConfigured = replyStyle.stringField("private_chat_prompts").isNotEmpty(),
        chatPromptsCount =
            replyStyle.arraySizeField("chat_prompts").let { count ->
                if (count > 0) count else chat.arraySizeField("prompts")
            },
        replyAtEnabled = chat.booleanField("enable_reply_at"),
        mentionedReplyEnabled = replyTiming.booleanField("mentioned_bot_reply"),
        inevitableAtReplyEnabled = replyTiming.booleanField("inevitable_at_reply"),
        talkValue = replyTiming.doubleField("talk_value"),
        maxContextSize = chat.intField("max_context_size") ?: chat.intField("max_context"),
        maxPrivateContextSize = chat.intField("max_private_context_size"),
        messageDebounceMode = replyTiming.stringField("message_debounce_mode"),
        privateMessageDebounceMode = replyTiming.stringField("private_message_debounce_mode"),
        groupQuoteFrequency = replyStyle.stringField("group_quote_frequency"),
        privateQuoteFrequency = replyStyle.stringField("private_quote_frequency"),
        memoryEnabled = memory.sectionObjectOrEmpty("plugin").booleanField("enabled"),
        personProfileEnabled = memoryProfile.booleanField("enabled"),
        heuristicRecallEnabled = memoryIntegration.booleanField("heuristic_memory_recall_enabled"),
        imageMemoryEnabled = memoryImage.booleanField("enabled"),
        expressionGlobalUse = expressionSummary?.globalUse,
        expressionGlobalLearn = expressionSummary?.globalLearn,
        expressionExtraRuleCount = expressionSummary?.extraCount ?: 0,
        jargonGlobalUse = jargonSummary?.globalUse,
        jargonGlobalLearn = jargonSummary?.globalLearn,
        jargonExtraRuleCount = jargonSummary?.extraCount ?: 0,
        stealEmojiEnabled = emoji.booleanField("steal_emoji"),
        emojiContentFiltrationEnabled = emoji.booleanField("content_filtration"),
        emojiNewSendLogicEnabled = emoji.booleanField("use_new_send_logic"),
        emojiMaxRegNum = emoji.intField("max_reg_num"),
        emojiDoReplaceEnabled = emoji.booleanField("do_replace"),
        emojiCleanupEnabled = emoji.sectionObjectOrEmpty("cache_cleanup").booleanField("enabled"),
        voiceAsrEnabled = voice.booleanField("enable_asr"),
        banWordsCount = messageReceive.arraySizeField("ban_words"),
        banRegexCount = messageReceive.arraySizeField("ban_msgs_regex"),
        imageQuality = visual.stringField("image_quality"),
        handleOversizedImagesEnabled = visual.booleanField("handle_oversized_images"),
        maxImageSizeMb = visual.doubleField("max_image_size_mb"),
        oversizedImageHandleMethod = visual.stringField("oversized_image_handle_method"),
        imageCleanupEnabled = visual.sectionObjectOrEmpty("image_cache_cleanup").booleanField("enabled"),
        postProcessEnabled = postProcess.booleanField("enable_response_post_process"),
        splitterEnabled = splitter.booleanField("enable"),
        splitterMode = splitter.stringField("mode"),
        splitterMaxLength = splitter.intField("max_length"),
        splitterMaxSplitNum = splitter.intField("max_split_num"),
        typoEnabled = typo.booleanField("enable"),
        typoCorrectionQuoteEnabled = typo.booleanField("enable_correction_quote"),
        expressionGroupCount =
            sharedGroupsOf(
                section = config.sectionObjectOrEmpty(SharedGroupKind.Expression.section),
                kind = SharedGroupKind.Expression,
            ).size,
        jargonGroupCount =
            sharedGroupsOf(
                section = config.sectionObjectOrEmpty(SharedGroupKind.Jargon.section),
                kind = SharedGroupKind.Jargon,
            ).size,
        memoryGroupCount =
            sharedGroupsOf(
                section = config.sectionObjectOrEmpty(SharedGroupKind.Memory.section),
                kind = SharedGroupKind.Memory,
            ).size,
    )
}

private fun JsonObject.learningSummaryField(): LearningRulesSummary? {
    val array: JsonArray = this["learning_list"] as? JsonArray ?: return null
    return summarizeLearningRules(learningRulesOf(array))
}

private fun JsonObject.stringField(key: String): String {
    val primitive: JsonPrimitive = this[key] as? JsonPrimitive ?: return ""
    return if (primitive.isString) primitive.content.trim() else ""
}

private fun JsonObject.intField(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

private fun JsonObject.doubleField(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.booleanField(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.arraySizeField(key: String): Int = (this[key] as? JsonArray)?.size ?: 0

private fun JsonObject.stringListField(key: String): List<String> =
    (this[key] as? JsonArray)
        .orEmpty()
        .mapNotNull { element ->
            val primitive: JsonPrimitive = element as? JsonPrimitive ?: return@mapNotNull null
            primitive
                .takeIf { it.isString }
                ?.content
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }

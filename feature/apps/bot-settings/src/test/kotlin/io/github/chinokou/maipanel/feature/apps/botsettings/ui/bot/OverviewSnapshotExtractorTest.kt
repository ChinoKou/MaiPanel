package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 概览配置摘要提取器的单元测试。 */
class OverviewSnapshotExtractorTest {
    @Test
    fun extractsSafeSummaryFromFullConfigFixture() {
        val snapshot: OverviewSnapshot = extractOverviewSnapshot(testConfig())
        assertEquals(OverviewSnapshotState.Ready, snapshot.loadState)
        assertEquals("麦麦", snapshot.nickname)
        assertEquals(listOf("小麦", "麦子"), snapshot.aliasesPreview)
        assertEquals(2, snapshot.aliasCount)
        assertEquals("默认人设", snapshot.selectedProfile)
        assertEquals(1, snapshot.profileCount)
        assertEquals(1, snapshot.platformCount)
        assertTrue(snapshot.personaConfigured)
        assertEquals(1, snapshot.configuredPersonaCount)
        assertEquals(1, snapshot.chatPromptsCount)
        assertEquals(20, snapshot.maxContextSize)
        assertEquals(true, snapshot.memoryEnabled)
        assertEquals(1, snapshot.expressionGroupCount)
        assertEquals(1, snapshot.jargonGroupCount)
        assertEquals(1, snapshot.memoryGroupCount)
        assertEquals(3, snapshot.totalSharedGroupCount)
    }

    @Test
    fun extractsAllCommonTabSummariesAndToleratesMismatchedFields() {
        val config: JsonObject =
            buildJsonObject {
                put(
                    "bot",
                    buildJsonObject {
                        put("nickname", JsonPrimitive("  小助手  "))
                        put(
                            "alias_names",
                            JsonArray(
                                listOf(
                                    JsonPrimitive("A"),
                                    JsonPrimitive("B"),
                                    JsonPrimitive("C"),
                                    JsonPrimitive("D"),
                                ),
                            ),
                        )
                        put("platforms", JsonArray(listOf(JsonPrimitive("qq"), JsonPrimitive("discord"))))
                    },
                )
                put(
                    "personality",
                    buildJsonObject {
                        put("personality", JsonPrimitive("温柔体贴的对话伙伴"))
                        put("behavior_style", JsonPrimitive("主动回应群聊话题"))
                        put("reply_style", JsonPrimitive(""))
                    },
                )
                put(
                    "chat",
                    buildJsonObject {
                        put("enable_reply_at", JsonPrimitive(true))
                        put("max_context_size", JsonPrimitive(50))
                        put("max_private_context_size", JsonPrimitive(75))
                        put(
                            "reply_timing",
                            buildJsonObject {
                                put("mentioned_bot_reply", JsonPrimitive(true))
                                put("inevitable_at_reply", JsonPrimitive(false))
                                put("talk_value", JsonPrimitive(0.75))
                                put("message_debounce_mode", JsonPrimitive("natural"))
                                put("private_message_debounce_mode", JsonPrimitive("steady"))
                            },
                        )
                        put(
                            "reply_style",
                            buildJsonObject {
                                put("group_quote_frequency", JsonPrimitive("occasionally"))
                                put("private_quote_frequency", JsonPrimitive("never"))
                                put("group_chat_prompt", JsonPrimitive("群聊提示词"))
                                put("private_chat_prompts", JsonPrimitive(""))
                                put("chat_prompts", JsonArray(listOf(JsonPrimitive("规则1"), JsonPrimitive("规则2"))))
                            },
                        )
                    },
                )
                put(
                    "a_memorix",
                    buildJsonObject {
                        put("plugin", buildJsonObject { put("enabled", JsonPrimitive(true)) })
                        put("person_profile", buildJsonObject { put("enabled", JsonPrimitive(false)) })
                        put(
                            "integration",
                            buildJsonObject { put("heuristic_memory_recall_enabled", JsonPrimitive(true)) },
                        )
                        put("image_memory", buildJsonObject { put("enabled", JsonPrimitive(true)) })
                    },
                )
                put(
                    "expression",
                    buildJsonObject {
                        put(
                            "learning_list",
                            JsonArray(
                                listOf(
                                    createLearningRule(platform = "", itemId = "", type = "group", use = true, learn = false),
                                    createLearningRule(platform = "qq", itemId = "1001", type = "group", use = true, learn = true),
                                    createLearningRule(platform = "qq", itemId = "", type = "private", use = false, learn = true),
                                ),
                            ),
                        )
                    },
                )
                put(
                    "jargon",
                    buildJsonObject {
                        put(
                            "learning_list",
                            JsonArray(
                                listOf(
                                    createLearningRule(platform = "qq", itemId = "2002", type = "group", use = true, learn = true),
                                ),
                            ),
                        )
                    },
                )
                put(
                    "emoji",
                    buildJsonObject {
                        put("steal_emoji", JsonPrimitive(true))
                        put("content_filtration", JsonPrimitive(true))
                        put("use_new_send_logic", JsonPrimitive(false))
                        put("max_reg_num", JsonPrimitive(200))
                        put("do_replace", JsonPrimitive(true))
                        put("cache_cleanup", buildJsonObject { put("enabled", JsonPrimitive(true)) })
                    },
                )
                put("voice", buildJsonObject { put("enable_asr", JsonPrimitive(true)) })
                put(
                    "message_receive",
                    buildJsonObject {
                        put("ban_words", JsonArray(listOf(JsonPrimitive("spam"))))
                        put("ban_msgs_regex", JsonArray(listOf(JsonPrimitive("^ad"), JsonPrimitive("test$"))))
                    },
                )
                put(
                    "visual",
                    buildJsonObject {
                        put("image_quality", JsonPrimitive("high"))
                        put("handle_oversized_images", JsonPrimitive(true))
                        put("max_image_size_mb", JsonPrimitive(10.0))
                        put("oversized_image_handle_method", JsonPrimitive("compress"))
                        put("image_cache_cleanup", buildJsonObject { put("enabled", JsonPrimitive(false)) })
                    },
                )
                put("response_post_process", buildJsonObject { put("enable_response_post_process", JsonPrimitive(false)) })
                put("chinese_typo", buildJsonObject { put("enable", JsonPrimitive("invalid-type")) })
                put(
                    "response_splitter",
                    buildJsonObject {
                        put("enable", JsonPrimitive(true))
                        put("mode", JsonPrimitive("rule"))
                        put("max_length", JsonPrimitive(120))
                        put("max_split_num", JsonPrimitive(3))
                    },
                )
            }

        val snapshot: OverviewSnapshot = extractOverviewSnapshot(config)
        assertEquals("小助手", snapshot.nickname)
        assertEquals(listOf("A", "B", "C"), snapshot.aliasesPreview)
        assertEquals(4, snapshot.aliasCount)
        assertEquals(2, snapshot.platformCount)
        assertTrue(snapshot.personaConfigured)
        assertTrue(snapshot.behaviorStyleConfigured)
        assertFalse(snapshot.replyStyleConfigured)
        assertEquals(2, snapshot.configuredPersonaCount)
        assertTrue(snapshot.groupPromptConfigured)
        assertFalse(snapshot.privatePromptConfigured)
        assertEquals(2, snapshot.chatPromptsCount)

        assertEquals(true, snapshot.replyAtEnabled)
        assertEquals(true, snapshot.mentionedReplyEnabled)
        assertEquals(false, snapshot.inevitableAtReplyEnabled)
        assertEquals(0.75, snapshot.talkValue)
        assertEquals(50, snapshot.maxContextSize)
        assertEquals(75, snapshot.maxPrivateContextSize)
        assertEquals("natural", snapshot.messageDebounceMode)
        assertEquals("steady", snapshot.privateMessageDebounceMode)
        assertEquals("occasionally", snapshot.groupQuoteFrequency)
        assertEquals("never", snapshot.privateQuoteFrequency)

        assertEquals(true, snapshot.memoryEnabled)
        assertEquals(false, snapshot.personProfileEnabled)
        assertEquals(true, snapshot.heuristicRecallEnabled)
        assertEquals(true, snapshot.imageMemoryEnabled)
        assertEquals(true, snapshot.expressionGlobalUse)
        assertEquals(false, snapshot.expressionGlobalLearn)
        assertEquals(2, snapshot.expressionExtraRuleCount)
        assertEquals(true, snapshot.jargonGlobalUse)
        assertEquals(true, snapshot.jargonGlobalLearn)
        assertEquals(1, snapshot.jargonExtraRuleCount)

        assertEquals(true, snapshot.stealEmojiEnabled)
        assertEquals(true, snapshot.emojiContentFiltrationEnabled)
        assertEquals(false, snapshot.emojiNewSendLogicEnabled)
        assertEquals(200, snapshot.emojiMaxRegNum)
        assertEquals(true, snapshot.emojiDoReplaceEnabled)
        assertEquals(true, snapshot.emojiCleanupEnabled)

        assertEquals(true, snapshot.voiceAsrEnabled)
        assertEquals(1, snapshot.banWordsCount)
        assertEquals(2, snapshot.banRegexCount)
        assertEquals("high", snapshot.imageQuality)
        assertEquals(true, snapshot.handleOversizedImagesEnabled)
        assertEquals(10.0, snapshot.maxImageSizeMb)
        assertEquals("compress", snapshot.oversizedImageHandleMethod)
        assertEquals(false, snapshot.imageCleanupEnabled)
        assertEquals(false, snapshot.postProcessEnabled)
        assertEquals(true, snapshot.splitterEnabled)
        assertEquals("rule", snapshot.splitterMode)
        assertEquals(120, snapshot.splitterMaxLength)
        assertEquals(3, snapshot.splitterMaxSplitNum)
        assertNull(snapshot.typoEnabled)

        assertEquals(8, snapshot.enabledCoreSwitchCount)
        assertEquals(12, snapshot.totalCoreSwitchCount)
    }

    @Test
    fun emptyConfigProducesReadyDefaults() {
        val snapshot: OverviewSnapshot = extractOverviewSnapshot(JsonObject(emptyMap()))
        assertEquals(OverviewSnapshotState.Ready, snapshot.loadState)
        assertEquals("", snapshot.nickname)
        assertEquals(0, snapshot.aliasCount)
        assertEquals(0, snapshot.configuredPersonaCount)
        assertEquals(0, snapshot.totalSharedGroupCount)
        assertNull(snapshot.maxContextSize)
        assertNull(snapshot.memoryEnabled)
        assertNull(snapshot.expressionGlobalUse)
        assertNull(snapshot.jargonGlobalUse)
        assertEquals(0, snapshot.enabledCoreSwitchCount)
        assertEquals(12, snapshot.totalCoreSwitchCount)
    }
}

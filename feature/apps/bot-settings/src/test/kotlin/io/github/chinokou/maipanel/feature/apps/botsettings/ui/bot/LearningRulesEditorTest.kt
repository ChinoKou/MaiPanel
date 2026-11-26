package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 学习规则的数据处理：全局识别、增删、平台选项、未知键保留与数组写回（docs/ARCHITECTURE.md §11.8）。 */
class LearningRulesEditorTest {
    @Test
    fun globalRuleRecognitionAcceptsBlankAndStar() {
        assertTrue(rule(platform = "", itemId = "").learningRuleIsGlobal())
        assertTrue(rule(platform = "*", itemId = "*").learningRuleIsGlobal())
        assertTrue(rule(platform = "", itemId = "*").learningRuleIsGlobal())
        assertFalse(rule(platform = "qq", itemId = "").learningRuleIsGlobal())
        assertFalse(rule(platform = "", itemId = "123").learningRuleIsGlobal())
    }

    @Test
    fun nonObjectEntriesAreIgnored() {
        val rules: List<JsonObject> =
            learningRulesOf(
                JsonArray(
                    listOf(
                        JsonPrimitive("bad"),
                        rule(platform = "qq", itemId = "1"),
                    ),
                ),
            )
        assertEquals(1, rules.size)
        assertEquals("qq", rules.single().learningRuleText(LEARNING_RULE_PLATFORM))
    }

    @Test
    fun globalFlagCreatesThenUpdatesTheSameRule() {
        val created: List<JsonObject> =
            withGlobalLearningFlag(rules = emptyList(), key = LEARNING_RULE_USE, checked = false)
        assertEquals(1, created.size)
        assertTrue(created.single().learningRuleIsGlobal())
        assertEquals(false, created.single().learningRuleFlag(LEARNING_RULE_USE))
        assertEquals(true, created.single().learningRuleFlag(LEARNING_RULE_LEARN))

        val updated: List<JsonObject> =
            withGlobalLearningFlag(rules = created, key = LEARNING_RULE_LEARN, checked = false)
        assertEquals(1, updated.size)
        assertEquals(false, updated.single().learningRuleFlag(LEARNING_RULE_USE))
        assertEquals(false, updated.single().learningRuleFlag(LEARNING_RULE_LEARN))
    }

    @Test
    fun updatePreservesUnknownKeysAndOnlyOverridesChanges() {
        val original: JsonObject =
            buildJsonObject {
                put("platform", "qq")
                put("item_id", "123")
                put("type", "group")
                put("use", true)
                put("learn", true)
                put("future_key", "保留")
            }
        val updated: JsonObject = updateLearningRule(rule = original, use = false)
        assertEquals("qq", updated.learningRuleText(LEARNING_RULE_PLATFORM))
        assertEquals("123", updated.learningRuleText(LEARNING_RULE_ITEM_ID))
        assertEquals("保留", (updated["future_key"] as JsonPrimitive).content)
        assertEquals(false, updated.learningRuleFlag(LEARNING_RULE_USE))
        assertEquals(true, updated.learningRuleFlag(LEARNING_RULE_LEARN))
    }

    @Test
    fun addAndRemoveRulesKeepOrder() {
        val global: JsonObject = createLearningRule(platform = "", itemId = "", type = LEARNING_RULE_TYPE_GROUP)
        val first: JsonObject = createLearningRule(platform = "qq", itemId = "", type = LEARNING_RULE_TYPE_GROUP)
        val second: JsonObject = createLearningRule(platform = "telegram", itemId = "9", type = LEARNING_RULE_TYPE_PRIVATE)
        val rules: List<JsonObject> = listOf(global) + first + second
        assertEquals(listOf(global, first), removeLearningRule(rules = rules, index = 2))
        assertEquals(rules, replaceLearningRule(rules = rules, index = 9, updated = first))
        val replaced: List<JsonObject> = replaceLearningRule(rules = rules, index = 1, updated = second)
        assertEquals(second, replaced[1])
    }

    @Test
    fun platformChoicesAddCurrentValueAndDeduplicate() {
        assertEquals(listOf("qq", "telegram"), learningPlatformChoices(options = listOf("qq", "qq"), current = "telegram"))
        assertEquals(listOf("qq", "custom"), learningPlatformChoices(options = listOf("qq"), current = "custom"))
        assertEquals(listOf("qq"), learningPlatformChoices(options = listOf("qq"), current = " "))
        assertEquals(emptyList<String>(), learningPlatformChoices(options = emptyList(), current = ""))
    }

    @Test
    fun rulesWriteBackAsJsonArray() {
        val rules: List<JsonObject> =
            listOf(
                createLearningRule(platform = "qq", itemId = "", type = LEARNING_RULE_TYPE_GROUP),
                createLearningRule(platform = "telegram", itemId = "9", type = LEARNING_RULE_TYPE_PRIVATE, use = false),
            )
        val array: JsonArray = learningRulesJson(rules)
        assertEquals(2, array.size)
        assertEquals("qq", array[0].jsonObject.learningRuleText(LEARNING_RULE_PLATFORM))
        assertEquals("9", array[1].jsonObject.learningRuleText(LEARNING_RULE_ITEM_ID))
        assertEquals(rules, learningRulesOf(array))
    }

    @Test
    fun addConfirmRequiresPlatformAndSpecificChatRequiresItemId() {
        assertFalse(canConfirmLearningRule(platform = "", specific = false, itemId = ""))
        assertTrue(canConfirmLearningRule(platform = "qq", specific = false, itemId = ""))
        assertFalse(canConfirmLearningRule(platform = "qq", specific = true, itemId = ""))
        assertTrue(canConfirmLearningRule(platform = "qq", specific = true, itemId = "123"))
        assertFalse(canConfirmLearningRule(platform = "", specific = true, itemId = "123"))
    }

    @Test
    fun clearingCustomRuleFieldsCannotCreateSecondGlobalRule() {
        val global: JsonObject = createLearningRule(platform = "", itemId = "", type = LEARNING_RULE_TYPE_GROUP)
        val platformDefault: JsonObject = createLearningRule(platform = "qq", itemId = "", type = LEARNING_RULE_TYPE_GROUP)
        val specific: JsonObject = createLearningRule(platform = "qq", itemId = "123", type = LEARNING_RULE_TYPE_GROUP)
        val rules: List<JsonObject> = listOf(global, platformDefault, specific)

        val clearedPlatform: JsonObject = updateCustomLearningRule(rule = platformDefault, platform = "")
        assertEquals("平台默认范围不能清空平台", "qq", clearedPlatform.learningRuleText(LEARNING_RULE_PLATFORM))
        assertFalse(clearedPlatform.learningRuleIsGlobal())

        val allPlatformsChat: JsonObject = updateCustomLearningRule(rule = specific, platform = "")
        assertFalse("具体聊天允许所有平台", allPlatformsChat.learningRuleIsGlobal())
        assertEquals("", allPlatformsChat.learningRuleText(LEARNING_RULE_PLATFORM))
        assertEquals("123", allPlatformsChat.learningRuleText(LEARNING_RULE_ITEM_ID))

        val clearedBoth: JsonObject = updateCustomLearningRule(rule = specific, platform = "", itemId = "")
        assertEquals("清空平台与聊天流不能把自定义规则变成全局规则", specific, clearedBoth)
        assertEquals(1, rules.count { rule -> rule.learningRuleIsGlobal() })
    }

    @Test
    fun summaryReflectsGlobalDefaultsAndExtraRuleCount() {
        assertEquals(
            LearningRulesSummary(globalUse = true, globalLearn = true, extraCount = 0, customized = false),
            summarizeLearningRules(emptyList()),
        )
        assertEquals(
            LearningRulesSummary(globalUse = true, globalLearn = true, extraCount = 0, customized = false),
            summarizeLearningRules(listOf(createLearningRule(platform = "", itemId = "", type = LEARNING_RULE_TYPE_GROUP))),
        )
        assertEquals(
            LearningRulesSummary(globalUse = false, globalLearn = true, extraCount = 0, customized = true),
            summarizeLearningRules(
                listOf(createLearningRule(platform = "", itemId = "", type = LEARNING_RULE_TYPE_GROUP, use = false, learn = true)),
            ),
        )
        assertEquals(
            LearningRulesSummary(globalUse = true, globalLearn = false, extraCount = 2, customized = true),
            summarizeLearningRules(
                listOf(
                    createLearningRule(platform = "", itemId = "", type = LEARNING_RULE_TYPE_GROUP, use = true, learn = false),
                    createLearningRule(platform = "qq", itemId = "", type = LEARNING_RULE_TYPE_GROUP),
                    createLearningRule(platform = "telegram", itemId = "9", type = LEARNING_RULE_TYPE_PRIVATE),
                ),
            ),
        )
    }

    private fun rule(
        platform: String,
        itemId: String,
    ): JsonObject =
        buildJsonObject {
            put(LEARNING_RULE_PLATFORM, platform)
            put(LEARNING_RULE_ITEM_ID, itemId)
            put(LEARNING_RULE_TYPE, LEARNING_RULE_TYPE_GROUP)
            put(LEARNING_RULE_USE, true)
            put(LEARNING_RULE_LEARN, true)
        }
}

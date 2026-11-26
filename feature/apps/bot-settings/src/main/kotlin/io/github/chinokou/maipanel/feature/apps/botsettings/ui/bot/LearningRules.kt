package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val LEARNING_RULE_PLATFORM: String = "platform"
internal const val LEARNING_RULE_ITEM_ID: String = "item_id"
internal const val LEARNING_RULE_TYPE: String = "type"
internal const val LEARNING_RULE_USE: String = "use"
internal const val LEARNING_RULE_LEARN: String = "learn"
internal const val LEARNING_RULE_TYPE_GROUP: String = "group"
internal const val LEARNING_RULE_TYPE_PRIVATE: String = "private"

/** 读取学习规则数组；非对象条目与非法值被忽略。 */
internal fun learningRulesOf(element: JsonElement?): List<JsonObject> =
    (element as? JsonArray)
        .orEmpty()
        .mapNotNull { item -> item as? JsonObject }

/** 把规则列表写回数组。 */
internal fun learningRulesJson(rules: List<JsonObject>): JsonArray = JsonArray(rules)

/** 平台与聊天流都为空（或 `*`）时是全局规则。 */
internal fun JsonObject.learningRuleIsGlobal(): Boolean {
    val platform: String = learningRuleText(LEARNING_RULE_PLATFORM)
    val itemId: String = learningRuleText(LEARNING_RULE_ITEM_ID)
    return (platform.isBlank() || platform == "*") && (itemId.isBlank() || itemId == "*")
}

internal fun JsonObject.learningRuleText(key: String): String =
    (this[key] as? JsonPrimitive)
        ?.takeIf { value -> value.isString }
        ?.content
        .orEmpty()

internal fun JsonObject.learningRuleFlag(key: String): Boolean =
    (this[key] as? JsonPrimitive)
        ?.content
        ?.toBooleanStrictOrNull()
        ?: true

/** 覆盖发生变化的键，其余键（包括未知键）原样保留。 */
internal fun updateLearningRule(
    rule: JsonObject,
    platform: String? = null,
    itemId: String? = null,
    type: String? = null,
    use: Boolean? = null,
    learn: Boolean? = null,
): JsonObject {
    val updated: MutableMap<String, JsonElement> = rule.toMutableMap()
    platform?.let { value -> updated[LEARNING_RULE_PLATFORM] = JsonPrimitive(value) }
    itemId?.let { value -> updated[LEARNING_RULE_ITEM_ID] = JsonPrimitive(value) }
    type?.let { value -> updated[LEARNING_RULE_TYPE] = JsonPrimitive(value) }
    use?.let { value -> updated[LEARNING_RULE_USE] = JsonPrimitive(value) }
    learn?.let { value -> updated[LEARNING_RULE_LEARN] = JsonPrimitive(value) }
    return JsonObject(updated)
}

/**
 * 更新一条非全局规则，并阻止它变成全局规则。
 *
 * 清空平台与聊天流会让规则与全局规则同形，编辑器不允许出现第二条全局规则；这种更新原样返回，
 * 由界面保持原值。
 */
internal fun updateCustomLearningRule(
    rule: JsonObject,
    platform: String? = null,
    itemId: String? = null,
    type: String? = null,
    use: Boolean? = null,
    learn: Boolean? = null,
): JsonObject {
    val updated = updateLearningRule(rule = rule, platform = platform, itemId = itemId, type = type, use = use, learn = learn)
    return if (!rule.learningRuleIsGlobal() && updated.learningRuleIsGlobal()) rule else updated
}

/** 新增规则能否确认：平台必填，具体聊天还要求聊天流 ID 非空。 */
internal fun canConfirmLearningRule(
    platform: String,
    specific: Boolean,
    itemId: String,
): Boolean = platform.isNotBlank() && (!specific || itemId.isNotBlank())

internal fun createLearningRule(
    platform: String,
    itemId: String,
    type: String,
    use: Boolean = true,
    learn: Boolean = true,
): JsonObject =
    JsonObject(
        mapOf(
            LEARNING_RULE_PLATFORM to JsonPrimitive(platform),
            LEARNING_RULE_ITEM_ID to JsonPrimitive(itemId),
            LEARNING_RULE_TYPE to JsonPrimitive(type),
            LEARNING_RULE_USE to JsonPrimitive(use),
            LEARNING_RULE_LEARN to JsonPrimitive(learn),
        ),
    )

/** 写入指定位置的规则；索引失效时原样返回。 */
internal fun replaceLearningRule(
    rules: List<JsonObject>,
    index: Int,
    updated: JsonObject,
): List<JsonObject> {
    if (index !in rules.indices) {
        return rules
    }
    return rules.toMutableList().also { list -> list[index] = updated }
}

internal fun removeLearningRule(
    rules: List<JsonObject>,
    index: Int,
): List<JsonObject> {
    if (index !in rules.indices) {
        return rules
    }
    return rules.toMutableList().also { list -> list.removeAt(index) }
}

/** 更新全局规则的使用或学习开关；没有全局规则时创建一条。 */
internal fun withGlobalLearningFlag(
    rules: List<JsonObject>,
    key: String,
    checked: Boolean,
): List<JsonObject> {
    val index: Int = rules.indexOfFirst { rule -> rule.learningRuleIsGlobal() }
    if (index >= 0) {
        val updated =
            when (key) {
                LEARNING_RULE_USE -> updateLearningRule(rules[index], use = checked)
                LEARNING_RULE_LEARN -> updateLearningRule(rules[index], learn = checked)
                else -> rules[index]
            }
        return replaceLearningRule(rules = rules, index = index, updated = updated)
    }
    val global: JsonObject =
        createLearningRule(
            platform = "",
            itemId = "",
            type = LEARNING_RULE_TYPE_GROUP,
            use = key != LEARNING_RULE_USE || checked,
            learn = key != LEARNING_RULE_LEARN || checked,
        )
    return listOf(global) + rules
}

/** 下拉选项：上下文平台列表加当前值，去空去重并保持顺序；允许「所有平台」时把空值放在最前。 */
internal fun learningPlatformChoices(
    options: List<String>,
    current: String,
    allowAllPlatforms: Boolean = false,
): List<String> {
    val values =
        (options + current)
            .map { value -> value.trim() }
            .filter { value -> value.isNotEmpty() }
            .distinct()
    return if (allowAllPlatforms) listOf("") + values else values
}

/** 学习规则的折叠摘要：全局默认开关状态、额外规则条数与是否有自定义规则或开关改动。 */
internal data class LearningRulesSummary(
    val globalUse: Boolean,
    val globalLearn: Boolean,
    val extraCount: Int,
    val customized: Boolean,
)

/** 计算学习规则的折叠摘要，无全局条目时按默认开启处理。 */
internal fun summarizeLearningRules(rules: List<JsonObject>): LearningRulesSummary {
    val globalRule: JsonObject? = rules.firstOrNull { rule -> rule.learningRuleIsGlobal() }
    val globalUse: Boolean = globalRule?.learningRuleFlag(LEARNING_RULE_USE) ?: true
    val globalLearn: Boolean = globalRule?.learningRuleFlag(LEARNING_RULE_LEARN) ?: true
    val extraCount: Int = rules.count { rule -> !rule.learningRuleIsGlobal() }
    return LearningRulesSummary(
        globalUse = globalUse,
        globalLearn = globalLearn,
        extraCount = extraCount,
        customized = extraCount > 0 || !globalUse || !globalLearn,
    )
}

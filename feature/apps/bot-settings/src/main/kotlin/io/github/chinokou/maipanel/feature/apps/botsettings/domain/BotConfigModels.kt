package io.github.chinokou.maipanel.feature.apps.botsettings.domain

import io.github.chinokou.maipanel.core.contract.chat.ChatStreamDto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 共享组的三种归属（docs/ARCHITECTURE.md §7.1 的配置行）。 */
public enum class SharedGroupKind(
    /** 所属顶层分区。 */
    public val section: String,
    /** 分区内的分组字段名。 */
    public val field: String,
) {
    /** 表达方式共享组（`expression.expression_groups`）。 */
    Expression(section = "expression", field = "expression_groups"),

    /** 黑话共享组（`jargon.jargon_groups`）。 */
    Jargon(section = "jargon", field = "jargon_groups"),

    /** 记忆共享组（`a_memorix.shared_memory_groups`）。 */
    Memory(section = "a_memorix", field = "shared_memory_groups"),
}

/** 共享组的一个目标聊天。 */
public data class SharedGroupTarget(
    public val platform: String,
    public val itemId: String,
    public val ruleType: String = RULE_TYPE_GROUP,
) {
    /** 与聊天流匹配的键。 */
    public val key: String
        get() = "${platform.lowercase()}:$itemId:$ruleType"
}

/** 一个共享组；[index] 是它在配置数组中的下标。 */
public data class SharedGroup(
    public val index: Int,
    public val targets: List<SharedGroupTarget> = emptyList(),
)

/** 聊天流列表里可供选择的目标。 */
public data class ChatTargetOption(
    public val sessionId: String,
    public val displayName: String,
    public val platform: String,
    public val targetId: String,
    public val ruleType: String,
    public val accountId: String? = null,
) {
    /** 与共享组目标匹配的键。 */
    public val key: String
        get() = "${platform.lowercase()}:$targetId:$ruleType"

    /** 综合显示名：显示名与账号不同时附上账号。 */
    public val label: String
        get() = if (accountId.isNullOrBlank() || accountId in displayName) displayName else "$displayName（$accountId）"
}

/** 从聊天流列表生成可选择的聊天目标；缺少标识的聊天流被忽略。 */
public fun chatTargetOptions(sessions: List<ChatStreamDto>): List<ChatTargetOption> =
    sessions.mapNotNull { session ->
        val targetId: String =
            session.targetId.takeIf { text -> text.isNotBlank() }
                ?: session.groupId?.takeIf { text -> text.isNotBlank() }
                ?: session.userId?.takeIf { text -> text.isNotBlank() }
                ?: return@mapNotNull null
        if (session.platform.isBlank()) {
            return@mapNotNull null
        }
        ChatTargetOption(
            sessionId = session.sessionId,
            displayName = session.displayName.ifBlank { "$targetId（${session.platform}）" },
            platform = session.platform,
            targetId = targetId,
            ruleType = if (session.chatType == RULE_TYPE_PRIVATE) RULE_TYPE_PRIVATE else RULE_TYPE_GROUP,
            accountId = session.accountId,
        )
    }

/** 读出分区中的共享组；无法识别的组与目标被忽略。 */
public fun sharedGroupsOf(
    section: JsonObject,
    kind: SharedGroupKind,
): List<SharedGroup> {
    val array: JsonArray = section[kind.field] as? JsonArray ?: return emptyList()
    return array.mapIndexedNotNull { index, element ->
        val group: JsonObject = element as? JsonObject ?: return@mapIndexedNotNull null
        val rawTargets: JsonElement? =
            group[TARGETS_KEY]
                ?: group[SharedGroupKind.Expression.field]
                ?: group[SharedGroupKind.Jargon.field]
        val targets: List<SharedGroupTarget> =
            (rawTargets as? JsonArray).orEmpty().mapNotNull { target -> parseTarget(target) }
        SharedGroup(index = index, targets = targets)
    }
}

/** 把共享组编码回配置数组；每个组只写 `targets`。 */
public fun encodeSharedGroups(groups: List<SharedGroup>): JsonArray =
    buildJsonArray {
        groups.forEach { group ->
            add(
                buildJsonObject {
                    put(
                        TARGETS_KEY,
                        buildJsonArray {
                            group.targets.forEach { target ->
                                add(
                                    buildJsonObject {
                                        put("platform", target.platform)
                                        put("item_id", target.itemId)
                                        put("rule_type", target.ruleType)
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
    }

/** 用新的共享组替换分区对象中的分组字段；其余键保持不变。 */
public fun JsonObject.withSharedGroups(
    kind: SharedGroupKind,
    groups: List<SharedGroup>,
): JsonObject = JsonObject(this + (kind.field to encodeSharedGroups(groups)))

/** 聊天流是否已被任一共享组引用。 */
public fun List<SharedGroup>.containsTarget(target: ChatTargetOption): Boolean =
    any { group ->
        group.targets.any { item ->
            item.key ==
                target.key
        }
    }

private fun parseTarget(element: JsonElement): SharedGroupTarget? {
    val target: JsonObject = element as? JsonObject ?: return null
    val platform: String = target.stringOrEmpty("platform")
    val itemId: String = target.stringOrEmpty("item_id")
    if (platform.isEmpty() || itemId.isEmpty()) {
        return null
    }
    val ruleType: String =
        when (target.stringOrEmpty("rule_type").ifEmpty { target.stringOrEmpty("type") }) {
            RULE_TYPE_PRIVATE -> RULE_TYPE_PRIVATE
            else -> RULE_TYPE_GROUP
        }
    return SharedGroupTarget(platform = platform, itemId = itemId, ruleType = ruleType)
}

private fun JsonObject.stringOrEmpty(key: String): String =
    (this[key] as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content.orEmpty()

/** 共享组目标匹配的私聊规则名。 */
public const val RULE_TYPE_PRIVATE: String = "private"

/** 共享组目标匹配的群聊规则名。 */
public const val RULE_TYPE_GROUP: String = "group"

private const val TARGETS_KEY: String = "targets"

/** 从配置树读取某个顶层分区的原始对象。 */
public fun JsonObject.sectionObjectOrEmpty(name: String): JsonObject = this[name] as? JsonObject ?: JsonObject(emptyMap())

package io.github.chinokou.maipanel.feature.apps.chat.domain

/** 单条聊天流的完整配置领域模型（对应 `ChatSessionDetailDto`）。 */
public data class ChatStreamDetail(
    public val sessionId: String,
    public val displayName: String,
    public val isGroupChat: Boolean,
    public val platform: String,
    public val targetId: String,
    public val groupId: String?,
    public val userId: String?,
    public val expression: ChatLearningSetting,
    public val jargon: ChatLearningSetting,
    public val talkFrequency: ChatTalkFrequencySetting,
    public val privateReply: ChatPrivateReplySetting?,
    public val prompts: ChatPromptsSetting,
    public val adapters: List<ChatStreamAdapterEntry>,
)

/** 表达或黑话学习开关状态。 */
public data class ChatLearningSetting(
    public val use: Boolean,
    public val learn: Boolean,
    public val matchedRuleTarget: String,
    public val isDefaultRule: Boolean,
)

/** 群聊动态发言频率总览与规则列表。 */
public data class ChatTalkFrequencySetting(
    public val enabled: Boolean,
    public val baseValue: Double,
    public val baseValueLabel: String,
    public val effectiveValue: Double,
    public val effectiveValueLabel: String,
    public val currentTime: String,
    public val matchedRules: List<ChatTalkFrequencyRule>,
)

/** 一条发言频率规则。 */
public data class ChatTalkFrequencyRule(
    public val platform: String,
    public val itemId: String,
    public val timeRange: String,
    public val value: Double,
    public val valueLabel: String,
    public val targetPriority: Int,
    public val timeActive: Boolean,
    public val isEffective: Boolean,
    public val isExactTarget: Boolean,
)

/** 私聊自动回复暂停配置。 */
public data class ChatPrivateReplySetting(
    public val paused: Boolean,
    public val globalPaused: Boolean,
    public val hasOverride: Boolean,
)

/** 聊天流的基础提示词与专属提示词。 */
public data class ChatPromptsSetting(
    public val basePromptTitle: String,
    public val basePrompt: String,
    public val chatPrompts: List<ChatExclusivePrompt>,
)

/** 一条聊天流专属 Prompt（保留服务端全局 `index` 用于安全删改）。 */
public data class ChatExclusivePrompt(
    public val globalIndex: Int,
    public val prompt: String,
)

/** 同平台运行中适配器及单流放行策略。 */
public data class ChatStreamAdapterEntry(
    public val adapterId: String,
    public val pluginId: String,
    public val gatewayName: String,
    public val platform: String,
    public val routed: Boolean,
    public val allowed: Boolean,
    public val configured: Boolean,
    public val listType: String,
    public val source: String,
    public val reason: String,
    /** 当前单流覆盖选择：`allow`、`block` 或 `inherit`。 */
    public val overrideAction: ChatAdapterOverrideAction,
)

/** 单流适配器放行覆盖动作。 */
public enum class ChatAdapterOverrideAction {
    Allow,
    Block,
    Inherit,
}

/** 适配器全局默认动作。 */
public data class ChatAdapterGlobalDefaults(
    public val groupAction: ChatAdapterOverrideAction,
    public val privateAction: ChatAdapterOverrideAction,
)

/** 物理删除聊天流后的分项清理摘要。 */
public data class ChatStreamDeleteSummary(
    public val sessionId: String,
    public val deletedTotal: Int,
    public val jargonDeleted: Int,
    public val jargonUnlinked: Int,
    public val items: List<ChatStreamDeleteItemSummary>,
)

public data class ChatStreamDeleteItemSummary(
    public val label: String,
    public val count: Int,
    public val unlinked: Int?,
)

/** 24 小时时间轴时段解析与合法性校验工具（供发言频率时间轴视图使用）。 */
public object TalkFrequencyTimeUtils {
    private val RANGE_REGEX: Regex = Regex("^(\\d{2}):(\\d{2})-(\\d{2}):(\\d{2})$")

    public data class ParsedRange(
        public val startMinute: Int,
        public val endMinute: Int,
        public val isAllDay: Boolean,
    )

    public fun parseRange(raw: String): ParsedRange? {
        val trimmed: String = raw.trim()
        if (trimmed.isEmpty() || trimmed == "*") {
            return ParsedRange(startMinute = 0, endMinute = 24 * 60, isAllDay = true)
        }
        val match: MatchResult = RANGE_REGEX.matchEntire(trimmed) ?: return null
        val sh: Int = match.groupValues[1].toIntOrNull() ?: return null
        val sm: Int = match.groupValues[2].toIntOrNull() ?: return null
        val eh: Int = match.groupValues[3].toIntOrNull() ?: return null
        val em: Int = match.groupValues[4].toIntOrNull() ?: return null
        if (sh !in 0..23 || sm !in 0..59) return null
        if (eh !in 0..24 || em !in 0..59 || (eh == 24 && em > 0)) return null
        return ParsedRange(
            startMinute = sh * 60 + sm,
            endMinute = eh * 60 + em,
            isAllDay = false,
        )
    }

    public fun isValidTimeRange(raw: String): Boolean = parseRange(raw) != null

    public fun formatMinute(minute: Int): String {
        val clamped: Int = minute.coerceIn(0, 24 * 60)
        val h: Int = clamped / 60
        val m: Int = clamped % 60
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }
}

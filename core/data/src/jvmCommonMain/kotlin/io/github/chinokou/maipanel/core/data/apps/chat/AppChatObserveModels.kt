package io.github.chinokou.maipanel.core.data.apps.chat

/** 聊天流实时观察存储域 `app_chat_observe` 的事件分类徽章常量。 */
public object AppChatObserveEventBadges {
    public const val MESSAGE: String = "MESSAGE"
    public const val PLANNER: String = "PLANNER"
    public const val FLOW: String = "FLOW"
    public const val SUBAGENT: String = "SUBAGENT"
    public const val RETRY: String = "RETRY"
    public const val ERROR: String = "ERROR"

    public val all: List<String> = listOf(MESSAGE, PLANNER, FLOW, SUBAGENT, RETRY, ERROR)
}

/** 一条持久化在 `app_chat_observe_events` 中的聊天流实时观察事件。 */
public data class AppChatObserveEventEntry(
    public val sessionId: String,
    public val sessionName: String = "",
    public val serverEventId: Long = 0L,
    public val eventType: String,
    public val runId: String = "",
    public val cycleId: Int? = null,
    public val badge: String,
    public val summary: String = "",
    public val payloadJson: String = "{}",
    public val eventTimeEpochMillis: Long,
    public val recordedAtEpochMillis: Long = eventTimeEpochMillis,
    public val dedupKey: String = "",
) {
    /**
     * 构造稳定去重键：
     * - Planner 进度与完成事件按 `(sessionId, runId, cycleId)` 归并原地更新；
     * - 其他事件按 `serverEventId` 或事件类型与时间戳去重。
     */
    public fun effectiveDedupKey(): String {
        if (dedupKey.isNotBlank()) return dedupKey
        if ((eventType == "planner.progress" || eventType == "planner.finalized") &&
            runId.isNotBlank() &&
            cycleId != null
        ) {
            return "planner:$sessionId|$runId|$cycleId"
        }
        if (serverEventId > 0L) {
            return "ev:$sessionId|$eventType|$serverEventId"
        }
        return "sig:$sessionId|$eventType|$eventTimeEpochMillis|${summary.hashCode()}"
    }

    /** 是否属于可原地覆盖更新的 Planner 轮次记录。 */
    public fun isUpsertablePlannerRecord(): Boolean =
        (eventType == "planner.progress" || eventType == "planner.finalized") &&
            runId.isNotBlank() &&
            cycleId != null
}

/** 带数据库自增序号的聊天流实时观察事件记录。 */
public data class StoredAppChatObserveEvent(
    public val seq: Long,
    public val entry: AppChatObserveEventEntry,
)

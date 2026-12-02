package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.realtime.ChatBotMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatErrorEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatHistoryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatNicknameUpdatedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionInfoEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSystemEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatTypingEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatUserMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatVirtualIdentitySetEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEntryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsEventDto
import io.github.chinokou.maipanel.core.contract.realtime.LogsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorFlowStepEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorLlmErrorEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorLlmRetryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageIngestedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageSentEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorMessageUpdatedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerRequestEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResetDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResponseEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerSnapshotDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorReplierRequestEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorReplierResponseEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionStartEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageRemovedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageStatusEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentFinishedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentHistoryDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentRoundEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentStartedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentToolResultEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorTimingGateResultEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorToolExecutionEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressUpdateEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginRuntimeChangedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * 五个实时域的域解码注册（docs/ARCHITECTURE.md §6.5 第 5、6、8 条）。
 *
 * 每个方法返回一个 [RealtimeDomain]，交给 [RealtimeChannel.subscribe] 使用。事件名与 contract 类型的
 * 对应关系是协议的一部分：不认识的 event 返回 null，由通道发出 `Undecodable` 并继续订阅；
 * `data` 不是合法 JSON 时抛出 [SerializationException]，通道同样按 `Undecodable` 处理。
 *
 * 推送型域 `chat` 不发送订阅请求；订阅型域用 [RealtimeDomainNames.subscriptionDomains] 的四个域。
 */
public object ContractRealtimeDomains {
    /** `maisaka_monitor` 连接级增量解码基准缓存上限，与服务端 `PlannerDeltaEncoder.MAX_PLANNER_BASES` 一致。 */
    public const val MAX_PLANNER_BASES: Int = 128

    /** `chat` 域：会话身份、历史、收发消息与输入状态等推送事件。 */
    public fun chat(): RealtimeDomain<ChatEventDto> =
        realtimeDomain(RealtimeDomainNames.CHAT) { event, data ->
            when (event) {
                "session_info" -> decodeData<ChatSessionInfoEventDto>(data)
                "history" -> decodeData<ChatHistoryEventDto>(data)
                "system" -> decodeData<ChatSystemEventDto>(data)
                "user_message" -> decodeData<ChatUserMessageEventDto>(data)
                "bot_message" -> decodeData<ChatBotMessageEventDto>(data)
                "typing" -> decodeData<ChatTypingEventDto>(data)
                "error" -> decodeData<ChatErrorEventDto>(data)
                "nickname_updated" -> decodeData<ChatNicknameUpdatedEventDto>(data)
                "virtual_identity_set" -> decodeData<ChatVirtualIdentitySetEventDto>(data)
                else -> null
            }
        }

    /** `logs` 域：订阅后的快照与实时日志条目。 */
    public fun logs(): RealtimeDomain<LogsEventDto> =
        realtimeDomain(RealtimeDomainNames.LOGS) { event, data ->
            when (event) {
                "snapshot" -> decodeData<LogsSnapshotEventDto>(data)
                "entry" -> decodeData<LogsEntryEventDto>(data)
                else -> null
            }
        }

    /** `plugin_progress` 域：插件安装与更新进度。 */
    public fun pluginProgress(): RealtimeDomain<PluginProgressEventDto> =
        realtimeDomain(RealtimeDomainNames.PLUGIN_PROGRESS) { event, data ->
            when (event) {
                "snapshot" -> decodeData<PluginProgressSnapshotEventDto>(data)
                "update" -> decodeData<PluginProgressUpdateEventDto>(data)
                else -> null
            }
        }

    /** `plugin_runtime` 域：插件装载状态变更信号，`data` 恒为 `{}`。 */
    public fun pluginRuntime(): RealtimeDomain<PluginRuntimeChangedEventDto> =
        realtimeDomain(RealtimeDomainNames.PLUGIN_RUNTIME) { event, data ->
            when (event) {
                "changed" -> decodeData<PluginRuntimeChangedEventDto>(data)
                else -> null
            }
        }

    /**
     * `maisaka_monitor` 域：每次调用返回新的解码器，增量状态按订阅累积。
     *
     * 重连后服务端先下发 `planner.reset` 重置基准，随后回放或增量继续；订阅方只收到完整状态。
     */
    public fun monitor(): RealtimeDomain<MonitorEventDto> = realtimeDomain(RealtimeDomainNames.MAISAKA_MONITOR, MonitorEventDecoder())
}

/** `planner.*` 增量解码缓存主键：按 `(session_id, run_id, cycle_id)` 隔离活跃轮次。 */
private data class PlannerBaseKey(
    val sessionId: String,
    val runId: String,
    val cycleId: Int,
)

/**
 * `maisaka_monitor` 的域解码器：复刻服务端 `PlannerDeltaEncoder` 协议，按 `(session_id, run_id, cycle_id)`
 * 缓存未结束轮次并还原 `planner.delta` 为完整 [MonitorPlannerSnapshotDto]（docs/ARCHITECTURE.md §6.5 第 6 条）。
 */
private class MonitorEventDecoder : RealtimeEventDecoder<MonitorEventDto> {
    private val bases: LinkedHashMap<PlannerBaseKey, JsonObject> = LinkedHashMap()

    override fun decode(
        event: String,
        data: String,
    ): MonitorEventDto? =
        when (event) {
            "planner.reset" -> {
                bases.clear()
                MonitorPlannerResetDto
            }

            "planner.progress", "planner.finalized" -> {
                decodePlannerSnapshot(event = event, data = data)
            }

            "planner.delta" -> {
                decodePlannerDelta(data = data)
            }

            "sessions.snapshot" -> {
                decodeData<MonitorSessionsSnapshotEventDto>(data)
            }

            "stage.snapshot" -> {
                decodeData<MonitorStageSnapshotEventDto>(data)
            }

            "subagent.history" -> {
                parseObject(data)?.let { payload -> MonitorSubagentHistoryDto(payload = payload) }
            }

            "session.start" -> {
                decodeData<MonitorSessionStartEventDto>(data)
            }

            "stage.status" -> {
                decodeData<MonitorStageStatusEventDto>(data)
            }

            "stage.removed" -> {
                decodeData<MonitorStageRemovedEventDto>(data)
            }

            "flow.step" -> {
                decodeData<MonitorFlowStepEventDto>(data)
            }

            "llm.retry" -> {
                decodeData<MonitorLlmRetryEventDto>(data)
            }

            "llm.error" -> {
                decodeData<MonitorLlmErrorEventDto>(data)
            }

            "message.ingested" -> {
                decodeData<MonitorMessageIngestedEventDto>(data)
            }

            "message.sent" -> {
                decodeData<MonitorMessageSentEventDto>(data)
            }

            "message.updated" -> {
                decodeData<MonitorMessageUpdatedEventDto>(data)
            }

            "timing_gate.result" -> {
                decodeData<MonitorTimingGateResultEventDto>(data)
            }

            "planner.request" -> {
                decodeData<MonitorPlannerRequestEventDto>(data)
            }

            "planner.response" -> {
                decodeData<MonitorPlannerResponseEventDto>(data)
            }

            "tool.execution" -> {
                decodeData<MonitorToolExecutionEventDto>(data)
            }

            "replier.request" -> {
                decodeData<MonitorReplierRequestEventDto>(data)
            }

            "replier.response" -> {
                decodeData<MonitorReplierResponseEventDto>(data)
            }

            "subagent.started" -> {
                decodeData<MonitorSubagentStartedEventDto>(data)
            }

            "subagent.round" -> {
                decodeData<MonitorSubagentRoundEventDto>(data)
            }

            "subagent.tool_result" -> {
                decodeData<MonitorSubagentToolResultEventDto>(data)
            }

            "subagent.finished" -> {
                decodeData<MonitorSubagentFinishedEventDto>(data)
            }

            else -> {
                null
            }
        }

    private fun decodePlannerSnapshot(
        event: String,
        data: String,
    ): MonitorPlannerSnapshotDto? {
        val snapshot: JsonObject = parseObject(data) ?: return null
        val sessionId: String = snapshot.stringField("session_id").orEmpty()
        val runId: String = snapshot.stringField("run_id").orEmpty()
        val cycleId: Int = snapshot.intField("cycle_id") ?: 0
        val eventId: Long = snapshot.longField("event_id") ?: 0L
        if (runId.isEmpty() || eventId <= 0L) {
            throw RealtimeDecoderCorruptedException("Planner 快照缺少有效的 run_id 或 event_id")
        }
        val key = PlannerBaseKey(sessionId = sessionId, runId = runId, cycleId = cycleId)
        val finalized: Boolean = event == EVENT_PLANNER_FINALIZED
        updateBase(key = key, snapshot = snapshot, finalized = finalized)
        return MonitorPlannerSnapshotDto(state = snapshot, finalized = finalized, eventId = eventId)
    }

    private fun decodePlannerDelta(data: String): MonitorPlannerSnapshotDto? {
        val delta: JsonObject = parseObject(data) ?: return null
        val sessionId: String = delta.stringField("session_id").orEmpty()
        val runId: String = delta.stringField("run_id").orEmpty()
        val cycleId: Int = delta.intField("cycle_id") ?: 0
        val baseEventId: Long =
            delta.longField("base_event_id")
                ?: throw RealtimeDecoderCorruptedException("Planner 增量缺少 base_event_id")
        val eventType: String = delta.stringField("event_type").orEmpty()
        if (eventType != EVENT_PLANNER_PROGRESS && eventType != EVENT_PLANNER_FINALIZED) {
            throw RealtimeDecoderCorruptedException("Planner 增量事件类型非法：$eventType")
        }
        val changes: JsonObject =
            delta["changes"] as? JsonObject
                ?: throw RealtimeDecoderCorruptedException("Planner 增量缺少 changes 对象")
        val nextEventId: Long = changes.longField("event_id") ?: 0L
        if (nextEventId <= 0L) {
            throw RealtimeDecoderCorruptedException("Planner 增量缺少有效 event_id")
        }

        val key = PlannerBaseKey(sessionId = sessionId, runId = runId, cycleId = cycleId)
        val previous: JsonObject =
            bases[key]
                ?: throw RealtimeDecoderCorruptedException("Planner 增量基准不存在")
        val previousEventId: Long = previous.longField("event_id") ?: 0L
        if (previousEventId != baseEventId) {
            throw RealtimeDecoderCorruptedException("Planner 增量基准版本不匹配")
        }

        val merged: MutableMap<String, JsonElement> = previous.toMutableMap()
        changes.forEach { (field, value) ->
            merged[field] = value
        }

        val removedElement: JsonElement? = delta["removed_fields"]
        if (removedElement != null && removedElement !is JsonNull) {
            val removedFields: JsonArray =
                removedElement as? JsonArray
                    ?: throw RealtimeDecoderCorruptedException("Planner 增量 removed_fields 不是数组")
            removedFields.forEach { fieldElement ->
                val fieldName: String =
                    (fieldElement as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.content
                        ?: throw RealtimeDecoderCorruptedException("Planner 增量 removed_fields 包含非字符串项")
                merged.remove(fieldName)
            }
        }

        val toolsFromElement: JsonElement? = delta["tools_from"]
        if (toolsFromElement != null && toolsFromElement !is JsonNull) {
            val toolsFrom: Int =
                (toolsFromElement as? JsonPrimitive)?.takeIf { primitive -> !primitive.isString }?.intOrNull
                    ?: throw RealtimeDecoderCorruptedException("Planner 工具增量位置无效")
            val previousTools: JsonArray = previous["tools"] as? JsonArray ?: JsonArray(emptyList())
            val deltaTools: JsonArray =
                delta["tools"] as? JsonArray
                    ?: throw RealtimeDecoderCorruptedException("Planner 工具增量缺少 tools 数组")
            if (toolsFrom < 0 || toolsFrom > previousTools.size) {
                throw RealtimeDecoderCorruptedException("Planner 工具增量位置越界")
            }
            merged["tools"] = JsonArray(previousTools.subList(0, toolsFrom) + deltaTools)
        }

        val restored = JsonObject(merged)
        val finalized: Boolean = eventType == EVENT_PLANNER_FINALIZED
        updateBase(key = key, snapshot = restored, finalized = finalized)
        return MonitorPlannerSnapshotDto(state = restored, finalized = finalized, eventId = nextEventId)
    }

    private fun updateBase(
        key: PlannerBaseKey,
        snapshot: JsonObject,
        finalized: Boolean,
    ) {
        if (finalized) {
            bases.remove(key)
            return
        }
        bases[key] = snapshot
        if (bases.size > ContractRealtimeDomains.MAX_PLANNER_BASES) {
            val iterator: MutableIterator<Map.Entry<PlannerBaseKey, JsonObject>> = bases.entries.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }

    private companion object {
        private const val EVENT_PLANNER_PROGRESS: String = "planner.progress"
        private const val EVENT_PLANNER_FINALIZED: String = "planner.finalized"
    }
}

private fun JsonObject.stringField(name: String): String? =
    (this[name] as? JsonPrimitive)?.takeIf { primitive -> primitive.isString }?.contentOrNull

private fun JsonObject.intField(name: String): Int? = (this[name] as? JsonPrimitive)?.takeIf { primitive -> !primitive.isString }?.intOrNull

private fun JsonObject.longField(name: String): Long? =
    (this[name] as? JsonPrimitive)?.takeIf { primitive -> !primitive.isString }?.longOrNull

/** 把事件载荷解析成 JSON 对象；不是 JSON 对象时返回 null，由通道按 `Undecodable` 处理。 */
private fun parseObject(data: String): JsonObject? =
    try {
        ContractJson.parseToJsonElement(data) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

private inline fun <reified T : Any> decodeData(data: String): T = ContractJson.decodeFromString(data)

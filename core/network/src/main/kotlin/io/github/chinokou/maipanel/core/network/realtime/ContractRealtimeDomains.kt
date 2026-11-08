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
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResetDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerSnapshotDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentHistoryDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressUpdateEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginRuntimeChangedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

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

/** `maisaka_monitor` 的域解码器：把 `planner.*` 增量叠加成完整状态（docs/ARCHITECTURE.md §6.5 第 6 条）。 */
private class MonitorEventDecoder : RealtimeEventDecoder<MonitorEventDto> {
    private var plannerState: JsonObject = JsonObject(emptyMap())

    override fun decode(
        event: String,
        data: String,
    ): MonitorEventDto? =
        when (event) {
            "planner.reset" -> {
                plannerState = JsonObject(emptyMap())
                MonitorPlannerResetDto
            }

            "planner.progress", "planner.finalized", "planner.delta" -> {
                val patch: JsonObject = parseObject(data) ?: return null
                plannerState = mergeJsonObjects(base = plannerState, patch = patch)
                MonitorPlannerSnapshotDto(state = plannerState, finalized = event == "planner.finalized")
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

            else -> {
                null
            }
        }
}

/**
 * 把增量对象叠加到已有状态上（RFC 7386 的 JSON 合并语义）。
 *
 * 对象逐键递归，数组与标量整体替换，`null` 删除同名键；`planner.reset` 之后从空对象重新开始。
 * 服务端以 `planner.reset` 为基准连续增量，客户端必须逐帧叠加，不能跳帧。
 */
private fun mergeJsonObjects(
    base: JsonObject,
    patch: JsonObject,
): JsonObject {
    val merged: MutableMap<String, JsonElement> = base.toMutableMap()
    patch.forEach { (key, value) ->
        if (value is JsonNull) {
            merged.remove(key)
        } else {
            val current: JsonElement = merged[key] ?: JsonNull
            merged[key] =
                if (current is JsonObject && value is JsonObject) {
                    mergeJsonObjects(base = current, patch = value)
                } else {
                    value
                }
        }
    }
    return JsonObject(merged)
}

/** 把事件载荷解析成 JSON 对象；不是 JSON 对象时返回 null，由通道按 `Undecodable` 处理。 */
private fun parseObject(data: String): JsonObject? =
    try {
        ContractJson.parseToJsonElement(data) as? JsonObject
    } catch (_: SerializationException) {
        null
    }

private inline fun <reified T : Any> decodeData(data: String): T = ContractJson.decodeFromString(data)

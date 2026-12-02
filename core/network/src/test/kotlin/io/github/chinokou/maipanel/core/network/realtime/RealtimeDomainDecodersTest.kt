package io.github.chinokou.maipanel.core.network.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.realtime.ChatBotMessageEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatHistoryEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatSessionInfoEventDto
import io.github.chinokou.maipanel.core.contract.realtime.ChatTypingEventDto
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
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResetDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerSnapshotDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionStartEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageRemovedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageStatusEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentFinishedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentRoundEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentStartedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSubagentToolResultEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressUpdateEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginRuntimeChangedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import io.github.chinokou.maipanel.core.contract.realtime.isKnownRealtimeDomain
import io.github.chinokou.maipanel.core.contract.realtime.parsedPayload
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 五个实时域的域解码注册（docs/ARCHITECTURE.md §6.5 第 5、6、8 条）。 */
class RealtimeDomainDecodersTest {
    @Test
    fun chatDomainDecodesPushEvents() {
        val domain: RealtimeDomain<ChatEventDto> = ContractRealtimeDomains.chat()
        assertEquals("chat", domain.name)

        val info = assertIs<ChatSessionInfoEventDto>(domain.decode("session_info", Fixtures.read("realtime", "chat-session-info")))
        assertEquals("owner", info.userId)
        assertIs<ChatHistoryEventDto>(domain.decode("history", Fixtures.read("realtime", "chat-history")))
        assertIs<ChatTypingEventDto>(domain.decode("typing", Fixtures.read("realtime", "chat-typing")))
        assertIs<ChatBotMessageEventDto>(domain.decode("bot_message", Fixtures.read("realtime", "chat-bot-message")))
    }

    @Test
    fun logsDomainDecodesSnapshotAndEntry() {
        val domain: RealtimeDomain<LogsEventDto> = ContractRealtimeDomains.logs()
        assertEquals("logs", domain.name)

        val snapshot: LogsSnapshotEventDto = assertIs(domain.decode("snapshot", Fixtures.read("realtime", "logs-snapshot")))
        assertEquals(2, snapshot.entries.size)
        val entry: LogsEntryEventDto = assertIs(domain.decode("entry", Fixtures.read("realtime", "logs-entry")))
        assertEquals("实时条目", entry.entry.message)
    }

    @Test
    fun pluginDomainsDecodeSnapshotsAndSignals() {
        val progressDomain: RealtimeDomain<PluginProgressEventDto> = ContractRealtimeDomains.pluginProgress()
        assertIs<PluginProgressSnapshotEventDto>(
            progressDomain.decode("snapshot", Fixtures.read("realtime", "plugin-progress-snapshot")),
        )
        val update: PluginProgressUpdateEventDto =
            assertIs(progressDomain.decode("update", Fixtures.read("realtime", "plugin-progress-update")))
        assertEquals("example-plugin", update.progress.pluginId)

        val runtimeDomain: RealtimeDomain<PluginRuntimeChangedEventDto> = ContractRealtimeDomains.pluginRuntime()
        assertIs<PluginRuntimeChangedEventDto>(
            runtimeDomain.decode("changed", Fixtures.read("realtime", "plugin-runtime-changed")),
        )
    }

    @Test
    fun unknownEventsDecodeToNull() {
        assertNull(ContractRealtimeDomains.chat().decode("future_event", "{}"))
        assertNull(ContractRealtimeDomains.logs().decode("future_event", "{}"))
        assertNull(ContractRealtimeDomains.pluginProgress().decode("future_event", "{}"))
        assertNull(ContractRealtimeDomains.pluginRuntime().decode("future_event", "{}"))
        assertNull(ContractRealtimeDomains.monitor().decode("future_event", "{}"))
    }

    @Test
    fun brokenJsonThrowsSerializationException() {
        assertFailsWith<SerializationException> {
            ContractRealtimeDomains.logs().decode("snapshot", "not-json")
        }
        assertFailsWith<SerializationException> {
            ContractRealtimeDomains.chat().decode("bot_message", """{"content":3}""")
        }
    }

    @Test
    fun unknownDomainHasNoRegisteredDecoder() {
        assertTrue(isKnownRealtimeDomain(RealtimeDomainNames.MAISAKA_MONITOR))
        assertFalse(isKnownRealtimeDomain("future_domain"), "未知域没有域解码器，调用方按 Undecodable 处理")
    }

    @Test
    fun monitorDecodesSessionStageAndLifecycleEvents() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        assertEquals("maisaka_monitor", domain.name)

        val sessions: MonitorSessionsSnapshotEventDto =
            assertIs(domain.decode("sessions.snapshot", Fixtures.read("realtime", "monitor-sessions-snapshot")))
        assertEquals(1, sessions.sessions.size)
        val stage: MonitorStageSnapshotEventDto =
            assertIs(domain.decode("stage.snapshot", Fixtures.read("realtime", "monitor-stage-snapshot")))
        assertEquals(1, stage.entries.size)

        val start: MonitorSessionStartEventDto =
            assertIs(
                domain.decode(
                    "session.start",
                    """{"event_id":1,"session_id":"s1","session_name":"测试群","is_group_chat":true,"platform":"qq","timestamp":100.5}""",
                ),
            )
        assertEquals("测试群", start.sessionName)
        assertIs<MonitorStageStatusEventDto>(
            domain.decode("stage.status", """{"event_id":2,"session_id":"s1","stage":"planner","detail":"思考中","timestamp":101.0}"""),
        )
        assertIs<MonitorStageRemovedEventDto>(
            domain.decode("stage.removed", """{"event_id":3,"session_id":"s1","timestamp":102.0}"""),
        )
        assertIs<MonitorMessageIngestedEventDto>(
            domain.decode(
                "message.ingested",
                """{"event_id":4,"session_id":"s1","speaker_name":"小明","content":"你好","message_id":"m1","timestamp":103.0}""",
            ),
        )
        assertIs<MonitorMessageSentEventDto>(
            domain.decode(
                "message.sent",
                """{"event_id":5,"session_id":"s1","speaker_name":"麦麦","content":"早安","message_id":"m2","timestamp":104.0}""",
            ),
        )
        assertIs<MonitorMessageUpdatedEventDto>(
            domain.decode(
                "message.updated",
                """{"event_id":6,"session_id":"s1","speaker_name":"小明","content":"[图片]","message_id":"m1","timestamp":105.0}""",
            ),
        )
        assertIs<MonitorFlowStepEventDto>(
            domain.decode(
                "flow.step",
                """{"event_id":7,"session_id":"s1","run_id":"r1","cycle_id":1,"step":"context.trimmed","title":"裁剪","detail":"移除 2 条","timestamp":106.0}""",
            ),
        )
        assertIs<MonitorLlmRetryEventDto>(
            domain.decode(
                "llm.retry",
                """{"event_id":8,"session_id":"s1","task_name":"planner","model_name":"m","attempt":1,"max_attempts":3,"reason":"timeout","retry_interval":2.0,"timestamp":107.0}""",
            ),
        )
        assertIs<MonitorLlmErrorEventDto>(
            domain.decode(
                "llm.error",
                """{"event_id":9,"session_id":"s1","task_name":"planner","model_name":"m","message":"rate limit","timestamp":108.0}""",
            ),
        )
        assertIs<MonitorSubagentStartedEventDto>(
            domain.decode(
                "subagent.started",
                """{"event_id":10,"session_id":"s1","task_id":"t1","call_id":"c1","description":"检索","granted_tools":["search"],"background":true,"max_rounds":4,"timestamp":109.0}""",
            ),
        )
        assertIs<MonitorSubagentRoundEventDto>(
            domain.decode(
                "subagent.round",
                """{"event_id":11,"session_id":"s1","task_id":"t1","round_index":1,"content":"执行检索","tool_calls":[],"timestamp":110.0}""",
            ),
        )
        assertIs<MonitorSubagentToolResultEventDto>(
            domain.decode(
                "subagent.tool_result",
                """{"event_id":12,"session_id":"s1","task_id":"t1","round_index":1,"call_id":"tc1","tool_name":"search","success":true,"summary":"ok","duration_ms":50,"timestamp":111.0}""",
            ),
        )
        assertIs<MonitorSubagentFinishedEventDto>(
            domain.decode(
                "subagent.finished",
                """{"event_id":13,"session_id":"s1","task_id":"t1","status":"completed","conclusion":"完成","error_message":"","tool_usage":{"search":1},"duration_ms":200,"timestamp":112.0}""",
            ),
        )
    }

    @Test
    fun monitorIncrementSequenceRestoresCompleteSnapshot() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()

        assertIs<MonitorPlannerResetDto>(domain.decode("planner.reset", "{}"))
        val progress: MonitorPlannerSnapshotDto =
            assertIs(domain.decode("planner.progress", Fixtures.read("realtime", "monitor-planner-progress")))
        assertEquals(false, progress.finalized)
        assertEquals(101L, progress.eventId)
        assertEquals(json(Fixtures.read("realtime", "monitor-planner-progress")), progress.state)

        val delta: MonitorPlannerSnapshotDto =
            assertIs(domain.decode("planner.delta", Fixtures.read("realtime", "monitor-planner-delta")))
        assertTrue(delta.finalized)
        assertEquals(102L, delta.eventId)
        assertEquals(
            json(Fixtures.read("realtime", "monitor-planner-finalized")),
            delta.state,
            "进度与增量叠加、移除字段并合并 tools 切片后的完整状态与完整快照等值",
        )
        val parsed = assertNotNull(delta.parsedPayload())
        assertEquals(2, parsed.tools.size)
        assertNull(parsed.activeToolCallId)
        assertEquals("completed", parsed.finalState.endReason)
    }

    @Test
    fun monitorResetClearsAccumulatedState() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        domain.decode("planner.progress", Fixtures.read("realtime", "monitor-planner-progress"))

        assertIs<MonitorPlannerResetDto>(domain.decode("planner.reset", "{}"))
        assertFailsWith<RealtimeDecoderCorruptedException> {
            domain.decode("planner.delta", Fixtures.read("realtime", "monitor-planner-delta"))
        }
    }

    @Test
    fun monitorEvictsOldestBaseBeyondCapacityAndDetectsMismatch() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        for (cycle in 1..129) {
            val payload =
                """{"session_id":"s1","run_id":"run-a","cycle_id":$cycle,"event_id":$cycle,"tools":[],"final_state":{"time_records":{},"agent_state":"running"}}"""
            assertIs<MonitorPlannerSnapshotDto>(domain.decode("planner.progress", payload))
        }
        // cycle 1 已被淘汰，对其发送 delta 必须抛出基准失步异常
        val staleDelta =
            """{"session_id":"s1","run_id":"run-a","cycle_id":1,"base_event_id":1,"event_type":"planner.finalized","changes":{"event_id":200},"removed_fields":[]}"""
        assertFailsWith<RealtimeDecoderCorruptedException> {
            domain.decode("planner.delta", staleDelta)
        }
        // cycle 129 仍在缓存内，增量可正常还原
        val liveDelta =
            """{"session_id":"s1","run_id":"run-a","cycle_id":129,"base_event_id":129,"event_type":"planner.finalized","changes":{"event_id":201},"removed_fields":[]}"""
        val restored: MonitorPlannerSnapshotDto = assertIs(domain.decode("planner.delta", liveDelta))
        assertTrue(restored.finalized)
        assertEquals(201L, restored.eventId)
    }

    @Test
    fun monitorBrokenJsonReturnsNullAndMissingRunIdThrowsCorrupted() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        domain.decode("planner.progress", Fixtures.read("realtime", "monitor-planner-progress"))

        assertNull(domain.decode("planner.delta", "[1,2,3]"), "增量不是对象时返回 null")
        assertNull(domain.decode("planner.delta", "not-json"), "坏 JSON 返回 null，不进入状态")
        assertFailsWith<RealtimeDecoderCorruptedException> {
            domain.decode("planner.progress", """{"session_id":"s1","cycle_id":1,"event_id":103}""")
        }
    }

    @Test
    fun realCapturedRealtimeFramesDecodeWithoutError() {
        val logsDomain = ContractRealtimeDomains.logs()
        val logsSnapshot =
            assertIs<LogsSnapshotEventDto>(logsDomain.decode("snapshot", Fixtures.read("realtime", "logs-snapshot-real")))
        assertTrue(logsSnapshot.entries.isNotEmpty(), "真实日志快照应包含条目")
        val logsEntry =
            assertIs<LogsEntryEventDto>(logsDomain.decode("entry", Fixtures.read("realtime", "logs-entry-real")))
        assertTrue(logsEntry.entry.message.isNotBlank())

        val chatDomain = ContractRealtimeDomains.chat()
        val sessionInfo =
            assertIs<ChatSessionInfoEventDto>(
                chatDomain.decode("session_info", Fixtures.read("realtime", "chat-session-info-real")),
            )
        assertTrue(sessionInfo.sessionId.isNotBlank())
        val botMessage =
            assertIs<ChatBotMessageEventDto>(
                chatDomain.decode("bot_message", Fixtures.read("realtime", "chat-bot-message-real")),
            )
        assertTrue(botMessage.content.isNotBlank())

        val monitorDomain = ContractRealtimeDomains.monitor()
        val monitorSessions =
            assertIs<MonitorSessionsSnapshotEventDto>(
                monitorDomain.decode("sessions.snapshot", Fixtures.read("realtime", "monitor-sessions-snapshot-real")),
            )
        assertTrue(monitorSessions.sessions.isNotEmpty())
        assertNotNull(monitorSessions.timestamp)
        assertIs<MonitorStageSnapshotEventDto>(
            monitorDomain.decode("stage.snapshot", Fixtures.read("realtime", "monitor-stage-snapshot-real")),
        )
    }

    @Test
    fun monitorReplaysCapturedRealPlannerDeltaSequence() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        val root = json(Fixtures.read("realtime", "monitor-planner-sequence-real"))
        val frames = root.getValue("frames").jsonArray
        assertTrue(frames.size >= 2, "真实规划帧序列应至少包含首帧与增量帧")

        val decodedSnapshots = mutableListOf<MonitorPlannerSnapshotDto>()
        frames.forEach { frameElement ->
            val frameObj = frameElement.jsonObject
            val event = frameObj.getValue("event").jsonPrimitive.content
            val data = frameObj.getValue("data").toString()
            val decoded = assertNotNull(domain.decode(event, data), "真实帧解码失败：$event")
            if (decoded is MonitorPlannerSnapshotDto) {
                decodedSnapshots += decoded
            }
        }

        assertTrue(decodedSnapshots.isNotEmpty(), "应成功还原真实规划快照")
        assertTrue(decodedSnapshots.any { it.finalized }, "真实帧序列应包含至少一次 finalized 快照")
        val finalizedWithTools =
            decodedSnapshots.firstOrNull { snapshot ->
                snapshot.finalized && (snapshot.parsedPayload()?.tools?.isNotEmpty() == true)
            } ?: decodedSnapshots.last { it.finalized }
        val payload = assertNotNull(finalizedWithTools.parsedPayload(), "还原后的完整快照应能解析为结构化载荷")
        assertTrue(payload.sessionId.isNotBlank())
        assertNotNull(payload.planner, "还原后的完整快照应包含 planner")
        assertTrue(payload.tools.isNotEmpty(), "首轮 reply 周期应还原出非空 tools 列表")
        assertTrue(
            !payload.finalState.agentState.isNullOrBlank() || !payload.finalState.endReason.isNullOrBlank(),
        )
    }

    private fun json(text: String): JsonObject = ContractJson.parseToJsonElement(text) as JsonObject
}

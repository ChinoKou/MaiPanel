package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CapturedRealtimeTest {
    @Test
    fun logsSnapshotAndEntryDecodeRealFrames() {
        val snapshot =
            ContractJson.decodeFromString<LogsSnapshotEventDto>(
                Fixtures.read("realtime", "logs-snapshot-real"),
            )
        assertTrue(snapshot.entries.isNotEmpty(), "真实日志快照应包含日志条目")
        snapshot.entries.forEach { entry ->
            assertNotNull(entry.localDateTime(), "真实日志时间应能解析：${entry.timestamp}")
            assertNotNull(entry.levelKind(), "真实日志等级应可识别：${entry.level}")
        }

        val entry =
            ContractJson.decodeFromString<LogsEntryEventDto>(
                Fixtures.read("realtime", "logs-entry-real"),
            )
        assertTrue(entry.entry.message.isNotBlank())
        assertNotNull(entry.entry.localDateTime())
    }

    @Test
    fun logsEntryAcceptsNumericMessageAndShortTimestamp() {
        val numericJson =
            """{"id":"log-num","timestamp":"12-02 16:14:53","level":"INFO","module":"remote","message":1796199722.146386}"""
        val decoded = ContractJson.decodeFromString<LogEntryDto>(numericJson)
        assertEquals("1796199722.146386", decoded.message)
        val dt = assertNotNull(decoded.localDateTime())
        assertEquals(12, dt.monthValue)
        assertEquals(2, dt.dayOfMonth)
        assertEquals(16, dt.hour)
        assertEquals(14, dt.minute)
        assertEquals(53, dt.second)
    }

    @Test
    fun chatSessionInfoAndBotMessageDecodeRealFrames() {
        val info =
            ContractJson.decodeFromString<ChatSessionInfoEventDto>(
                Fixtures.read("realtime", "chat-session-info-real"),
            )
        assertTrue(info.sessionId.isNotBlank())
        assertTrue(info.botName.isNotBlank())

        val botMessage =
            ContractJson.decodeFromString<ChatBotMessageEventDto>(
                Fixtures.read("realtime", "chat-bot-message-real"),
            )
        assertTrue(botMessage.content.isNotBlank())
        assertTrue(botMessage.sender.isBot)
        assertNotNull(botMessage.timestampInstant())
    }

    @Test
    fun monitorSnapshotsAndPlannerSequenceDecodeRealFrames() {
        val sessions =
            ContractJson.decodeFromString<MonitorSessionsSnapshotEventDto>(
                Fixtures.read("realtime", "monitor-sessions-snapshot-real"),
            )
        assertTrue(sessions.sessions.isNotEmpty(), "对话完成后监控会话快照应非空")
        assertNotNull(sessions.timestamp, "监控会话快照应包含 timestamp")

        val stage =
            ContractJson.decodeFromString<MonitorStageSnapshotEventDto>(
                Fixtures.read("realtime", "monitor-stage-snapshot-real"),
            )
        assertNotNull(stage.timestamp)

        val sequence =
            ContractJson
                .parseToJsonElement(
                    Fixtures.read("realtime", "monitor-planner-sequence-real"),
                ).jsonObject
        val frames: JsonArray = sequence.getValue("frames").jsonArray
        assertTrue(frames.size >= 2, "真实规划帧序列应至少包含首帧与增量帧")
        val events =
            frames.map {
                it.jsonObject
                    .getValue("event")
                    .jsonPrimitive.content
            }
        assertTrue(events.contains("planner.progress"), "帧序列应包含 planner.progress")
        assertTrue(events.contains("planner.delta"), "帧序列应包含 planner.delta")
        frames.forEach { frame ->
            val data: JsonObject = frame.jsonObject.getValue("data").jsonObject
            assertTrue(data.containsKey("session_id"))
        }
    }
}

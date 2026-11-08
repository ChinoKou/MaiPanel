package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 五个实时域的 DTO 解码（契约快照 `websocket.md` 第 3 至 7 节）。 */
class RealtimeDomainsDtoTest {
    @Test
    fun chatSessionOpenResponseDecodesClient() {
        val response: ChatSessionOpenResponseDto = decode("chat-session-open-response")

        assertEquals("chat-1", response.session)
        assertEquals("0123456789abcdef0123456789abcdef:chat-1", response.sessionId)
        assertEquals("webui", response.clientMode)
        assertEquals("MaiPanel", response.client.name)
    }

    @Test
    fun chatSessionInfoKeepsCapabilitiesAndIdentity() {
        val info: ChatSessionInfoEventDto = decode("chat-session-info")

        assertEquals("owner", info.userId)
        assertEquals("麦麦", info.botName)
        assertEquals("internal", info.platform)
        assertEquals("10001", info.botQqText())
        assertEquals(true, info.virtualMode)
        assertTrue(info.capabilities.richSegments)
        assertEquals("示例人物", info.virtualIdentity?.userNickname)
    }

    @Test
    fun chatHistoryDecodesSegmentsAndHelpers() {
        val history: ChatHistoryEventDto = decode("chat-history")

        assertEquals(2, history.messages.size)
        assertNull(history.groupId)
        val first: ChatHistoryMessageDto = history.messages.first()
        assertEquals("user", first.type)
        assertEquals(Instant.ofEpochMilli(1762576800500), first.timestampInstant())
        val segments: List<ChatMessageSegmentDto> = requireNotNull(first.segments)
        assertEquals(7, segments.size)
        assertEquals("你好 ", segments[0].asText())
        assertEquals("data:image/png;base64,aGVsbG8=", segments[1].asMediaDataUrl())
        assertNull(segments[0].asMediaDataUrl(), "文本段没有媒体数据")
        assertEquals("说明.txt", segments[2].asFile()?.name)
        assertEquals(8L, segments[2].asFile()?.size)
        assertEquals("10001", segments[3].asAt()?.targetUserId)
        assertEquals("m-0", segments[4].asReply()?.targetMessageId)
        val forward: List<JsonObject> = segments[5].forwardNodes()
        assertEquals(1, forward.size)
        assertEquals("示例节点", (forward.single()["name"] as JsonPrimitive).content)
        val unknown: ChatMessageSegmentDto = segments[6]
        assertEquals("future_segment", unknown.type)
        assertNull(unknown.asText())
        assertNull(unknown.asMediaDataUrl())
        assertNull(unknown.asFile())
        assertNull(unknown.asAt())
        assertNull(unknown.asReply())
        assertTrue(unknown.forwardNodes().isEmpty())
        assertTrue(history.messages[1].isBot)
        assertNull(history.messages[1].segments)
    }

    @Test
    fun chatUserMessageKeepsRawAttachments() {
        val message: ChatUserMessageEventDto = decode("chat-user-message")

        assertEquals("你好 [图片]", message.content)
        assertEquals("你好", message.rawContent)
        assertEquals(1, message.images.size)
        assertEquals("uuid-1", message.messageId)
        assertEquals("owner", message.origin)
        assertEquals(Instant.ofEpochMilli(1762576800500), message.timestampInstant())
    }

    @Test
    fun chatBotMessageDecodesRichSegments() {
        val message: ChatBotMessageEventDto = decode("chat-bot-message")

        assertEquals("rich", message.messageType)
        assertEquals(2, message.segments?.size)
        assertNull(message.sender.avatar)
        assertTrue(message.sender.isBot)
        assertEquals("data:image/png;base64,aGVsbG8=", message.segments?.get(1)?.asMediaDataUrl())
    }

    @Test
    fun chatTypingDecodesFlag() {
        assertEquals(true, decode<ChatTypingEventDto>("chat-typing").isTyping)
    }

    @Test
    fun logsSnapshotDecodesEntriesAndLevels() {
        val snapshot: LogsSnapshotEventDto = decode("logs-snapshot")

        assertEquals(2, snapshot.entries.size)
        val first: LogEntryDto = snapshot.entries.first()
        assertEquals(LogLevel.Info, first.levelKind())
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0, 0), first.localDateTime())
        assertEquals("#7aa2f7", first.moduleColor)
        assertEquals(LogLevel.Error, snapshot.entries[1].levelKind())
    }

    @Test
    fun logsEntryIsWrappedInEntryObject() {
        val event: LogsEntryEventDto = decode("logs-entry")

        assertEquals("实时条目", event.entry.message)
        assertEquals("日志", event.entry.moduleDisplayName)
    }

    @Test
    fun pluginProgressSnapshotIsIdle() {
        val snapshot: PluginProgressSnapshotEventDto = decode("plugin-progress-snapshot")

        assertTrue(snapshot.progress.isIdle())
        assertEquals(12, snapshot.progress.loadedPlugins)
    }

    @Test
    fun pluginProgressUpdateKeepsMirrorFallbackFields() {
        val update: PluginProgressUpdateEventDto = decode("plugin-progress-update")

        val progress: PluginProgressDto = update.progress
        assertEquals("install", progress.operation)
        assertEquals(42, progress.progress)
        assertEquals("example-plugin", progress.pluginId)
        assertEquals("示例镜像", progress.mirrorName)
        assertEquals(1, progress.mirrorIndex)
        assertEquals(2, progress.totalMirrors)
        assertEquals(2, progress.attempt)
        assertEquals(3, progress.maxAttempts)
        assertEquals(12349.5, progress.timestamp)
    }

    @Test
    fun pluginRuntimeChangedDecodesEmptyData() {
        assertEquals(null, decode<PluginRuntimeChangedEventDto>("plugin-runtime-changed").timestamp)
    }

    @Test
    fun subscriptionAckIsBoundOnlyWithBothFields() {
        val ack: RealtimeSubscriptionAckDto = ContractJson.decodeFromString("""{"domain":"logs","topic":"main"}""")

        assertTrue(ack.isBound())
        assertTrue(!RealtimeSubscriptionAckDto().isBound())
    }

    @Test
    fun monitorSubscribeResponseEchoesParameters() {
        val response: MonitorSubscribeResponseDto = decode("monitor-subscribe-response")

        assertEquals("maisaka_monitor", response.domain)
        assertEquals(MonitorModes.PAGED, response.mode)
        assertEquals(120L, response.sinceEventId)
        assertEquals(500, response.replayLimit)
        assertTrue(response.isPaged())
    }

    @Test
    fun monitorSnapshotsKeepRawElements() {
        val sessions: MonitorSessionsSnapshotEventDto = decode("monitor-sessions-snapshot")
        assertEquals(1, sessions.sessions.size)
        assertEquals("session-a", (sessions.sessions.single()["session_id"] as JsonPrimitive).content)
        assertEquals(1762576805.5, sessions.timestamp)

        val stage: MonitorStageSnapshotEventDto = decode("monitor-stage-snapshot")
        assertEquals(1, stage.entries.size)
        assertEquals("planner", (stage.entries.single()["stage"] as JsonPrimitive).content)
    }

    @Test
    fun monitorHistoryLoadResponseDecodesPaging() {
        val response: MonitorHistoryLoadResponseDto = decode("monitor-history-load-response")

        assertEquals("session-a", response.sessionId)
        assertEquals(2, response.count)
        assertEquals(88L, response.oldestEventId)
        assertTrue(response.hasMore)
    }

    @Test
    fun monitorSubagentHistoryKeepsRawPayload() {
        val payload: JsonObject = decode("monitor-subagent-history")

        assertIs<JsonPrimitive>(payload["timestamp"])
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("realtime", name))
}

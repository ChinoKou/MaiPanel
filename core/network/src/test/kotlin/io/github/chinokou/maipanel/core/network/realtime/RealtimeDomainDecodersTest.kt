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
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerResetDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorPlannerSnapshotDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorSessionsSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.MonitorStageSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressSnapshotEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginProgressUpdateEventDto
import io.github.chinokou.maipanel.core.contract.realtime.PluginRuntimeChangedEventDto
import io.github.chinokou.maipanel.core.contract.realtime.RealtimeDomainNames
import io.github.chinokou.maipanel.core.contract.realtime.isKnownRealtimeDomain
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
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
    fun monitorDecodesSessionAndStageSnapshots() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        assertEquals("maisaka_monitor", domain.name)

        val sessions: MonitorSessionsSnapshotEventDto =
            assertIs(domain.decode("sessions.snapshot", Fixtures.read("realtime", "monitor-sessions-snapshot")))
        assertEquals(1, sessions.sessions.size)
        val stage: MonitorStageSnapshotEventDto =
            assertIs(domain.decode("stage.snapshot", Fixtures.read("realtime", "monitor-stage-snapshot")))
        assertEquals(1, stage.entries.size)
    }

    @Test
    fun monitorIncrementSequenceRestoresCompleteSnapshot() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()

        assertIs<MonitorPlannerResetDto>(domain.decode("planner.reset", "{}"))
        val progress: MonitorPlannerSnapshotDto =
            assertIs(domain.decode("planner.progress", Fixtures.read("realtime", "monitor-planner-progress")))
        assertEquals(false, progress.finalized)
        assertEquals(json(Fixtures.read("realtime", "monitor-planner-progress")), progress.state)

        val delta: MonitorPlannerSnapshotDto =
            assertIs(domain.decode("planner.delta", Fixtures.read("realtime", "monitor-planner-delta")))
        assertEquals(false, delta.finalized)
        assertEquals(
            json(Fixtures.read("realtime", "monitor-planner-finalized")),
            delta.state,
            "进度与增量叠加后的完整状态与完整快照等值",
        )

        val finalized: MonitorPlannerSnapshotDto =
            assertIs(domain.decode("planner.finalized", Fixtures.read("realtime", "monitor-planner-finalized")))
        assertTrue(finalized.finalized)
        assertEquals(delta.state, finalized.state, "完整状态重复叠加后不变")
    }

    @Test
    fun monitorResetClearsAccumulatedState() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        domain.decode("planner.progress", Fixtures.read("realtime", "monitor-planner-progress"))

        assertIs<MonitorPlannerResetDto>(domain.decode("planner.reset", "{}"))
        val restarted: MonitorPlannerSnapshotDto = assertIs(domain.decode("planner.progress", """{"event_id":201}"""))
        assertEquals(json("""{"event_id":201}"""), restarted.state)
    }

    @Test
    fun monitorBrokenIncrementBecomesUndecodableInput() {
        val domain: RealtimeDomain<MonitorEventDto> = ContractRealtimeDomains.monitor()
        domain.decode("planner.progress", Fixtures.read("realtime", "monitor-planner-progress"))

        assertNull(domain.decode("planner.delta", "[1,2,3]"), "增量不是对象时返回 null")
        assertNull(domain.decode("planner.delta", "not-json"), "坏 JSON 返回 null，不进入状态")
        val unchanged: MonitorPlannerSnapshotDto = assertIs(domain.decode("planner.progress", """{"event_id":103}"""))
        assertEquals(103L, (unchanged.state["event_id"] as JsonPrimitive).content.toLong())
    }

    private fun json(text: String): JsonObject = ContractJson.parseToJsonElement(text) as JsonObject
}

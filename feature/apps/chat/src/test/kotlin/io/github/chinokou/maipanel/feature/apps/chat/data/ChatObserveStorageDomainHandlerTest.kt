package io.github.chinokou.maipanel.feature.apps.chat.data

import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventBadges
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntry
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatObserveEventStore
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals

class ChatObserveStorageDomainHandlerTest {
    @Test
    fun queriesExportsAndClearsChatObserveEvents() =
        runBlocking {
            val clock = FakeClock(Instant.parse("2026-11-27T08:00:00Z"))
            val store = InMemoryAppChatObserveEventStore(clock = clock)
            val handler = ChatObserveStorageDomainHandler(eventStore = store)
            val profile = ProfileId("p-observe")
            val baseMillis = clock.now().toEpochMilli()

            store.appendOrUpdateLive(
                profile,
                AppChatObserveEventEntry(
                    sessionId = "sess-1",
                    sessionName = "研发群",
                    serverEventId = 101L,
                    eventType = "planner.finalized",
                    runId = "run-1",
                    cycleId = 1,
                    badge = AppChatObserveEventBadges.PLANNER,
                    summary = "第 #1 轮 · deepseek-chat",
                    eventTimeEpochMillis = baseMillis,
                    recordedAtEpochMillis = baseMillis,
                ),
            )
            store.appendOrUpdateLive(
                profile,
                AppChatObserveEventEntry(
                    sessionId = "sess-1",
                    sessionName = "研发群",
                    serverEventId = 102L,
                    eventType = "llm.error",
                    badge = AppChatObserveEventBadges.ERROR,
                    summary = "deepseek-chat: 超时",
                    eventTimeEpochMillis = baseMillis + 5_000L,
                    recordedAtEpochMillis = baseMillis + 5_000L,
                ),
            )

            assertEquals(2, handler.summary(profile).recordCount)
            val errors =
                handler.queryRecords(
                    profileId = profile,
                    filter = StorageRecordFilter(badges = setOf(AppChatObserveEventBadges.ERROR)),
                    limit = 20,
                    offset = 0,
                )
            assertEquals(1, errors.size)
            assertEquals("ERROR", errors.single().badge)
            assertEquals("llm.error", errors.single().secondaryLabel)

            val exported = handler.exportRecords(profile, StorageRecordFilter())
            assertEquals(2, exported.size)
            assertEquals(
                "sess-1",
                exported
                    .first()
                    .attributes["session_id"]
                    ?.toString()
                    ?.trim('"'),
            )
            assertEquals(
                "run-1",
                exported
                    .first()
                    .attributes["run_id"]
                    ?.toString()
                    ?.trim('"'),
            )

            handler.clear(profile)
            assertEquals(0, handler.summary(profile).recordCount)
        }
}

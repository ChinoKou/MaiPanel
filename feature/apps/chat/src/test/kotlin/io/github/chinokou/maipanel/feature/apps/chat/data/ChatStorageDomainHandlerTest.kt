package io.github.chinokou.maipanel.feature.apps.chat.data

import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.InMemoryAppChatMessageStore
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ChatStorageDomainHandlerTest {
    @Test
    fun queriesExportsAndClearsMessagesWithMediaCache() =
        runBlocking {
            val clock = FakeClock(Instant.parse("2026-11-27T08:00:00Z"))
            val store = InMemoryAppChatMessageStore(clock = clock)
            val cache = InMemoryChatMediaCacheStore()
            val handler = ChatStorageDomainHandler(chatMessageStore = store, mediaCacheStore = cache)
            val profile = ProfileId("p-chat")

            val cacheKey = cache.put(profile, byteArrayOf(7, 8, 9))
            assertNotNull(cache.get(profile, cacheKey))

            val baseMillis = clock.now().toEpochMilli()
            store.appendLive(
                profile,
                AppChatMessageEntry(
                    tabId = ChatConstants.DEFAULT_TAB_ID,
                    serverMessageId = "m1",
                    role = AppChatMessageRoles.USER,
                    senderName = "主人",
                    content = "早安麦麦",
                    eventTimeEpochMillis = baseMillis,
                ),
            )
            store.appendLive(
                profile,
                AppChatMessageEntry(
                    tabId = ChatConstants.DEFAULT_TAB_ID,
                    serverMessageId = "m2",
                    role = AppChatMessageRoles.BOT,
                    senderName = "麦麦",
                    content = "早安呀！",
                    eventTimeEpochMillis = baseMillis + 10_000L,
                ),
            )

            assertEquals(2, handler.summary(profile).recordCount)
            val botOnly =
                handler.queryRecords(
                    profileId = profile,
                    filter = StorageRecordFilter(badges = setOf(AppChatMessageRoles.BOT)),
                    limit = 20,
                    offset = 0,
                )
            assertEquals(1, botOnly.size)
            assertEquals("BOT", botOnly.first().badge)
            assertEquals("早安呀！", botOnly.first().summary)

            val exported = handler.exportRecords(profile, StorageRecordFilter())
            assertEquals(2, exported.size)
            assertEquals(
                "m1",
                exported
                    .first()
                    .attributes["server_message_id"]
                    ?.toString()
                    ?.trim('"'),
            )

            handler.clear(profile)
            assertEquals(0, handler.summary(profile).recordCount)
            assertNull(cache.get(profile, cacheKey))
        }
}

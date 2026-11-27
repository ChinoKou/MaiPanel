package io.github.chinokou.maipanel.core.data.panel.home

import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.RoomProfileStore
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 本地通知收件箱持久化、去重更新、已读管理与实例级联清理测试（docs/ARCHITECTURE.md §8、§12）。 */
class NotificationInboxStoreTest {
    @get:Rule
    val temp: TemporaryFolder = TemporaryFolder()

    @Test
    fun recordsPersistsUnreadBadgeAndSupportsReadDeleteReloadAndProfileCascade() {
        runBlocking {
            val dir = temp.newFolder("inbox").toPath()
            TestMaiPanelDatabase.create(dir).use { db ->
                val profileStore = RoomProfileStore(db)
                profileStore.upsert(
                    BackendProfile(
                        id = ProfileId("p1"),
                        displayName = "Alpha",
                        endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                        trustPolicy = TrustPolicy.System,
                        cleartextAcknowledged = true,
                    ),
                )
                val store = RoomNotificationInboxStore(db)
                assertEquals(0, store.observeUnreadCount().first())

                store.record(
                    StoredNotificationEntry(
                        id = "err-1",
                        channelId = "logs_error",
                        sourceModuleId = "logs",
                        profileId = "p1",
                        title = "ERROR · core",
                        body = "connection dropped",
                        timestampEpochMillis = 1_000L,
                        targetAppId = "chat",
                        targetProfileId = "p1",
                        targetArgs = mapOf("sessionId" to "s-1", "panel" to "subagent"),
                    ),
                )
                store.record(
                    StoredNotificationEntry(
                        id = "crash-1",
                        channelId = "system_crash",
                        title = "Crash captured",
                        body = "IllegalStateException",
                        severity = "HIGH",
                        timestampEpochMillis = 2_000L,
                    ),
                )

                assertEquals(2, store.observeUnreadCount().first())
                val ordered = store.observeAll().first()
                assertEquals(listOf("crash-1", "err-1"), ordered.map { it.id })
                assertEquals(
                    mapOf("sessionId" to "s-1", "panel" to "subagent"),
                    ordered.first { it.id == "err-1" }.targetArgs,
                )

                store.markRead("crash-1")
                assertEquals(1, store.observeUnreadCount().first())
                assertTrue(
                    store
                        .observeAll()
                        .first()
                        .first { it.id == "crash-1" }
                        .read,
                )

                store.record(
                    StoredNotificationEntry(
                        id = "crash-1",
                        channelId = "system_crash",
                        title = "Crash captured",
                        body = "IllegalStateException",
                        severity = "HIGH",
                        timestampEpochMillis = 2_500L,
                    ),
                )
                assertEquals(1, store.observeUnreadCount().first())

                store.record(
                    StoredNotificationEntry(
                        id = "crash-1",
                        channelId = "system_crash",
                        title = "Crash captured",
                        body = "New cause detected",
                        severity = "HIGH",
                        timestampEpochMillis = 3_000L,
                    ),
                )
                assertEquals(2, store.observeUnreadCount().first())
                assertFalse(
                    store
                        .observeAll()
                        .first()
                        .first { it.id == "crash-1" }
                        .read,
                )
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val profileStore = RoomProfileStore(reopenedDb)
                val reopened = RoomNotificationInboxStore(reopenedDb)
                val handler = NotificationInboxStorageDomainHandler(reopened)
                assertEquals(2, reopened.observeAll().first().size)
                assertEquals(2, handler.summary(null).recordCount)

                profileStore.delete(ProfileId("p1"))
                assertEquals(listOf("crash-1"), reopened.observeAll().first().map { it.id })
                assertEquals(1, reopened.observeUnreadCount().first())

                val rows = handler.queryRecords(null, StorageRecordFilter(query = "New cause"))
                assertEquals(1, rows.size)
                assertEquals(1, handler.countRecords(null, StorageRecordFilter(stateFilter = StorageStateFilters.UNREAD)))
                assertEquals(1, handler.exportRecords(null).size)

                reopened.markAllRead()
                assertEquals(0, reopened.observeUnreadCount().first())
                reopened.clearRead()
                assertTrue(reopened.observeAll().first().isEmpty())
            }
        }
    }
}

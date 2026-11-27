package io.github.chinokou.maipanel.core.data.apps

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatMessageRoles
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventBadges
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatObserveEventEntry
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTab
import io.github.chinokou.maipanel.core.data.apps.chat.RoomAppChatConfigStore
import io.github.chinokou.maipanel.core.data.apps.chat.RoomAppChatMessageStore
import io.github.chinokou.maipanel.core.data.apps.chat.RoomAppChatObserveEventStore
import io.github.chinokou.maipanel.core.data.apps.reasoning.RoomAppReasoningConfigStore
import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.data.panel.connection.RoomProfileStore
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.endpoint.TrustPolicy
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 麦麦聊天消息、聊天流观察事件与推理过程配置 Room 仓储测试。 */
class RoomAppChatAndReasoningStoreTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    @Test
    fun chatStoreDeduplicatesLiveAndHistoryAndPersistsVirtualTabsAndObservePrefs(): Unit =
        runBlocking {
            val clock = FakeClock(Instant.ofEpochMilli(10_000_000L))
            val dir = tempFolder.newFolder("chat-store").toPath()
            TestMaiPanelDatabase.create(dir).use { db ->
                val profileId = ProfileId("p-chat")
                seedProfile(db, profileId)
                val messageStore = RoomAppChatMessageStore(db, clock, DefaultAppDispatchers, batchCoalesceMillis = 0L)
                val configStore = RoomAppChatConfigStore(db)
                try {
                    val m1 =
                        AppChatMessageEntry(
                            tabId = "webui-default",
                            serverMessageId = "msg-1",
                            role = AppChatMessageRoles.USER,
                            senderName = "主人",
                            content = "你好麦麦",
                            eventTimeEpochMillis = 9_990_000L,
                            recordedAtEpochMillis = 9_990_000L,
                        )
                    assertTrue(messageStore.appendLive(profileId, m1))
                    assertFalse(messageStore.appendLive(profileId, m1), "同去重键不重复写入")

                    val insertedHistory: Int =
                        messageStore.mergeHistory(
                            profileId = profileId,
                            tabId = "webui-default",
                            entries =
                                listOf(
                                    m1,
                                    AppChatMessageEntry(
                                        tabId = "webui-default",
                                        serverMessageId = "msg-2",
                                        role = AppChatMessageRoles.BOT,
                                        senderName = "麦麦",
                                        content = "早安呀",
                                        eventTimeEpochMillis = 9_991_000L,
                                        recordedAtEpochMillis = 9_991_000L,
                                    ),
                                ),
                        )
                    assertEquals(1, insertedHistory)
                    assertEquals(2, messageStore.countRecords(profileId))
                    assertEquals(
                        1,
                        messageStore.countRecords(profileId, StorageRecordFilter(badges = setOf(AppChatMessageRoles.BOT))),
                    )

                    configStore.updateConfig {
                        it.copy(
                            userName = "小千",
                            hideNotificationPreview = true,
                            autoExpandPlanner = true,
                            observeHistoryPageSize = 150,
                            hiddenObserveBadges = setOf(AppChatObserveEventBadges.FLOW),
                        )
                    }
                    val updated = configStore.config.first()
                    assertEquals("小千", updated.userName)
                    assertTrue(updated.hideNotificationPreview)
                    assertTrue(updated.autoExpandPlanner)
                    assertEquals(150, updated.observeHistoryPageSize)
                    assertEquals(setOf(AppChatObserveEventBadges.FLOW), updated.hiddenObserveBadges)

                    val tab =
                        AppChatVirtualTab(
                            id = "tab-1",
                            label = "虚拟测试群",
                            platform = "qq",
                            personId = "person-1",
                            userId = "10086",
                            userName = "测试员",
                            groupName = "虚拟测试群",
                            createdAtEpochMillis = 9_992_000L,
                            sortOrder = 1,
                        )
                    configStore.upsertVirtualTab(profileId, tab)
                    assertEquals(listOf(tab), configStore.currentVirtualTabs(profileId))
                    configStore.deleteVirtualTab(profileId, "tab-1")
                    assertTrue(configStore.currentVirtualTabs(profileId).isEmpty())
                } finally {
                    messageStore.close()
                }
            }
        }

    @Test
    fun observeStoreUpsertsPlannerInPlaceAndReasoningConfigPersists(): Unit =
        runBlocking {
            val clock = FakeClock(Instant.ofEpochMilli(20_000_000L))
            val dir = tempFolder.newFolder("observe-store").toPath()
            TestMaiPanelDatabase.create(dir).use { db ->
                val profileId = ProfileId("p-obs")
                seedProfile(db, profileId)
                val eventStore = RoomAppChatObserveEventStore(db, clock, DefaultAppDispatchers, batchCoalesceMillis = 0L)
                val reasoningConfigStore = RoomAppReasoningConfigStore(db)
                try {
                    val progress1 =
                        AppChatObserveEventEntry(
                            sessionId = "s1",
                            sessionName = "群一",
                            serverEventId = 10L,
                            eventType = "planner.progress",
                            runId = "r1",
                            cycleId = 1,
                            badge = AppChatObserveEventBadges.PLANNER,
                            summary = "思考中",
                            eventTimeEpochMillis = 19_990_000L,
                            recordedAtEpochMillis = 19_990_000L,
                        )
                    val finalized =
                        progress1.copy(
                            serverEventId = 12L,
                            eventType = "planner.finalized",
                            summary = "已完成",
                            eventTimeEpochMillis = 19_991_000L,
                            recordedAtEpochMillis = 19_991_000L,
                        )
                    val staleProgress = progress1.copy(serverEventId = 11L, summary = "迟到进度")

                    assertTrue(eventStore.appendOrUpdateLive(profileId, progress1))
                    assertTrue(eventStore.appendOrUpdateLive(profileId, finalized))
                    assertFalse(eventStore.appendOrUpdateLive(profileId, staleProgress), "已完成轮次不能被旧进度覆盖")

                    eventStore.flush()
                    val rows = eventStore.queryRecords(profileId)
                    assertEquals(1, rows.size)
                    assertEquals("planner.finalized", rows.single().entry.eventType)
                    assertEquals("已完成", rows.single().entry.summary)

                    eventStore.mergeBatch(
                        profileId = profileId,
                        entries =
                            (1..5).map { idx ->
                                AppChatObserveEventEntry(
                                    sessionId = "s1",
                                    sessionName = "群一",
                                    serverEventId = 100L + idx,
                                    eventType = "llm.error",
                                    badge = AppChatObserveEventBadges.ERROR,
                                    summary = "错误 $idx",
                                    eventTimeEpochMillis = 19_992_000L + idx,
                                    recordedAtEpochMillis = 19_992_000L + idx,
                                )
                            },
                        policy = DomainStoragePolicy(retentionDays = 7, maxCount = 3),
                    )
                    assertEquals(3, eventStore.countRecords(profileId))

                    reasoningConfigStore.update { it.copy(eraseNicknameOnExport = false) }
                    val cfg = reasoningConfigStore.config.first()
                    assertFalse(cfg.eraseNicknameOnExport)
                } finally {
                    eventStore.close()
                }
            }
        }

    private suspend fun seedProfile(
        db: io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase,
        profileId: ProfileId,
    ) {
        RoomProfileStore(db).upsert(
            BackendProfile(
                id = profileId,
                displayName = "Bot",
                endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
                trustPolicy = TrustPolicy.System,
                cleartextAcknowledged = true,
            ),
        )
    }
}

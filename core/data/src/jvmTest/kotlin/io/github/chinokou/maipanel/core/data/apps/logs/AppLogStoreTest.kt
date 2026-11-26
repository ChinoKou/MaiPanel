package io.github.chinokou.maipanel.core.data.apps.logs

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.time.TimeFilterGranularity
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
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
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 实时日志应用表（`app_logs_entries` 与 `app_logs_config`）持久化、去重与外键级联测试（docs/ARCHITECTURE.md §8）。 */
class AppLogStoreTest {
    @get:Rule
    val temp: TemporaryFolder = TemporaryFolder()

    @Test
    fun batchesLiveWritesDedupsSnapshotsAppliesPolicyAndCascadesOnProfileDelete() {
        runBlocking {
            val dir = temp.newFolder("app-logs").toPath()
            val clock = FakeClock(Instant.parse("2026-11-23T12:00:00Z"))
            val nowMillis: Long = clock.now().toEpochMilli()
            val profileA = ProfileId("bot-alpha")
            val profileB = ProfileId("bot-beta")
            val policy = DomainStoragePolicy(enabled = true, retentionDays = 7, maxCount = 50)

            TestMaiPanelDatabase.create(dir).use { db ->
                val profileStore = RoomProfileStore(db, clock)
                profileStore.upsert(sampleProfile(profileA))
                profileStore.upsert(sampleProfile(profileB))

                RoomAppLogStore(
                    database = db,
                    clock = clock,
                    dispatchers = DefaultAppDispatchers,
                    batchCoalesceMillis = 5L,
                ).use { store ->
                    val firstLive =
                        AppLogEntry(
                            id = "live-1",
                            timestamp = "2026-11-23 19:59:00",
                            level = "info",
                            module = "replyer",
                            message = "首条实时日志",
                            recordedAtEpochMillis = nowMillis - 60_000L,
                        )
                    assertTrue(store.appendLive(profileA, firstLive, policy))
                    assertFalse(store.appendLive(profileA, firstLive, policy), "相同 live id 重复投递应跳过")
                    assertTrue(
                        store.appendLive(
                            profileB,
                            firstLive.copy(id = "beta-1", message = "另一个实例日志"),
                            policy,
                        ),
                    )

                    val merged =
                        store.mergeSnapshot(
                            profileA,
                            listOf(
                                AppLogEntry(
                                    id = "snap-dup",
                                    timestamp = "2026-11-23 19:59:00",
                                    level = "INFO",
                                    module = "replyer",
                                    message = "首条实时日志",
                                    fromSnapshot = true,
                                    recordedAtEpochMillis = nowMillis - 60_000L,
                                ),
                                AppLogEntry(
                                    id = "snap-new",
                                    timestamp = "2026-11-23 19:59:30",
                                    level = "ERROR",
                                    module = "llm_api",
                                    message = "模型请求失败",
                                    fromSnapshot = true,
                                    recordedAtEpochMillis = nowMillis - 30_000L,
                                ),
                            ),
                            policy,
                        )
                    assertEquals(1, merged)
                    assertEquals(2, store.countRecords(profileA))
                    assertEquals(1, store.countRecords(profileB))

                    val searched = store.queryRecords(profileA, StorageRecordFilter(query = "失败"))
                    assertEquals(1, searched.size)
                    assertEquals("ERROR", searched.single().entry.level)
                    val levelFiltered = store.queryRecords(profileA, StorageRecordFilter(badges = setOf("ERROR")))
                    assertEquals(1, levelFiltered.size)
                    assertEquals(1, store.deleteMatching(profileA, StorageRecordFilter(query = "失败")))
                    assertEquals(1, store.observeEntries(profileA).first().size)

                    clock.advanceBy(Duration.ofDays(8))
                    store.applyPolicy(profileA, policy)
                    assertTrue(store.currentEntries(profileA).isEmpty())

                    val kept =
                        AppLogEntry(
                            id = "live-2",
                            timestamp = "2026-12-01 20:00:00",
                            level = "INFO",
                            module = "main",
                            message = "保留记录",
                            recordedAtEpochMillis = clock.now().toEpochMilli(),
                        )
                    assertTrue(store.appendLive(profileA, kept, policy))
                    store.flush()
                }
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val profileStore = RoomProfileStore(reopenedDb, clock)
                RoomAppLogStore(
                    database = reopenedDb,
                    clock = clock,
                    dispatchers = DefaultAppDispatchers,
                    batchCoalesceMillis = 0L,
                ).use { reopened ->
                    assertEquals(1, reopened.currentEntries(profileA).size)
                    assertEquals("保留记录", reopened.currentEntries(profileA).single().message)

                    profileStore.delete(profileA)
                    assertEquals(0, reopened.countRecords(profileA))
                    assertEquals(1, reopened.countRecords(profileB))
                }
            }
        }
    }

    @Test
    fun appLogsConfigStorePersistsTypedColumnsAndResetsCustomRangeToAll() {
        runBlocking {
            val dir = temp.newFolder("app-logs-config").toPath()
            TestMaiPanelDatabase.create(dir).use { db ->
                val configStore = RoomAppLogsConfigStore(db)
                assertEquals(AppLogsConfig(), configStore.config.first())

                configStore.update {
                    AppLogsConfig(
                        minLevel = "ERROR",
                        hiddenModules = setOf("noise", "heartbeat"),
                        timeRange = TimeRangeFilter.Relative(TimeFilterGranularity.Hour, 6),
                        fontSizeSp = 16,
                        lineSpacingDp = 8,
                        wrapMode = AppLogWrapMode.CompactPreview,
                        backgroundGapHintDismissed = true,
                        replayCount = 500,
                    )
                }
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val configStore = RoomAppLogsConfigStore(reopenedDb)
                val restored = configStore.config.first()
                assertEquals("ERROR", restored.minLevel)
                assertEquals(setOf("noise", "heartbeat"), restored.hiddenModules)
                assertEquals(TimeRangeFilter.Relative(TimeFilterGranularity.Hour, 6), restored.timeRange)
                assertEquals(16, restored.fontSizeSp)
                assertEquals(8, restored.lineSpacingDp)
                assertEquals(AppLogWrapMode.CompactPreview, restored.wrapMode)
                assertTrue(restored.backgroundGapHintDismissed)
                assertEquals(500, restored.replayCount)

                configStore.update { current ->
                    current.copy(timeRange = TimeRangeFilter.Custom(startEpochMillis = 100L, endEpochMillis = 200L))
                }
                assertEquals(TimeRangeFilter.All, configStore.config.first().timeRange)
            }
        }
    }

    private fun sampleProfile(id: ProfileId): BackendProfile =
        BackendProfile(
            id = id,
            displayName = id.value,
            endpoint = ServerEndpoint(Scheme.Http, "127.0.0.1", 8001, ""),
            trustPolicy = TrustPolicy.System,
            cleartextAcknowledged = true,
        )
}

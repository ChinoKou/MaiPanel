package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.FakeClock
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 本地分段日志持久存储：写入、重放去重、损坏行跳过与保留策略清理（docs/ARCHITECTURE.md §8）。 */
class FileLogHistoryStoreTest {
    @get:Rule
    val tempFolder: TemporaryFolder = TemporaryFolder()

    private val profileA: ProfileId = ProfileId("instance-a")
    private val profileB: ProfileId = ProfileId("instance-b")

    private val testDispatchers: AppDispatchers =
        FakeAppDispatchers(
            io = Dispatchers.Unconfined,
            default = Dispatchers.Unconfined,
        )

    private fun newStore(
        baseDir: Path,
        clock: FakeClock = FakeClock(Instant.parse("2026-11-18T10:00:00Z")),
        logger: RecordingLogger = RecordingLogger(),
        maxRecordsPerShard: Int = 500,
    ): FileLogHistoryStore =
        FileLogHistoryStore(
            storageRoot = HistoryStorageRoot(baseDir),
            clock = clock,
            dispatchers = testDispatchers,
            logger = logger,
            zoneId = ZoneOffset.UTC,
            maxRecordsPerShard = maxRecordsPerShard,
        )

    @Test
    fun persistedEntriesSurviveNewStoreInstanceAndCorruptedLinesAreSkipped() =
        runTest {
            val baseDir: Path = tempFolder.newFolder("logs-persist").toPath()
            val policy = LogRetentionPolicy(retentionDays = 7, maxCount = 500)
            val logger = RecordingLogger()
            val firstStore = newStore(baseDir, logger = logger, maxRecordsPerShard = 2)

            assertTrue(firstStore.appendLive(profileA, entry(id = "1", message = "first", display = "核心"), policy))
            assertTrue(firstStore.appendLive(profileA, entry(id = "2", message = "second"), policy))
            assertTrue(firstStore.appendLive(profileA, entry(id = "3", message = "third"), policy))
            assertFalse(firstStore.appendLive(profileA, entry(id = "2", message = "second"), policy), "相同实时 id 不应重复入库")

            val segmentsDir: Path = HistoryStorageRoot(baseDir).domainDir(profileA, "logs").resolve("segments")
            val shardFiles: List<Path> =
                Files.newDirectoryStream(segmentsDir, "*.jsonl").use { stream ->
                    stream.toList().sortedBy { file -> file.fileName.toString() }
                }
            assertEquals(2, shardFiles.size, "超过单分片容量后应自动滚动生成新分片")
            Files.writeString(
                shardFiles.first(),
                Files.readString(shardFiles.first()) + "{broken-json-line\n",
            )

            val reopenedStore = newStore(baseDir, logger = logger, maxRecordsPerShard = 2)
            val loaded: List<StoredLogEntry> = reopenedStore.observeEntries(profileA).first()
            assertEquals(listOf("first", "second", "third"), loaded.map { it.message })
            assertEquals("核心", loaded.first().moduleDisplayName)
            assertTrue(logger.entries.any { record -> record.level == RecordingLogger.Level.Warn })
        }

    @Test
    fun mergeSnapshotDeduplicatesAcrossChangedIdsWhilePreservingIdenticalSecondDuplicates() =
        runTest {
            val baseDir: Path = tempFolder.newFolder("logs-snapshot").toPath()
            val store = newStore(baseDir)
            val policy = LogRetentionPolicy(retentionDays = 7, maxCount = 500)

            store.appendLive(
                profileA,
                entry(id = "live-1", timestamp = "2026-11-18 10:00:01", message = "heartbeat", display = "心跳"),
                policy,
            )
            store.appendLive(
                profileA,
                entry(id = "live-2", timestamp = "2026-11-18 10:00:02", message = "tick", display = "调度"),
                policy,
            )

            val inserted: Int =
                store.mergeSnapshot(
                    profileA,
                    listOf(
                        entry(id = "snap-0", timestamp = "2026-11-18 10:00:01", message = "heartbeat"),
                        entry(id = "snap-1", timestamp = "2026-11-18 10:00:02", message = "tick"),
                        entry(id = "snap-2", timestamp = "2026-11-18 10:00:02", message = "tick"),
                        entry(id = "snap-3", timestamp = "2026-11-18 10:00:03", message = "after-reconnect"),
                    ),
                    policy,
                )

            assertEquals(2, inserted, "同秒第二条缺失日志与重连后的新日志应补齐，已有条目不重复写入")
            val result: List<StoredLogEntry> = store.currentEntries(profileA)
            assertEquals(listOf("heartbeat", "tick", "tick", "after-reconnect"), result.map { it.message })
            assertEquals("心跳", result[0].moduleDisplayName, "已存 live 条目的模块别名不能被快照抹掉")
            assertEquals("调度", result[1].moduleDisplayName)
        }

    @Test
    fun mergeSnapshotInsertsMissingEarlierEntriesWhenLiveArrivedFirst() =
        runTest {
            val baseDir: Path = tempFolder.newFolder("logs-race").toPath()
            val store = newStore(baseDir)
            val policy = LogRetentionPolicy(retentionDays = 7, maxCount = 500)

            store.appendLive(
                profileA,
                entry(id = "live-now", timestamp = "2026-11-18 10:00:05", message = "newest"),
                policy,
            )

            val inserted: Int =
                store.mergeSnapshot(
                    profileA,
                    listOf(
                        entry(id = "snap-0", timestamp = "2026-11-18 10:00:02", message = "earlier"),
                        entry(id = "snap-1", timestamp = "2026-11-18 10:00:05", message = "newest"),
                    ),
                    policy,
                )

            assertEquals(1, inserted)
            assertEquals(listOf("earlier", "newest"), store.currentEntries(profileA).map { it.message })
        }

    @Test
    fun retentionDaysAndMaxCountPruneOldShardsAndTrimHead() =
        runTest {
            val baseDir: Path = tempFolder.newFolder("logs-prune").toPath()
            val clock = FakeClock(Instant.parse("2026-11-18T12:00:00Z"))
            val store = newStore(baseDir, clock = clock, maxRecordsPerShard = 2)
            val initialPolicy = LogRetentionPolicy(retentionDays = 30, maxCount = 100)

            store.appendLive(profileA, entry(id = "d10", timestamp = "2026-11-10 08:00:00", message = "old-10"), initialPolicy)
            store.appendLive(profileA, entry(id = "d16", timestamp = "2026-11-16 08:00:00", message = "day-16"), initialPolicy)
            store.appendLive(profileA, entry(id = "d17a", timestamp = "2026-11-17 08:00:00", message = "day-17-a"), initialPolicy)
            store.appendLive(profileA, entry(id = "d17b", timestamp = "2026-11-17 09:00:00", message = "day-17-b"), initialPolicy)
            store.appendLive(profileA, entry(id = "d18", timestamp = "2026-11-18 08:00:00", message = "day-18"), initialPolicy)

            store.applyPolicy(profileA, LogRetentionPolicy(retentionDays = 3, maxCount = 3))

            val remaining: List<StoredLogEntry> = store.currentEntries(profileA)
            assertEquals(listOf("day-17-a", "day-17-b", "day-18"), remaining.map { it.message })
        }

    @Test
    fun clearProfileLogsAndCleanupIsolateMultipleProfiles() =
        runTest {
            val baseDir: Path = tempFolder.newFolder("logs-clear").toPath()
            val root = HistoryStorageRoot(baseDir)
            val store = newStore(baseDir)
            val cleanup = FileProfileHistoryCleanup(storageRoot = root, logHistoryStore = store)
            val policy = LogRetentionPolicy()

            store.appendLive(profileA, entry(id = "a1", message = "a-msg"), policy)
            store.appendLive(profileB, entry(id = "b1", message = "b-msg"), policy)

            cleanup.deleteProfileHistory(profileA)

            assertTrue(store.currentEntries(profileA).isEmpty())
            assertFalse(Files.exists(root.profileDir(profileA)))
            assertEquals(listOf("b-msg"), store.currentEntries(profileB).map { it.message })
        }

    private fun entry(
        id: String,
        timestamp: String = "2026-11-18 10:00:00",
        level: String = "INFO",
        module: String = "core",
        message: String,
        display: String? = null,
    ): StoredLogEntry =
        StoredLogEntry(
            id = id,
            timestamp = timestamp,
            level = level,
            module = module,
            message = message,
            moduleDisplayName = display,
        )
}

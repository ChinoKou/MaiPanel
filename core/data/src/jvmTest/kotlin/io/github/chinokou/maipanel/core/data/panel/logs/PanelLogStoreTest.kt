package io.github.chinokou.maipanel.core.data.panel.logs

import androidx.room3.Transactor
import androidx.room3.useWriterConnection
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.testing.TestMaiPanelDatabase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 面板本体日志、强类型配置表、崩溃脱敏与短超时保护及游标分页测试（docs/ARCHITECTURE.md §8、§12）。 */
class PanelLogStoreTest {
    @get:Rule
    val temp: TemporaryFolder = TemporaryFolder()

    @Test
    fun capturesCrashStackTraceAsCriticalCrashRowWithoutSensitiveMessageText() {
        runBlocking {
            val dir = temp.newFolder("crash").toPath()
            val captured: PanelLogEntry
            TestMaiPanelDatabase.create(dir).use { db ->
                RoomPanelLogStore(db, clock = { 5_000L }).use { store ->
                    captured =
                        store.capture(
                            IllegalStateException("secret-token-value", IllegalArgumentException("secret-cause-value")),
                            "1.0-test",
                            threadId = 7L,
                        )
                    assertEquals("CRITICAL", captured.level)
                    assertTrue(captured.isCrash)
                    assertFalse(captured.message.contains("secret-token-value"))
                    assertFalse(captured.stackTrace.contains("secret-cause-value"))
                    assertTrue(captured.stackTrace.contains("IllegalStateException"))
                    assertTrue(captured.stackTrace.contains("IllegalArgumentException"))
                }
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                RoomPanelLogStore(reopenedDb).use { store ->
                    val entries = store.loadRecentEntries()
                    assertEquals(1, entries.size)
                    assertEquals(captured.id, entries.single().id)
                    assertTrue(entries.single().isCrash)
                    assertEquals("CRITICAL", entries.single().level)
                }
            }
        }
    }

    @Test
    fun crashCaptureReturnsPromptlyWhenWriteLockContended() {
        runBlocking {
            TestMaiPanelDatabase.create(temp.newFolder("crash-timeout").toPath()).use { db ->
                RoomPanelLogStore(db, clock = { 5_000L }, crashWriteTimeoutMillis = 50L).use { store ->
                    val lockEntered = CompletableDeferred<Unit>()
                    val releaseLock = CompletableDeferred<Unit>()
                    val blocker =
                        launch(Dispatchers.IO) {
                            db.room.useWriterConnection { transactor ->
                                transactor.withTransaction(Transactor.SQLiteTransactionType.IMMEDIATE) {
                                    lockEntered.complete(Unit)
                                    releaseLock.await()
                                }
                            }
                        }
                    lockEntered.await()
                    val startedNanos = System.nanoTime()
                    val entry = store.capture(RuntimeException("boom"), "1.0-test", threadId = 9L)
                    val elapsedMillis = (System.nanoTime() - startedNanos) / 1_000_000L
                    releaseLock.complete(Unit)
                    blocker.join()

                    assertTrue(entry.isCrash)
                    assertTrue(elapsedMillis < 1_000L, "崩溃写库超限时应尽快放弃而不阻塞进程，实际耗时 ${elapsedMillis}ms")
                    assertEquals(0, store.countTotal())
                }
            }
        }
    }

    @Test
    fun enqueueWritesBatchWithoutBlockingCallerAndNormalizesWarnLevel() {
        runBlocking {
            var now = 1_000L
            TestMaiPanelDatabase.create(temp.newFolder("async-batch").toPath()).use { db ->
                RoomPanelLogStore(
                    database = db,
                    clock = {
                        now += 10L
                        now
                    },
                    batchCoalesceMillis = 0L,
                ).use { store ->
                    assertTrue(store.enqueue("debug", "probe finished"))
                    assertTrue(store.enqueue("warn", "retry scheduled"))
                    assertTrue(store.enqueue("error", "handshake failed"))

                    val entries = store.loadRecentEntries(limit = 10)
                    assertEquals(3, entries.size)
                    assertEquals(listOf("DEBUG", "WARNING", "ERROR"), entries.map(PanelLogEntry::level))
                    assertTrue(entries.none(PanelLogEntry::isCrash))
                }
            }
        }
    }

    @Test
    fun boundedEnqueueKeepsNewestEntriesWhenOverCapacityAndClearDropsPending() {
        runBlocking {
            var now = 100L
            TestMaiPanelDatabase.create(temp.newFolder("overflow").toPath()).use { db ->
                RoomPanelLogStore(
                    database = db,
                    clock = { ++now },
                    batchCoalesceMillis = 5L,
                ).use { store ->
                    repeat(700) { index ->
                        assertTrue(store.enqueue("INFO", "msg-$index"))
                    }
                    val entries = store.loadRecentEntries(limit = 1_000)
                    assertTrue(entries.isNotEmpty())
                    assertEquals("msg-699", entries.last().message)

                    store.enqueue("INFO", "before-clear")
                    store.clear()
                    assertEquals(0, store.loadRecentEntries().size)
                }
            }
        }
    }

    @Test
    fun cursorPaginationReadsOlderPagesInOrderAndTracksRevisionAndHandlerActions() {
        runBlocking {
            var now = 1_000L
            TestMaiPanelDatabase.create(temp.newFolder("cursor-paging").toPath()).use { db ->
                RoomPanelLogStore(
                    database = db,
                    clock = {
                        now += 100L
                        now
                    },
                    batchCoalesceMillis = 0L,
                ).use { store ->
                    val initialRevision = store.revision.value
                    repeat(5) { index ->
                        store.record("INFO", "entry-$index")
                    }
                    assertTrue(store.revision.value > initialRevision)

                    val newestPage = store.loadPageBefore(beforeSeq = null, limit = 2)
                    assertEquals(5, newestPage.totalCount)
                    assertTrue(newestPage.hasMoreOlder)
                    assertEquals(listOf("entry-3", "entry-4"), newestPage.records.map { it.entry.message })

                    val middlePage =
                        store.loadPageBefore(
                            beforeSeq = newestPage.records.first().seq,
                            limit = 2,
                        )
                    assertTrue(middlePage.hasMoreOlder)
                    assertEquals(listOf("entry-1", "entry-2"), middlePage.records.map { it.entry.message })

                    val oldestPage =
                        store.loadPageBefore(
                            beforeSeq = middlePage.records.first().seq,
                            limit = 2,
                        )
                    assertFalse(oldestPage.hasMoreOlder)
                    assertEquals(listOf("entry-0"), oldestPage.records.map { it.entry.message })

                    val afterSeq = newestPage.records.last().seq
                    store.enqueue("ERROR", "entry-5")
                    store.flush()
                    val appended = store.loadNewerThan(afterSeq = afterSeq)
                    assertEquals(listOf("entry-5"), appended.map { it.entry.message })

                    val handler = PanelLogStorageDomainHandler(store)
                    assertEquals(6, handler.summary(null).recordCount)
                    val matched = handler.queryRecords(null, StorageRecordFilter(query = "entry-5"))
                    assertEquals(1, matched.size)
                    assertEquals(1, handler.deleteMatching(null, StorageRecordFilter(query = "entry-5")))
                    assertEquals(5, handler.countRecords(null))
                    handler.applyPolicy(null, DomainStoragePolicy(enabled = true, retentionDays = 14, maxCount = 2))
                    assertEquals(2, handler.countRecords(null))
                    assertEquals(2, handler.exportRecords(null).size)
                }
            }
        }
    }

    @Test
    fun panelLogsConfigStorePersistsTypedColumnsAndClampsBounds() {
        runBlocking {
            val dir = temp.newFolder("panel-logs-config").toPath()
            TestMaiPanelDatabase.create(dir).use { db ->
                val configStore = RoomPanelLogsConfigStore(db)
                assertEquals(PanelLogsConfig(), configStore.config.first())

                configStore.update {
                    PanelLogsConfig(
                        minLevel = "Error",
                        wrapMode = "SingleLineScroll",
                        fontSizeSp = 99,
                        lineSpacingDp = -4,
                    )
                }
                val saved = configStore.config.first()
                assertEquals("Error", saved.minLevel)
                assertEquals("SingleLineScroll", saved.wrapMode)
                assertEquals(PanelLogsLayoutLimits.MAX_FONT_SIZE_SP, saved.fontSizeSp)
                assertEquals(PanelLogsLayoutLimits.MIN_LINE_SPACING_DP, saved.lineSpacingDp)
            }

            TestMaiPanelDatabase.create(dir).use { reopenedDb ->
                val configStore = RoomPanelLogsConfigStore(reopenedDb)
                val restored = configStore.config.first()
                assertEquals("Error", restored.minLevel)
                assertEquals("SingleLineScroll", restored.wrapMode)
                assertEquals(PanelLogsLayoutLimits.MAX_FONT_SIZE_SP, restored.fontSizeSp)
                assertEquals(PanelLogsLayoutLimits.MIN_LINE_SPACING_DP, restored.lineSpacingDp)
            }
        }
    }
}

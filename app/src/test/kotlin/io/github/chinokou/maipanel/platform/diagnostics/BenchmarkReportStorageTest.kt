package io.github.chinokou.maipanel.platform.diagnostics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkConfig
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.data.diagnostics.BenchmarkReportCodec
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class BenchmarkReportStorageTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val codec = BenchmarkReportCodec()

    @Test
    fun checkpointBecomesInterruptedAndKeepsItsLastCompletedStep() =
        runTest {
            val store = store(StandardTestDispatcher(testScheduler))
            store.save(report("checkpoint").copy(status = BenchmarkStatus.Running, lastCompletedStepId = "settings-enter"))
            store.recoverInterrupted()
            val restored = requireNotNull(store.read("checkpoint"))
            assertEquals(BenchmarkStatus.Interrupted, restored.status)
            assertEquals("settings-enter", restored.lastCompletedStepId)
            assertEquals(BenchmarkStatus.Interrupted, store.history().single().status)
            assertFalse(File(context.filesDir, "diagnostics").exists())
        }

    @Test
    fun historyIsBoundedAndNewestReportRemainsAvailable() =
        runTest {
            val store = store(StandardTestDispatcher(testScheduler))
            repeat(25) { index ->
                store.save(report("retention-$index").copy(createdAtEpochMillis = index.toLong()))
            }
            val history = store.history()
            assertEquals(20, history.size)
            assertEquals("retention-24", history.first().id)
            assertNull(store.read("retention-0"))
        }

    @Test
    fun reportIdsCannotEscapePrivateDirectory() =
        runTest {
            val store = store(StandardTestDispatcher(testScheduler))
            assertFailsWith<IllegalArgumentException> { store.read("../profiles") }
            assertFailsWith<IllegalArgumentException> { store.save(report("a/b")) }
        }

    @Test
    fun failedCheckpointWriteRetainsPreviouslyCommittedReport() =
        runTest {
            val store = store(StandardTestDispatcher(testScheduler))
            val committed = report("failed-write").copy(status = BenchmarkStatus.Running, lastCompletedStepId = "step-a")
            store.save(committed)
            val pending = File(context.noBackupFilesDir, "diagnostics/reports/failed-write.json.pending")
            check(pending.mkdir())
            assertFailsWith<IOException> { store.save(committed.copy(lastCompletedStepId = "step-b")) }
            assertEquals(committed, store.read("failed-write"))
            assertFalse(pending.exists())
        }

    @Test
    fun incompleteAtomicWriteKeepsCheckpointAndInvalidJsonIsVisible() =
        runTest {
            val store = store(StandardTestDispatcher(testScheduler))
            store.save(report("atomic").copy(status = BenchmarkStatus.Running))
            val directory = File(context.noBackupFilesDir, "diagnostics/reports")
            val file = File(directory, "atomic.json")
            val pending = File(directory, "atomic.json.pending")
            pending.writeText("incomplete-write", Charsets.UTF_8)
            store.recoverInterrupted()
            assertEquals(BenchmarkStatus.Interrupted, store.read("atomic")?.status)
            assertFalse(pending.exists())
            file.writeText("broken-json", Charsets.UTF_8)
            assertFailsWith<IOException> { store.history() }
        }

    private fun store(dispatcher: CoroutineDispatcher): AndroidBenchmarkReportStore =
        AndroidBenchmarkReportStore(context, codec, FakeAppDispatchers(io = dispatcher, default = dispatcher))
}

private fun report(id: String): BenchmarkReport = BenchmarkReport(id, 1L, BenchmarkConfig(), BenchmarkStatus.Completed)

package io.github.chinokou.maipanel.platform.diagnostics

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportStore
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportSummary
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.summary
import io.github.chinokou.maipanel.core.data.diagnostics.BenchmarkReportCodec
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject
import javax.inject.Singleton

/** 报告保存在不参与备份的应用私有目录，阶段检查点同步完成后使用原子替换。 */
@Singleton
internal class AndroidBenchmarkReportStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val codec: BenchmarkReportCodec,
        private val dispatchers: AppDispatchers,
    ) : BenchmarkReportStore {
        private val directory: File = File(context.noBackupFilesDir, "diagnostics/reports")
        private val mutex: Mutex = Mutex()

        override suspend fun save(report: BenchmarkReport) {
            withContext(dispatchers.io) {
                mutex.withLock {
                    write(report)
                    prune()
                }
            }
        }

        override suspend fun read(id: String): BenchmarkReport? =
            withContext(dispatchers.io) {
                mutex.withLock {
                    val file: File = reportFile(id)
                    if (!file.exists()) null else readFile(file)
                }
            }

        override suspend fun history(): List<BenchmarkReportSummary> =
            withContext(dispatchers.io) {
                mutex.withLock {
                    reportFiles()
                        .map { file -> readFile(file).summary() }
                        .sortedByDescending { report -> report.createdAtEpochMillis }
                }
            }

        override suspend fun recoverInterrupted() {
            withContext(dispatchers.io) {
                mutex.withLock {
                    reportFiles().forEach { file ->
                        val report: BenchmarkReport = readFile(file)
                        if (report.status == BenchmarkStatus.Running) {
                            write(report.copy(status = BenchmarkStatus.Interrupted, reason = "Process ended before this run completed."))
                        }
                    }
                    directory.listFiles().orEmpty().filter { file -> file.name.endsWith(".json.pending") }.forEach { file ->
                        if (!file.delete()) throw IOException("Cannot remove an unfinished report write.")
                    }
                    prune()
                }
            }
        }

        private fun reportFile(id: String): File {
            requireSafeReportId(id)
            return File(directory, "$id.json")
        }

        private fun reportFiles(): List<File> {
            if (!directory.exists()) return emptyList()
            val files: Array<File> = directory.listFiles() ?: throw IOException("Cannot list benchmark reports.")
            return files.filter { file -> file.isFile && file.extension == "json" }
        }

        private fun readFile(file: File): BenchmarkReport {
            if (file.length() > MAX_REPORT_BYTES) {
                throw IOException("Benchmark report exceeds the storage limit: ${file.name}.")
            }
            val text: String = file.readText(Charsets.UTF_8)
            val report: BenchmarkReport =
                try {
                    codec.decode(text)
                } catch (_: SerializationException) {
                    throw IOException("Benchmark report could not be decoded: ${file.name}.")
                } catch (_: IllegalArgumentException) {
                    throw IOException("Benchmark report contains invalid data: ${file.name}.")
                }
            if (report.id != file.nameWithoutExtension) throw IOException("Benchmark report identity does not match its filename.")
            return report
        }

        private fun write(report: BenchmarkReport) {
            val bytes: ByteArray = codec.encode(report).toByteArray(Charsets.UTF_8)
            if (bytes.size > MAX_REPORT_BYTES) throw IOException("Benchmark report exceeds the storage limit.")
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create benchmark report directory.")
            val destination: File = reportFile(report.id)
            val temporary: File = File(directory, "${destination.name}.pending")
            try {
                FileOutputStream(temporary).use { stream ->
                    stream.write(bytes)
                    stream.fd.sync()
                }
                // 同目录原子替换失败时保留正式文件，并把文件系统不支持该操作的原因交给调用方。
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (error: IOException) {
                try {
                    Files.deleteIfExists(temporary.toPath())
                } catch (cleanup: IOException) {
                    error.addSuppressed(cleanup)
                }
                throw error
            }
        }

        private fun prune() {
            val candidates: List<File> = reportFiles()
            if (candidates.size <= MAX_REPORTS && candidates.sumOf { file -> file.length() } <= MAX_STORAGE_BYTES) return
            val files: List<File> = candidates.sortedByDescending { file -> readFile(file).createdAtEpochMillis }
            var total: Long = 0L
            files.forEachIndexed { index, file ->
                total += file.length()
                if (index >= MAX_REPORTS || total > MAX_STORAGE_BYTES) {
                    Files.delete(file.toPath())
                }
            }
        }
    }

internal fun requireSafeReportId(id: String) {
    require(id.matches(Regex("[A-Za-z0-9-]{1,96}"))) { "报告标识只能包含字母、数字与连字符" }
}

private const val MAX_REPORTS: Int = 20
private const val MAX_REPORT_BYTES: Int = 32 * 1024 * 1024
private const val MAX_STORAGE_BYTES: Long = 64L * 1024L * 1024L

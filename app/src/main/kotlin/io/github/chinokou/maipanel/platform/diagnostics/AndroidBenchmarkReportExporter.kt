package io.github.chinokou.maipanel.platform.diagnostics

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReport
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportExporter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkReportFormat
import io.github.chinokou.maipanel.core.data.diagnostics.BenchmarkReportCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** 系统分享只授权专用缓存目录中的一个报告文件。 */
@Singleton
internal class AndroidBenchmarkReportExporter
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val codec: BenchmarkReportCodec,
        private val dispatchers: AppDispatchers,
    ) : BenchmarkReportExporter {
        override suspend fun copy(
            report: BenchmarkReport,
            format: BenchmarkReportFormat,
        ) {
            val text: String =
                withContext(dispatchers.default) {
                    when (format) {
                        BenchmarkReportFormat.Readable -> codec.readable(report)
                        BenchmarkReportFormat.Json -> codec.clipboardJson(report)
                    }
                }
            if (text.toByteArray(Charsets.UTF_8).size > MAX_CLIPBOARD_BYTES) {
                throw IOException("Benchmark summary is too large for the clipboard; export the report file.")
            }
            withContext(Dispatchers.Main.immediate) {
                val clipboard: ClipboardManager = requireNotNull(context.getSystemService(ClipboardManager::class.java))
                try {
                    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.benchmark_report_label), text))
                } catch (_: SecurityException) {
                    throw IOException("The system denied clipboard access.")
                }
            }
        }

        override suspend fun share(report: BenchmarkReport) {
            val file: File =
                withContext(dispatchers.io) {
                    requireSafeReportId(report.id)
                    val directory: File = File(context.cacheDir, "diagnostics-export")
                    if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create report export directory.")
                    val destination: File = File(directory, "${report.id}.json")
                    destination.writeText(codec.encode(report), Charsets.UTF_8)
                    val files: Array<File> = directory.listFiles() ?: throw IOException("Cannot list report exports.")
                    files
                        .filter { candidate -> candidate != destination && candidate.isFile }
                        .sortedByDescending { candidate -> candidate.lastModified() }
                        .drop(MAX_PREVIOUS_EXPORTS)
                        .forEach { expired -> if (!expired.delete()) throw IOException("Cannot remove an expired report export.") }
                    destination
                }
            withContext(Dispatchers.Main.immediate) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.diagnostics.files", file)
                val send: Intent =
                    Intent(Intent.ACTION_SEND)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                send.clipData = ClipData.newRawUri(context.getString(R.string.benchmark_report_label), uri)
                val chooser: Intent =
                    Intent
                        .createChooser(send, context.getString(R.string.benchmark_report_share))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(chooser)
                } catch (_: ActivityNotFoundException) {
                    throw IOException("No app can share the benchmark report.")
                }
            }
        }
    }

private const val MAX_PREVIOUS_EXPORTS: Int = 4
private const val MAX_CLIPBOARD_BYTES: Int = 256 * 1024

package io.github.chinokou.maipanel.core.ui.export

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import io.github.chinokou.maipanel.core.common.platform.TextDocumentExporter
import io.github.chinokou.maipanel.core.common.platform.TextExportResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * 当前组合的文本文件导出能力（docs/ARCHITECTURE.md §11.5）。
 *
 * 由应用外壳通过 [rememberTextDocumentExporter] 提供，测试与预览可注入替身。
 */
public val LocalTextDocumentExporter: ProvidableCompositionLocal<TextDocumentExporter> =
    staticCompositionLocalOf {
        throw IllegalStateException("应用外壳必须提供 TextDocumentExporter（docs/ARCHITECTURE.md §11.5）")
    }

/** 预览环境使用的纯文本导出占位实现。 */
public object PreviewTextDocumentExporter : TextDocumentExporter {
    override suspend fun exportText(
        suggestedFileName: String,
        mimeType: String,
        content: String,
    ): TextExportResult = TextExportResult.Exported
}

/**
 * 基于系统文档创建器（SAF）的文本文件导出实现（docs/ARCHITECTURE.md §11.5）。
 *
 * 由用户手动选取保存位置并将文本按 UTF-8 写入目标文档；写入磁盘在 IO 调度器执行。
 */
@Composable
public fun rememberTextDocumentExporter(mimeType: String = MIME_TEXT_PLAIN): TextDocumentExporter {
    val context: Context = LocalContext.current
    val coordinator = remember { CreateDocumentCoordinator() }
    val launcher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(mimeType),
        ) { uri ->
            coordinator.complete(uri)
        }
    return remember(context, launcher) {
        TextDocumentExporter { suggestedFileName, _, content ->
            coordinator.export(
                context = context,
                suggestedFileName = suggestedFileName,
                content = content,
                launchPicker = { name -> launcher.launch(name) },
            )
        }
    }
}

private class CreateDocumentCoordinator {
    private val mutex: Mutex = Mutex()
    private var pendingUri: CompletableDeferred<Uri?>? = null

    fun complete(uri: Uri?) {
        pendingUri?.complete(uri)
    }

    suspend fun export(
        context: Context,
        suggestedFileName: String,
        content: String,
        launchPicker: (String) -> Unit,
    ): TextExportResult =
        mutex.withLock {
            val deferred: CompletableDeferred<Uri?> = CompletableDeferred()
            pendingUri = deferred
            try {
                launchPicker(suggestedFileName)
                val targetUri: Uri = deferred.await() ?: return@withLock TextExportResult.Cancelled
                val written: Boolean =
                    withContext(Dispatchers.IO) {
                        try {
                            context.contentResolver.openOutputStream(targetUri)?.use { stream ->
                                stream.write(content.toByteArray(Charsets.UTF_8))
                                stream.flush()
                            } != null
                        } catch (_: IOException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                    }
                if (written) TextExportResult.Exported else TextExportResult.Failed
            } finally {
                if (pendingUri === deferred) {
                    pendingUri = null
                }
            }
        }
}

private const val MIME_TEXT_PLAIN: String = "text/plain"

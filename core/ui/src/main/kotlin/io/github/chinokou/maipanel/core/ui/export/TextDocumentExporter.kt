package io.github.chinokou.maipanel.core.ui.export

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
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
        content: Sequence<String>,
    ): TextExportResult = TextExportResult.Exported
}

/**
 * 基于系统文档创建器（SAF）的文本文件导出实现（docs/ARCHITECTURE.md §11.5）。
 *
 * 每次导出按调用方传入的建议文件名与 MIME 类型打开系统保存弹窗，并将文本按 UTF-8 流式写入目标文档；
 * 磁盘写入在 IO 调度器执行。
 */
@Composable
public fun rememberTextDocumentExporter(defaultMimeType: String = MIME_TEXT_PLAIN): TextDocumentExporter {
    val context: Context = LocalContext.current
    val coordinator = remember { CreateDocumentCoordinator() }
    val launcher =
        rememberLauncherForActivityResult(
            contract = CreateDocumentWithMimeContract(),
        ) { uri ->
            coordinator.complete(uri)
        }
    return remember(context, launcher, defaultMimeType) {
        TextDocumentExporter { suggestedFileName, mimeType, content ->
            val resolvedMime: String = mimeType.trim().ifEmpty { defaultMimeType }
            coordinator.export(
                context = context,
                request = CreateDocumentRequest(suggestedFileName = suggestedFileName, mimeType = resolvedMime),
                content = content,
                launchPicker = { request -> launcher.launch(request) },
            )
        }
    }
}

private data class CreateDocumentRequest(
    val suggestedFileName: String,
    val mimeType: String,
)

private class CreateDocumentWithMimeContract : ActivityResultContract<CreateDocumentRequest, Uri?>() {
    override fun createIntent(
        context: Context,
        input: CreateDocumentRequest,
    ): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mimeType
            putExtra(Intent.EXTRA_TITLE, input.suggestedFileName)
        }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): Uri? = if (resultCode == Activity.RESULT_OK) intent?.data else null
}

private class CreateDocumentCoordinator {
    private val mutex: Mutex = Mutex()
    private var pendingUri: CompletableDeferred<Uri?>? = null

    fun complete(uri: Uri?) {
        pendingUri?.complete(uri)
    }

    suspend fun export(
        context: Context,
        request: CreateDocumentRequest,
        content: Sequence<String>,
        launchPicker: (CreateDocumentRequest) -> Unit,
    ): TextExportResult =
        mutex.withLock {
            val deferred: CompletableDeferred<Uri?> = CompletableDeferred()
            pendingUri = deferred
            try {
                launchPicker(request)
                val targetUri: Uri = deferred.await() ?: return@withLock TextExportResult.Cancelled
                val written: Boolean =
                    withContext(Dispatchers.IO) {
                        try {
                            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
                                var first = true
                                content.forEach { line ->
                                    if (!first) {
                                        writer.write('\n'.code)
                                    }
                                    writer.write(line)
                                    first = false
                                }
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

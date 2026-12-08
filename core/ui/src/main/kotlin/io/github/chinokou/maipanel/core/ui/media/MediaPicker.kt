package io.github.chinokou.maipanel.core.ui.media

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/** 从系统文件或相册选择器读取到的单条本地媒体项，与 Android `Uri` 解耦。 */
public data class PickedMediaItem(
    public val fileName: String,
    public val mimeType: String,
    public val bytes: ByteArray,
    public val sizeBytes: Long = bytes.size.toLong(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PickedMediaItem) return false
        return fileName == other.fileName &&
            mimeType == other.mimeType &&
            sizeBytes == other.sizeBytes &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result: Int = fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + sizeBytes.hashCode()
        return result
    }
}

/** 面向大文件上传的临时文件引用，由调用方在使用完成后删除 [file]。 */
public data class PickedTempFile(
    public val fileName: String,
    public val mimeType: String,
    public val file: File,
    public val sizeBytes: Long,
)

/** 二进制文档导出结果。 */
public enum class BinaryExportResult {
    Exported,
    Cancelled,
    Failed,
}

/** 面向 feature 层的媒体选择与二进制保存接口（docs/ARCHITECTURE.md §11.5）。 */
public interface MediaPicker {
    /** 选择一张或多张图片（受 [maxItems] 与 [maxBytesPerItem] 限制）。 */
    public suspend fun pickImages(
        maxItems: Int = 8,
        maxBytesPerItem: Long = DEFAULT_MAX_MEDIA_BYTES,
    ): List<PickedMediaItem>

    /** 选择一张单图（如头像或单个自定义表情）。 */
    public suspend fun pickSingleImage(maxBytes: Long = DEFAULT_MAX_MEDIA_BYTES): PickedMediaItem?

    /** 选择一个或多个任意类型文件。 */
    public suspend fun pickFiles(
        maxItems: Int = 6,
        maxBytesPerItem: Long = DEFAULT_MAX_FILE_BYTES,
    ): List<PickedMediaItem>

    /** 选择单个大文件并流式拷贝至应用私有缓存临时文件，避免一次性读入内存。 */
    public suspend fun pickFileToTempFile(maxBytes: Long = DEFAULT_MAX_TEMP_FILE_BYTES): PickedTempFile? = null

    /** 打开系统文档保存器写出二进制字节流。 */
    public suspend fun saveBinaryDocument(
        suggestedFileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): BinaryExportResult

    /** 打开系统文档保存器，将本机文件 [sourceFile] 流式拷贝至用户选定位置。 */
    public suspend fun saveFileToDocument(
        suggestedFileName: String,
        mimeType: String,
        sourceFile: File,
    ): BinaryExportResult = BinaryExportResult.Failed

    public companion object {
        public const val DEFAULT_MAX_MEDIA_BYTES: Long = 10L * 1024L * 1024L
        public const val DEFAULT_MAX_FILE_BYTES: Long = 25L * 1024L * 1024L
        public const val DEFAULT_MAX_TEMP_FILE_BYTES: Long = 512L * 1024L * 1024L
    }
}

/** 预览与默认占位使用的空实现。 */
public object PreviewMediaPicker : MediaPicker {
    override suspend fun pickImages(
        maxItems: Int,
        maxBytesPerItem: Long,
    ): List<PickedMediaItem> = emptyList()

    override suspend fun pickSingleImage(maxBytes: Long): PickedMediaItem? = null

    override suspend fun pickFiles(
        maxItems: Int,
        maxBytesPerItem: Long,
    ): List<PickedMediaItem> = emptyList()

    override suspend fun saveBinaryDocument(
        suggestedFileName: String,
        mimeType: String,
        bytes: ByteArray,
    ): BinaryExportResult = BinaryExportResult.Exported

    override suspend fun saveFileToDocument(
        suggestedFileName: String,
        mimeType: String,
        sourceFile: File,
    ): BinaryExportResult = BinaryExportResult.Exported
}

/** 当前组合的媒体与文件选择能力，由应用外壳通过 [rememberMediaPicker] 提供。 */
public val LocalMediaPicker: ProvidableCompositionLocal<MediaPicker> =
    staticCompositionLocalOf { PreviewMediaPicker }

/** 基于 Android SAF（`ACTION_OPEN_DOCUMENT` 与 `ACTION_CREATE_DOCUMENT`）构建 [MediaPicker]。 */
@Composable
public fun rememberMediaPicker(): MediaPicker {
    val context: Context = LocalContext.current
    val openCoordinator = remember { OpenDocumentsCoordinator() }
    val saveCoordinator = remember { SaveBinaryCoordinator() }

    val openLauncher =
        rememberLauncherForActivityResult(contract = OpenDocumentsContract()) { uris ->
            openCoordinator.complete(uris)
        }
    val saveLauncher =
        rememberLauncherForActivityResult(contract = CreateBinaryDocumentContract()) { uri ->
            saveCoordinator.complete(uri)
        }

    return remember(context, openLauncher, saveLauncher) {
        object : MediaPicker {
            override suspend fun pickImages(
                maxItems: Int,
                maxBytesPerItem: Long,
            ): List<PickedMediaItem> =
                openCoordinator.pick(
                    context = context,
                    request = OpenDocumentsRequest(mimeType = "image/*", allowMultiple = maxItems > 1),
                    maxItems = maxItems.coerceAtLeast(1),
                    maxBytesPerItem = maxBytesPerItem,
                    launch = openLauncher::launch,
                )

            override suspend fun pickSingleImage(maxBytes: Long): PickedMediaItem? =
                openCoordinator
                    .pick(
                        context = context,
                        request = OpenDocumentsRequest(mimeType = "image/*", allowMultiple = false),
                        maxItems = 1,
                        maxBytesPerItem = maxBytes,
                        launch = openLauncher::launch,
                    ).firstOrNull()

            override suspend fun pickFiles(
                maxItems: Int,
                maxBytesPerItem: Long,
            ): List<PickedMediaItem> =
                openCoordinator.pick(
                    context = context,
                    request = OpenDocumentsRequest(mimeType = "*/*", allowMultiple = maxItems > 1),
                    maxItems = maxItems.coerceAtLeast(1),
                    maxBytesPerItem = maxBytesPerItem,
                    launch = openLauncher::launch,
                )

            override suspend fun pickFileToTempFile(maxBytes: Long): PickedTempFile? =
                openCoordinator.pickToTempFile(
                    context = context,
                    request = OpenDocumentsRequest(mimeType = "*/*", allowMultiple = false),
                    maxBytes = maxBytes,
                    launch = openLauncher::launch,
                )

            override suspend fun saveBinaryDocument(
                suggestedFileName: String,
                mimeType: String,
                bytes: ByteArray,
            ): BinaryExportResult =
                saveCoordinator.save(
                    context = context,
                    request = SaveBinaryRequest(fileName = suggestedFileName, mimeType = mimeType.ifBlank { "application/octet-stream" }),
                    bytes = bytes,
                    launch = saveLauncher::launch,
                )

            override suspend fun saveFileToDocument(
                suggestedFileName: String,
                mimeType: String,
                sourceFile: File,
            ): BinaryExportResult =
                saveCoordinator.saveFile(
                    context = context,
                    request = SaveBinaryRequest(fileName = suggestedFileName, mimeType = mimeType.ifBlank { "application/octet-stream" }),
                    sourceFile = sourceFile,
                    launch = saveLauncher::launch,
                )
        }
    }
}

private data class OpenDocumentsRequest(
    val mimeType: String,
    val allowMultiple: Boolean,
)

private class OpenDocumentsContract : ActivityResultContract<OpenDocumentsRequest, List<Uri>>() {
    override fun createIntent(
        context: Context,
        input: OpenDocumentsRequest,
    ): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mimeType
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, input.allowMultiple)
        }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val results: MutableList<Uri> = ArrayList()
        val clip = intent.clipData
        if (clip != null) {
            for (index in 0 until clip.itemCount) {
                clip.getItemAt(index)?.uri?.let(results::add)
            }
        }
        intent.data?.let { single ->
            if (single !in results) results.add(single)
        }
        return results
    }
}

private data class SaveBinaryRequest(
    val fileName: String,
    val mimeType: String,
)

private class CreateBinaryDocumentContract : ActivityResultContract<SaveBinaryRequest, Uri?>() {
    override fun createIntent(
        context: Context,
        input: SaveBinaryRequest,
    ): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mimeType
            putExtra(Intent.EXTRA_TITLE, input.fileName)
        }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): Uri? = if (resultCode == Activity.RESULT_OK) intent?.data else null
}

private class OpenDocumentsCoordinator {
    private val mutex: Mutex = Mutex()
    private var pending: CompletableDeferred<List<Uri>>? = null

    fun complete(uris: List<Uri>) {
        pending?.complete(uris)
    }

    suspend fun pick(
        context: Context,
        request: OpenDocumentsRequest,
        maxItems: Int,
        maxBytesPerItem: Long,
        launch: (OpenDocumentsRequest) -> Unit,
    ): List<PickedMediaItem> =
        mutex.withLock {
            val deferred = CompletableDeferred<List<Uri>>()
            pending = deferred
            try {
                launch(request)
                val uris: List<Uri> = deferred.await().take(maxItems)
                if (uris.isEmpty()) return@withLock emptyList()
                withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri -> readPickedItem(context, uri, maxBytesPerItem) }
                }
            } finally {
                if (pending === deferred) pending = null
            }
        }

    suspend fun pickToTempFile(
        context: Context,
        request: OpenDocumentsRequest,
        maxBytes: Long,
        launch: (OpenDocumentsRequest) -> Unit,
    ): PickedTempFile? =
        mutex.withLock {
            val deferred = CompletableDeferred<List<Uri>>()
            pending = deferred
            try {
                launch(request)
                val uri: Uri = deferred.await().firstOrNull() ?: return@withLock null
                withContext(Dispatchers.IO) {
                    copyUriToTempFile(context = context, uri = uri, maxBytes = maxBytes)
                }
            } finally {
                if (pending === deferred) pending = null
            }
        }

    private fun copyUriToTempFile(
        context: Context,
        uri: Uri,
        maxBytes: Long,
    ): PickedTempFile? {
        return try {
            val resolver = context.contentResolver
            val mimeType: String = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = "upload.bin"
            var reportedSize = -1L
            val cursor: Cursor? = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx: Int = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                        displayName = c.getString(nameIdx)
                    }
                    val sizeIdx: Int = c.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                        reportedSize = c.getLong(sizeIdx)
                    }
                }
            }
            if (reportedSize > maxBytes) return null
            val cacheDir = File(context.cacheDir, "picked_transfers").apply { mkdirs() }
            val tempFile = File(cacheDir, "picked-${UUID.randomUUID()}.tmp")
            var written = 0L
            val copied =
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(STREAM_BUFFER_BYTES)
                        while (true) {
                            val read: Int = input.read(buffer)
                            if (read == -1) break
                            written += read
                            if (written > maxBytes) {
                                tempFile.delete()
                                return@copyUriToTempFile null
                            }
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                    true
                } ?: false
            if (!copied) {
                tempFile.delete()
                return null
            }
            PickedTempFile(
                fileName = displayName,
                mimeType = mimeType,
                file = tempFile,
                sizeBytes = written,
            )
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun readPickedItem(
        context: Context,
        uri: Uri,
        maxBytes: Long,
    ): PickedMediaItem? {
        return try {
            val resolver = context.contentResolver
            val mimeType: String = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = "attachment"
            var reportedSize = -1L
            val cursor: Cursor? = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx: Int = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                        displayName = c.getString(nameIdx)
                    }
                    val sizeIdx: Int = c.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                        reportedSize = c.getLong(sizeIdx)
                    }
                }
            }
            if (reportedSize > maxBytes) return null
            val bytes: ByteArray =
                resolver.openInputStream(uri)?.use { stream ->
                    val data: ByteArray = stream.readBytes()
                    if (data.size.toLong() > maxBytes) return null
                    data
                } ?: return null
            PickedMediaItem(
                fileName = displayName,
                mimeType = mimeType,
                bytes = bytes,
                sizeBytes = bytes.size.toLong(),
            )
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}

private class SaveBinaryCoordinator {
    private val mutex: Mutex = Mutex()
    private var pending: CompletableDeferred<Uri?>? = null

    fun complete(uri: Uri?) {
        pending?.complete(uri)
    }

    suspend fun save(
        context: Context,
        request: SaveBinaryRequest,
        bytes: ByteArray,
        launch: (SaveBinaryRequest) -> Unit,
    ): BinaryExportResult =
        mutex.withLock {
            val deferred = CompletableDeferred<Uri?>()
            pending = deferred
            try {
                launch(request)
                val target: Uri = deferred.await() ?: return@withLock BinaryExportResult.Cancelled
                val ok: Boolean =
                    withContext(Dispatchers.IO) {
                        try {
                            context.contentResolver.openOutputStream(target)?.use { out ->
                                out.write(bytes)
                                out.flush()
                            } != null
                        } catch (_: IOException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                    }
                if (ok) BinaryExportResult.Exported else BinaryExportResult.Failed
            } finally {
                if (pending === deferred) pending = null
            }
        }

    suspend fun saveFile(
        context: Context,
        request: SaveBinaryRequest,
        sourceFile: File,
        launch: (SaveBinaryRequest) -> Unit,
    ): BinaryExportResult =
        mutex.withLock {
            val deferred = CompletableDeferred<Uri?>()
            pending = deferred
            try {
                launch(request)
                val target: Uri = deferred.await() ?: return@withLock BinaryExportResult.Cancelled
                val ok: Boolean =
                    withContext(Dispatchers.IO) {
                        try {
                            context.contentResolver.openOutputStream(target)?.use { out ->
                                FileInputStream(sourceFile).use { input ->
                                    val buffer = ByteArray(STREAM_BUFFER_BYTES)
                                    while (true) {
                                        val read: Int = input.read(buffer)
                                        if (read == -1) break
                                        out.write(buffer, 0, read)
                                    }
                                    out.flush()
                                }
                            } != null
                        } catch (_: IOException) {
                            false
                        } catch (_: SecurityException) {
                            false
                        }
                    }
                if (ok) BinaryExportResult.Exported else BinaryExportResult.Failed
            } finally {
                if (pending === deferred) pending = null
            }
        }
}

private const val STREAM_BUFFER_BYTES: Int = 64 * 1024

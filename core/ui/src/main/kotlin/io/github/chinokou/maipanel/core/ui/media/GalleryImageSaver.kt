package io.github.chinokou.maipanel.core.ui.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** 按图片文件头部魔数推断 MIME 类型，避免服务端缺失或泛化 Content-Type 时误判后缀。 */
internal fun sniffImageMimeType(bytes: ByteArray): String? {
    if (bytes.size >= 6) {
        val isGif87 =
            bytes[0] == 0x47.toByte() &&
                bytes[1] == 0x49.toByte() &&
                bytes[2] == 0x46.toByte() &&
                bytes[3] == 0x38.toByte() &&
                (bytes[4] == 0x37.toByte() || bytes[4] == 0x39.toByte()) &&
                bytes[5] == 0x61.toByte()
        if (isGif87) return "image/gif"
    }
    if (bytes.size >= 8) {
        val isPng =
            bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() &&
                bytes[3] == 0x47.toByte()
        if (isPng) return "image/png"
    }
    if (bytes.size >= 3) {
        val isJpeg =
            bytes[0] == 0xFF.toByte() &&
                bytes[1] == 0xD8.toByte() &&
                bytes[2] == 0xFF.toByte()
        if (isJpeg) return "image/jpeg"
    }
    if (bytes.size >= 12) {
        val isRiff =
            bytes[0] == 0x52.toByte() &&
                bytes[1] == 0x49.toByte() &&
                bytes[2] == 0x46.toByte() &&
                bytes[3] == 0x46.toByte()
        val isWebp =
            bytes[8] == 0x57.toByte() &&
                bytes[9] == 0x45.toByte() &&
                bytes[10] == 0x42.toByte() &&
                bytes[11] == 0x50.toByte()
        if (isRiff && isWebp) return "image/webp"
    }
    return null
}

/** 根据 MIME 类型解析常见图片文件扩展名。 */
internal fun extensionForImageMime(mimeType: String?): String =
    when (mimeType?.substringBefore(';')?.trim()?.lowercase()) {
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        "image/jpeg", "image/jpg" -> "jpg"
        "image/bmp" -> "bmp"
        else -> "png"
    }

/**
 * 将原始图片字节无损写入系统相册（`Pictures/MaiPanel`），支持动态 GIF 与 WebP 原文件保存。
 *
 * 本项目 minSdk 29，通过 MediaStore `IS_PENDING` 原子写入，无需任何外置存储运行时权限。
 */
public suspend fun saveImageToGallery(
    context: Context,
    bytes: ByteArray,
    suggestedFileName: String,
    mimeType: String? = null,
): Boolean =
    withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) return@withContext false
        val resolvedMime: String =
            sniffImageMimeType(bytes)
                ?: mimeType?.substringBefore(';')?.trim()?.takeIf { it.startsWith("image/") }
                ?: "image/png"
        val ext: String = extensionForImageMime(resolvedMime)
        val cleanBase: String =
            suggestedFileName
                .trim()
                .substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9\\u4e00-\\u9fa5._-]"), "_")
                .trim('_')
                .take(48)
                .ifBlank { "maipanel_${System.currentTimeMillis()}" }
        val displayName = "$cleanBase.$ext"

        val resolver = context.applicationContext.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, resolvedMime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MaiPanel")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            val stream = resolver.openOutputStream(insertedUri) ?: return@withContext false
            stream.use { out ->
                out.write(bytes)
                out.flush()
            }
            val publishValues = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(insertedUri, publishValues, null, null)
            true
        } catch (_: IOException) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            false
        } catch (_: SecurityException) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            false
        } catch (_: IllegalArgumentException) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            false
        }
    }

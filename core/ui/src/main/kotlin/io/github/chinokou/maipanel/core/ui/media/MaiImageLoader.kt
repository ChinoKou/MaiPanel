package io.github.chinokou.maipanel.core.ui.media

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.gif.AnimatedImageDecoder
import coil3.key.Keyer
import coil3.request.Options
import coil3.request.bitmapConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.Path.Companion.toOkioPath
import java.io.File

/** 原始媒体文件字节与内容类型，供无损保存到系统相册等场景使用。 */
public data class RawMediaBytes(
    public val bytes: ByteArray,
    public val contentType: String? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RawMediaBytes) return false
        return contentType == other.contentType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + (contentType?.hashCode() ?: 0)
}

/**
 * 图片加载器（docs/ARCHITECTURE.md §11.6 第 11 条、§12）。
 *
 * 包一层 Coil 的 [ImageLoader]：`Mai*` 组件的公开签名只使用 Compose 基础类型与本项目类型（R10），
 * 外部平台层经 [createMaiImageLoader] 注入按会话鉴权的 [SessionMediaByteFetcher]，测试经 [LocalMaiImageLoader] 注入替身。
 */
public class MaiImageLoader internal constructor(
    internal val imageLoader: ImageLoader,
    private val sessionFetcher: SessionMediaByteFetcher? = null,
    internal val volatileBytesCache: VolatileRawBytesCache = VolatileRawBytesCache(),
) {
    /**
     * 启用或调整页面作用域的内存原始字节缓存容量（供列表/网格复用动图原图字节，避免来回滚动重复请求）。
     *
     * 仅缓存压缩后的原始文件字节，并同时受条目数上限 [maxEntries] 与总字节上限 [maxBytes] 约束。
     */
    public fun configureVolatileBytesCache(
        maxEntries: Int,
        maxBytes: Long = DEFAULT_VOLATILE_BYTES_CACHE_MAX_BYTES,
    ) {
        volatileBytesCache.configure(maxEntries = maxEntries, maxBytes = maxBytes)
    }

    /** 立即销毁页面作用域的内存原始字节缓存并释放所有字节引用。 */
    public fun clearVolatileBytesCache() {
        volatileBytesCache.clear()
    }

    /** 释放该加载器占用的内存缓存与协程资源；会话切换或关闭时由宿主调用。 */
    public fun shutdown() {
        volatileBytesCache.clear()
        imageLoader.shutdown()
    }

    /**
     * 读取指定 [MediaSource] 的原始字节（完整保留动态 GIF/WebP 原文件，不经位图重编码）。
     * 依次尝试内存字节缓存、实例磁盘缓存，未命中时再经会话拉取器获取并写入缓存。
     */
    public suspend fun loadRawBytes(source: MediaSource): RawMediaBytes? =
        when (source) {
            is MediaSource.Inline -> {
                RawMediaBytes(
                    bytes = source.bytes,
                    contentType = source.contentType.takeIf(String::isNotBlank) ?: sniffImageMimeType(source.bytes),
                )
            }

            is MediaSource.SessionPath -> {
                runCatching {
                    resolveSessionPathBytes(
                        data = source,
                        diskCache = imageLoader.diskCache,
                        fetcher = sessionFetcher,
                        volatileBytesCache = volatileBytesCache,
                        readMemory = true,
                        writeMemory = true,
                        readDisk = true,
                        writeDisk = true,
                    ).raw
                }.getOrNull()
            }
        }
}

/** 按会话路径拉取图片字节的结果。 */
public sealed interface SessionMediaFetchResult {
    /** 成功获取图片字节与内容类型。 */
    public data class Loaded(
        public val bytes: ByteArray,
        public val contentType: String? = null,
    ) : SessionMediaFetchResult {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Loaded) return false
            return contentType == other.contentType && bytes.contentEquals(other.bytes)
        }

        override fun hashCode(): Int = 31 * bytes.contentHashCode() + (contentType?.hashCode() ?: 0)
    }

    /** 服务端明确返回无头像或不支持（例如 `/api/webui/avatar` 返回 204），头像组件应静默呈现默认占位。 */
    public data object NotAvailable : SessionMediaFetchResult

    /** 拉取或网络失败。 */
    public data class Failed(
        public val reason: String,
    ) : SessionMediaFetchResult
}

/**
 * 供 `app/platform/image` 注入的会话媒体字节拉取器（docs/ARCHITECTURE.md §12 第 1 条）。
 *
 * Coil 与缓存细节留在 `core:ui` 内部，平台层仅负责使用当前会话的 OkHttp 连接执行鉴权拉取。
 */
public fun interface SessionMediaByteFetcher {
    public suspend fun fetch(source: MediaSource.SessionPath): SessionMediaFetchResult
}

/** 表示远端明确不存在图片资源（例如头像 204），供组件区分静默占位与真实错误。 */
public class MediaUnavailableException(
    message: String = "媒体资源不存在",
) : IllegalStateException(message)

/**
 * 构建绑定到指定会话的 [MaiImageLoader]（docs/ARCHITECTURE.md §12 第 1 条）。
 *
 * @param context Android 应用上下文。
 * @param fetcher 按当前 `BackendSession` 拉取 [MediaSource.SessionPath] 字节的实现。
 * @param cacheDirectory 可选的实例隔离磁盘缓存目录（例如 `cacheDir/session_images/<profileId>`）。
 */
public fun createMaiImageLoader(
    context: Context,
    fetcher: SessionMediaByteFetcher,
    cacheDirectory: File? = null,
): MaiImageLoader {
    val appContext: Context = context.applicationContext
    val volatileBytesCache = VolatileRawBytesCache()
    val builder: ImageLoader.Builder =
        ImageLoader
            .Builder(appContext)
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .components {
                // minSdk 29 >= API 28，使用系统原生 ImageDecoder 解码动态 GIF / WebP / HEIF。
                add(AnimatedImageDecoder.Factory())
                add(SessionPathKeyer)
                add(SessionPathFetcherFactory(fetcher = fetcher, volatileBytesCache = volatileBytesCache))
            }
    if (cacheDirectory != null) {
        builder.diskCache {
            DiskCache
                .Builder()
                .directory(cacheDirectory.toOkioPath())
                .maxSizeBytes(DEFAULT_DISK_CACHE_BYTES)
                .build()
        }
    }
    return MaiImageLoader(
        imageLoader = builder.build(),
        sessionFetcher = fetcher,
        volatileBytesCache = volatileBytesCache,
    )
}

internal fun sessionPathCacheKey(data: MediaSource.SessionPath): String {
    if (data.query.isEmpty()) return data.path
    val queryString: String = data.query.joinToString("&") { (k, v) -> "$k=$v" }
    return "${data.path}?$queryString"
}

private object SessionPathKeyer : Keyer<MediaSource.SessionPath> {
    override fun key(
        data: MediaSource.SessionPath,
        options: Options,
    ): String = sessionPathCacheKey(data)
}

internal class SessionPathFetcherFactory(
    private val fetcher: SessionMediaByteFetcher,
    private val volatileBytesCache: VolatileRawBytesCache,
) : Fetcher.Factory<MediaSource.SessionPath> {
    override fun create(
        data: MediaSource.SessionPath,
        options: Options,
        imageLoader: ImageLoader,
    ): Fetcher =
        Fetcher {
            fetchSessionPathBytes(
                data = data,
                options = options,
                diskCache = imageLoader.diskCache,
                fetcher = fetcher,
                volatileBytesCache = volatileBytesCache,
            )
        }
}

internal data class SessionPathResolvedBytes(
    val raw: RawMediaBytes,
    val dataSource: DataSource,
)

internal suspend fun fetchSessionPathBytes(
    data: MediaSource.SessionPath,
    options: Options,
    diskCache: DiskCache?,
    fetcher: SessionMediaByteFetcher,
    volatileBytesCache: VolatileRawBytesCache,
): FetchResult {
    val resolved =
        resolveSessionPathBytes(
            data = data,
            diskCache = diskCache,
            fetcher = fetcher,
            volatileBytesCache = volatileBytesCache,
            readMemory = options.memoryCachePolicy.readEnabled,
            writeMemory = options.memoryCachePolicy.writeEnabled,
            readDisk = options.diskCachePolicy.readEnabled,
            writeDisk = options.diskCachePolicy.writeEnabled,
        )
    val buffer = Buffer().write(resolved.raw.bytes)
    return SourceFetchResult(
        source = ImageSource(source = buffer, fileSystem = options.fileSystem),
        mimeType = resolved.raw.contentType,
        dataSource = resolved.dataSource,
    )
}

internal suspend fun resolveSessionPathBytes(
    data: MediaSource.SessionPath,
    diskCache: DiskCache?,
    fetcher: SessionMediaByteFetcher?,
    volatileBytesCache: VolatileRawBytesCache,
    readMemory: Boolean = true,
    writeMemory: Boolean = true,
    readDisk: Boolean = true,
    writeDisk: Boolean = true,
): SessionPathResolvedBytes {
    val key = sessionPathCacheKey(data)

    // 1. 优先命中页面作用域的内存原始字节缓存（动图滑出后再滑回可直接零 I/O 解码）
    if (readMemory) {
        volatileBytesCache.get(key)?.let { cached ->
            return SessionPathResolvedBytes(raw = cached, dataSource = DataSource.MEMORY)
        }
    }

    // 2. 其次命中实例隔离的磁盘缓存，并按需回填内存字节缓存
    if (readDisk) {
        readFromDiskCache(diskCache, key)?.let { cached ->
            if (writeMemory) {
                volatileBytesCache.put(key, cached)
            }
            return SessionPathResolvedBytes(raw = cached, dataSource = DataSource.DISK)
        }
    }

    // 3. 均未命中时通过会话连接发起网络请求，并回写内存字节缓存与磁盘缓存
    val activeFetcher = fetcher ?: throw MediaUnavailableException("会话媒体拉取器未配置")
    return when (val result: SessionMediaFetchResult = activeFetcher.fetch(data)) {
        is SessionMediaFetchResult.Loaded -> {
            val mimeType = result.contentType ?: sniffImageMimeType(result.bytes)
            val raw = RawMediaBytes(bytes = result.bytes, contentType = mimeType)
            if (writeMemory) {
                volatileBytesCache.put(key, raw)
            }
            if (writeDisk) {
                writeToDiskCache(diskCache, key, result.bytes)
            }
            SessionPathResolvedBytes(raw = raw, dataSource = DataSource.NETWORK)
        }

        SessionMediaFetchResult.NotAvailable -> {
            throw MediaUnavailableException("资源不可用")
        }

        is SessionMediaFetchResult.Failed -> {
            throw IllegalStateException(result.reason)
        }
    }
}

private suspend fun readFromDiskCache(
    diskCache: DiskCache?,
    key: String,
): RawMediaBytes? {
    if (diskCache == null) return null
    val bytes =
        withContext(Dispatchers.IO) {
            runCatching {
                diskCache.openSnapshot(key)?.use { snapshot ->
                    diskCache.fileSystem.read(snapshot.data) { readByteArray() }
                }
            }.getOrNull()
        } ?: return null
    if (bytes.isEmpty()) return null
    return RawMediaBytes(bytes = bytes, contentType = sniffImageMimeType(bytes))
}

private suspend fun writeToDiskCache(
    diskCache: DiskCache?,
    key: String,
    bytes: ByteArray,
) {
    if (diskCache == null || bytes.isEmpty()) return
    withContext(Dispatchers.IO) {
        val editor = diskCache.openEditor(key) ?: return@withContext
        val succeeded =
            runCatching {
                diskCache.fileSystem.write(editor.data) { write(bytes) }
                editor.commit()
            }.isSuccess
        if (!succeeded) {
            runCatching { editor.abort() }
        }
    }
}

/**
 * 线程安全的页面级原始媒体字节 LRU 缓存。
 *
 * 默认关闭（上限为 0）；进入高密度动图页面时按「3 倍单页数量 + 总字节上限」启用，离开页面时立即 [clear] 释放内存。
 */
internal class VolatileRawBytesCache {
    private val lock: Any = Any()
    private val entries: LinkedHashMap<String, RawMediaBytes> = LinkedHashMap(16, 0.75f, true)
    private var maxEntries: Int = 0
    private var maxBytes: Long = DEFAULT_VOLATILE_BYTES_CACHE_MAX_BYTES
    private var currentBytes: Long = 0L

    fun configure(
        maxEntries: Int,
        maxBytes: Long = DEFAULT_VOLATILE_BYTES_CACHE_MAX_BYTES,
    ) {
        synchronized(lock) {
            this.maxEntries = maxEntries.coerceAtLeast(0)
            this.maxBytes = maxBytes.coerceAtLeast(0L)
            if (this.maxEntries == 0 || this.maxBytes == 0L) {
                entries.clear()
                currentBytes = 0L
            } else {
                evictOverflowLocked()
            }
        }
    }

    fun get(key: String): RawMediaBytes? = synchronized(lock) { entries[key] }

    fun put(
        key: String,
        value: RawMediaBytes,
    ) {
        val size = value.bytes.size.toLong()
        if (size <= 0L) return
        synchronized(lock) {
            if (maxEntries <= 0 || maxBytes <= 0L) return
            if (size > maxBytes || size > MAX_SINGLE_VOLATILE_ENTRY_BYTES) return
            val previous = entries.put(key, value)
            if (previous != null) {
                currentBytes -= previous.bytes.size.toLong()
            }
            currentBytes += size
            evictOverflowLocked()
        }
    }

    fun clear() {
        synchronized(lock) {
            entries.clear()
            currentBytes = 0L
            maxEntries = 0
        }
    }

    fun entryCount(): Int = synchronized(lock) { entries.size }

    fun byteCount(): Long = synchronized(lock) { currentBytes }

    private fun evictOverflowLocked() {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext() && (entries.size > maxEntries || currentBytes > maxBytes)) {
            val eldest = iterator.next()
            currentBytes -=
                eldest.value.bytes.size
                    .toLong()
            iterator.remove()
        }
        if (currentBytes < 0L) {
            currentBytes = 0L
        }
    }
}

/**
 * 当前组合的图片加载器。
 *
 * 由页面在组合中提供；没有提供时读取默认值属于装配缺陷，抛出 `IllegalStateException`。
 */
public val LocalMaiImageLoader: ProvidableCompositionLocal<MaiImageLoader> =
    staticCompositionLocalOf {
        throw IllegalStateException("页面必须提供 MaiImageLoader（docs/ARCHITECTURE.md §11.6）")
    }

private val sharedLock: Any = Any()

private var sharedImageLoader: MaiImageLoader? = null

/**
 * 取得进程内共享的离线内联图片加载器（docs/ARCHITECTURE.md §11.6 第 11 条）。
 *
 * 内联字节只需要 `coil-compose`，不引入网络构件。生产界面在会话就绪后由应用外壳通过
 * [createMaiImageLoader] 提供支持会话路径的加载器。
 */
@Composable
public fun rememberMaiImageLoader(): MaiImageLoader {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        synchronized(sharedLock) {
            sharedImageLoader ?: MaiImageLoader(
                imageLoader =
                    ImageLoader
                        .Builder(context)
                        .bitmapConfig(Bitmap.Config.ARGB_8888)
                        .components {
                            add(AnimatedImageDecoder.Factory())
                        }.build(),
            ).also { loader -> sharedImageLoader = loader }
        }
    }
}

private const val DEFAULT_DISK_CACHE_BYTES: Long = 96L * 1024L * 1024L
private const val DEFAULT_VOLATILE_BYTES_CACHE_MAX_BYTES: Long = 64L * 1024L * 1024L
private const val MAX_SINGLE_VOLATILE_ENTRY_BYTES: Long = 16L * 1024L * 1024L

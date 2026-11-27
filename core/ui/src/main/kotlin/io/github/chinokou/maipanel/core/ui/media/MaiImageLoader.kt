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
import coil3.key.Keyer
import coil3.request.Options
import coil3.request.bitmapConfig
import okio.Buffer
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * 图片加载器（docs/ARCHITECTURE.md §11.6 第 11 条、§12）。
 *
 * 包一层 Coil 的 [ImageLoader]：`Mai*` 组件的公开签名只使用 Compose 基础类型与本项目类型（R10），
 * 外部平台层经 [createMaiImageLoader] 注入按会话鉴权的 [SessionMediaByteFetcher]，测试经 [LocalMaiImageLoader] 注入替身。
 */
public class MaiImageLoader internal constructor(
    internal val imageLoader: ImageLoader,
) {
    /** 释放该加载器占用的内存缓存与协程资源；会话切换或关闭时由宿主调用。 */
    public fun shutdown() {
        imageLoader.shutdown()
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
    val builder: ImageLoader.Builder =
        ImageLoader
            .Builder(appContext)
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .components {
                add(SessionPathKeyer)
                add(SessionPathFetcherFactory(fetcher))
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
    return MaiImageLoader(imageLoader = builder.build())
}

private object SessionPathKeyer : Keyer<MediaSource.SessionPath> {
    override fun key(
        data: MediaSource.SessionPath,
        options: Options,
    ): String {
        if (data.query.isEmpty()) return data.path
        val queryString: String = data.query.joinToString("&") { (k, v) -> "$k=$v" }
        return "${data.path}?$queryString"
    }
}

private class SessionPathFetcherFactory(
    private val fetcher: SessionMediaByteFetcher,
) : Fetcher.Factory<MediaSource.SessionPath> {
    override fun create(
        data: MediaSource.SessionPath,
        options: Options,
        imageLoader: ImageLoader,
    ): Fetcher =
        Fetcher {
            when (val result: SessionMediaFetchResult = fetcher.fetch(data)) {
                is SessionMediaFetchResult.Loaded -> {
                    val buffer = Buffer().write(result.bytes)
                    SourceFetchResult(
                        source = ImageSource(source = buffer, fileSystem = options.fileSystem),
                        mimeType = result.contentType,
                        dataSource = DataSource.NETWORK,
                    )
                }

                SessionMediaFetchResult.NotAvailable -> {
                    throw MediaUnavailableException("资源不可用")
                }

                is SessionMediaFetchResult.Failed -> {
                    throw IllegalStateException(result.reason)
                }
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
                        .build(),
            ).also { loader -> sharedImageLoader = loader }
        }
    }
}

private const val DEFAULT_DISK_CACHE_BYTES: Long = 32L * 1024L * 1024L

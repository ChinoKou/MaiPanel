package io.github.chinokou.maipanel.platform.image

import android.content.Context
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.session.BackendSession
import io.github.chinokou.maipanel.core.network.session.PlatformAdapterApi
import io.github.chinokou.maipanel.core.network.session.platformCallFactory
import io.github.chinokou.maipanel.core.ui.media.MaiImageLoader
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.core.ui.media.SessionMediaByteFetcher
import io.github.chinokou.maipanel.core.ui.media.SessionMediaFetchResult
import io.github.chinokou.maipanel.core.ui.media.createMaiImageLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * 为当前 [BackendSession] 构建按会话鉴权的图片加载器（docs/ARCHITECTURE.md §12 第 1 条）。
 *
 * 复用当前会话的 OkHttp [Call.Factory]（自动携带 `maibot_session` Cookie、同源检查与证书固定策略），
 * 并在磁盘上按实例档案分目录隔离缓存。
 */
internal object SessionImageLoaderFactory {
    @OptIn(PlatformAdapterApi::class)
    fun create(
        context: Context,
        profileId: String,
        session: BackendSession,
        dispatchers: AppDispatchers,
    ): MaiImageLoader {
        val callFactory: Call.Factory = session.platformCallFactory()
        val endpoint: ServerEndpoint = session.endpoint
        val cacheDir: File = cacheDirectoryFor(context = context, profileId = profileId)
        val fetcher =
            SessionMediaByteFetcher { source ->
                fetchMediaBytes(
                    callFactory = callFactory,
                    endpoint = endpoint,
                    source = source,
                    dispatchers = dispatchers,
                )
            }
        return createMaiImageLoader(
            context = context,
            fetcher = fetcher,
            cacheDirectory = cacheDir,
        )
    }

    /** 清理指定实例的磁盘图片缓存目录（实例删除时调用）。 */
    fun clearProfileCache(
        context: Context,
        profileId: String,
    ) {
        val dir: File = cacheDirectoryFor(context = context, profileId = profileId)
        runCatching { dir.deleteRecursively() }
    }

    private fun cacheDirectoryFor(
        context: Context,
        profileId: String,
    ): File {
        val safeId: String = profileId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(File(context.cacheDir, "session_images"), safeId)
    }

    private suspend fun fetchMediaBytes(
        callFactory: Call.Factory,
        endpoint: ServerEndpoint,
        source: MediaSource.SessionPath,
        dispatchers: AppDispatchers,
    ): SessionMediaFetchResult =
        withContext(dispatchers.io) {
            val url: HttpUrl = buildUrl(endpoint = endpoint, source = source)
            var attempt = 0
            while (attempt <= MAX_ACCEPTED_RETRIES) {
                val request: Request =
                    Request
                        .Builder()
                        .url(url)
                        .get()
                        .build()
                try {
                    callFactory.newCall(request).execute().use { response ->
                        when (response.code) {
                            200 -> {
                                val bytes: ByteArray = response.body.bytes()
                                val contentType: String? = response.header("Content-Type")
                                return@withContext SessionMediaFetchResult.Loaded(
                                    bytes = bytes,
                                    contentType = contentType,
                                )
                            }

                            204 -> {
                                // `/api/webui/avatar` 在无头像或平台不支持时返回 204，静默交由头像组件渲染占位。
                                return@withContext SessionMediaFetchResult.NotAvailable
                            }

                            202 -> {
                                // `/api/webui/emoji/{id}/thumbnail` 生成缩略图时返回 202，按 Retry-After 延迟重试。
                                if (attempt >= MAX_ACCEPTED_RETRIES) {
                                    return@withContext SessionMediaFetchResult.Failed("缩略图仍在生成中")
                                }
                                val retrySeconds: Long =
                                    response
                                        .header("Retry-After")
                                        ?.trim()
                                        ?.toLongOrNull()
                                        ?.coerceIn(1L, 5L)
                                        ?: DEFAULT_RETRY_AFTER_SECONDS
                                attempt += 1
                                delay(retrySeconds * 1_000L)
                            }

                            else -> {
                                return@withContext SessionMediaFetchResult.Failed("HTTP ${response.code}")
                            }
                        }
                    }
                } catch (error: IOException) {
                    return@withContext SessionMediaFetchResult.Failed(error.message ?: "网络请求失败")
                }
            }
            SessionMediaFetchResult.Failed("媒体加载超时")
        }

    private fun buildUrl(
        endpoint: ServerEndpoint,
        source: MediaSource.SessionPath,
    ): HttpUrl {
        val schemeName: String =
            when (endpoint.scheme) {
                Scheme.Http -> "http"
                Scheme.Https -> "https"
            }
        val builder: HttpUrl.Builder =
            HttpUrl
                .Builder()
                .scheme(schemeName)
                .host(endpoint.host)
                .port(endpoint.port)
        val combinedPath: String = endpoint.basePath.trimEnd('/') + source.path
        combinedPath
            .split('/')
            .filter { segment -> segment.isNotEmpty() }
            .forEach { segment -> builder.addPathSegment(segment) }
        source.query.forEach { (key, value) ->
            builder.addQueryParameter(key, value)
        }
        return builder.build()
    }

    private const val MAX_ACCEPTED_RETRIES: Int = 3
    private const val DEFAULT_RETRY_AFTER_SECONDS: Long = 1L
}

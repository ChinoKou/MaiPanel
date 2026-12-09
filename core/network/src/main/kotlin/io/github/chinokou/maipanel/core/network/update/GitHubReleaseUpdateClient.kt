package io.github.chinokou.maipanel.core.network.update

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.result.NetworkFailure
import io.github.chinokou.maipanel.core.common.result.RequestSummary
import io.github.chinokou.maipanel.core.common.update.AppUpdateCandidate
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateChecker
import io.github.chinokou.maipanel.core.common.update.MirrorProbeResult
import io.github.chinokou.maipanel.core.common.update.UpdateApkAsset
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.contract.compat.CoreSupport
import io.github.chinokou.maipanel.core.contract.compat.CoreVersion
import io.github.chinokou.maipanel.core.contract.update.AppReleaseVersion
import io.github.chinokou.maipanel.core.contract.update.ParsedReleaseManifest
import io.github.chinokou.maipanel.core.contract.update.ReleaseManifestParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 独立于实例会话的 GitHub Release 更新检查与 APK 下载客户端（docs/ARCHITECTURE.md R5、R11）。
 *
 * - 通过 GitHub Releases 固定资产链接读取 `release-manifest.json`，规避 `api.github.com` 匿名限流；
 * - 支持对已启用的官方源与镜像源进行分批短超时并发竞速，首个返回合法清单的源立即胜出并取消其余请求；
 * - 下载 APK 时按胜出源优先顺序流式写入临时文件并强制校验 SHA-256，校验失败自动删除并切换下一个源；
 * - 不携带任何 MaiBot 凭证，且与 `BackendSession` 完全隔离。
 */
public class GitHubReleaseUpdateClient(
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val manifestUrlProvider: (AppUpdateChannel) -> String = ::defaultManifestUrl,
    private val assetUrlProvider: (tagName: String, fileName: String) -> String = ::defaultAssetUrl,
    private val connectivityProbeUrlProvider: () -> String = ::defaultConnectivityProbeUrl,
    private val probeConnectTimeoutMillis: Long = DEFAULT_PROBE_CONNECT_TIMEOUT_MS,
    private val probeReadTimeoutMillis: Long = DEFAULT_PROBE_READ_TIMEOUT_MS,
    private val probeCallTimeoutMillis: Long = DEFAULT_PROBE_CALL_TIMEOUT_MS,
    private val downloadConnectTimeoutMillis: Long = DEFAULT_DOWNLOAD_CONNECT_TIMEOUT_MS,
    private val downloadReadTimeoutMillis: Long = DEFAULT_DOWNLOAD_READ_TIMEOUT_MS,
    private val raceBatchSize: Int = DEFAULT_RACE_BATCH_SIZE,
    private val requireHttpsMirrors: Boolean = true,
) : AppUpdateChecker {
    private val lastWinningMirrorId: AtomicReference<String?> = AtomicReference<String?>(null)

    private val probeClient: OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(probeConnectTimeoutMillis, TimeUnit.MILLISECONDS)
            .readTimeout(probeReadTimeoutMillis, TimeUnit.MILLISECONDS)
            .callTimeout(probeCallTimeoutMillis, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

    private val downloadClient: OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(downloadConnectTimeoutMillis, TimeUnit.MILLISECONDS)
            .readTimeout(downloadReadTimeoutMillis, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

    override suspend fun check(
        channel: AppUpdateChannel,
        currentVersion: AppVersion,
        supportedAbis: List<String>,
        mirrors: List<UpdateMirror>,
        serverCoreVersion: String?,
    ): AppUpdateCheckResult =
        withContext(dispatchers.io) {
            val orderedMirrors: List<UpdateMirror> = prepareCandidates(mirrors)
            val targetUrl: String = manifestUrlProvider(channel)
            val batchSize: Int = raceBatchSize.coerceAtLeast(1)
            val failureReasons: MutableList<String> = mutableListOf()

            var winner: ManifestFetchSuccess? = null
            for (batch in orderedMirrors.chunked(batchSize)) {
                val batchOutcome: BatchRaceOutcome = raceManifestBatch(batch = batch, targetUrl = targetUrl, expectedChannel = channel)
                if (batchOutcome.winner != null) {
                    winner = batchOutcome.winner
                    break
                }
                failureReasons += batchOutcome.errors
            }

            val resolved: ManifestFetchSuccess =
                winner
                    ?: return@withContext AppUpdateCheckResult.Failed(
                        message = "无法获取更新清单，已尝试 ${orderedMirrors.size} 个源均失败",
                        detail = failureReasons.take(4).joinToString("；"),
                    )

            lastWinningMirrorId.set(resolved.mirror.id)
            val manifest: ParsedReleaseManifest = resolved.manifest
            val selectedAsset: UpdateApkAsset =
                manifest.selectAssetForAbis(supportedAbis)
                    ?: return@withContext AppUpdateCheckResult.Failed(
                        message = "新版本清单未包含适配当前设备的安装包",
                    )

            val remoteVersionCode: Long = selectedAsset.versionCode.takeIf { it > 0L } ?: manifest.versionCode
            val isNewer: Boolean =
                AppReleaseVersion.isRemoteNewer(
                    currentVersionName = currentVersion.name,
                    currentVersionCode = currentVersion.code,
                    remoteVersionName = manifest.versionName,
                    remoteVersionCode = remoteVersionCode,
                )
            if (!isNewer) {
                return@withContext AppUpdateCheckResult.UpToDate(
                    channel = channel,
                    latestVersionName = manifest.versionName,
                    sourceMirrorName = resolved.mirror.name,
                )
            }

            val parsedServerCore: CoreVersion? = serverCoreVersion?.let(CoreVersion::parse)
            val coversServerCore: Boolean? =
                parsedServerCore?.let { coreVer ->
                    manifest.coreCompatibility.classify(coreVer) == CoreSupport.Supported
                }

            val officialApkUrl: String = assetUrlProvider(manifest.tagName, selectedAsset.fileName)
            val resolvedDownloadUrl: String = resolved.mirror.rewriteUrl(officialApkUrl)
            AppUpdateCheckResult.UpdateAvailable(
                candidate =
                    AppUpdateCandidate(
                        channel = manifest.channel,
                        versionName = manifest.versionName,
                        versionCode = remoteVersionCode,
                        tagName = manifest.tagName,
                        commitSha = manifest.commitSha,
                        publishedAt = manifest.publishedAt,
                        releaseUrl = manifest.releaseUrl,
                        releaseNotes = manifest.releaseNotes,
                        coreCompatibility = manifest.coreCompatibilitySummary(),
                        selectedAsset = selectedAsset,
                        downloadUrl = resolvedDownloadUrl,
                        officialDownloadUrl = officialApkUrl,
                        sourceMirrorId = resolved.mirror.id,
                        sourceMirrorName = resolved.mirror.name,
                        coversServerCoreVersion = coversServerCore,
                    ),
            )
        }

    override suspend fun downloadApk(
        candidate: AppUpdateCandidate,
        mirrors: List<UpdateMirror>,
        destinationFile: Path,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApiResult<Path> =
        withContext(dispatchers.io) {
            val orderedMirrors: List<UpdateMirror> =
                prepareDownloadCandidates(
                    preferredMirrorId = candidate.sourceMirrorId,
                    mirrors = mirrors,
                )
            val officialApkUrl: String = candidate.officialDownloadUrl
            val expectedSha: String =
                candidate.selectedAsset.sha256
                    .trim()
                    .lowercase()
            val expectedSize: Long = candidate.selectedAsset.sizeBytes
            destinationFile.parent?.let(Files::createDirectories)
            val partFile: Path = destinationFile.resolveSibling("${destinationFile.fileName}.part")

            var lastError: ApiError =
                ApiError.Network(
                    request = RequestSummary(method = "GET", pathTemplate = candidate.selectedAsset.fileName),
                    failure = NetworkFailure.Unreachable,
                )

            for (mirror in orderedMirrors) {
                if (!isActive) {
                    throw CancellationException("APK 下载已取消")
                }
                val downloadUrl: String = mirror.rewriteUrl(officialApkUrl)
                val summary = RequestSummary(method = "GET", pathTemplate = candidate.selectedAsset.fileName)
                val attemptResult: ApiResult<Path> =
                    downloadSingleAttempt(
                        url = downloadUrl,
                        partFile = partFile,
                        destinationFile = destinationFile,
                        expectedSha = expectedSha,
                        expectedSize = expectedSize,
                        summary = summary,
                        onProgress = onProgress,
                    )
                when (attemptResult) {
                    is ApiResult.Success -> {
                        lastWinningMirrorId.set(mirror.id)
                        return@withContext attemptResult
                    }

                    is ApiResult.Failure -> {
                        logger.warn("更新包源 ${mirror.name} 下载失败，准备切换下一个源：${attemptResult.error}")
                        lastError = attemptResult.error
                    }
                }
            }
            ApiResult.Failure(lastError)
        }

    override suspend fun probeMirror(
        mirror: UpdateMirror,
        channel: AppUpdateChannel,
    ): MirrorProbeResult =
        withContext(dispatchers.io) {
            if (!isMirrorUrlAllowed(mirror)) {
                return@withContext MirrorProbeResult(
                    mirrorId = mirror.id,
                    reachable = false,
                    errorMessage = "镜像地址必须使用 HTTPS",
                )
            }
            val targetUrl: String = manifestUrlProvider(channel)
            val startNanos: Long = System.nanoTime()
            val outcome: ManifestSingleOutcome =
                fetchManifestFromMirror(
                    mirror = mirror,
                    targetUrl = targetUrl,
                    expectedChannel = channel,
                )
            val elapsedMs: Long = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos).coerceAtLeast(1L)
            when (outcome) {
                is ManifestSingleOutcome.Success -> {
                    MirrorProbeResult(
                        mirrorId = mirror.id,
                        reachable = true,
                        latencyMillis = elapsedMs,
                    )
                }

                is ManifestSingleOutcome.Failure -> {
                    if (outcome.httpCode == HTTP_NOT_FOUND) {
                        probeReleaseAssetConnectivity(mirror)
                    } else {
                        MirrorProbeResult(
                            mirrorId = mirror.id,
                            reachable = false,
                            errorMessage = outcome.reason,
                        )
                    }
                }
            }
        }

    private suspend fun raceManifestBatch(
        batch: List<UpdateMirror>,
        targetUrl: String,
        expectedChannel: AppUpdateChannel,
    ): BatchRaceOutcome =
        coroutineScope {
            val winnerDeferred: CompletableDeferred<ManifestFetchSuccess?> = CompletableDeferred()
            val remaining = AtomicInteger(batch.size)
            val errors: MutableList<String> = mutableListOf()
            val jobs: List<Job> =
                batch.map { mirror ->
                    launch(dispatchers.io) {
                        val outcome: ManifestSingleOutcome =
                            fetchManifestFromMirror(
                                mirror = mirror,
                                targetUrl = targetUrl,
                                expectedChannel = expectedChannel,
                            )
                        when (outcome) {
                            is ManifestSingleOutcome.Success -> {
                                winnerDeferred.complete(ManifestFetchSuccess(mirror = mirror, manifest = outcome.manifest))
                            }

                            is ManifestSingleOutcome.Failure -> {
                                synchronized(errors) {
                                    errors += "${mirror.name}: ${outcome.reason}"
                                }
                                if (remaining.decrementAndGet() == 0) {
                                    winnerDeferred.complete(null)
                                }
                            }
                        }
                    }
                }
            val winner: ManifestFetchSuccess? = winnerDeferred.await()
            jobs.forEach { job -> job.cancel() }
            BatchRaceOutcome(winner = winner, errors = errors)
        }

    private fun fetchManifestFromMirror(
        mirror: UpdateMirror,
        targetUrl: String,
        expectedChannel: AppUpdateChannel,
    ): ManifestSingleOutcome {
        val requestUrl: String = mirror.rewriteUrl(targetUrl)
        val request: Request =
            Request
                .Builder()
                .url(requestUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
        val call: Call = probeClient.newCall(request)
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return ManifestSingleOutcome.Failure(
                        reason = "HTTP ${response.code}",
                        httpCode = response.code,
                    )
                }
                val bodyText: String = response.body.string()
                val parsed: ParsedReleaseManifest =
                    ReleaseManifestParser.parse(bodyText)
                        ?: return ManifestSingleOutcome.Failure("清单格式或校验字段无效")
                if (parsed.channel != expectedChannel) {
                    return ManifestSingleOutcome.Failure("清单通道不匹配（收到 ${parsed.channel}）")
                }
                ManifestSingleOutcome.Success(parsed)
            }
        } catch (error: IOException) {
            ManifestSingleOutcome.Failure(error.message ?: error.javaClass.simpleName)
        } catch (error: IllegalArgumentException) {
            ManifestSingleOutcome.Failure(error.message ?: "无效 URL")
        }
    }

    /**
     * 当目标通道尚未发布含 `release-manifest.json` 的 Release（返回 404）时，
     * 改用已发布 Release 的 `SHA256SUMS.txt` 校验真实代理下载链路并测量响应延迟，
     * 同时拦下劫持返回 HTML 首页的假镜像。
     */
    private fun probeReleaseAssetConnectivity(mirror: UpdateMirror): MirrorProbeResult {
        val probeUrl: String = mirror.rewriteUrl(connectivityProbeUrlProvider())
        val request: Request =
            Request
                .Builder()
                .url(probeUrl)
                .header("Accept", "text/plain")
                .header("Cache-Control", "no-cache")
                .get()
                .build()
        val startNanos: Long = System.nanoTime()
        return try {
            probeClient.newCall(request).execute().use { response ->
                val elapsedMs: Long = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos).coerceAtLeast(1L)
                if (!response.isSuccessful) {
                    return MirrorProbeResult(
                        mirrorId = mirror.id,
                        reachable = false,
                        errorMessage = "HTTP ${response.code}",
                    )
                }
                val bodyText: String = response.body.string()
                val validChecksums: Boolean =
                    bodyText
                        .lineSequence()
                        .map(String::trim)
                        .any { line -> SHA256_LINE_REGEX.matches(line) }
                if (!validChecksums) {
                    return MirrorProbeResult(
                        mirrorId = mirror.id,
                        reachable = false,
                        errorMessage = "代理返回内容无效",
                    )
                }
                MirrorProbeResult(
                    mirrorId = mirror.id,
                    reachable = true,
                    latencyMillis = elapsedMs,
                )
            }
        } catch (error: IOException) {
            MirrorProbeResult(
                mirrorId = mirror.id,
                reachable = false,
                errorMessage = error.message ?: error.javaClass.simpleName,
            )
        } catch (error: IllegalArgumentException) {
            MirrorProbeResult(
                mirrorId = mirror.id,
                reachable = false,
                errorMessage = error.message ?: "无效 URL",
            )
        }
    }

    private suspend fun downloadSingleAttempt(
        url: String,
        partFile: Path,
        destinationFile: Path,
        expectedSha: String,
        expectedSize: Long,
        summary: RequestSummary,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): ApiResult<Path> {
        Files.deleteIfExists(partFile)
        val request: Request =
            Request
                .Builder()
                .url(url)
                .get()
                .build()
        val call: Call = downloadClient.newCall(request)
        return try {
            call.execute().use { response: Response ->
                if (!response.isSuccessful) {
                    return ApiResult.Failure(
                        ApiError.Http(request = summary, status = response.code, message = "HTTP ${response.code}"),
                    )
                }
                val body = response.body
                val reportedLength: Long = body.contentLength()
                val totalBytes: Long = if (reportedLength > 0L) reportedLength else expectedSize
                val digest: MessageDigest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReported = 0L
                onProgress(0L, totalBytes)

                body.byteStream().use { input ->
                    Files.newOutputStream(partFile).use { output ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                        while (true) {
                            if (!kotlin.coroutines.coroutineContext.isActive) {
                                call.cancel()
                                throw CancellationException("下载已取消")
                            }
                            val read: Int = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastReported >= PROGRESS_STEP_BYTES || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReported = downloaded
                                onProgress(downloaded, totalBytes)
                            }
                        }
                    }
                }
                onProgress(downloaded, totalBytes)
                val actualSha: String =
                    digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }
                if (actualSha != expectedSha) {
                    Files.deleteIfExists(partFile)
                    return ApiResult.Failure(
                        ApiError.Contract(
                            request = summary,
                            reason = "APK SHA-256 校验不匹配（期望 ${expectedSha.take(12)}，实际 ${actualSha.take(12)}）",
                        ),
                    )
                }
                Files.move(partFile, destinationFile, StandardCopyOption.REPLACE_EXISTING)
                ApiResult.Success(destinationFile)
            }
        } catch (cancelled: CancellationException) {
            call.cancel()
            Files.deleteIfExists(partFile)
            throw cancelled
        } catch (error: IOException) {
            Files.deleteIfExists(partFile)
            ApiResult.Failure(
                ApiError.Network(request = summary, failure = NetworkFailure.Unreachable),
            )
        } catch (error: IllegalArgumentException) {
            Files.deleteIfExists(partFile)
            ApiResult.Failure(
                ApiError.Contract(request = summary, reason = error.message ?: "无效下载地址"),
            )
        }
    }

    private fun prepareCandidates(mirrors: List<UpdateMirror>): List<UpdateMirror> {
        val enabled: List<UpdateMirror> =
            mirrors
                .filter { mirror -> mirror.enabled && isMirrorUrlAllowed(mirror) }
                .sortedBy { mirror -> mirror.sortOrder }
        val baseList: List<UpdateMirror> =
            if (enabled.isNotEmpty()) {
                enabled
            } else {
                listOf(OFFICIAL_FALLBACK_MIRROR)
            }
        val preferredId: String? = lastWinningMirrorId.get()
        if (preferredId == null) {
            return baseList
        }
        val preferred: UpdateMirror? = baseList.firstOrNull { mirror -> mirror.id == preferredId }
        return if (preferred == null) {
            baseList
        } else {
            listOf(preferred) + baseList.filterNot { mirror -> mirror.id == preferredId }
        }
    }

    private fun prepareDownloadCandidates(
        preferredMirrorId: String,
        mirrors: List<UpdateMirror>,
    ): List<UpdateMirror> {
        val enabled: List<UpdateMirror> =
            mirrors
                .filter { mirror -> mirror.enabled && isMirrorUrlAllowed(mirror) }
                .sortedBy { mirror -> mirror.sortOrder }
        val ordered: MutableList<UpdateMirror> = mutableListOf()
        enabled.firstOrNull { mirror -> mirror.id == preferredMirrorId }?.let(ordered::add)
        enabled.filterNot { mirror -> mirror.id == preferredMirrorId }.forEach(ordered::add)
        if (ordered.none { mirror -> mirror.isOfficial }) {
            ordered += OFFICIAL_FALLBACK_MIRROR
        }
        return ordered
    }

    private fun isMirrorUrlAllowed(mirror: UpdateMirror): Boolean {
        if (mirror.isOfficial) {
            return true
        }
        val prefix: String = mirror.urlPrefix.trim()
        return if (requireHttpsMirrors) {
            prefix.startsWith("https://", ignoreCase = true)
        } else {
            prefix.startsWith("https://", ignoreCase = true) || prefix.startsWith("http://", ignoreCase = true)
        }
    }

    private data class ManifestFetchSuccess(
        val mirror: UpdateMirror,
        val manifest: ParsedReleaseManifest,
    )

    private data class BatchRaceOutcome(
        val winner: ManifestFetchSuccess?,
        val errors: List<String>,
    )

    private sealed interface ManifestSingleOutcome {
        data class Success(
            val manifest: ParsedReleaseManifest,
        ) : ManifestSingleOutcome

        data class Failure(
            val reason: String,
            val httpCode: Int? = null,
        ) : ManifestSingleOutcome
    }

    public companion object {
        public const val REPO_OWNER: String = "ChinoKou"
        public const val REPO_NAME: String = "MaiPanel"
        public const val MANIFEST_FILE_NAME: String = "release-manifest.json"
        public const val CHECKSUMS_FILE_NAME: String = "SHA256SUMS.txt"
        public const val NIGHTLY_TAG: String = "nightly"

        private const val HTTP_NOT_FOUND: Int = 404
        private val SHA256_LINE_REGEX: Regex = Regex("^[0-9a-fA-F]{64}\\s+\\S+$")

        private const val DEFAULT_PROBE_CONNECT_TIMEOUT_MS: Long = 3_000L
        private const val DEFAULT_PROBE_READ_TIMEOUT_MS: Long = 5_000L
        private const val DEFAULT_PROBE_CALL_TIMEOUT_MS: Long = 7_000L
        private const val DEFAULT_DOWNLOAD_CONNECT_TIMEOUT_MS: Long = 10_000L
        private const val DEFAULT_DOWNLOAD_READ_TIMEOUT_MS: Long = 30_000L
        private const val DEFAULT_RACE_BATCH_SIZE: Int = 4
        private const val DOWNLOAD_BUFFER_BYTES: Int = 16 * 1024
        private const val PROGRESS_STEP_BYTES: Long = 32 * 1024L

        private val OFFICIAL_FALLBACK_MIRROR: UpdateMirror =
            UpdateMirror(
                id = UpdateMirror.OFFICIAL_ID,
                name = "GitHub 官方直连",
                urlPrefix = "",
                enabled = true,
                sortOrder = 0,
                builtIn = true,
            )

        public fun defaultManifestUrl(channel: AppUpdateChannel): String =
            when (channel) {
                AppUpdateChannel.Stable -> {
                    "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest/download/$MANIFEST_FILE_NAME"
                }

                AppUpdateChannel.Nightly -> {
                    "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$NIGHTLY_TAG/$MANIFEST_FILE_NAME"
                }
            }

        public fun defaultAssetUrl(
            tagName: String,
            fileName: String,
        ): String = "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/$tagName/$fileName"

        public fun defaultConnectivityProbeUrl(): String =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest/download/$CHECKSUMS_FILE_NAME"
    }
}

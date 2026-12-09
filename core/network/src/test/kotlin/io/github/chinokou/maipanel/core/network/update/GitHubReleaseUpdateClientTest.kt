package io.github.chinokou.maipanel.core.network.update

import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.update.AppUpdateChannel
import io.github.chinokou.maipanel.core.common.update.AppUpdateCheckResult
import io.github.chinokou.maipanel.core.common.update.UpdateMirror
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.test.runTest
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** [GitHubReleaseUpdateClient] 镜像竞速、失败切换与 APK SHA-256 校验测试。 */
class GitHubReleaseUpdateClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun fallsBackFromBrokenMirrorToValidMirrorAndEvaluatesCoreCompatibility() =
        runTest {
            val apkBytes: ByteArray = "fake-apk-content-v0.2.0".toByteArray()
            val apkSha: String = sha256Hex(apkBytes)
            val manifestJson: String =
                """
                {
                  "schemaVersion": 1,
                  "channel": "stable",
                  "versionName": "0.2.0",
                  "versionCode": 203000,
                  "tagName": "v0.2.0",
                  "commitSha": "abc1234",
                  "publishedAt": "2026-12-09T00:00:00Z",
                  "releaseUrl": "https://github.com/ChinoKou/MaiPanel/releases/tag/v0.2.0",
                  "releaseNotes": "新增自动更新支持",
                  "coreCompatibility": {
                    "min": "1.3.19",
                    "max": "1.4.5",
                    "excluded": ["1.4.2"]
                  },
                  "assets": [
                    {
                      "abi": "arm64-v8a",
                      "fileName": "MaiPanel-v0.2.0-arm64-v8a.apk",
                      "sha256": "$apkSha",
                      "sizeBytes": ${apkBytes.size},
                      "versionCode": 203002
                    }
                  ]
                }
                """.trimIndent()

            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val path: String = request.url.encodedPath
                        return when {
                            path.startsWith("/broken/") -> {
                                MockResponse(code = 200, body = "<html>Mirror Error Page</html>")
                            }

                            path.startsWith("/corrupt-apk/") && path.endsWith(".apk") -> {
                                MockResponse(code = 200, body = "corrupted-bytes")
                            }

                            path.startsWith("/good/") && path.endsWith("release-manifest.json") -> {
                                MockResponse(code = 200, body = manifestJson)
                            }

                            path.startsWith("/good/") && path.endsWith(".apk") -> {
                                MockResponse(code = 200, body = String(apkBytes))
                            }

                            else -> {
                                MockResponse(code = 404)
                            }
                        }
                    }
                }

            val base: String = server.url("/").toString().removeSuffix("/")
            val mirrors: List<UpdateMirror> =
                listOf(
                    UpdateMirror(id = "broken", name = "坏镜像", urlPrefix = "$base/broken/", enabled = true, sortOrder = 0),
                    UpdateMirror(id = "good", name = "可用镜像", urlPrefix = "$base/good/", enabled = true, sortOrder = 1),
                )
            val client =
                GitHubReleaseUpdateClient(
                    dispatchers = DefaultAppDispatchers,
                    logger = RecordingLogger(),
                    manifestUrlProvider = { "https://github.com/ChinoKou/MaiPanel/releases/latest/download/release-manifest.json" },
                    assetUrlProvider = { tag, file -> "https://github.com/ChinoKou/MaiPanel/releases/download/$tag/$file" },
                    requireHttpsMirrors = false,
                )

            val result: AppUpdateCheckResult =
                client.check(
                    channel = AppUpdateChannel.Stable,
                    currentVersion = AppVersion(name = "0.0.1", code = 1992L),
                    supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
                    mirrors = mirrors,
                    serverCoreVersion = "1.4.3",
                )
            val available = assertIs<AppUpdateCheckResult.UpdateAvailable>(result)
            assertEquals("0.2.0", available.candidate.versionName)
            assertEquals("good", available.candidate.sourceMirrorId)
            assertEquals(true, available.candidate.coversServerCoreVersion)

            // 下载时首个镜像返回损坏内容，自动删除并切换至 good 镜像通过 SHA-256 校验。
            val downloadMirrors: List<UpdateMirror> =
                listOf(
                    UpdateMirror(id = "corrupt", name = "损坏源", urlPrefix = "$base/corrupt-apk/", enabled = true, sortOrder = 0),
                    UpdateMirror(id = "good", name = "可用镜像", urlPrefix = "$base/good/", enabled = true, sortOrder = 1),
                )
            val tempDir: Path = Files.createTempDirectory("maipanel-dl-test")
            try {
                val targetFile: Path = tempDir.resolve("MaiPanel-v0.2.0-arm64-v8a.apk")
                val downloadResult: ApiResult<Path> =
                    client.downloadApk(
                        candidate = available.candidate.copy(sourceMirrorId = "corrupt"),
                        mirrors = downloadMirrors,
                        destinationFile = targetFile,
                        onProgress = { _, _ -> },
                    )
                val saved: Path = assertIs<ApiResult.Success<Path>>(downloadResult).value
                assertTrue(Files.isRegularFile(saved))
                assertEquals(apkSha, sha256Hex(Files.readAllBytes(saved)))
            } finally {
                tempDir.toFile().deleteRecursively()
            }
        }

    @Test
    fun probeMirrorFallsBackToChecksumsWhenManifestReturns404AndRejectsHijackedHtml() =
        runTest {
            val validChecksums =
                "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef  MaiPanel-v0.0.1-arm64-v8a.apk\n"
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        val path: String = request.url.encodedPath
                        return when {
                            path.startsWith("/good/") && path.endsWith("release-manifest.json") -> {
                                MockResponse(code = 404)
                            }

                            path.startsWith("/good/") && path.endsWith("SHA256SUMS.txt") -> {
                                MockResponse(code = 200, body = validChecksums)
                            }

                            path.startsWith("/hijack/") -> {
                                MockResponse(code = 200, body = "<html>Fake Proxy Landing Page</html>")
                            }

                            else -> {
                                MockResponse(code = 502)
                            }
                        }
                    }
                }

            val base: String = server.url("/").toString().removeSuffix("/")
            val client =
                GitHubReleaseUpdateClient(
                    dispatchers = DefaultAppDispatchers,
                    logger = RecordingLogger(),
                    manifestUrlProvider = { "https://github.com/ChinoKou/MaiPanel/releases/latest/download/release-manifest.json" },
                    connectivityProbeUrlProvider = { "https://github.com/ChinoKou/MaiPanel/releases/latest/download/SHA256SUMS.txt" },
                    requireHttpsMirrors = false,
                )

            val goodResult =
                client.probeMirror(
                    mirror = UpdateMirror(id = "good", name = "可用源", urlPrefix = "$base/good/"),
                    channel = AppUpdateChannel.Stable,
                )
            assertTrue(goodResult.reachable)
            assertTrue((goodResult.latencyMillis ?: 0L) > 0L)

            val hijackResult =
                client.probeMirror(
                    mirror = UpdateMirror(id = "hijack", name = "劫持源", urlPrefix = "$base/hijack/"),
                    channel = AppUpdateChannel.Stable,
                )
            assertEquals(false, hijackResult.reachable)
        }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xFF) }
}

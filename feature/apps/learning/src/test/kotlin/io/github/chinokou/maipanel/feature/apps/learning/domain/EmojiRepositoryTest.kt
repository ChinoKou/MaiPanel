package io.github.chinokou.maipanel.feature.apps.learning.domain

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.session.SessionState
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import io.github.chinokou.maipanel.core.testing.await
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EmojiRepositoryTest {
    private lateinit var environment: TestSessionEnvironment
    private lateinit var repository: EmojiRepository

    @Before
    fun setUp() =
        runBlocking {
            environment = TestSessionEnvironment()
            repository = EmojiRepository(sessionController = environment.controller)
            environment.routeHandshake()
            environment.seedProfile(accessToken = Secret.of("tok"))
            environment.controller.connect()
            await("session ready") { environment.controller.state.value as? SessionState.Ready }
            Unit
        }

    @After
    fun tearDown() {
        environment.close()
    }

    @Test
    fun normalizesPageSizeToColumnMultiplesWithinLimit() {
        assertEquals(24, normalizeEmojiPageSize(requestedSize = 25, columns = 3))
        assertEquals(96, normalizeEmojiPageSize(requestedSize = 120, columns = 6))
        assertEquals(4, normalizeEmojiPageSize(requestedSize = 1, columns = 4))
    }

    @Test
    fun uploadsSingleAndBatchEmojisAndManagesThumbnailCache() =
        runBlocking {
            environment.server.on("POST", "/api/webui/emoji/upload") {
                FakeResponse(
                    body =
                        """{"success":true,"message":"上传成功","data":{"id":99,"description":"开心",""" +
                            """"emotion":"开心,可爱","status":"adopted","is_registered":true,"format":"png"}}""",
                )
            }
            environment.server.on("POST", "/api/webui/emoji/batch/upload") {
                FakeResponse(
                    body =
                        """{"success":true,"total":2,"uploaded":2,"failed":0,"details":[""" +
                            """{"filename":"a.png","success":true,"id":101,"existed":false},""" +
                            """{"filename":"b.png","success":true,"id":102,"existed":true}]}""",
                )
            }
            environment.server.on("GET", "/api/webui/emoji/thumbnail-cache/stats") {
                FakeResponse(
                    body =
                        """{"success":true,"cache_dir":"/data/cache","total_count":40,"total_size_mb":4.5,""" +
                            """"emoji_count":50,"coverage_percent":80.0}""",
                )
            }
            environment.server.on("POST", "/api/webui/emoji/thumbnail-cache/preheat") {
                FakeResponse(body = """{"success":true,"generated_count":10,"skipped_count":40,"failed_count":0}""")
            }
            environment.server.on("POST", "/api/webui/emoji/thumbnail-cache/cleanup") {
                FakeResponse(body = """{"success":true,"cleaned_count":2,"kept_count":38}""")
            }
            environment.server.on("DELETE", "/api/webui/emoji/thumbnail-cache/clear") {
                FakeResponse(body = """{"success":true,"cleaned_count":38,"kept_count":0}""")
            }

            val single =
                assertIs<ApiResult.Success<EmojiUploadOutcome>>(
                    repository.uploadSingle(
                        file = EmojiUploadDraftFile("1", "a.png", "image/png", byteArrayOf(1, 2, 3)),
                        description = "开心",
                        emotions = listOf("开心"),
                    ),
                ).value
            assertEquals(1L, single.uploaded)
            assertEquals(99L, single.details.first().emojiId)

            val batch =
                assertIs<ApiResult.Success<EmojiUploadOutcome>>(
                    repository.uploadBatch(
                        files =
                            listOf(
                                EmojiUploadDraftFile("1", "a.png", "image/png", byteArrayOf(1, 2)),
                                EmojiUploadDraftFile("2", "b.png", "image/png", byteArrayOf(3, 4)),
                            ),
                        emotions = listOf("搞笑"),
                    ),
                ).value
            assertEquals(2L, batch.uploaded)
            assertEquals(2, batch.details.size)

            val stats = assertIs<ApiResult.Success<EmojiThumbnailCacheStats>>(repository.loadThumbnailCacheStats()).value
            assertEquals(80.0, stats.coveragePercent)

            val preheat = assertIs<ApiResult.Success<EmojiThumbnailCachePreheatOutcome>>(repository.preheatThumbnailCache(50)).value
            assertEquals(10L, preheat.generatedCount)

            val cleanup = assertIs<ApiResult.Success<EmojiThumbnailCacheCleanupOutcome>>(repository.cleanupThumbnailCache()).value
            assertEquals(2L, cleanup.cleanedCount)

            val cleared = assertIs<ApiResult.Success<EmojiThumbnailCacheCleanupOutcome>>(repository.clearThumbnailCache()).value
            assertEquals(38L, cleared.cleanedCount)
        }

    @Test
    fun replaysCapturedEmojiRealFixtures() {
        runBlocking {
            environment.server.on("GET", "/api/webui/emoji/list") {
                FakeResponse(body = Fixtures.read("avatarEmoji", "emoji-list-real"))
            }
            environment.server.on("GET", "/api/webui/emoji/stats/summary") {
                FakeResponse(body = Fixtures.read("avatarEmoji", "emoji-stats-real"))
            }
            environment.server.on("GET", "/api/webui/emoji/thumbnail-cache/stats") {
                FakeResponse(body = Fixtures.read("avatarEmoji", "emoji-thumbnail-cache-stats-real"))
            }

            assertIs<ApiResult.Success<EmojiPageResult>>(
                repository.loadList(
                    page = 1,
                    pageSize = 20,
                    search = null,
                    status = EmojiStatusFilter.All,
                    format = null,
                    sortBy = EmojiSortBy.RegisterTime,
                    sortOrder = EmojiSortOrder.Desc,
                ),
            )
            assertIs<ApiResult.Success<EmojiStatsSummary>>(repository.loadStats())
            assertIs<ApiResult.Success<EmojiThumbnailCacheStats>>(repository.loadThumbnailCacheStats())
        }
    }

    @Test
    fun updatesEmojiEmotionAndStatusWithoutDescriptionOverride() =
        runBlocking {
            environment.server.on("PATCH", "/api/webui/emoji/99") {
                FakeResponse(
                    body =
                        """{"success":true,"message":"更新成功","data":{"id":99,"description":"开心,可爱",""" +
                            """"emotion":"开心,可爱","status":"discarded","is_registered":false,"is_banned":true,"format":"gif"}}""",
                )
            }

            val updated =
                assertIs<ApiResult.Success<EmojiItem?>>(
                    repository.updateEmoji(
                        emojiId = 99L,
                        emotions = listOf("开心", "可爱"),
                        isRegistered = false,
                        isBanned = true,
                    ),
                ).value

            assertEquals(EmojiItemStatus.Discarded, updated?.status)
            assertEquals(listOf("开心", "可爱"), updated?.emotions)
            val patchBody =
                environment.server
                    .requests()
                    .last { it.method == "PATCH" && it.url.encodedPath == "/api/webui/emoji/99" }
                    .body
                    ?.utf8()
                    .orEmpty()
            assertTrue(patchBody.contains(""""emotion":"开心,可爱""""))
            assertTrue(patchBody.contains(""""is_registered":false"""))
            assertTrue(patchBody.contains(""""is_banned":true"""))
            assertFalse(patchBody.contains(""""description""""))
        }
}

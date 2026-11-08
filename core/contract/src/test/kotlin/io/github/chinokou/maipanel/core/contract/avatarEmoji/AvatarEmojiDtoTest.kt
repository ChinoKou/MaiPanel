package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.contract.error.parseErrorBody
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 头像与表情域 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class AvatarEmojiDtoTest {
    @Test
    fun emojiList() {
        val response: EmojiListResponseDto = decode("emoji-list")

        assertTrue(response.success)
        assertEquals(2L, response.total)
        assertEquals(1, response.page)
        assertEquals(20, response.pageSize)
        assertEquals(2, response.data.size)
        val first: EmojiResponseDto = response.data.first()
        assertEquals(1024L, first.id)
        assertEquals("data/emoji/sample_smile.webp", first.fullPath)
        assertEquals("webp", first.format)
        assertEquals(64, first.emojiHash.length)
        assertEquals("示例表情：开心", first.description)
        assertEquals(18L, first.queryCount)
        assertEquals(18L, first.usageCount)
        assertTrue(first.isRegistered)
        assertFalse(first.isBanned)
        assertEquals("adopted", first.status)
        assertEquals("开心,愉快", first.emotion)
        assertEquals(1762300000.25, first.recordTime)
        assertEquals(1762300100.5, first.registerTime)
        assertEquals(1762390000.0, first.lastUsedTime)
        val second: EmojiResponseDto = response.data.last()
        assertEquals("unknown", second.format)
        assertEquals("", second.description)
        assertNull(second.emotion)
        assertEquals(0.0, second.recordTime)
        assertNull(second.registerTime)
        assertNull(second.lastUsedTime)
    }

    @Test
    fun emojiListEmpty() {
        val response: EmojiListResponseDto = decode("emoji-list-empty")

        assertTrue(response.success)
        assertEquals(0L, response.total)
        assertTrue(response.data.isEmpty())
    }

    @Test
    fun emojiListErrorUsesFastApiDetail() {
        val error = parseErrorBody(Fixtures.read("avatarEmoji", "emoji-list-error"))

        assertEquals("获取表情包列表失败: 数据库不可用", error.message)
        assertTrue(error.fieldErrors.isEmpty())
    }

    @Test
    fun emojiStatsSummary() {
        val response: EmojiStatsSummaryResponseDto = decode("emoji-stats-summary")

        assertTrue(response.success)
        val stats: EmojiStatsDto = response.data
        assertEquals(12L, stats.total)
        assertEquals(3L, stats.recentCount)
        assertTrue(stats.collectingEnabled)
        assertEquals(7L, stats.registered)
        assertEquals(1L, stats.banned)
        assertEquals(5L, stats.unregistered)
        assertEquals(4L, stats.known)
        assertEquals(1L, stats.unknown)
        assertEquals(stats.registered, stats.adopted, "adopted 与 registered 是同值别名")
        assertEquals(stats.banned, stats.discarded, "discarded 与 banned 是同值别名")
        assertEquals(mapOf("webp" to 8L, "png" to 3L, "unknown" to 1L), stats.formats)
        assertEquals(2, stats.topUsed.size)
        assertEquals(1024L, stats.topUsed.first().id)
        assertEquals(18L, stats.topUsed.first().usageCount)
        assertEquals("示例表情：疑问", stats.topUsed.last().description)
    }

    @Test
    fun emojiStatsSummaryErrorUsesFastApiDetail() {
        val error = parseErrorBody(Fixtures.read("avatarEmoji", "emoji-stats-summary-error"))

        assertEquals("获取统计数据失败: 数据库不可用", error.message)
    }

    @Test
    fun thumbnailCacheStats() {
        val response: ThumbnailCacheStatsResponseDto = decode("thumbnail-cache-stats")

        assertTrue(response.success)
        assertEquals("/srv/maibot/data/emoji_thumbnails", response.cacheDir)
        assertEquals(9L, response.totalCount)
        assertEquals(0.42, response.totalSizeMb)
        assertEquals(12L, response.emojiCount)
        assertEquals(75.0, response.coveragePercent)
    }

    @Test
    fun thumbnailCacheCleanup() {
        val response: ThumbnailCacheCleanupResponseDto = decode("thumbnail-cache-cleanup")

        assertTrue(response.success)
        assertEquals(2L, response.cleanedCount)
        assertEquals(9L, response.keptCount)
        assertTrue(response.message.orEmpty().contains("孤立缓存"))
    }

    @Test
    fun thumbnailCacheClearWhenDirectoryMissing() {
        val response: ThumbnailCacheCleanupResponseDto = decode("thumbnail-cache-clear")

        assertTrue(response.success)
        assertEquals(0L, response.cleanedCount)
        assertEquals(0L, response.keptCount)
        assertEquals("缓存目录不存在，无需清理", response.message)
    }

    @Test
    fun thumbnailCachePreheat() {
        val response: ThumbnailCachePreheatResponseDto = decode("thumbnail-cache-preheat")

        assertTrue(response.success)
        assertEquals(3L, response.generatedCount)
        assertEquals(1L, response.skippedCount)
        assertEquals(0L, response.failedCount)
        assertTrue(response.message.orEmpty().contains("预热完成"))
    }

    @Test
    fun thumbnailStillGenerating() {
        val pending: EmojiThumbnailPendingDto = decode("thumbnail-generating")

        assertEquals("generating", pending.status)
        assertEquals(1024L, pending.emojiId)
        assertTrue(pending.message.isNotEmpty())
    }

    @Test
    fun emojiDetail() {
        val response: EmojiDetailResponseDto = decode("emoji-detail")

        assertTrue(response.success)
        val emoji: EmojiResponseDto = requireNotNull(response.data) { "详情响应带 data" }
        assertEquals(1024L, emoji.id)
        assertEquals("adopted", emoji.status)
        assertEquals(1762300100.5, emoji.registerTime)
    }

    @Test
    fun emojiUpdateResult() {
        val response: EmojiMutationResponseDto = decode("emoji-updated")

        assertTrue(response.success)
        assertEquals("成功更新 2 个字段", response.message)
        assertEquals("开心,愉快", response.data?.description, "只传 emotion 时它覆盖写入 description")
    }

    @Test
    fun emojiBannedClearsRegisteredState() {
        val response: EmojiMutationResponseDto = decode("emoji-banned")

        assertTrue(response.success)
        assertEquals("表情包禁用成功", response.message)
        val emoji: EmojiResponseDto = requireNotNull(response.data) { "封禁响应带 data" }
        assertTrue(emoji.isBanned)
        assertFalse(emoji.isRegistered)
        assertEquals("discarded", emoji.status)
        assertNull(emoji.registerTime)
    }

    @Test
    fun emojiRegistered() {
        val response: EmojiMutationResponseDto = decode("emoji-registered")

        assertTrue(response.success)
        assertEquals("表情包已注册", response.message)
        assertEquals("adopted", response.data?.status)
    }

    @Test
    fun emojiUploaded() {
        val response: EmojiMutationResponseDto = decode("emoji-upload")

        assertTrue(response.success)
        assertEquals("表情包上传成功并已注册", response.message)
        val emoji: EmojiResponseDto = requireNotNull(response.data) { "上传响应带 data" }
        assertEquals(1027L, emoji.id)
        assertEquals("png", emoji.format)
        assertTrue(emoji.isRegistered)
        assertEquals(1762400000.0, emoji.registerTime)
    }

    @Test
    fun emojiUploadErrorUsesFastApiDetail() {
        val error = parseErrorBody(Fixtures.read("avatarEmoji", "emoji-upload-error"))

        assertTrue(error.message.orEmpty().contains("不支持的文件类型"), "上传被拒绝时错误体说明支持的 content-type")
    }

    @Test
    fun emojiDeleted() {
        val response: MessageResponseDto = decode("emoji-deleted")

        assertTrue(response.success)
        assertTrue(response.message.orEmpty().contains("成功删除表情包"))
    }

    @Test
    fun emojiBatchDeleteReportsPartialFailure() {
        val response: EmojiBatchDeleteResponseDto = decode("emoji-batch-delete")

        assertTrue(response.success, "单条失败不改整体 success")
        assertEquals(2L, response.deletedCount)
        assertEquals(1L, response.failedCount)
        assertEquals(listOf(9999L), response.failedIds)
        assertTrue(response.message.orEmpty().contains("1 个失败"))
    }

    @Test
    fun emojiBatchDeleteErrorUsesFastApiDetail() {
        val error = parseErrorBody(Fixtures.read("avatarEmoji", "emoji-batch-delete-error"))

        assertEquals("未提供要删除的表情包ID", error.message)
    }

    @Test
    fun emojiBatchUploadReportsPerFileResults() {
        val response: EmojiBatchUploadResponseDto = decode("emoji-batch-upload")

        assertTrue(response.success)
        assertEquals(3L, response.total)
        assertEquals(2L, response.uploaded)
        assertEquals(1L, response.failed)
        assertEquals(3, response.details.size)
        val created: EmojiBatchUploadItemDto = response.details.first()
        assertTrue(created.success)
        assertEquals(1027L, created.id)
        assertNull(created.error)
        val existed: EmojiBatchUploadItemDto = response.details[1]
        assertTrue(existed.existed)
        assertEquals(1028L, existed.id)
        val rejected: EmojiBatchUploadItemDto = response.details.last()
        assertFalse(rejected.success)
        assertNull(rejected.id)
        assertTrue(rejected.error.orEmpty().contains("不支持的文件类型"))
    }

    @Test
    fun emojiBatchUploadErrorUsesFastApiDetail() {
        val error = parseErrorBody(Fixtures.read("avatarEmoji", "emoji-batch-upload-error"))

        assertTrue(error.message.orEmpty().contains("批量上传失败"))
    }

    @Test
    fun userEmojiList() {
        val response: UserEmojiListResponseDto = decode("user-emojis")

        assertEquals(100, response.limit)
        assertEquals(2, response.items.size)
        val first: UserEmojiDto = response.items.first()
        assertEquals("0a1b2c3d4e5f60718293a4b5c6d7e8f9", first.id)
        assertEquals("image/png", first.contentType)
        assertTrue(first.contentUrl.contains("user_id=webui_demo_user"))
        assertEquals(1762300000.5, first.createdAt)
        assertEquals("image/webp", response.items.last().contentType)
    }

    @Test
    fun userEmojiListEmpty() {
        val response: UserEmojiListResponseDto = decode("user-emojis-empty")

        assertTrue(response.items.isEmpty())
        assertEquals(100, response.limit)
    }

    @Test
    fun userEmojiCreated() {
        val response: UserEmojiCreateResponseDto = decode("user-emoji-created")

        assertEquals("2a3b4c5d6e7f8091a2b3c4d5e6f70819", response.item.id)
        assertEquals("image/gif", response.item.contentType)
        assertEquals(1762500000.0, response.item.createdAt)
    }

    @Test
    fun userEmojiDeletedEchoesIdVerbatim() {
        val response: UserEmojiDeleteResponseDto = decode("user-emoji-deleted")

        assertTrue(response.success)
        assertEquals("0A1B2C3D4E5F60718293A4B5C6D7E8F9", response.id, "回显原样，不转小写")
    }

    @Test
    fun webuiAvatarUploaded() {
        val response: WebuiAvatarUploadResponseDto = decode("avatar-uploaded")

        assertTrue(response.success)
        assertTrue(response.avatarUrl.contains("platform=internal"))
        assertTrue(response.avatarUrl.contains("user_id=webui_demo_user"))
    }

    @Test
    fun missingFieldsUseDefaults() {
        val list: EmojiListResponseDto = ContractJson.decodeFromString("""{"success": true}""")

        assertEquals(0L, list.total)
        assertEquals(0, list.page)
        assertTrue(list.data.isEmpty())
        assertNull(list.message)
        val emoji: EmojiResponseDto = ContractJson.decodeFromString("{}")

        assertEquals(0L, emoji.id)
        assertEquals("", emoji.format)
        assertNull(emoji.emotion)
        assertNull(emoji.registerTime)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("avatarEmoji", name))
}

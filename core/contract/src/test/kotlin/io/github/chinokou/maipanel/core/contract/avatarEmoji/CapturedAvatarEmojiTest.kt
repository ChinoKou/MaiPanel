package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CapturedAvatarEmojiTest {
    @Test
    fun userEmojisDecodeRealResponse() {
        val dto =
            ContractJson.decodeFromString<UserEmojiListResponseDto>(
                Fixtures.read("avatarEmoji", "user-emojis-real"),
            )
        assertTrue(dto.limit > 0, "用户表情上限应大于 0")
        assertTrue(dto.items.isNotEmpty(), "真实样本应包含已上传的用户表情")
        val first = dto.items.first()
        assertTrue(first.id.isNotBlank())
        assertTrue(first.contentType.startsWith("image/"))
        assertTrue(first.contentUrl.contains("/api/webui/user-emojis/"))
    }

    @Test
    fun imageEndpointHelpersBuildExpectedPathsAndQueries() {
        assertEquals(
            "/api/webui/user-emojis/emoji-1/content",
            ImageEndpoints.UserEmojiContent.resolvePath("emoji-1"),
        )
        assertEquals(
            listOf("user_id" to "webui_owner"),
            ImageEndpoints.UserEmojiContent.queryParameters("webui_owner"),
        )
        assertEquals(
            listOf("platform" to "internal", "user_id" to "owner", "v" to "1"),
            ImageEndpoints.Avatar.queryParameters(platform = "internal", userId = "owner", version = 1L),
        )
    }

    @Test
    fun emojiLibraryRealFixturesDecode() {
        val list =
            ContractJson.decodeFromString<EmojiListResponseDto>(
                Fixtures.read("avatarEmoji", "emoji-list-real"),
            )
        assertTrue(list.success)
        assertTrue(list.page >= 1)

        val stats =
            ContractJson.decodeFromString<EmojiStatsSummaryResponseDto>(
                Fixtures.read("avatarEmoji", "emoji-stats-real"),
            )
        assertTrue(stats.success)

        val cache =
            ContractJson.decodeFromString<ThumbnailCacheStatsResponseDto>(
                Fixtures.read("avatarEmoji", "emoji-thumbnail-cache-stats-real"),
            )
        assertTrue(cache.success)
    }
}

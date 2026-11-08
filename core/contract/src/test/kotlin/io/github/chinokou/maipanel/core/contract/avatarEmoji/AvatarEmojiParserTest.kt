package io.github.chinokou.maipanel.core.contract.avatarEmoji

import io.github.chinokou.maipanel.core.contract.ContractJson
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 头像与表情域解析规则与请求体编码的用例（docs/ARCHITECTURE.md §2 第 6 条、§6.4 第 3 条）。 */
class AvatarEmojiParserTest {
    @Test
    fun statusIsNormalisedToEnum() {
        assertEquals(EmojiStatus.Known, parseEmojiStatus("known"))
        assertEquals(EmojiStatus.Unknown, parseEmojiStatus("unknown"))
        assertEquals(EmojiStatus.Adopted, parseEmojiStatus("adopted"))
        assertEquals(EmojiStatus.Discarded, parseEmojiStatus("discarded"))
        assertEquals(EmojiStatus.Discarded, parseEmojiStatus("DISCARDED"))
        assertEquals(EmojiStatus.Unrecognized, parseEmojiStatus("pending"))
        assertEquals(EmojiStatus.Unrecognized, parseEmojiStatus(null))
    }

    @Test
    fun dtoStatusUsesParser() {
        assertEquals(EmojiStatus.Adopted, EmojiResponseDto(status = "adopted").statusKind())
        assertEquals(EmojiStatus.Unrecognized, EmojiResponseDto(status = "").statusKind())
    }

    @Test
    fun emotionTagsAreSplitAndDeduplicated() {
        assertEquals(listOf("开心", "愉快"), EmojiResponseDto(emotion = "开心,愉快").emotionTags())
        assertEquals(listOf("开心"), EmojiResponseDto(emotion = "开心, ,开心").emotionTags())
        assertTrue(EmojiResponseDto(emotion = null).emotionTags().isEmpty())
        assertTrue(EmojiResponseDto(emotion = "").emotionTags().isEmpty())
    }

    @Test
    fun batchDeleteRequestCarriesIds() {
        val encoded: String =
            ContractJson.encodeToString(EmojiBatchDeleteRequestDto(emojiIds = listOf(3L, 5L)))

        assertEquals("""{"emoji_ids":[3,5]}""", encoded)
    }

    @Test
    fun updateRequestEncodesOnlyProvidedKeys() {
        assertEquals(
            """{"is_banned":true}""",
            ContractJson.encodeToString(EmojiUpdateRequestDto(isBanned = true)),
        )
        assertEquals(
            """{"description":"示例","is_registered":true,"emotion":"开心"}""",
            ContractJson.encodeToString(
                EmojiUpdateRequestDto(description = "示例", isRegistered = true, emotion = "开心"),
            ),
        )
    }
}

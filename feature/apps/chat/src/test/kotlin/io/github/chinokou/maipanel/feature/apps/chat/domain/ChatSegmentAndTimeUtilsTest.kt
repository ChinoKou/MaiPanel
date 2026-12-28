package io.github.chinokou.maipanel.feature.apps.chat.domain

import io.github.chinokou.maipanel.core.contract.chat.ChatMessageSegmentDto
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.InMemoryChatMediaCacheStore
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.util.Base64
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatSegmentAndTimeUtilsTest {
    @Test
    fun largeInlineMediaIsOffloadedAndResolvedViaCacheStore() {
        val cache = InMemoryChatMediaCacheStore()
        val profile = ProfileId("p-media")
        val bigBytes = ByteArray(ChatConstants.INLINE_MEDIA_OFFLOAD_THRESHOLD_BYTES + 128) { idx -> (idx % 251).toByte() }
        val smallBytes = byteArrayOf(1, 2, 3, 4)

        val dtos =
            listOf(
                ChatMessageSegmentDto(type = "text", data = JsonPrimitive("你好")),
                ChatMessageSegmentDto(
                    type = "image",
                    data = JsonPrimitive("data:image/png;base64,${Base64.getEncoder().encodeToString(bigBytes)}"),
                ),
                ChatMessageSegmentDto(
                    type = "emoji",
                    data = JsonPrimitive("data:image/webp;base64,${Base64.getEncoder().encodeToString(smallBytes)}"),
                ),
                ChatMessageSegmentDto(
                    type = "reply",
                    data =
                        JsonObject(
                            mapOf(
                                "target_message_id" to JsonPrimitive("m-1"),
                                "target_message_sender_nickname" to JsonPrimitive("小麦"),
                                "target_message_content" to JsonPrimitive("上一句话"),
                            ),
                        ),
                ),
                ChatMessageSegmentDto(
                    type = "at",
                    data =
                        JsonObject(
                            mapOf(
                                "target_user_id" to JsonPrimitive("u-42"),
                                "target_user_nickname" to JsonPrimitive("Alice"),
                            ),
                        ),
                ),
                ChatMessageSegmentDto(
                    type = "forward",
                    data =
                        JsonArray(
                            listOf(
                                JsonObject(mapOf("sender_name" to JsonPrimitive("A"), "content" to JsonPrimitive("hello"))),
                                JsonObject(mapOf("sender_name" to JsonPrimitive("B"), "content" to JsonPrimitive("world"))),
                            ),
                        ),
                ),
            )

        val segments = ChatSegmentCodec.fromContractSegments(profile, dtos, cache)
        assertEquals(6, segments.size)

        val image = segments[1] as ChatRichSegment.Image
        assertNull(image.inlineBase64)
        assertNotNull(image.cacheKey)
        assertEquals("image/png", image.mimeType)

        val emoji = segments[2] as ChatRichSegment.Emoji
        assertNotNull(emoji.inlineBase64)
        assertNull(emoji.cacheKey)

        val json = ChatSegmentCodec.encodeToJson(segments)
        assertNotNull(json)
        val restored = ChatSegmentCodec.decodeFromJson(json)
        assertEquals(6, restored.size)

        val restoredImage = restored[1] as ChatRichSegment.Image
        val resolvedBig = ChatSegmentCodec.resolveBytes(profile, restoredImage.inlineBase64, restoredImage.cacheKey, cache)
        assertNotNull(resolvedBig)
        assertContentEquals(bigBytes, resolvedBig)

        val restoredEmoji = restored[2] as ChatRichSegment.Emoji
        val resolvedSmall = ChatSegmentCodec.resolveBytes(profile, restoredEmoji.inlineBase64, restoredEmoji.cacheKey, cache)
        assertNotNull(resolvedSmall)
        assertContentEquals(smallBytes, resolvedSmall)

        val reply = restored[3] as ChatRichSegment.Reply
        assertEquals("m-1", reply.targetMessageId)
        assertEquals("小麦", reply.senderName)
        assertEquals("上一句话", reply.preview)

        val forward = restored[5] as ChatRichSegment.Forward
        assertEquals(2, forward.nodes.size)
        assertEquals("hello", forward.nodes[0].content)
    }

    @Test
    fun talkFrequencyTimeUtilsParsesValidAndRejectsInvalidRanges() {
        val allDay = TalkFrequencyTimeUtils.parseRange("*")
        assertNotNull(allDay)
        assertTrue(allDay.isAllDay)

        val daytime = TalkFrequencyTimeUtils.parseRange("09:00-23:30")
        assertNotNull(daytime)
        assertFalse(daytime.isAllDay)
        assertEquals(9 * 60, daytime.startMinute)
        assertEquals(23 * 60 + 30, daytime.endMinute)

        val overnight = TalkFrequencyTimeUtils.parseRange("22:00-06:00")
        assertNotNull(overnight)
        assertTrue(overnight.isCrossMidnight)
        assertEquals(22 * 60, overnight.startMinute)
        assertEquals(6 * 60, overnight.endMinute)

        assertNull(TalkFrequencyTimeUtils.parseRange("25:00-26:00"))
        assertNull(TalkFrequencyTimeUtils.parseRange("09:60-10:00"))
        assertNull(TalkFrequencyTimeUtils.parseRange("not-a-range"))
        assertEquals("08:05", TalkFrequencyTimeUtils.formatMinute(8 * 60 + 5))
        assertEquals(17 * 60 + 34, TalkFrequencyTimeUtils.parseClockMinute("17:34"))
        assertEquals(23 * 60 + 55, TalkFrequencyTimeUtils.shiftClockMinute(0, -5))
        assertEquals(0.03, TalkFrequencyTimeUtils.roundFrequency(0.03f))
        assertEquals("0.03", TalkFrequencyTimeUtils.formatCleanFrequency(0.03))
        assertEquals("1", TalkFrequencyTimeUtils.formatCleanFrequency(1.0))
        assertTrue(ChatCollector.isConnectionWelcomeNotice("已连接到本地聊天室，可以开始与 三月七 对话了！"))
        assertFalse(ChatCollector.isConnectionWelcomeNotice("在呢在呢，怎么啦？"))
    }
}

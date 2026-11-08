package io.github.chinokou.maipanel.core.contract.chat

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 聊天域的枚举、时间、可空字段与分页归一（docs/ARCHITECTURE.md §2 第 6 条）。 */
class ChatParserTest {
    @Test
    fun chatTypeParserCoversKnownValuesAndKindAccessors() {
        assertEquals(ChatType.Group, parseChatType("group"))
        assertEquals(ChatType.Private, parseChatType("PRIVATE"))
        assertEquals(ChatType.Unknown, parseChatType("channel"), "未知取值不抛异常")
        assertEquals(ChatType.Unknown, parseChatType(""))
        assertEquals(ChatType.Unknown, parseChatType(null))

        assertEquals(ChatType.Private, ChatStreamDto(chatType = "private").chatTypeKind())
        assertEquals(ChatType.Group, ChatSessionDetailDto(chatType = "group").chatTypeKind())
        assertEquals(ChatType.Group, ChatMatchedLearningRuleDto(type = "GROUP").typeKind())
        assertEquals(ChatType.Private, ChatTalkRuleDto(type = "private").typeKind())
        assertEquals(ChatType.Group, ChatPromptsDto(basePromptType = "group").basePromptTypeKind())
        assertEquals(ChatType.Private, ChatPromptRuleDto(ruleType = "private").ruleTypeKind())
        assertEquals(ChatType.Group, ChatAdapterPolicyResultDto(chatType = "group").chatTypeKind())
    }

    @Test
    fun messageRoleAndFormatParsers() {
        assertEquals(ChatMessageRole.Bot, parseChatMessageRole("bot"))
        assertEquals(ChatMessageRole.User, parseChatMessageRole("USER"))
        assertEquals(ChatMessageRole.Unknown, parseChatMessageRole("system"))
        assertEquals(ChatMessageRole.Unknown, parseChatMessageRole(null))
        assertEquals(ChatMessageRole.Bot, ChatHistoryMessageDto(type = "bot").roleKind())

        assertEquals(ChatMessageFormat.Text, parseChatMessageFormat("text"))
        assertEquals(ChatMessageFormat.Rich, parseChatMessageFormat("RICH"))
        assertEquals(ChatMessageFormat.Unknown, parseChatMessageFormat("markdown"))
        assertEquals(ChatMessageFormat.Unknown, parseChatMessageFormat(null))
        assertEquals(ChatMessageFormat.Rich, ChatHistoryMessageDto(messageType = "rich").formatKind())
    }

    @Test
    fun learningKindParserCoversPathValues() {
        assertEquals(ChatLearningKind.Expression, parseChatLearningKind("expression"))
        assertEquals(ChatLearningKind.Jargon, parseChatLearningKind("Jargon"))
        assertEquals(ChatLearningKind.Unknown, parseChatLearningKind("memory"))
        assertEquals(ChatLearningKind.Unknown, parseChatLearningKind(null))
    }

    @Test
    fun segmentKindParserCoversEverySnapshotValue() {
        assertEquals(ChatSegmentKind.Text, parseChatSegmentKind("text"))
        assertEquals(ChatSegmentKind.Image, parseChatSegmentKind("IMAGE"))
        assertEquals(ChatSegmentKind.Emoji, parseChatSegmentKind("emoji"))
        assertEquals(ChatSegmentKind.Voice, parseChatSegmentKind("voice"))
        assertEquals(ChatSegmentKind.File, parseChatSegmentKind("file"))
        assertEquals(ChatSegmentKind.At, parseChatSegmentKind("at"))
        assertEquals(ChatSegmentKind.Reply, parseChatSegmentKind("reply"))
        assertEquals(ChatSegmentKind.Forward, parseChatSegmentKind("forward"))
        assertEquals(ChatSegmentKind.Unknown, parseChatSegmentKind("markdown"))
        assertEquals(ChatSegmentKind.Unknown, parseChatSegmentKind(null))
        assertEquals(ChatSegmentKind.Text, ChatMessageSegmentDto(type = "text").segmentKind())
    }

    @Test
    fun segmentAccessorsReadTextAndInlineMedia() {
        val text: ChatMessageSegmentDto =
            ChatMessageSegmentDto(type = "text", data = JsonPrimitive("占位文本"))
        assertEquals("占位文本", text.textOrNull())
        assertNull(text.inlineMediaOrNull(), "文本段不是内联媒体")

        val image: ChatMessageSegmentDto =
            ChatMessageSegmentDto(type = "image", data = JsonPrimitive("data:image/png;base64,AAAA"))
        assertEquals("data:image/png;base64,AAAA", image.inlineMediaOrNull())
        assertNull(image.textOrNull(), "图片段没有纯文本")

        val numericText: ChatMessageSegmentDto =
            ChatMessageSegmentDto(type = "text", data = JsonPrimitive(1))
        assertNull(numericText.textOrNull(), "数据不是字符串时不做文本取值")

        val brokenMedia: ChatMessageSegmentDto =
            ChatMessageSegmentDto(type = "emoji", data = JsonNull)
        assertNull(brokenMedia.inlineMediaOrNull())

        val file: ChatMessageSegmentDto =
            ChatMessageSegmentDto(type = "file", data = JsonObject(emptyMap()))
        assertNull(file.textOrNull())
        assertNull(file.inlineMediaOrNull())
    }

    @Test
    fun epochTimesAndServerClockTime() {
        val stream: ChatStreamDto =
            ChatStreamDto(
                createdAt = 1700000000.5,
                lastActiveAt = 1700003600.0,
                latestMessageAt = null,
            )
        assertEquals(Instant.ofEpochSecond(1700000000, 500_000_000), stream.createdInstant())
        assertEquals(Instant.ofEpochSecond(1700003600), stream.lastActiveInstant())
        assertNull(stream.latestMessageInstant())
        assertNull(ChatStreamDto(createdAt = Double.NaN).createdInstant(), "非有限值返回 null")
        assertEquals(Instant.EPOCH, ChatStreamDto(createdAt = 0.0).createdInstant(), "聊天流用 null 表示没有记录")

        assertEquals(
            Instant.ofEpochSecond(1700000100, 750_000_000),
            ChatHistoryMessageDto(timestamp = 1700000100.75).sentInstant(),
        )
        assertNull(ChatHistoryMessageDto(timestamp = Double.POSITIVE_INFINITY).sentInstant())

        assertEquals(LocalTime.of(9, 30), parseServerClockTime("09:30"))
        assertEquals(LocalTime.of(23, 5), parseServerClockTime("23:05"))
        assertNull(parseServerClockTime(""))
        assertNull(parseServerClockTime("   "))
        assertNull(parseServerClockTime(null))
        assertNull(parseServerClockTime("9:30"), "服务端补零，未补零的文本按无法解析处理")
        assertNull(parseServerClockTime("25:00"), "越界时刻返回 null")
        assertEquals(LocalTime.of(9, 30), ChatTalkFrequencyDto(currentTime = "09:30").currentLocalTime())
        assertNull(ChatTalkFrequencyDto().currentLocalTime(), "缺字段时是空串")
    }

    @Test
    fun displayFallbacksFollowSnapshotOrder() {
        assertEquals("占位显示名", ChatStreamDto(displayName = "占位显示名").displayTitle())
        assertEquals("target-placeholder", ChatStreamDto(displayName = " ", targetId = "target-placeholder").displayTitle())
        assertEquals("session-placeholder", ChatStreamDto(sessionId = "session-placeholder").displayTitle())

        assertEquals("占位显示名", ChatPersonDto(displayName = "占位显示名").displayLabel())
        assertEquals("占位称呼", ChatPersonDto(personName = "占位称呼").displayLabel())
        assertEquals("占位昵称", ChatPersonDto(nickname = "占位昵称", userId = "10001").displayLabel())
        assertEquals(
            "10001",
            ChatPersonDto(personName = " ", nickname = "", userId = "10001", displayName = "").displayLabel(),
        )
        assertEquals("", ChatPersonDto().displayLabel())

        assertEquals("占位发送者", ChatHistoryMessageDto(senderName = "占位发送者").senderLabel())
        assertEquals("id-placeholder", ChatHistoryMessageDto(senderName = " ", senderId = "id-placeholder").senderLabel())
    }

    @Test
    fun segmentListNormalizesTextMessages() {
        assertTrue(ChatHistoryMessageDto().segmentsOrEmpty().isEmpty())

        val segments: List<ChatMessageSegmentDto> = listOf(ChatMessageSegmentDto(type = "text", data = JsonPrimitive("占位")))
        assertEquals(segments, ChatHistoryMessageDto(segments = segments).segmentsOrEmpty())
    }

    @Test
    fun detailHelpersSelectAdaptersRulesAndStatus() {
        val routed: ChatAdapterDetailDto =
            ChatAdapterDetailDto(adapterId = "adapter-placeholder-1", routed = true)
        val idle: ChatAdapterDetailDto =
            ChatAdapterDetailDto(adapterId = "adapter-placeholder-2", routed = false)
        val detail: ChatSessionDetailDto =
            ChatSessionDetailDto(
                chatType = "group",
                adapters = listOf(routed, idle),
                talkFrequency =
                    ChatTalkFrequencyDto(
                        matchedRules =
                            listOf(
                                ChatTalkRuleDto(time = "*", isEffective = false),
                                ChatTalkRuleDto(time = "08:00-12:00", isEffective = true),
                            ),
                    ),
            )

        assertTrue(detail.isGroup())
        assertFalse(detail.isPrivate())
        assertEquals(routed, detail.adapterById("adapter-placeholder-1"))
        assertEquals(listOf(routed), detail.routedAdapters())
        assertEquals("08:00-12:00", detail.talkFrequency.effectiveRule()?.time)
        assertNull(ChatSessionDetailDto().talkFrequency.effectiveRule())

        assertFalse(ChatPrivateReplyDetailDto(hasOverride = true).followsGlobal())
        assertTrue(ChatPrivateReplyDetailDto(hasOverride = false).followsGlobal())
        assertTrue(ChatAdapterStatusDto(allowed = false).isBlocked())
        assertFalse(ChatAdapterStatusDto(allowed = true).isBlocked())

        val group: ChatAdapterPolicyGroupDto = ChatAdapterPolicyGroupDto(id = "group-placeholder")
        assertNull(ChatAdapterHostPolicyDto().activePolicyGroup(), "没有配置分组时为 null")
        assertNull(ChatAdapterHostPolicyDto(activeGroup = "group-missing").activePolicyGroup())
        assertEquals(
            group,
            ChatAdapterHostPolicyDto(activeGroup = "group-placeholder", policyGroups = listOf(group)).activePolicyGroup(),
        )
        assertNull(ChatAdapterHostPolicyDto(activeGroup = null, policyGroups = listOf(group)).activePolicyGroup())
    }

    @Test
    fun policyParsersCoverEverySnapshotValue() {
        assertEquals(ChatPolicyListType.None, parseChatPolicyListType(null))
        assertEquals(ChatPolicyListType.None, parseChatPolicyListType(""))
        assertEquals(ChatPolicyListType.Override, parseChatPolicyListType("override"))
        assertEquals(ChatPolicyListType.Default, parseChatPolicyListType("DEFAULT"))
        assertEquals(ChatPolicyListType.Whitelist, parseChatPolicyListType("whitelist"))
        assertEquals(ChatPolicyListType.Blacklist, parseChatPolicyListType("blacklist"))
        assertEquals(ChatPolicyListType.Unknown, parseChatPolicyListType("other"))
        assertEquals(ChatPolicyListType.Whitelist, ChatAdapterPolicyResultDto(listType = "whitelist").listTypeKind())

        assertEquals(ChatPolicySource.None, parseChatPolicySource(null))
        assertEquals(ChatPolicySource.None, parseChatPolicySource(""))
        assertEquals(ChatPolicySource.Adapter, parseChatPolicySource("adapter"))
        assertEquals(ChatPolicySource.Defaults, parseChatPolicySource("DEFAULTS"))
        assertEquals(ChatPolicySource.InternalPlatform, parseChatPolicySource("internal_platform"))
        assertEquals(ChatPolicySource.ImplicitDefault, parseChatPolicySource("implicit_default"))
        assertEquals(ChatPolicySource.Unknown, parseChatPolicySource("other"))
        assertEquals(ChatPolicySource.Adapter, ChatAdapterPolicyResultDto(source = "adapter").sourceKind())

        assertEquals(ChatPolicyAction.Allow, parseChatPolicyAction("allow"))
        assertEquals(ChatPolicyAction.Block, parseChatPolicyAction("BLOCK"))
        assertEquals(ChatPolicyAction.Inherit, parseChatPolicyAction("inherit"))
        assertEquals(ChatPolicyAction.Unknown, parseChatPolicyAction("other"))
        assertEquals(ChatPolicyAction.Unknown, parseChatPolicyAction(null))
        val section: ChatAdapterPolicySectionDto = ChatAdapterPolicySectionDto(defaultAction = "block")
        assertEquals(ChatPolicyAction.Block, section.defaultActionKind())

        assertEquals(ChatAdapterDefaultAction.Allow, parseChatAdapterDefaultAction("allow"))
        assertEquals(ChatAdapterDefaultAction.Block, parseChatAdapterDefaultAction("BLOCK"))
        assertEquals(ChatAdapterDefaultAction.Unknown, parseChatAdapterDefaultAction("inherit"))
        assertEquals(ChatAdapterDefaultAction.Unknown, parseChatAdapterDefaultAction(null))
        val defaults: ChatAdapterPolicyGlobalDefaultsDto =
            ChatAdapterPolicyGlobalDefaultsDto(group = "block", privateSection = "allow")
        assertEquals(ChatAdapterDefaultAction.Block, defaults.groupAction())
        assertEquals(ChatAdapterDefaultAction.Allow, defaults.privateAction())
    }

    @Test
    fun paginationDistinguishesEmptyAndLastPage() {
        assertTrue(ChatSessionListResponseDto(success = true).isEmptyPage())
        assertFalse(ChatSessionListResponseDto(success = true, sessions = listOf(ChatStreamDto())).isEmptyPage())
        assertTrue(ChatSessionListResponseDto(success = true).isLastPage(200))
        assertFalse(ChatSessionListResponseDto(success = true).isLastPage(0), "limit 不是正数时不做末尾判断")
        assertFalse(
            ChatSessionListResponseDto(success = true, sessions = List(2) { ChatStreamDto() }).isLastPage(2),
        )
        assertTrue(
            ChatSessionListResponseDto(success = true, sessions = List(2) { ChatStreamDto() }).isLastPage(3),
        )

        assertTrue(ChatHistoryResponseDto(success = true).isEmptyPage())
        assertTrue(ChatHistoryResponseDto(success = true).isLastPage(50))
        assertFalse(ChatHistoryResponseDto(success = true).isLastPage(0))
        val fullPage: ChatHistoryResponseDto =
            ChatHistoryResponseDto(success = true, messages = List(50) { ChatHistoryMessageDto() })
        assertFalse(fullPage.isLastPage(50), "整页返回说明可能还有更早的消息")
        assertTrue(fullPage.isLastPage(51))
    }
}

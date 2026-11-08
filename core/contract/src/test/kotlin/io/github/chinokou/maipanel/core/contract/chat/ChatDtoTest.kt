package io.github.chinokou.maipanel.core.contract.chat

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import io.github.chinokou.maipanel.core.contract.error.ParsedError
import io.github.chinokou.maipanel.core.contract.error.parseErrorBody
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 聊天域 DTO 的 fixtures 解码与请求体编码（契约快照 `chat.md`）。 */
class ChatDtoTest {
    // ------------------------------------------------------------ 会话列表

    @Test
    fun sessionListDecodesInternalAndExternalStreams() {
        val response: ChatSessionListResponseDto = decode("sessions-list")

        assertTrue(response.success)
        assertEquals(2, response.total)
        assertEquals(2, response.sessions.size)
        assertFalse(response.isEmptyPage())

        val internalStream: ChatStreamDto = response.sessions.first()
        assertEquals(12L, internalStream.id)
        assertEquals("session-placeholder-internal", internalStream.sessionId)
        assertEquals("占位私聊", internalStream.displayName)
        assertEquals(ChatType.Private, internalStream.chatTypeKind())
        assertEquals("owner", internalStream.targetId)
        assertEquals("internal", internalStream.platform)
        assertNull(internalStream.accountId)
        assertNull(internalStream.scope)
        assertEquals("owner", internalStream.userId)
        assertEquals("占位昵称", internalStream.userNickname)
        assertNull(internalStream.userCardname)
        assertNull(internalStream.groupId)
        assertNull(internalStream.groupName)
        assertEquals(42, internalStream.messageCount)
        assertEquals(3, internalStream.expressionCount)
        assertEquals(1, internalStream.jargonCount)
        assertEquals(Instant.ofEpochSecond(1700000000, 500_000_000), internalStream.createdInstant())
        assertEquals(Instant.ofEpochSecond(1700003600), internalStream.lastActiveInstant())
        assertEquals("", internalStream.latestMessage, "服务端写死为空串")
        assertEquals(Instant.ofEpochSecond(1700003600), internalStream.latestMessageInstant())
        assertEquals("占位私聊", internalStream.displayTitle())

        val groupStream: ChatStreamDto = response.sessions.last()
        assertEquals(8L, groupStream.id)
        assertEquals(ChatType.Group, groupStream.chatTypeKind())
        assertEquals("group-placeholder-1", groupStream.groupId)
        assertEquals("占位群名", groupStream.groupName)
        assertNull(groupStream.userId)
        assertNull(groupStream.createdInstant())
        assertNull(groupStream.lastActiveInstant())
        assertNull(groupStream.latestMessageInstant())
        assertEquals(7, groupStream.messageCount)
        assertEquals("占位群聊", groupStream.displayTitle())
    }

    @Test
    fun sessionListPageBoundaryDistinguishesEmptyAndLastPage() {
        val response: ChatSessionListResponseDto = decode("sessions-list")

        assertFalse(response.isLastPage(2), "返回条数等于 limit 说明后面可能还有")
        assertTrue(response.isLastPage(3), "返回条数小于 limit 说明已到尾")

        val empty: ChatSessionListResponseDto = decode("sessions-list-empty")
        assertTrue(empty.success)
        assertEquals(0, empty.total)
        assertTrue(empty.isEmptyPage())
        assertTrue(empty.isLastPage(200))
        assertFalse(empty.isLastPage(0), "limit 不是正数时不做末尾判断")
    }

    // ------------------------------------------------------------ 会话详情

    @Test
    fun sessionDetailDecodesGroupConfiguration() {
        val response: ChatSessionDetailResponseDto = decode("session-detail")

        assertTrue(response.success)
        val detail: ChatSessionDetailDto = response.detail
        assertEquals("session-placeholder-group", detail.sessionId)
        assertEquals("占位群聊", detail.displayName)
        assertEquals(ChatType.Group, detail.chatTypeKind())
        assertTrue(detail.isGroup())
        assertFalse(detail.isPrivate())
        assertEquals("qq", detail.platform)
        assertEquals("group-placeholder-1", detail.groupId)
        assertNull(detail.userId)

        assertTrue(detail.expression.use)
        assertFalse(detail.expression.learn)
        val matchedRule: ChatMatchedLearningRuleDto = assertNotNull(detail.expression.matchedRule)
        assertEquals("qq", matchedRule.platform)
        assertEquals("group-placeholder-1", matchedRule.itemId)
        assertEquals(ChatType.Group, matchedRule.typeKind())
        assertTrue(matchedRule.use)
        assertFalse(matchedRule.learn)
        assertFalse(matchedRule.isDefault)
        assertFalse(matchedRule.isPlatformDefault)
        assertFalse(matchedRule.isWildcard)

        assertTrue(detail.jargon.use)
        assertTrue(detail.jargon.learn)
        assertNull(detail.jargon.matchedRule, "null 表示没有命中项")

        val frequency: ChatTalkFrequencyDto = detail.talkFrequency
        assertTrue(frequency.enabled)
        assertEquals(0.2, frequency.baseValue)
        assertEquals("0.20（20.0%）", frequency.baseValueLabel)
        assertEquals(0.35, frequency.effectiveValue)
        assertEquals("0.35（35.0%）", frequency.effectiveValueLabel)
        assertEquals("09:30", frequency.currentTime)
        assertEquals(2, frequency.matchedRules.size)
        val effectiveRule: ChatTalkRuleDto = assertNotNull(frequency.effectiveRule())
        assertEquals("08:00-12:00", effectiveRule.time)
        assertEquals(0.35, effectiveRule.value)
        assertEquals(5, effectiveRule.targetPriority)
        assertEquals(2, effectiveRule.timePriority)
        assertTrue(effectiveRule.timeActive)
        assertTrue(effectiveRule.isEffective)
        assertFalse(effectiveRule.isDefaultTarget)
        assertEquals(ChatType.Group, effectiveRule.typeKind())
        val fallbackRule: ChatTalkRuleDto = frequency.matchedRules.last()
        assertEquals("*", fallbackRule.time)
        assertEquals(1, fallbackRule.targetPriority)
        assertEquals(3, fallbackRule.timePriority)
        assertFalse(fallbackRule.isEffective)
        assertTrue(fallbackRule.isDefaultTarget)

        assertNull(detail.privateReply, "群聊没有私聊暂停结构")
        assertEquals(ChatType.Group, detail.prompts.basePromptTypeKind())
        assertEquals("群聊提示词", detail.prompts.basePromptTitle)
        assertEquals("占位基础提示词", detail.prompts.basePrompt)
        assertEquals(
            3,
            detail.prompts.chatPrompts
                .single()
                .index,
        )
        assertEquals(
            ChatType.Group,
            detail.prompts.chatPrompts
                .single()
                .ruleTypeKind(),
        )

        assertEquals(2, detail.adapters.size)
        val routed: ChatAdapterDetailDto = assertNotNull(detail.adapterById("adapter-placeholder-1"))
        assertEquals("plugin-placeholder", routed.pluginId)
        assertEquals("gateway-placeholder", routed.gatewayName)
        assertEquals("onebot", routed.protocol)
        assertEquals("", routed.routeType)
        assertTrue(routed.sendBound)
        assertTrue(routed.receiveBound)
        assertTrue(routed.routed)
        assertTrue(routed.policy.allowed)
        assertTrue(routed.policy.configured)
        assertEquals(ChatType.Group, routed.policy.chatTypeKind())
        assertEquals(ChatPolicyListType.Whitelist, routed.policy.listTypeKind())
        assertEquals(ChatPolicySource.Adapter, routed.policy.sourceKind())
        assertEquals("matched_whitelist", routed.policy.reason)
        assertEquals(listOf("group-placeholder-1"), routed.policy.matchedIds)

        val idle: ChatAdapterDetailDto = assertNotNull(detail.adapterById("adapter-placeholder-2"))
        assertFalse(idle.routed)
        assertFalse(idle.policy.configured)
        assertEquals(ChatPolicyListType.None, idle.policy.listTypeKind())
        assertEquals(ChatPolicySource.ImplicitDefault, idle.policy.sourceKind())
        assertTrue(idle.policy.matchedIds.isEmpty())

        assertEquals(1, detail.routedAdapters().size)
        assertNull(detail.adapterById("adapter-placeholder-missing"))
    }

    @Test
    fun sessionDetailPrivateKeepsMissingOptionalFields() {
        val response: ChatSessionDetailResponseDto = decode("session-detail-private")

        assertTrue(response.success)
        val detail: ChatSessionDetailDto = response.detail
        assertEquals(ChatType.Private, detail.chatTypeKind())
        assertTrue(detail.isPrivate())
        assertEquals("telegram", detail.platform)
        assertEquals("user-placeholder-1", detail.userId)
        assertNull(detail.groupId)

        assertNull(detail.expression.matchedRule)
        assertNull(detail.jargon.matchedRule)
        assertFalse(detail.talkFrequency.enabled)
        assertEquals(1.0, detail.talkFrequency.baseValue)
        assertEquals("正常回复", detail.talkFrequency.baseValueLabel)
        assertEquals("", detail.talkFrequency.currentTime, "缺字段取默认空串")
        assertTrue(detail.talkFrequency.matchedRules.isEmpty())
        assertNull(detail.talkFrequency.effectiveRule())

        val privateReply: ChatPrivateReplyDetailDto = assertNotNull(detail.privateReply)
        assertFalse(privateReply.paused)
        assertTrue(privateReply.globalPaused)
        assertFalse(privateReply.hasOverride, "缺 has_override 时取 false")
        assertTrue(privateReply.followsGlobal())

        assertEquals("", detail.prompts.basePromptTitle, "缺字段取默认空串")
        assertEquals("占位私聊提示词", detail.prompts.basePrompt)
        assertTrue(detail.prompts.chatPrompts.isEmpty())
        assertTrue(detail.adapters.isEmpty())
    }

    @Test
    fun writeEchoDetailDecodesUpdatedRules() {
        val response: ChatSessionDetailResponseDto = decode("detail-after-write")

        assertTrue(response.success)
        val detail: ChatSessionDetailDto = response.detail
        assertEquals("session-placeholder-group", detail.sessionId)
        assertFalse(detail.expression.use)
        assertTrue(detail.expression.learn)
        val matchedRule: ChatMatchedLearningRuleDto = assertNotNull(detail.expression.matchedRule)
        assertFalse(matchedRule.use)
        assertTrue(matchedRule.learn)
        assertEquals(2, detail.prompts.chatPrompts.size)
        assertEquals(listOf(3, 4), detail.prompts.chatPrompts.map { rule -> rule.index })
        assertEquals(
            "占位新增提示词",
            detail.prompts.chatPrompts
                .last()
                .prompt,
        )
        assertTrue(detail.talkFrequency.matchedRules.isEmpty())
        assertTrue(detail.adapters.isEmpty())
    }

    // ------------------------------------------------------------ 内置聊天室历史

    @Test
    fun historyDecodesTextAndRichMessagesWithInlineMedia() {
        val response: ChatHistoryResponseDto = decode("history")

        assertTrue(response.success)
        assertEquals(3, response.total)
        assertEquals(3, response.messages.size)
        assertFalse(response.isEmptyPage())

        val userMessage: ChatHistoryMessageDto = response.messages.first()
        assertEquals("message-placeholder-1", userMessage.id)
        assertEquals(ChatMessageRole.User, userMessage.roleKind())
        assertEquals(ChatMessageFormat.Text, userMessage.formatKind())
        assertEquals("占位历史消息一", userMessage.content)
        assertEquals(Instant.ofEpochSecond(1700000000, 250_000_000), userMessage.sentInstant())
        assertEquals("占位昵称", userMessage.senderLabel())
        assertEquals("user-placeholder-1", userMessage.senderId)
        assertFalse(userMessage.isBot)
        assertTrue(userMessage.segmentsOrEmpty().isEmpty(), "文本消息的 segments 为 null")

        val richMessage: ChatHistoryMessageDto = response.messages[1]
        assertEquals(ChatMessageRole.Bot, richMessage.roleKind())
        assertEquals(ChatMessageFormat.Rich, richMessage.formatKind())
        val segments: List<ChatMessageSegmentDto> = richMessage.segmentsOrEmpty()
        assertEquals(9, segments.size)
        assertEquals(
            listOf(
                ChatSegmentKind.Text,
                ChatSegmentKind.Image,
                ChatSegmentKind.Emoji,
                ChatSegmentKind.Voice,
                ChatSegmentKind.File,
                ChatSegmentKind.At,
                ChatSegmentKind.Reply,
                ChatSegmentKind.Forward,
                ChatSegmentKind.Unknown,
            ),
            segments.map { segment -> segment.segmentKind() },
        )
        assertEquals("占位富文本开头", segments[0].textOrNull())
        assertNull(segments[0].inlineMediaOrNull(), "文本段不是内联媒体")
        assertTrue(segments[1].inlineMediaOrNull().orEmpty().startsWith("data:image/png;base64,"))
        assertTrue(segments[2].inlineMediaOrNull().orEmpty().startsWith("data:image/gif;base64,"))
        assertTrue(segments[3].inlineMediaOrNull().orEmpty().startsWith("data:audio/wav;base64,"))
        assertNull(segments[1].textOrNull(), "图片段没有纯文本")
        assertIs<JsonObject>(segments[4].data, "文件段的数据是对象")
        assertIs<JsonObject>(segments[5].data, "提及段的数据是对象")
        assertIs<JsonObject>(segments[6].data, "引用回复段的数据是对象")
        assertIs<JsonArray>(segments[7].data, "合并转发段的数据是节点数组")
        assertNull(segments[7].inlineMediaOrNull())
        assertEquals("markdown", segments[8].originalType)

        val longMessage: ChatHistoryMessageDto = response.messages.last()
        assertEquals(ChatMessageFormat.Text, longMessage.formatKind())
        assertEquals(600, longMessage.content.length)
        assertEquals(
            Instant.ofEpochSecond(1700000200, 750_000_000),
            longMessage.sentInstant(),
        )
        assertEquals("占位机器人", longMessage.senderLabel())
    }

    @Test
    fun historyEmptyPageAndClearResult() {
        val empty: ChatHistoryResponseDto = decode("history-empty")
        assertTrue(empty.success)
        assertTrue(empty.messages.isEmpty())
        assertEquals(0, empty.total)
        assertTrue(empty.isEmptyPage())
        assertTrue(empty.isLastPage(50))

        val cleared: MessageResponseDto = decode("history-cleared")
        assertTrue(cleared.success)
        assertEquals("已清空 3 条聊天记录", cleared.message, "清空条数只在 message 文字里")
    }

    // ------------------------------------------------------------ 元信息与人物

    @Test
    fun infoDecodesBareDictionary() {
        val info: ChatInfoDto = decode("info")

        assertEquals("占位机器人", info.botName)
        assertEquals("internal", info.platform)
        assertEquals(2, info.activeSessions)
    }

    @Test
    fun personsDecodeKnownAndUnknownPeople() {
        val response: ChatPersonListResponseDto = decode("persons")

        assertTrue(response.success)
        assertNull(response.message)
        assertEquals(2, response.total)
        val known: ChatPersonDto = response.persons.first()
        assertEquals("person-placeholder-1", known.personId)
        assertEquals("user-placeholder-1", known.userId)
        assertEquals("占位称呼", known.personName)
        assertEquals("占位昵称", known.nickname)
        assertTrue(known.isKnown)
        assertEquals("qq", known.platform)
        assertEquals("占位称呼", known.displayLabel())

        val unknown: ChatPersonDto = response.persons.last()
        assertNull(unknown.personName)
        assertFalse(unknown.isKnown)
        assertEquals("占位昵称二", unknown.displayLabel())
    }

    @Test
    fun personsQueryFailureIsBusinessFailure() {
        val response: ChatPersonListResponseDto = decode("persons-error")

        assertFalse(response.success, "HTTP 200 加 success:false 是业务失败")
        assertEquals("角色库查询失败", response.message)
        assertTrue(response.persons.isEmpty())
        assertEquals(0, response.total)
    }

    @Test
    fun platformsAggregateCounts() {
        val response: ChatPlatformListResponseDto = decode("platforms")

        assertTrue(response.success)
        assertEquals(2, response.platforms.size)
        assertEquals(ChatPlatformCountDto(platform = "qq", count = 6), response.platforms.first())
        assertEquals(ChatPlatformCountDto(platform = "telegram", count = 3), response.platforms.last())

        val failure: ChatPlatformListResponseDto = decode("platforms-error")
        assertFalse(failure.success)
        assertEquals("平台统计查询失败", failure.message)
        assertTrue(failure.platforms.isEmpty())
    }

    // ------------------------------------------------------------ 目标解析与放行状态

    @Test
    fun resolveTargetHitAndMiss() {
        val hit: ChatResolveTargetResponseDto = decode("resolve-target")

        assertTrue(hit.success)
        assertTrue(hit.found)
        val stream: ChatStreamDto = assertNotNull(hit.session)
        assertEquals("session-placeholder-group", stream.sessionId)
        assertEquals(0, stream.messageCount, "解析路径不统计消息数")
        assertEquals(0, stream.expressionCount)
        assertEquals(0, stream.jargonCount)

        val miss: ChatResolveTargetResponseDto = decode("resolve-target-missing")
        assertTrue(miss.success)
        assertFalse(miss.found)
        assertNull(miss.session)
    }

    @Test
    fun resolveTargetsKeepsInputOrder() {
        val response: ChatResolveTargetsResponseDto = decode("resolve-targets")

        assertTrue(response.success)
        assertEquals(2, response.results.size)
        assertTrue(response.results.first().found)
        assertNotNull(response.results.first().session)
        assertFalse(response.results.last().found)
        assertNull(response.results.last().session)
    }

    @Test
    fun adapterStatusKeepsKnownStreamsOnly() {
        val response: ChatAdapterStatusResponseDto = decode("adapter-status")

        assertTrue(response.success)
        assertEquals(3, response.statuses.size)
        val allowed: ChatAdapterStatusDto = assertNotNull(response.statuses["session-placeholder-group"])
        assertTrue(allowed.allowed)
        assertEquals("", allowed.reason, "空 reason 表示放行")
        assertFalse(allowed.isBlocked())
        val unavailable: ChatAdapterStatusDto = assertNotNull(response.statuses["session-placeholder-internal"])
        assertTrue(unavailable.allowed)
        assertEquals("adapter_unavailable", unavailable.reason)
        val blocked: ChatAdapterStatusDto = assertNotNull(response.statuses["session-placeholder-private"])
        assertFalse(blocked.allowed)
        assertTrue(blocked.isBlocked())
        assertNull(response.statuses["session-placeholder-missing"], "不存在的流不出现在结果里")

        val empty: ChatAdapterStatusResponseDto = decode("adapter-status-empty")
        assertTrue(empty.success)
        assertTrue(empty.statuses.isEmpty())
    }

    // ------------------------------------------------------------ 适配器策略

    @Test
    fun adapterPluginPolicyDecodesGroupsAndIdentity() {
        val response: ChatAdapterPluginPolicyResponseDto = decode("adapter-policy-read")

        assertTrue(response.success)
        assertEquals("plugin-placeholder", response.pluginId)
        assertEquals(ChatAdapterDefaultAction.Block, response.globalDefaults.groupAction())
        assertEquals(ChatAdapterDefaultAction.Allow, response.globalDefaults.privateAction())

        val policy: ChatAdapterHostPolicyDto = response.policy
        assertEquals(ChatPolicyAction.Inherit, policy.group.defaultActionKind())
        assertEquals(listOf("group-placeholder-1"), policy.group.allowIds)
        assertTrue(policy.group.denyIds.isEmpty())
        assertEquals(ChatPolicyAction.Block, policy.privateSection.defaultActionKind())
        assertEquals(listOf("user-placeholder-9"), policy.privateSection.denyIds)
        assertEquals("group-default", policy.activeGroup)
        val activeGroup: ChatAdapterPolicyGroupDto = assertNotNull(policy.activePolicyGroup())
        assertEquals("占位分组", activeGroup.name)
        assertTrue(activeGroup.group.allowIds.contains("group-placeholder-1"))

        val identity: ChatAdapterIdentityDto = assertNotNull(response.activeIdentity)
        assertEquals("adapter-placeholder-1", identity.adapterId)
        assertEquals("plugin-placeholder", identity.pluginId)
        assertEquals("gateway-placeholder", identity.gatewayName)
        assertEquals("qq", identity.platform)
        assertEquals("account-placeholder", identity.accountId)
        assertEquals("scope-placeholder", identity.scope)
        assertTrue(response.hasEntry)
        val entry: ChatAdapterAccountEntryDto = response.accountEntries.single()
        assertEquals("account-placeholder", entry.accountId)
        assertNotNull(entry.rules.group)
        assertNull(entry.rules.privateSection, "只含配置过的聊天类型")
    }

    @Test
    fun adapterPluginPolicyWriteEchoDecodesSwitchedGroup() {
        val response: ChatAdapterPluginPolicyResponseDto = decode("adapter-policy-write")

        assertTrue(response.success)
        assertEquals(ChatPolicyAction.Allow, response.policy.group.defaultActionKind())
        assertEquals(listOf("group-placeholder-2"), response.policy.group.denyIds)
        assertEquals("group-switched", response.policy.activeGroup)
        val identity: ChatAdapterIdentityDto = assertNotNull(response.activeIdentity)
        assertNull(identity.scope)
        assertEquals(ChatAdapterDefaultAction.Allow, response.globalDefaults.groupAction())
        assertTrue(response.accountEntries.isEmpty())
    }

    @Test
    fun adapterPolicyDefaultsDecodeAndEncode() {
        val response: ChatAdapterPolicyDefaultsResponseDto = decode("adapter-policy-defaults")

        assertTrue(response.success)
        assertEquals(ChatAdapterDefaultAction.Block, response.defaults.groupAction())
        assertEquals(ChatAdapterDefaultAction.Allow, response.defaults.privateAction())

        assertEquals(
            "{}",
            ContractJson.encodeToString(ChatAdapterPolicyDefaultsRequestDto()),
            "两项取默认值时省略，服务端按 allow 处理",
        )
        val groupOnly: String =
            ContractJson.encodeToString(ChatAdapterPolicyDefaultsRequestDto(group = ChatPolicyAction.Block))
        assertTrue(groupOnly.contains("\"group\":\"block\""))
        assertFalse(groupOnly.contains("\"private\""), "没传的私聊项由服务端写默认值")
        val both: String =
            ContractJson.encodeToString(
                ChatAdapterPolicyDefaultsRequestDto(
                    group = ChatPolicyAction.Block,
                    privateSection = ChatPolicyAction.Block,
                ),
            )
        assertTrue(both.contains("\"group\":\"block\""))
        assertTrue(both.contains("\"private\":\"block\""))
    }

    @Test
    fun adapterPluginPolicyUpdateRequestEncodesGroups() {
        assertEquals("{}", ContractJson.encodeToString(ChatAdapterPolicyUpdateRequestDto()))

        val request: ChatAdapterPolicyUpdateRequestDto =
            ChatAdapterPolicyUpdateRequestDto(
                group = ChatAdapterPolicySectionDto(defaultAction = ChatPolicyAction.Allow.wireValue),
                privateSection = ChatAdapterPolicySectionDto(defaultAction = ChatPolicyAction.Block.wireValue),
                policyGroups =
                    listOf(
                        ChatAdapterPolicyGroupDto(
                            id = "group-placeholder",
                            name = "占位分组",
                            group = ChatAdapterPolicySectionDto(defaultAction = ChatPolicyAction.Allow.wireValue),
                            privateSection = ChatAdapterPolicySectionDto(defaultAction = ChatPolicyAction.Block.wireValue),
                        ),
                    ),
                activeGroup = "group-placeholder",
            )
        val encoded: String = ContractJson.encodeToString(request)

        assertTrue(encoded.contains("\"default_action\":\"allow\""))
        assertTrue(encoded.contains("\"policy_groups\":["))
        assertTrue(encoded.contains("\"active_group\":\"group-placeholder\""))
    }

    // ------------------------------------------------------------ 删除与写操作

    @Test
    fun sessionDeleteDecodesConditionalItems() {
        val response: ChatSessionDeleteResponseDto = decode("session-deleted")

        assertTrue(response.success)
        assertEquals("session-placeholder-group", response.sessionId)
        assertEquals(57, response.deletedTotal)
        assertEquals(1, response.jargons.deleted)
        assertEquals(2, response.jargons.unlinked)
        assertEquals(3, response.jargons.removedRefs)
        assertEquals(8, response.items.size)
        val overrideItem: ChatSessionDeleteItemDto = response.items.first()
        assertEquals("adapter_policy_overrides", overrideItem.key)
        assertEquals(1, overrideItem.count)
        assertNull(overrideItem.unlinked, "unlinked 只有黑话项有")
        val jargonItem: ChatSessionDeleteItemDto = response.items[1]
        assertEquals("jargons", jargonItem.key)
        assertEquals(2, jargonItem.unlinked)
        assertEquals("chat_sessions", response.items.last().key)
        assertEquals(1, response.items.last().count)
    }

    @Test
    fun writeRequestBodiesEncodeOnlyExplicitFields() {
        assertEquals("{}", ContractJson.encodeToString(ChatLearningUpdateRequestDto()))

        val stopped: String =
            ContractJson.encodeToString(ChatLearningUpdateRequestDto(use = false, learn = false))
        assertTrue(stopped.contains("\"use\":false"))
        assertTrue(stopped.contains("\"learn\":false"))

        val prompt: String = ContractJson.encodeToString(ChatPromptSaveRequestDto(prompt = "占位提示词"))
        assertEquals("{\"prompt\":\"占位提示词\"}", prompt)

        val frequency: String =
            ContractJson.encodeToString(
                ChatTalkFrequencySaveRequestDto(
                    previousTime = "*",
                    time = "08:00-12:00",
                    value = 0.35,
                ),
            )
        assertTrue(frequency.contains("\"previous_time\":\"*\""))
        assertTrue(frequency.contains("\"time\":\"08:00-12:00\""))
        assertTrue(frequency.contains("\"value\":0.35"))

        val defaultTime: String = ContractJson.encodeToString(ChatTalkFrequencySaveRequestDto(value = 0.2))
        assertTrue(defaultTime.contains("\"value\":0.2"))
        assertFalse(defaultTime.contains("\"time\""), "缺省的时段由服务端按 * 处理")

        val adapterPolicy: String =
            ContractJson.encodeToString(
                ChatSessionAdapterPolicyRequestDto(
                    adapterId = "adapter-placeholder-1",
                    action = ChatPolicyAction.Inherit,
                ),
            )
        assertEquals("{\"adapter_id\":\"adapter-placeholder-1\",\"action\":\"inherit\"}", adapterPolicy)
    }

    @Test
    fun privateReplyPauseKeepsExplicitNullOnTheWire() {
        assertEquals(
            "{\"paused\":null}",
            ContractJson.encodeToString(
                ChatPrivateReplyPauseRequestDto(paused = ChatPrivateReplyPauseSetting.FollowGlobal),
            ),
            "null 表示删除覆盖，必须真的写进请求体",
        )
        assertEquals(
            "{\"paused\":true}",
            ContractJson.encodeToString(ChatPrivateReplyPauseRequestDto(paused = ChatPrivateReplyPauseSetting.Paused)),
        )
        assertEquals(
            "{\"paused\":false}",
            ContractJson.encodeToString(ChatPrivateReplyPauseRequestDto(paused = ChatPrivateReplyPauseSetting.Resumed)),
        )
        assertEquals(
            ChatPrivateReplyPauseSetting.FollowGlobal,
            ContractJson.decodeFromString<ChatPrivateReplyPauseRequestDto>("{\"paused\":null}").paused,
        )
        assertEquals(
            ChatPrivateReplyPauseSetting.Paused,
            ContractJson.decodeFromString<ChatPrivateReplyPauseRequestDto>("{\"paused\":true}").paused,
        )
        assertFailsWith<SerializationException>("缺 paused 的请求体与快照的 422 对齐") {
            ContractJson.decodeFromString<ChatPrivateReplyPauseRequestDto>("{}")
        }
    }

    // ------------------------------------------------------------ 错误分支

    @Test
    fun notFoundBodyCarriesServerMessage() {
        val notFound: ParsedError = parseErrorBody(Fixtures.read("chat", "session-not-found"))
        assertEquals("聊天流不存在: session-placeholder-missing", notFound.message)
        assertTrue(notFound.fieldErrors.isEmpty())

        val adapterOffline: ParsedError = parseErrorBody(Fixtures.read("chat", "adapter-policy-not-running"))
        assertEquals("适配器当前未运行，无法确定规则归属，请先启动适配器", adapterOffline.message)

        val emptyPrompt: ParsedError = parseErrorBody(Fixtures.read("chat", "prompt-empty"))
        assertEquals("Prompt 不能为空", emptyPrompt.message)
    }

    @Test
    fun validationBodiesCarryFieldLocations() {
        val frequency: ParsedError = parseErrorBody(Fixtures.read("chat", "talk-frequency-value-out-of-range"))
        assertNull(frequency.message)
        val frequencyError = frequency.fieldErrors.single()
        assertEquals(listOf("body", "value"), frequencyError.location)
        assertEquals("less_than_equal", frequencyError.type)
        assertTrue(frequencyError.message.contains("less than or equal to 1"))

        val limit: ParsedError = parseErrorBody(Fixtures.read("chat", "sessions-limit-out-of-range"))
        assertEquals(listOf("query", "limit"), limit.fieldErrors.single().location)
        assertEquals("less_than_equal", limit.fieldErrors.single().type)

        val paused: ParsedError = parseErrorBody(Fixtures.read("chat", "private-reply-pause-missing"))
        assertEquals(listOf("body", "paused"), paused.fieldErrors.single().location)
        assertEquals("missing", paused.fieldErrors.single().type)

        val action: ParsedError = parseErrorBody(Fixtures.read("chat", "adapter-policy-invalid-action"))
        assertEquals(listOf("body", "group", "default_action"), action.fieldErrors.single().location)
        assertEquals("enum", action.fieldErrors.single().type)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("chat", name))
}

package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 语料域 DTO 的 fixtures 解码（契约快照）。 */
class CorpusDtoTest {
    @Test
    fun personListDecodesKnownAndUnknownProfiles() {
        val response: PersonListResponseDto = decode("person-list")

        assertTrue(response.success)
        assertEquals(2, response.total)
        assertEquals(1, response.page)
        assertEquals(20, response.pageSize)
        val known: PersonInfoDto = response.data.first()
        assertEquals(7L, known.id)
        assertTrue(known.isKnown)
        assertEquals("person-placeholder-1", known.personId)
        assertEquals("占位称呼一", known.personName)
        assertEquals("占位理由", known.nameReason)
        assertEquals("qq", known.platform)
        assertEquals("10001", known.userId)
        assertEquals("占位昵称一", known.nickname)
        val groupNickNames = assertNotNull(known.groupNickNames)
        assertEquals("group-1", groupNickNames.single().groupId)
        assertEquals("占位群名片", groupNickNames.single().groupCardName)
        assertEquals("占位记忆要点", known.memoryPoints)
        assertEquals(3, known.knowTimes)
        assertEquals(Instant.ofEpochSecond(1700000000, 500_000_000), known.knowSinceInstant())
        assertEquals(Instant.ofEpochSecond(1700003600), known.lastKnowInstant())
        assertEquals("占位称呼一", known.displayName())

        val unknown: PersonInfoDto = response.data.last()
        assertFalse(unknown.isKnown)
        assertNull(unknown.personName)
        assertNull(unknown.nickname)
        assertNull(unknown.groupNickNames)
        assertNull(unknown.memoryPoints)
        assertNull(unknown.knowTimes)
        assertNull(unknown.knowSince)
        assertNull(unknown.lastKnow)
        assertNull(unknown.knowSinceInstant())
        assertNull(unknown.lastKnowInstant())
        assertEquals("10002", unknown.displayName())
    }

    @Test
    fun personListEmptyDecodesEmptyData() {
        val response: PersonListResponseDto = decode("person-list-empty")

        assertTrue(response.success)
        assertEquals(0, response.total)
        assertTrue(response.data.isEmpty())
    }

    @Test
    fun personStatsDecodesPlatformCounts() {
        val response: PersonStatsResponseDto = decode("person-stats")

        assertEquals(9, response.data.total)
        assertEquals(4, response.data.known)
        assertEquals(5, response.data.unknown)
        assertEquals(mapOf("qq" to 6, "telegram" to 3), response.data.platforms)
    }

    @Test
    fun personBatchDeleteKeepsOverallAndItemFailures() {
        val response: PersonBatchDeleteResponseDto = decode("person-batch-delete-partial")

        assertTrue(response.success, "整体结果由信封的 success 表示")
        assertEquals(2, response.deletedCount)
        assertEquals(1, response.failedCount, "逐项失败数量单独保留")
        assertEquals(listOf("person-placeholder-missing"), response.failedIds)
        assertTrue(response.hasItemFailures())
    }

    @Test
    fun expressionListDistinguishesGlobalRecordAndMissingFields() {
        val response: ExpressionListResponseDto = decode("expression-list")

        assertTrue(response.success)
        assertEquals(2, response.total)
        val scoped: ExpressionDto = response.data.first()
        assertEquals(11L, scoped.id)
        assertEquals("占位情景一", scoped.situation)
        assertEquals("占位风格一", scoped.style)
        assertEquals(Instant.ofEpochSecond(1700007200, 250_000_000), scoped.lastActiveInstant())
        assertEquals(Instant.ofEpochSecond(1699999999), scoped.createInstant())
        assertEquals("chat-1", scoped.chatId)
        assertEquals("占位聊天流", scoped.chatName)
        assertTrue(scoped.checked)
        assertEquals(ExpressionModifier.User, scoped.modifierKind())
        assertFalse(scoped.isGlobalRecord())

        val global: ExpressionDto = response.data.last()
        assertEquals(0.0, global.lastActiveTime, "服务端用 0 表示无记录")
        assertNull(global.lastActiveInstant())
        assertNull(global.createDate)
        assertNull(global.createInstant())
        assertNull(global.modifiedBy)
        assertNull(global.modifierKind(), "没有修改来源时保持 null")
        assertEquals("", global.chatId)
        assertTrue(global.isGlobalRecord())
    }

    @Test
    fun expressionListEmptyDecodesEmptyData() {
        val response: ExpressionListResponseDto = decode("expression-list-empty")

        assertEquals(0, response.total)
        assertTrue(response.data.isEmpty())
    }

    @Test
    fun expressionChatsAndTargetsDecodeCounts() {
        val chats: ChatListResponseDto = decode("expression-chats")
        val counted: ChatInfoDto = chats.data.first()
        assertEquals(2, counted.expressionCount)
        assertTrue(counted.hasExpressionCount())
        assertTrue(counted.isGroup)
        assertFalse(counted.isLegacy)
        assertFalse(counted.isOtherAccount)
        assertTrue(counted.useExpression)
        assertTrue(counted.enableLearning)
        assertEquals("account-1", counted.accountId)
        assertEquals("group-1", counted.targetId)
        val legacy: ChatInfoDto = chats.data.last()
        assertTrue(legacy.isLegacy)
        assertEquals(0, legacy.expressionCount)

        val targets: ChatListResponseDto = decode("expression-chat-targets")
        val target: ChatInfoDto = targets.data.first()
        assertNull(target.expressionCount, "导入目标端点的 expression_count 恒为 null")
        assertFalse(target.hasExpressionCount())
        val missingFlags: ChatInfoDto = targets.data.last()
        assertTrue(missingFlags.isLegacy)
        assertFalse(missingFlags.isGroup)
        assertFalse(missingFlags.isOtherAccount)
        assertTrue(missingFlags.useExpression)
        assertTrue(missingFlags.enableLearning)
    }

    @Test
    fun expressionClustersDecodeSummaryAndEmptyIndex() {
        val response: ExpressionClusterListResponseDto = decode("expression-clusters")

        assertTrue(response.success)
        assertTrue(response.indexExists)
        assertEquals("data/vectors/expression-index.json", response.indexPath)
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0), response.generatedLocalDateTime())
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 30, 0, 123_456_000), response.updatedLocalDateTime())
        assertEquals("占位模型", response.embeddingModel)
        assertNull(response.embeddingDimension, "维度为 0 时服务端输出 null")
        assertEquals(3, response.sampleCount)
        val cluster: ExpressionClusterDto = response.clusters.single()
        assertEquals("profile-1", cluster.embeddingProfileMarker)
        assertEquals(2L, cluster.clusterId)
        assertEquals(2, cluster.size)
        assertEquals(2, cluster.members.size)
        assertEquals(ExpressionModifier.Ai, cluster.members.first().modifierKind())
        assertNull(cluster.members.last().chatId)

        val empty: ExpressionClusterListResponseDto = decode("expression-clusters-empty")
        assertFalse(empty.indexExists)
        assertTrue(empty.clusters.isEmpty())
        assertNull(empty.generatedLocalDateTime())
        assertNull(empty.updatedLocalDateTime())
    }

    @Test
    fun expressionClusterMembersDecodeNestedMemberList() {
        val response: ExpressionClusterMemberListResponseDto = decode("expression-cluster-members")

        val cluster: ExpressionClusterDto = assertNotNull(response.cluster)
        assertEquals(2L, cluster.clusterId)
        assertEquals(2, response.data.size)
        assertEquals(ExpressionModifier.User, response.data.first().modifierKind())
        assertNull(response.data.last().modifiedBy)
        assertNull(response.data.last().modifierKind())
    }

    @Test
    fun expressionReviewLogsDecodeTimesAndOptionalFields() {
        val response: ExpressionReviewLogListResponseDto = decode("expression-review-logs")

        assertEquals(2, response.total)
        val passed: ExpressionReviewLogDto = response.data.first()
        assertEquals("review-log-1", passed.id)
        assertEquals(Instant.ofEpochSecond(1700000000), passed.createdInstant())
        assertEquals(11L, passed.expressionId)
        assertEquals("chat-1", passed.sessionId)
        assertTrue(passed.passed)
        assertFalse(passed.rescued)
        assertNull(passed.rescuedAt)
        assertNull(passed.rescuedInstant())
        assertNull(passed.error)

        val rejected: ExpressionReviewLogDto = response.data.last()
        assertEquals(Instant.ofEpochSecond(1700000100, 500_000_000), rejected.createdInstant())
        assertNull(rejected.expressionId, "被审记录可能已删除")
        assertTrue(rejected.rescued)
        assertEquals(12L, rejected.rescuedExpressionId)
        assertEquals(Instant.ofEpochSecond(1700000200), rejected.rescuedInstant())
        assertEquals("占位审核错误", rejected.error)
    }

    @Test
    fun expressionReviewStatsAreTopLevelWithoutEnvelope() {
        val stats: ExpressionReviewStatsDto = decode("expression-review-stats")

        assertEquals(10, stats.total)
        assertEquals(4, stats.unchecked)
        assertEquals(6, stats.passed)
        assertEquals(5, stats.aiChecked)
        assertEquals(1, stats.userChecked)
    }

    @Test
    fun expressionReviewBatchKeepsOverallAndItemResults() {
        val partial: ExpressionReviewBatchResponseDto = decode("expression-review-batch-partial")
        assertTrue(partial.success, "整体结果在信封上")
        assertEquals(2, partial.total)
        assertEquals(1, partial.succeeded)
        assertEquals(1, partial.failed)
        assertTrue(partial.hasItemFailures())
        assertEquals(listOf(99L), partial.failedItemIds())
        assertEquals("未找到 ID 为 99 的表达方式", partial.results.last().message)

        val rejected: ExpressionReviewBatchResponseDto = decode("expression-review-batch-rejected")
        assertFalse(rejected.success, "整体失败与逐项失败分开表示")
        assertEquals(2, rejected.failed)
        assertEquals(listOf(21L, 22L), rejected.failedItemIds())
        assertTrue(rejected.results.all { result -> !result.success })
        assertEquals("批量审核失败", rejected.message)
    }

    @Test
    fun expressionVectorSpacesDecodeSpacesAndIndexState() {
        val response: ExpressionVectorSpacesResponseDto = decode("expression-vector-spaces")

        assertTrue(response.success)
        assertEquals(ExpressionVectorIndexState.Ready, response.indexStateKind())
        assertEquals("profile-1", response.targetSpaceId)
        assertNull(response.lastError)
        assertEquals(2, response.items.size)
        val active: ExpressionVectorSpaceDto = response.items.first()
        assertEquals("profile-1", active.spaceId)
        assertEquals(ExpressionVectorSpaceState.Active, active.stateKind())
        assertFalse(active.canDelete)
        assertEquals(12L, active.vectorCount)
        assertEquals(12L, active.counts.expression)
        assertEquals(49152L, active.sizeBytes)
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0), active.lastUsedLocalDateTime())
        assertEquals(setOf("model", "dimension", "version"), active.embeddingFingerprint.keys)
        val saved: ExpressionVectorSpaceDto = response.items.last()
        assertEquals(ExpressionVectorSpaceState.Saved, saved.stateKind())
        assertTrue(saved.canDelete, "可删除只出现在 saved 分组")
        assertTrue(saved.embeddingFingerprint.isEmpty())
        assertNull(saved.lastUsedAt)
        assertNull(saved.lastUsedLocalDateTime())
        assertNull(saved.lastUsedInstant())

        val epochResponse: ExpressionVectorSpacesResponseDto =
            ContractJson.decodeFromString(
                ExpressionVectorSpacesResponseDto.serializer(),
                """{"success":true,"state":"ready","items":[{"space_id":"s1","state":"active","last_used_at":1764769200.5}]}""",
            )
        val epochSpace: ExpressionVectorSpaceDto = epochResponse.items.single()
        assertEquals(1764769200_500L, epochSpace.lastUsedInstant()?.toEpochMilli())
        assertNull(epochSpace.lastUsedLocalDateTime())
    }

    @Test
    fun expressionVectorBuildProgressDecodesStatuses() {
        val running: ExpressionVectorBuildProgressDto = decode("expression-vector-build-progress")
        assertEquals(ExpressionVectorBuildStatus.Running, running.statusKind())
        assertEquals(3, running.completed)
        assertEquals(9, running.total)
        assertEquals(33.3, running.percent)

        val disabled: ExpressionVectorBuildProgressDto = decode("expression-vector-build-progress-disabled")
        assertEquals(ExpressionVectorBuildStatus.Disabled, disabled.statusKind())
        assertEquals(0, disabled.completed)
        assertEquals(0, disabled.total)
        assertEquals(0.0, disabled.percent)
    }

    @Test
    fun expressionStatsDecodeTotals() {
        val response: ExpressionStatsSummaryResponseDto = decode("expression-stats-summary")

        assertEquals(12, response.data.total)
        assertEquals(5, response.data.recent7Days)
        assertEquals(2, response.data.chatCount)
        assertEquals(mapOf("chat-1" to 8, "chat-2" to 4), response.data.topChats)
    }

    @Test
    fun expressionExportDecodesIsoTimesAndModifiers() {
        val response: ExpressionExportResponseDto = decode("expression-export")

        assertTrue(response.success)
        assertEquals(1, response.version)
        assertEquals("maibot.expression.export", response.type)
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0), response.exportedLocalDateTime())
        assertEquals("占位聊天流", response.sourceChatName)
        assertEquals(2, response.count)
        val exported: ExpressionExportItemDto = response.expressions.first()
        assertEquals("占位情景一", exported.situation)
        assertEquals("[\"占位内容一\"]", exported.contentList)
        assertEquals(3, exported.count)
        assertEquals(LocalDateTime.of(2026, 11, 7, 9, 0), exported.lastActiveLocalDateTime())
        assertEquals(LocalDateTime.of(2026, 11, 1, 8, 0), exported.createLocalDateTime())
        assertTrue(exported.checked)
        assertEquals(ExpressionModifier.User, exported.modifierKind())
        assertEquals(ExpressionModifier.User, exported.importModifier())
        val empty: ExpressionExportItemDto = response.expressions.last()
        assertEquals("[]", empty.contentList)
        assertNull(empty.lastActiveLocalDateTime())
        assertNull(empty.createLocalDateTime())
        assertNull(empty.modifierKind())
        assertNull(empty.importModifier())
    }

    @Test
    fun expressionExportItemMinimalUsesDefaults() {
        val item: ExpressionExportItemDto = decode("expression-export-item-minimal")

        assertEquals("占位情景", item.situation)
        assertEquals("占位风格", item.style)
        assertEquals("[]", item.contentList)
        assertEquals(0, item.count)
        assertFalse(item.checked)
        assertNull(item.lastActiveTime)
        assertNull(item.createTime)
        assertNull(item.modifiedBy)
        assertNull(item.importModifier())
    }

    @Test
    fun expressionImportResponsesSeparateOverallAndItemFailures() {
        val partial: ExpressionImportResponseDto = decode("expression-import-partial")
        assertTrue(partial.success)
        val counts: CorpusImportCounts = partial.importCounts()
        assertEquals(1, counts.imported)
        assertEquals(1, counts.skipped)
        assertEquals(1, counts.failed)
        assertEquals(3, counts.total)
        assertTrue(counts.hasItemFailures)

        val refused: ExpressionImportResponseDto = decode("expression-import-refused")
        assertFalse(refused.success, "整体失败由信封表示")
        assertEquals("导入文件中没有表达方式", refused.message)
        assertEquals(0, refused.importCounts().total)
        assertFalse(refused.importCounts().hasItemFailures)
    }

    @Test
    fun expressionLegacyPreviewDecodesGroups() {
        val response: LegacyExpressionImportPreviewResponseDto = decode("expression-legacy-preview")

        assertTrue(response.success)
        assertEquals("data/webui_legacy_expression_imports/upload-1.db", response.dbPath)
        assertEquals(5, response.totalCount)
        assertEquals(1, response.matchedCount)
        assertEquals(1, response.unmatchedCount)
        val matched: LegacyExpressionImportGroupDto = response.groups.first()
        assertEquals("old-chat-1", matched.oldChatId)
        assertEquals(3, matched.expressionCount)
        assertEquals(CorpusChatType.Group, matched.chatTypeKind())
        assertTrue(matched.matched)
        assertEquals("chat-1", matched.matchedSessionId)
        assertEquals("account-1", matched.matchedSessions.single().accountId)
        val unmatched: LegacyExpressionImportGroupDto = response.groups.last()
        assertEquals(CorpusChatType.Unknown, unmatched.chatTypeKind())
        assertFalse(unmatched.matched)
        assertNull(unmatched.matchedSessionId)
        assertTrue(unmatched.matchedSessions.isEmpty())
    }

    @Test
    fun expressionLegacyImportCountsIncludeIgnoredGroups() {
        val response: LegacyExpressionImportResponseDto = decode("expression-legacy-import")

        assertTrue(response.success)
        assertEquals(CorpusImportCounts(imported = 3, skipped = 1, failed = 1), response.importCounts())
        assertEquals(1, response.ignoredGroupCount)
    }

    @Test
    fun expressionCreateAndUpdateDecodeMutationEnvelope() {
        val created: ExpressionCreateResponseDto = decode("expression-create")
        assertTrue(created.success)
        assertEquals("表达方式创建成功", created.message)
        val createdData: ExpressionDto = assertNotNull(created.data)
        assertEquals(21L, createdData.id)
        assertFalse(createdData.checked)
        assertNull(createdData.modifierKind())

        val updated: ExpressionUpdateResponseDto = decode("expression-update")
        assertEquals("成功更新 2 个字段", updated.message)
        val updatedData: ExpressionDto = assertNotNull(updated.data)
        assertTrue(updatedData.checked)
        assertEquals(ExpressionModifier.User, updatedData.modifierKind())
    }

    @Test
    fun jargonListDecodesTimestampsAndLegacyFlag() {
        val response: JargonListResponseDto = decode("jargon-list")

        assertTrue(response.success)
        assertEquals(2, response.total)
        val confirmed: JargonDto = response.data.first()
        assertEquals(31L, confirmed.id)
        assertEquals("占位词一", confirmed.content)
        assertEquals("占位含义一", confirmed.meaning)
        assertEquals("chat-1", confirmed.sessionId)
        assertEquals(listOf("chat-1", "chat-2"), confirmed.sessionIds)
        assertEquals(listOf("占位聊天流", "占位聊天流二"), confirmed.chatNames)
        assertEquals(4, confirmed.count)
        assertTrue(confirmed.isJargon)
        assertFalse(confirmed.isLegacyEmptyMeaning)
        assertTrue(confirmed.isComplete)
        assertFalse(confirmed.isGlobal)
        assertEquals(JargonCreator.Ai, confirmed.creatorKind())
        assertEquals(
            LocalDateTime.of(2026, 11, 8, 10, 0, 0, 123_456_000),
            confirmed.createdLocalDateTime(),
        )
        assertEquals(LocalDateTime.of(2026, 11, 8, 11, 0), confirmed.updatedLocalDateTime())

        val legacy: JargonDto = response.data.last()
        assertNull(legacy.meaning)
        assertEquals("", legacy.sessionId)
        assertTrue(legacy.sessionIds.isEmpty())
        assertTrue(legacy.isGlobal)
        assertTrue(legacy.isLegacyEmptyMeaning)
        assertEquals(JargonCreator.Manual, legacy.creatorKind())
        assertEquals("", legacy.createdTimestamp)
        assertNull(legacy.createdLocalDateTime())
        assertNull(legacy.updatedLocalDateTime())
    }

    @Test
    fun jargonListEmptyDecodesEmptyData() {
        val response: JargonListResponseDto = decode("jargon-list-empty")

        assertEquals(0, response.total)
        assertTrue(response.data.isEmpty())
    }

    @Test
    fun jargonChatsAndGroupsDecodeCounts() {
        val chats: JargonChatListResponseDto = decode("jargon-chats")
        assertEquals(2, chats.data.size)
        assertEquals(4, chats.data.first().jargonCount)
        assertEquals("qq", chats.data.first().platform)
        assertNull(chats.data.last().platform, "旧归属不在会话表时为 null")
        assertEquals(1, chats.data.last().jargonCount)

        val groups: JargonGroupListResponseDto = decode("jargon-groups")
        assertEquals(2, groups.data.size)
        assertEquals(listOf("chat-1", "chat-2"), groups.data.first().sessionIds)
        assertEquals(
            4,
            groups.data
                .first()
                .members
                .single()
                .jargonCount,
        )
        assertFalse(groups.data.first().isGlobal)
        assertTrue(groups.data.last().isGlobal)
        assertTrue(
            groups.data
                .last()
                .members
                .isEmpty(),
        )
    }

    @Test
    fun jargonStatsDecodeNumbers() {
        val response: JargonStatsResponseDto = decode("jargon-stats")

        assertEquals(8, response.data.total)
        assertEquals(5, response.data.confirmedJargon)
        assertEquals(3, response.data.confirmedNotJargon)
        assertEquals(1, response.data.pending)
        assertEquals(2, response.data.manualJargon)
        assertEquals(1, response.data.globalCount)
        assertEquals(4, response.data.completeCount)
        assertEquals(2, response.data.chatCount)
        assertEquals(mapOf("chat-1" to 4, "chat-2" to 2), response.data.topChats)
    }

    @Test
    fun jargonExportDecodesTargets() {
        val response: JargonExportResponseDto = decode("jargon-export")

        assertTrue(response.success)
        assertEquals(1, response.version)
        assertEquals("maibot.jargon.export", response.type)
        assertEquals(LocalDateTime.of(2026, 11, 8, 10, 0), response.exportedLocalDateTime())
        assertTrue(response.includeChatInfo)
        assertEquals(2, response.jargons.size)
        val first: JargonExportItemDto = response.jargons.first()
        assertEquals(JargonCreator.Ai, first.creatorKind())
        val targets = assertNotNull(first.targets)
        assertEquals(2, targets.size)
        assertEquals(CorpusChatType.Group, targets.first().targetTypeKind())
        assertEquals("account-1", targets.first().accountId)
        assertNull(targets.first().scope)
        assertEquals(CorpusChatType.Private, targets.last().targetTypeKind())
        assertEquals("好友", targets.last().scope)
        val second: JargonExportItemDto = response.jargons.last()
        assertNull(second.targets, "include_chat_info=false 时为 null")
        assertEquals("", second.meaning)
        assertEquals(JargonCreator.Manual, second.creatorKind())
    }

    @Test
    fun jargonExportItemMinimalUsesDefaults() {
        val item: JargonExportItemDto = decode("jargon-export-item-minimal")

        assertEquals("占位词三", item.content)
        assertEquals("", item.meaning)
        assertEquals(0, item.count)
        assertFalse(item.isJargon)
        assertFalse(item.isComplete)
        assertFalse(item.isGlobal)
        assertEquals("MANUAL", item.createdBy)
        assertEquals(JargonCreator.Manual, item.creatorKind())
        assertNull(item.targets)
    }

    @Test
    fun jargonImportResponseCounts() {
        val response: JargonImportResponseDto = decode("jargon-import-partial")

        assertTrue(response.success)
        assertEquals(CorpusImportCounts(imported = 2, skipped = 1, failed = 1), response.importCounts())
        assertTrue(response.importCounts().hasItemFailures)
    }

    @Test
    fun jargonBatchSetJargonKeepsDataNull() {
        val response: JargonUpdateResponseDto = decode("jargon-batch-set-jargon")

        assertTrue(response.success)
        assertEquals("成功更新 3 条黑话状态", response.message)
        assertNull(response.data, "批量设置判定的 data 恒为 null")
    }

    @Test
    fun learningPrepareKeepsEveryChunk() {
        val response: PrepareTextResponseDto = decode("learning-prepare")

        assertEquals(listOf("占位文段一。第二句。", "占位文段二。"), response.chunks)
    }

    @Test
    fun learningExtractKeepsCandidatesAndDefaultsEvidence() {
        val response: ExtractTextResponseDto = decode("learning-extract")

        assertEquals(2, response.candidates.size)
        assertEquals("占位候选标题一", response.candidates.first().title)
        assertEquals("占位候选描述一", response.candidates.first().description)
        assertEquals("占位候选依据一", response.candidates.first().evidence)
        assertEquals("", response.candidates.last().evidence, "模型没有给出依据时为空串")

        val empty: ExtractTextResponseDto = decode("learning-extract-empty")
        assertTrue(empty.candidates.isEmpty())
    }

    @Test
    fun longTextIsNotTruncated() {
        val maximumChunk: String = "占位".repeat(2_250)
        val encoded: String = ContractJson.encodeToString(PrepareTextResponseDto(chunks = listOf(maximumChunk)))
        val decoded: PrepareTextResponseDto = ContractJson.decodeFromString(encoded)

        assertEquals(4_500, maximumChunk.length, "用例构造的段落长度应正好是 4500 字符")
        assertEquals(maximumChunk.length, decoded.chunks.single().length, "DTO 不截断长文本")
        assertEquals(maximumChunk, decoded.chunks.single())
    }

    @Test
    fun requestDtosOmitAbsentOptionalFields() {
        assertEquals("{}", ContractJson.encodeToString(PersonUpdateRequestDto()))
        assertEquals("{}", ContractJson.encodeToString(ExpressionUpdateRequestDto()))
        assertEquals("{}", ContractJson.encodeToString(JargonUpdateRequestDto()))

        val createExpression: String =
            ContractJson.encodeToString(ExpressionCreateRequestDto(situation = "占位情景", style = "占位风格"))
        assertTrue(createExpression.contains("\"situation\":\"占位情景\""))
        assertTrue(createExpression.contains("\"style\":\"占位风格\""))
        assertFalse(createExpression.contains("chat_id"))
        assertFalse(createExpression.contains("is_global"))

        val extract: String =
            ContractJson.encodeToString(ExtractTextRequestDto(kind = TextLearningKind.Expression, text = "占位文本"))
        assertTrue(extract.contains("\"expression\""), "抽取目标的线上取值是 expression")

        val overwrite: String =
            ContractJson.encodeToString(
                JargonImportRequestDto(jargons = emptyList(), conflictStrategy = JargonConflictStrategy.Overwrite),
            )
        assertTrue(overwrite.contains("\"overwrite\""), "冲突处理的线上取值是 overwrite")

        val createdBy: String =
            ContractJson.encodeToString(JargonUpdateRequestDto(createdBy = JargonCreator.Ai))
        assertTrue(createdBy.contains("\"created_by\":\"AI\""), "创建来源的线上取值是大写 AI")
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("corpus", name))
}

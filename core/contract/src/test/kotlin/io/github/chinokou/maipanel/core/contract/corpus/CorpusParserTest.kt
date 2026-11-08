package io.github.chinokou.maipanel.core.contract.corpus

import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 语料域的枚举、时间与批量结果归一（docs/ARCHITECTURE.md §2 第 6 条）。 */
class CorpusParserTest {
    @Test
    fun expressionModifierRecognizesBothCases() {
        assertEquals(ExpressionModifier.Ai, parseExpressionModifier("ai"))
        assertEquals(ExpressionModifier.User, parseExpressionModifier("user"))
        assertEquals(ExpressionModifier.Ai, parseExpressionModifier("AI"), "导出条目里是大写")
        assertEquals(ExpressionModifier.User, parseExpressionModifier("USER"))
        assertEquals(ExpressionModifier.Unknown, parseExpressionModifier("robot"), "未知取值不抛异常")
        assertEquals(ExpressionModifier.Unknown, parseExpressionModifier(""))
        assertNull(parseExpressionModifier(null), "没有修改来源时保持 null")
    }

    @Test
    fun exportItemImportModifierDropsUnknownValue() {
        assertEquals(ExpressionModifier.Ai, ExpressionExportItemDto(modifiedBy = "AI").importModifier())
        assertEquals(ExpressionModifier.User, ExpressionExportItemDto(modifiedBy = "user").importModifier())
        assertNull(ExpressionExportItemDto(modifiedBy = "robot").importModifier(), "非法来源按 null 导入")
        assertNull(ExpressionExportItemDto().importModifier())
        assertEquals(ExpressionModifier.Unknown, ExpressionExportItemDto(modifiedBy = "robot").modifierKind())
    }

    @Test
    fun jargonCreatorIgnoresAsciiCase() {
        assertEquals(JargonCreator.Ai, parseJargonCreator("AI"))
        assertEquals(JargonCreator.Ai, parseJargonCreator("ai"))
        assertEquals(JargonCreator.Manual, parseJargonCreator("manual"))
        assertEquals(JargonCreator.Manual, parseJargonCreator("MANUAL"))
        assertEquals(JargonCreator.Unknown, parseJargonCreator("other"))
        assertEquals(JargonCreator.Unknown, parseJargonCreator(null))
        assertEquals(JargonCreator.Manual, JargonExportItemDto(createdBy = "MANUAL").creatorKind())
        assertEquals(JargonCreator.Unknown, JargonDto().creatorKind(), "缺失时取默认空串")
    }

    @Test
    fun corpusChatTypeParserHandlesLegacyAndTargetValues() {
        assertEquals(CorpusChatType.Group, parseCorpusChatType("group"))
        assertEquals(CorpusChatType.Private, parseCorpusChatType("PRIVATE"))
        assertEquals(CorpusChatType.Unknown, parseCorpusChatType("channel"))
        assertEquals(CorpusChatType.Unknown, parseCorpusChatType(null))
    }

    @Test
    fun vectorSpaceStateParserCoversEverySnapshotValue() {
        assertEquals(ExpressionVectorSpaceState.Saved, parseExpressionVectorSpaceState("saved"))
        assertEquals(ExpressionVectorSpaceState.Syncing, parseExpressionVectorSpaceState("syncing"))
        assertEquals(ExpressionVectorSpaceState.Active, parseExpressionVectorSpaceState("ACTIVE"))
        assertEquals(ExpressionVectorSpaceState.Unknown, parseExpressionVectorSpaceState("archived"))
        assertEquals(ExpressionVectorSpaceState.Unknown, parseExpressionVectorSpaceState(null))
    }

    @Test
    fun vectorIndexStateParserCoversEverySnapshotValue() {
        assertEquals(ExpressionVectorIndexState.Syncing, parseExpressionVectorIndexState("syncing"))
        assertEquals(ExpressionVectorIndexState.Failed, parseExpressionVectorIndexState("failed"))
        assertEquals(ExpressionVectorIndexState.Ready, parseExpressionVectorIndexState("ready"))
        assertEquals(ExpressionVectorIndexState.Empty, parseExpressionVectorIndexState("empty"))
        assertEquals(ExpressionVectorIndexState.Unknown, parseExpressionVectorIndexState("unknown-value"))
    }

    @Test
    fun vectorBuildStatusParserCoversEverySnapshotValue() {
        assertEquals(ExpressionVectorBuildStatus.Disabled, parseExpressionVectorBuildStatus("disabled"))
        assertEquals(ExpressionVectorBuildStatus.Unconfigured, parseExpressionVectorBuildStatus("unconfigured"))
        assertEquals(ExpressionVectorBuildStatus.WaitingProfile, parseExpressionVectorBuildStatus("waiting_profile"))
        assertEquals(ExpressionVectorBuildStatus.Completed, parseExpressionVectorBuildStatus("completed"))
        assertEquals(ExpressionVectorBuildStatus.Running, parseExpressionVectorBuildStatus("running"))
        assertEquals(ExpressionVectorBuildStatus.Pending, parseExpressionVectorBuildStatus("pending"))
        assertEquals(ExpressionVectorBuildStatus.Unknown, parseExpressionVectorBuildStatus("paused"))
        assertEquals(ExpressionVectorBuildStatus.Unknown, parseExpressionVectorBuildStatus(null))
    }

    @Test
    fun jargonDatabaseTimestampHandlesSpaceSeparatorAndFraction() {
        assertEquals(
            LocalDateTime.of(2026, 11, 8, 10, 0, 0, 123_456_000),
            parseJargonDatabaseTimestamp("2026-11-08 10:00:00.123456"),
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 8, 10, 0),
            parseJargonDatabaseTimestamp("2026-11-08 10:00:00"),
            "秒为整时没有小数部分",
        )
        assertNull(parseJargonDatabaseTimestamp(""))
        assertNull(parseJargonDatabaseTimestamp("   "))
        assertNull(parseJargonDatabaseTimestamp(null))
        assertNull(parseJargonDatabaseTimestamp("不是时间"), "无法解析时返回 null，不抛异常")
    }

    @Test
    fun zeroEpochSecondsMeansNoRecord() {
        assertNull(ExpressionDto(lastActiveTime = 0.0).lastActiveInstant())
        assertEquals(
            Instant.ofEpochSecond(1700000000),
            ExpressionDto(lastActiveTime = 1700000000.0).lastActiveInstant(),
        )
        assertNull(ExpressionDto().createInstant())
        assertNull(ExpressionReviewLogDto(createdAt = 0.0).createdInstant())
        assertEquals(Instant.ofEpochSecond(1700000100), ExpressionReviewLogDto(createdAt = 1700000100.0).createdInstant())
        assertNull(ExpressionReviewLogDto().rescuedInstant())
        assertNull(ExpressionReviewLogDto(rescuedAt = Double.NaN).rescuedInstant(), "非有限值返回 null")
    }

    @Test
    fun personDisplayNameFallsBackInServerOrder() {
        assertEquals("占位称呼", PersonInfoDto(personName = "占位称呼").displayName())
        assertEquals("占位昵称", PersonInfoDto(nickname = "占位昵称").displayName())
        assertEquals("占位昵称", PersonInfoDto(nickname = "占位昵称", userId = "10001").displayName())
        assertEquals("10001", PersonInfoDto(personName = " ", nickname = "", userId = "10001").displayName())
        assertEquals("", PersonInfoDto().displayName())
    }

    @Test
    fun expressionGlobalRecordUsesEmptyChatId() {
        assertTrue(ExpressionDto(chatId = "").isGlobalRecord())
        assertFalse(ExpressionDto(chatId = "chat-1").isGlobalRecord())
    }

    @Test
    fun importCountsKeepSkippedAndFailedSeparate() {
        val counts = CorpusImportCounts(imported = 2, skipped = 3, failed = 1)

        assertEquals(6, counts.total)
        assertTrue(counts.hasItemFailures)
        assertFalse(CorpusImportCounts(imported = 2, skipped = 3, failed = 0).hasItemFailures)
    }

    @Test
    fun batchReviewFailedIdsComeFromItemResults() {
        val response: ExpressionReviewBatchResponseDto =
            ExpressionReviewBatchResponseDto(
                success = true,
                total = 3,
                succeeded = 2,
                failed = 1,
                results =
                    listOf(
                        ExpressionReviewBatchResultDto(id = 1, success = true, message = "已设为人工通过"),
                        ExpressionReviewBatchResultDto(id = 2, success = true, message = "已设为人工通过"),
                        ExpressionReviewBatchResultDto(id = 3, success = false, message = "占位失败原因"),
                    ),
            )

        assertTrue(response.success, "整体成功")
        assertTrue(response.hasItemFailures(), "逐项失败仍单独保留")
        assertEquals(listOf(3L), response.failedItemIds())
    }

    @Test
    fun personBatchDeleteHasItemFailures() {
        assertTrue(PersonBatchDeleteResponseDto(success = true, failedCount = 1).hasItemFailures())
        assertFalse(PersonBatchDeleteResponseDto(success = true).hasItemFailures())
    }
}

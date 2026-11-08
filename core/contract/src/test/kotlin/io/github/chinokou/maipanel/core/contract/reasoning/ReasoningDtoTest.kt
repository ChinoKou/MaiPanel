package io.github.chinokou.maipanel.core.contract.reasoning

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 推理过程域 DTO 的 fixtures 解码（契约快照 `reasoning.md`）。 */
class ReasoningDtoTest {
    @Test
    fun activeContextDecodesRunningSnapshot() {
        val context: ReasoningActiveContextDto = decode("active-context")

        assertEquals(listOf("示例滚动摘要一", "示例滚动摘要二"), context.memory)
        assertEquals(listOf("简短语气"), context.expressions)
        assertEquals(2, context.jargon.size)
        assertEquals("示例黑话一", context.jargon.first().name)
        assertEquals(listOf("reply", "emoji"), context.tools)
        assertTrue(context.runtimeActive)
        assertEquals(1762576800123L, context.replyerTimestamp)
        assertEquals(Instant.ofEpochMilli(1762576800123L), context.replyerInstant())
    }

    @Test
    fun inactiveContextKeepsEmptyCollectionsAndNullTimestamp() {
        val context: ReasoningActiveContextDto = decode("active-context-inactive")

        assertTrue(!context.runtimeActive)
        assertTrue(context.memory.isEmpty())
        assertTrue(context.jargon.isEmpty())
        assertNull(context.replyerTimestamp)
        assertNull(context.replyerInstant())
    }

    @Test
    fun fileDecodesMetadataAndAvatars() {
        val file: ReasoningFileDto = decode("file")

        assertEquals("planner/qq_group_100001/1762576800000.json", file.path)
        assertEquals(2048L, file.size)
        assertEquals(1762576810.5, file.modifiedAt)
        assertEquals(Instant.ofEpochMilli(1762576810500L), file.modifiedInstant())
        assertEquals(Duration.ofMillis(1234), file.duration())
        assertEquals(300, file.promptTokens)
        val avatar: ReasoningMessageAvatarDto = file.messageAvatars.getValue("m-1")
        assertEquals("示例好友", avatar.displayName)
        assertEquals("/api/webui/avatar/qq/10001", avatar.avatarUrl)
    }

    @Test
    fun oldFileAllowsNullMetadata() {
        val file: ReasoningFileDto = decode("file-old")

        assertNull(file.modelName)
        assertNull(file.durationMs)
        assertNull(file.totalTokens)
        assertNull(file.duration())
        assertTrue(file.messageAvatars.isEmpty())
        assertTrue(file.modifiedInstant() != null, "文件时间来自磁盘，旧日志也有")
    }

    @Test
    fun fileListDecodesPagingAndNavigation() {
        val list: ReasoningFileListDto = decode("files")

        assertEquals(2, list.total)
        assertEquals(1, list.page)
        assertEquals(50, list.pageSize)
        assertEquals("qq_group_100001", list.selectedSession)
        assertEquals(2, list.items.size)
        val first: ReasoningFileItemDto = list.items.first()
        assertEquals(Instant.ofEpochMilli(1762576800000L), first.timestampInstant())
        assertEquals(Duration.ofMillis(800), first.duration())
        assertNull(first.selectedExpressions)
        assertTrue(first.relatedJsonPaths.isEmpty())
        val second: ReasoningFileItemDto = list.items[1]
        assertNull(second.timestamp, "无法解析的 stem 时间")
        assertEquals(Instant.ofEpochMilli(1762576790000L), second.timestampInstant())
        assertEquals("简短语气", second.selectedExpressions?.single()?.style)
        assertEquals(2, list.stageInfos.size)
        assertEquals(3, list.stageInfos.last().sessionCount)
        assertEquals(Instant.ofEpochMilli(1762576810500L), list.stageInfos.last().latestModifiedInstant())
        val session: ReasoningSessionInfoDto = list.sessionInfos.single()
        assertEquals("示例群聊", session.displayName)
        assertTrue(session.matchedCurrentAccount)
    }

    @Test
    fun stagesDecodeStageInfos() {
        val stages: ReasoningStagesDto = decode("stages")

        assertEquals(listOf("expression_selector", "planner", "replyer"), stages.stages)
        assertEquals(3, stages.stageInfos.size)
        assertEquals(1, stages.stageInfos.first().sessionCount)
        assertNull(stages.stageInfos.last().latestModifiedInstant(), "没有会话时修改时间为 0")
    }

    @Test
    fun stageDeleteDecodesCounts() {
        val result: ReasoningStageDeleteDto = decode("stage-delete")

        assertEquals("planner", result.stage)
        assertEquals(12, result.deletedFiles)
    }

    @Test
    fun replayDecodesTokensAndAttempts() {
        val replay: ReasoningReplayResponseDto = decode("replay")

        assertTrue(replay.success)
        assertEquals(1, replay.outputItems.size)
        assertEquals(6, replay.schemaVersion)
        assertEquals(1, replay.generationAttempts.size)
        assertEquals(400, replay.totalTokens)
        assertEquals(100, replay.promptCacheHitTokens)
        assertEquals(220, replay.promptCacheMissTokens)
        assertEquals(Duration.ofMillis(4321), replay.duration())
        assertNull(replay.message)
    }

    @Test
    fun replayFailureKeepsBusinessMessage() {
        val replay: ReasoningReplayResponseDto = decode("replay-failure")

        assertTrue(!replay.success)
        assertEquals("重放 Items 反序列化失败", replay.message)
        assertTrue(replay.outputItems.isEmpty())
    }

    @Test
    fun toolCallRecordsDecodeStems() {
        val records: ReasoningToolCallRecordsDto = decode("tool-call-records")

        assertEquals(2, records.records.size)
        val first: ReasoningToolCallRecordDto = records.records.first()
        assertEquals("call-1", first.callId)
        assertEquals("replyer", first.stage)
        assertEquals(Instant.ofEpochMilli(1762576805000L), first.stemInstant())
    }

    @Test
    fun toolCallSourceIsNullable() {
        assertEquals("planner", decode<ReasoningToolCallSourceDto>("tool-call-source").record?.stage)
        assertNull(decode<ReasoningToolCallSourceDto>("tool-call-source-missing").record)
    }

    @Test
    fun replayRequestEncodesOnlyNonDefaultFields() {
        val request: ReasoningReplayRequestDto = ReasoningReplayRequestDto(modelName = "example-model")

        val text: String = ContractJson.encodeToString(ReasoningReplayRequestDto.serializer(), request)
        assertTrue(text.contains("\"model_name\":\"example-model\""))
        assertTrue(!text.contains("\"item_schema_version\""), "等于服务端缺省值的字段不参与编码")
        assertTrue(!text.contains("source_path"), "缺省字段不参与编码")

        val explicit: String =
            ContractJson.encodeToString(
                ReasoningReplayRequestDto.serializer(),
                ReasoningReplayRequestDto(modelName = "example-model", itemSchemaVersion = 2),
            )
        assertTrue(explicit.contains("\"item_schema_version\":2"), "与服务端缺省不同的版本号必须写出")
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("reasoning", name))
}

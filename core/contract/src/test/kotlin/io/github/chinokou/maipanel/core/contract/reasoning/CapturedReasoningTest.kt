package io.github.chinokou.maipanel.core.contract.reasoning

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CapturedReasoningTest {
    @Test
    fun stagesFilesAndStructuredV6PromptDecodeRealResponses() {
        val stages = ContractJson.decodeFromString<ReasoningStagesDto>(Fixtures.read("reasoning", "stages-real"))
        assertTrue(stages.stages.contains("planner"), "真实阶段列表应包含 planner")
        assertTrue(stages.stageInfos.isNotEmpty())

        val files = ContractJson.decodeFromString<ReasoningFileListDto>(Fixtures.read("reasoning", "files-real"))
        assertTrue(files.items.isNotEmpty(), "planner 阶段文件列表应非空")
        assertTrue(
            files.items
                .first()
                .jsonPath
                ?.endsWith(".json") == true,
        )

        val file = ContractJson.decodeFromString<ReasoningFileDto>(Fixtures.read("reasoning", "file-real"))
        assertTrue(file.path.endsWith(".json"))
        val structured = assertNotNull(ReasoningStructuredPromptParser.parseStructuredPrompt(file.content))
        assertEquals(ReasoningSchemaConstants.PROMPT_SCHEMA_VERSION, structured.schemaVersion)
        assertTrue(structured.requestItems.isNotEmpty(), "真实 v6 推理日志应包含 request_items")
        assertTrue(structured.outputItems.isNotEmpty(), "真实 v6 推理日志应包含 output_items")
        assertTrue(structured.toolDefinitions.isNotEmpty(), "真实 v6 推理日志应包含 tool_definitions")
        assertTrue(structured.generationAttempts.isNotEmpty(), "真实 v6 推理日志应包含 generation_attempts")
        structured.requestItems.forEach { item ->
            assertTrue(
                item.itemType in ReasoningSchemaConstants.KNOWN_CONTEXT_ITEM_TYPES,
                "未知的 request ContextItem 类型：${item.itemType}",
            )
        }
        structured.outputItems.forEach { item ->
            assertTrue(
                item.itemType in ReasoningSchemaConstants.KNOWN_CONTEXT_ITEM_TYPES,
                "未知的 output ContextItem 类型：${item.itemType}",
            )
        }
    }

    @Test
    fun toolCallTraceActiveContextAndReplayDecodeRealResponses() {
        val records =
            ContractJson.decodeFromString<ReasoningToolCallRecordsDto>(
                Fixtures.read("reasoning", "tool-call-records-real"),
            )
        assertTrue(records.records.isNotEmpty(), "真实工具调用正向追踪记录应非空")

        val source =
            ContractJson.decodeFromString<ReasoningToolCallSourceDto>(
                Fixtures.read("reasoning", "tool-call-source-real"),
            )
        val sourceRecord = assertNotNull(source.record, "真实工具调用反向追踪应定位到来源记录")
        assertEquals(records.records.first().callId, sourceRecord.callId)

        val activeContext =
            ContractJson.decodeFromString<ReasoningActiveContextDto>(
                Fixtures.read("reasoning", "active-context-real"),
            )
        assertTrue(activeContext.runtimeActive || activeContext.tools.isNotEmpty() || activeContext.memory.isEmpty())

        val replay =
            ContractJson.decodeFromString<ReasoningReplayResponseDto>(
                Fixtures.read("reasoning", "replay-real"),
            )
        assertTrue(replay.success, "真实重放响应应为成功")
        assertEquals(ReasoningSchemaConstants.PROMPT_SCHEMA_VERSION, replay.schemaVersion)
        assertTrue(replay.outputItems.isNotEmpty(), "重放响应应包含 output_items")
        assertTrue(replay.generationAttempts.isNotEmpty(), "重放响应应包含 generation_attempts")
    }

    @Test
    fun replayRequestDefaultsMatchSchemaConstantAndAvatarTargetParsesSafely() {
        val request = ReasoningReplayRequestDto(modelName = "maipanel-mock-chat")
        assertEquals(ReasoningSchemaConstants.ITEM_SCHEMA_VERSION, request.itemSchemaVersion)

        val target =
            ReasoningMessageAvatarDto(
                avatarUrl = "/api/webui/avatar?platform=internal&user_id=owner&type=user",
            ).parseAvatarEndpointTarget()
        assertEquals(
            "/api/webui/avatar" to listOf("platform" to "internal", "user_id" to "owner", "type" to "user"),
            target,
        )
        assertNull(ReasoningMessageAvatarDto(avatarUrl = "https://example.com/a.png").parseAvatarEndpointTarget())
        assertEquals(
            listOf("path" to "planner/internal_private_owner/1.png"),
            ReasoningImageEndpoint.queryParameters("planner/internal_private_owner/1.png"),
        )
    }
}

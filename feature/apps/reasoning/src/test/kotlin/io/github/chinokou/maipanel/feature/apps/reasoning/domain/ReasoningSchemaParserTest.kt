package io.github.chinokou.maipanel.feature.apps.reasoning.domain

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.reasoning.ReasoningFileDto
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReasoningSchemaParserTest {
    @Test
    fun buildsFiveStageGroupsWithExpectedDefaults() {
        val input =
            listOf(
                ReasoningStageCard("replyer", "回复器", 2, 100L),
                ReasoningStageCard("planner", "规划器", 3, 200L),
                ReasoningStageCard("jargon_learner", "黑话抽取", 1, 50L),
                ReasoningStageCard("emotion", "表情包发送", 1, 40L),
                ReasoningStageCard("llm_error", "LLM 请求异常", 1, 30L),
                ReasoningStageCard("timing_gate", "时机判断", 1, 10L),
            )
        val groups = ReasoningSchemaParser.buildStageGroups(input)
        assertEquals(listOf("core", "learners", "others", "llm-errors", "removed"), groups.map { it.key })
        assertEquals(listOf("planner", "replyer"), groups[0].stages.map { it.name })
        assertFalse(groups[0].collapsedByDefault)
        assertFalse(groups[1].collapsedByDefault)
        assertFalse(groups[2].collapsedByDefault)
        assertTrue(groups[3].collapsedByDefault)
        assertTrue(groups[4].collapsedByDefault)
    }

    @Test
    fun parsesPromptHtmlUriAcrossFormats() {
        val queryUri = "/api/webui/reasoning-process/html?path=planner%2Fqq_group_100%2F1730000000000.html"
        val fromQuery = ReasoningSchemaParser.parsePromptHtmlUri(queryUri)
        assertEquals(PromptRecordTarget("planner", "qq_group_100", "1730000000000"), fromQuery)

        val directPath = "replyer/webui_private_owner/1730000001234.json"
        val fromDirect = ReasoningSchemaParser.parsePromptHtmlUri(directPath)
        assertEquals(PromptRecordTarget("replyer", "webui_private_owner", "1730000001234"), fromDirect)

        assertNull(ReasoningSchemaParser.parsePromptHtmlUri("invalid.html"))
        assertNull(ReasoningSchemaParser.parsePromptHtmlUri(null))
    }

    @Test
    fun migratesLegacyPromptSchemaToV6AndParsesMessageBlocks() {
        val legacyJson =
            """
            {
              "request": {"kind": "planner", "task_name": "main", "call_id": "call-root-1"},
              "metadata": {"model_name": "deepseek-chat", "provider_name": "ds", "status": "ok", "duration_ms": 420.5},
              "messages": [
                {"role": "system", "content": "你是麦麦"},
                {"role": "user", "content": "前导说明\n<message user=\"小明\" time=\"12:00\" msg_id=\"m1\">今天天气不错</message>"},
                {"role": "assistant", "reasoning_content": "先查一下资料", "content": "收到", "tool_calls": [{"id": "tc-1", "function": {"name": "search_web", "arguments": {"q": "天气"}}}]},
                {"role": "tool", "tool_call_id": "tc-1", "tool_name": "search_web", "content": "晴 22度"}
              ],
              "output": {"content": "今天挺暖和的"}
            }
            """.trimIndent()
        val parsed = ReasoningSchemaParser.parseStructuredPrompt(legacyJson)
        assertNotNull(parsed)
        assertEquals(6, parsed.schemaVersion)
        assertEquals("deepseek-chat", parsed.modelName)
        assertEquals("call-root-1", parsed.headerCallId)
        assertEquals(
            listOf(
                "SystemMessageItem",
                "UserMessageItem",
                "ReasoningItem",
                "AssistantMessageItem",
                "FunctionCallItem",
                "FunctionCallOutputItem",
            ),
            parsed.requestItems.map { it.itemType },
        )
        assertEquals(1, parsed.outputItems.size)
        assertEquals("今天挺暖和的", parsed.outputItems.single().readableText)

        val blocks = ReasoningSchemaParser.parseNaturalTextBlocks(parsed.requestItems[1].readableText)
        assertEquals(2, blocks.size)
        val msgBlock = blocks[1] as ParsedNaturalBlock.MessageBlock
        assertEquals("小明", msgBlock.user)
        assertEquals("m1", msgBlock.msgId)
        assertEquals("今天天气不错", msgBlock.body)
    }

    @Test
    fun mergesJargonLearningPayloadsAndAnonymizesNicknamesLongestFirst() {
        val primary =
            ReasoningSchemaParser.parseStructuredPrompt(
                """{"request":{"kind":"jargon_step_1"},"metadata":{"model_name":"m1"},"request_items":[],"output_items":[]}""",
            )
        assertNotNull(primary)
        val extra =
            """{"request":{"kind":"jargon_step_2"},"metadata":{"model_name":"m2","duration_ms":120.0},"request_items":[],"output_items":[]}"""
        val merged = ReasoningSchemaParser.mergeJargonLearningPayloads(primary, listOf(extra))
        assertEquals(1, merged.jargonLearningCalls.size)
        assertEquals("jargon_step_2", merged.jargonLearningCalls.single().inferenceStage)
        assertEquals("m2", merged.jargonLearningCalls.single().modelName)

        val raw =
            """{"user":"小明","members":[{"user_name":"小明明","note":"小明明对小明说：<message user=\"小明明\">你好小明</message>"}]}"""
        val anonymized = ReasoningSchemaParser.eraseNicknamesInJson(raw)
        assertFalse(anonymized.contains("小明"))
        assertTrue(anonymized.contains("用户A"))
        assertTrue(anonymized.contains("用户B"))
        assertFalse(anonymized.contains("用户A明"))
    }

    @Test
    fun parsesProductionV6FieldsAttemptsToolParamsChineseCallIdAndJargonSubStages() {
        val prodJson =
            """
            {
              "request": {
                "kind": "replyer",
                "task_name": "chat_reply",
                "selection_reason": "调用ID: call_cn_9001\n按最近会话热度选择模型",
                "source": "maisaka"
              },
              "metadata": {
                "model_name": "cpa/gemini-4-neon-xhigh",
                "provider_name": "cpa",
                "status": "succeeded",
                "duration_ms": 1820.5,
                "prompt_tokens": 20843,
                "completion_tokens": 1404,
                "total_tokens": 22247,
                "prompt_cache_hit_tokens": 15200,
                "prompt_cache_miss_tokens": 5643,
                "prompt_cache_reported": true,
                "request_source": "runtime_planner",
                "client_type": "openai_compat",
                "request_id": "req-42",
                "created_at": "2026-11-27T14:09:33.935052+08:00"
              },
              "request_parameters": {
                "temperature": 0.7,
                "max_tokens": 2048
              },
              "model_info": {
                "model_identifier": "gemini-4-neon",
                "api_type": "openai"
              },
              "request_items": [],
              "output_items": [],
              "tool_definitions": [
                {
                  "type": "function",
                  "function": {
                    "name": "web_fetch",
                    "description": "抓取指定网页",
                    "parameters": {
                      "type": "object",
                      "required": ["url"],
                      "properties": {
                        "url": {"type": "string", "description": "目标网址"},
                        "max_chars": {"type": "integer", "description": "截断长度"}
                      }
                    }
                  }
                }
              ],
              "generation_attempts": [
                {
                  "attempt_id": "att-1",
                  "workflow_purpose": "primary",
                  "workflow_attempt": 1,
                  "provider_attempt": 1,
                  "model_attempt": 1,
                  "status": "failed",
                  "started_at": "2026-11-27T14:09:30+08:00",
                  "duration_ms": 510.0,
                  "provider": "backup-gw",
                  "endpoint": "/v1/chat/completions",
                  "model": "cpa/gemini-4-neon-xhigh",
                  "client_type": "aiohttp",
                  "operation": "chat.completions",
                  "wire_protocol": "openai_chat",
                  "retry_interval": 2.5,
                  "request_parameters": {"temperature": 0.7},
                  "error": {
                    "type": "RateLimitError",
                    "status_code": 429,
                    "message": "rate limit reached"
                  }
                },
                {
                  "attempt_id": "att-2",
                  "workflow_purpose": "primary",
                  "workflow_attempt": 1,
                  "provider_attempt": 2,
                  "model_attempt": 1,
                  "status": "succeeded",
                  "started_at": "2026-11-27T14:09:33+08:00",
                  "duration_ms": 1300.0,
                  "provider": "cpa",
                  "endpoint": "/v1/responses",
                  "model": "cpa/gemini-4-neon-xhigh",
                  "client_type": "openai_compat",
                  "operation": "responses.create",
                  "wire_protocol": "openai_responses"
                }
              ]
            }
            """.trimIndent()

        val parsed = ReasoningSchemaParser.parseStructuredPrompt(prodJson)
        assertNotNull(parsed)
        assertEquals("call_cn_9001", parsed.headerCallId)
        assertTrue(parsed.selectionReason.contains("按最近会话热度选择模型"))
        assertEquals(20843, parsed.promptTokens)
        assertEquals(1404, parsed.completionTokens)
        assertEquals(22247, parsed.totalTokens)
        assertEquals(15200, parsed.cacheHitTokens)
        assertEquals(5643, parsed.cacheMissTokens)
        assertTrue(parsed.cacheReported)
        assertEquals("runtime_planner", parsed.requestSource)
        assertEquals("openai_compat", parsed.clientType)
        assertEquals("req-42", parsed.requestId)
        assertEquals("2026-11-27T14:09:33.935052+08:00", parsed.createdAt)
        assertEquals(mapOf("temperature" to "0.7", "max_tokens" to "2048"), parsed.requestParameters)
        assertNotNull(parsed.modelInfoSummary)
        assertTrue(parsed.modelInfoSummary.contains("gemini-4-neon"))

        assertEquals(1, parsed.toolDefinitions.size)
        val params = parsed.toolDefinitions.single().parameters
        assertEquals(2, params.size)
        assertEquals("url", params[0].name)
        assertEquals("string", params[0].type)
        assertTrue(params[0].required)
        assertEquals("max_chars", params[1].name)
        assertFalse(params[1].required)

        assertEquals(2, parsed.generationAttempts.size)
        val first = parsed.generationAttempts[0]
        assertEquals(1, first.workflowAttempt)
        assertEquals("aiohttp", first.clientType)
        assertEquals("chat.completions", first.operation)
        assertEquals("openai_chat", first.wireProtocol)
        assertEquals("RateLimitError", first.errorType)
        assertEquals(429, first.errorStatusCode)
        assertEquals("rate limit reached", first.errorMessage)
        assertEquals(2.5, first.retryIntervalSec)
        assertEquals("temperature=0.7", first.requestParametersSummary)

        val second = parsed.generationAttempts[1]
        assertEquals(2, second.providerAttempt)
        assertEquals("openai_responses", second.wireProtocol)
        assertNull(second.errorMessage)

        val jargonPrimary =
            ReasoningSchemaParser.parseStructuredPrompt(
                """{"request":{"kind":"jargon_learning_update"},"metadata":{"model_name":"m1"},"request_items":[],"output_items":[]}""",
            )
        assertNotNull(jargonPrimary)
        val jargonSub =
            """{"request":{"kind":"jargon_learning_update"},"presentation":{"output_title":"compare"},"metadata":{"model_name":"m2"},"request_items":[],"output_items":[]}"""
        val mergedJargon = ReasoningSchemaParser.mergeJargonLearningPayloads(jargonPrimary, listOf(jargonSub))
        assertEquals("compare", mergedJargon.jargonLearningCalls.single().inferenceStage)

        assertEquals("reply、web_fetch", ReasoningSchemaParser.normalizeActionPreview("动作：reply、web_fetch"))
        assertEquals("stop", ReasoningSchemaParser.normalizeActionPreview("动作: stop"))
    }

    @Test
    fun parsesSelectionReasonChipsAndDeduplicatesModelAndCallId() {
        val chips =
            ReasoningSchemaParser.parseSelectionReasonChips(
                raw =
                    "call_id: tc-99\n调用ID: parent-1\n请求模型: cpa/gpt-4o\ngpt-4o\n" +
                        "主规划模型\n快速响应档 | 主规划模型",
                modelName = "cpa/gpt-4o",
            )
        assertEquals(listOf("主规划模型", "快速响应档"), chips)
        assertEquals(emptyList(), ReasoningSchemaParser.parseSelectionReasonChips("  ", "gpt-4o"))
    }

    @Test
    fun parsesOverviewSelectionInfoForPlannerLearnersAndSnapshots() {
        val planner =
            ReasoningSchemaParser.parseOverviewSelectionInfo(
                raw = "实际发送 53 条上下文|聊天消息 40 条|tool 4 条|cache_window 60->120|tool_turn_overflow +2\n请求模型：cpa/gemini-4",
                modelName = "cpa/gemini-4",
            )
        assertEquals(
            listOf(
                ReasoningOverviewSpec("发送上下文", "53 条"),
                ReasoningOverviewSpec("聊天消息", "40 条"),
                ReasoningOverviewSpec("工具消息", "4 条"),
                ReasoningOverviewSpec("轮次溢出", "+2 条"),
            ),
            planner.specs,
        )
        assertTrue(planner.notes.isEmpty())

        val learner =
            ReasoningSchemaParser.parseOverviewSelectionInfo(
                raw =
                    "会话ID: qq_123\nLearner会话ID: qq_123\n来源: chat_history\n学习素材数: 42\n" +
                        "构建消息数: 2\n用途: 从聊天记录中抽取黑话候选，支持直接重放。",
                modelName = "cpa/gemini-4",
            )
        assertEquals(
            listOf(
                ReasoningOverviewSpec("来源", "chat_history"),
                ReasoningOverviewSpec("学习素材数", "42"),
                ReasoningOverviewSpec("构建消息数", "2"),
            ),
            learner.specs,
        )
        assertEquals(listOf("从聊天记录中抽取黑话候选，支持直接重放。"), learner.notes)

        val compaction =
            ReasoningSchemaParser.parseOverviewSelectionInfo(
                raw = "滚动状态摘要（Planner 请求快照与任务配置）",
                modelName = "cpa/gemini-4",
            )
        assertTrue(compaction.specs.isEmpty())
        assertEquals(listOf("滚动状态摘要（Planner 请求快照与任务配置）"), compaction.notes)
    }

    @Test
    fun createsReplayTemplatesSyncsBidirectionalJsonAndBuildsEnabledPayloads() {
        val types =
            listOf(
                "SystemMessageItem",
                "UserMessageItem",
                "AssistantMessageItem",
                "ReasoningItem",
                "FunctionCallItem",
                "FunctionCallOutputItem",
            )
        val created = types.mapIndexed { idx, type -> ReasoningSchemaParser.createTemplateReplayItem(type, "tpl-$idx") }
        created.forEachIndexed { idx, item ->
            assertEquals("tpl-$idx", item.id)
            assertEquals(types[idx], item.itemType)
            assertFalse(item.jsonMode)
            assertTrue(item.rawJson.contains("  \"item_type\": \"${types[idx]}\""))
        }
        assertTrue(created[1].textContent.contains("<message user="))
        assertEquals("reply", created[4].toolName)
        assertEquals("{\"ok\": true}", created[5].textContent)
        assertTrue(created[5].toolOutputSuccess)

        val editedCall =
            created[4].copy(
                toolName = "search_mem",
                toolArgsJson = "{\"query\":\"shapez\",\"limit\":3}",
            )
        val syncedCallJson = ReasoningSchemaParser.syncReplayItemToPrettyJson(editedCall)
        assertTrue(syncedCallJson.contains("  \"tool_call\": {"))
        val reparsedCall =
            ReasoningSchemaParser.parseReplayItemFromJson(
                rawJson = syncedCallJson,
                fallbackId = "fallback",
                enabled = false,
            )
        assertTrue(reparsedCall.isSuccess)
        val parsedCallItem = reparsedCall.getOrThrow()
        assertEquals("search_mem", parsedCallItem.toolName)
        assertFalse(parsedCallItem.enabled)
        assertTrue(parsedCallItem.toolArgsJson.contains("  \"query\": \"shapez\""))

        assertTrue(ReasoningSchemaParser.parseReplayItemFromJson("""{"parts":[]}""", "x").isFailure)
        assertTrue(ReasoningSchemaParser.parseReplayItemFromJson("{bad", "x").isFailure)

        val formatted = ReasoningSchemaParser.formatJsonForEditor("""{"a":1,"b":[2]}""")
        assertTrue(formatted.isSuccess)
        assertEquals("{\n  \"a\": 1,\n  \"b\": [\n    2\n  ]\n}", formatted.getOrThrow())
        assertTrue(ReasoningSchemaParser.formatJsonForEditor("   ").isFailure)
        assertTrue(ReasoningSchemaParser.formatJsonForEditor("{broken").isFailure)

        val validToolJson =
            """{"type":"function","function":{"name":"lookup","description":"检索","parameters":{"type":"object","properties":{"k":{"type":"string"}},"required":["k"]}}}"""
        val parsedTool = ReasoningSchemaParser.parseReplayToolDefFromJson(validToolJson, "t-1", enabled = false)
        assertTrue(parsedTool.isSuccess)
        val toolDef = parsedTool.getOrThrow()
        assertEquals("lookup", toolDef.name)
        assertEquals("检索", toolDef.description)
        assertFalse(toolDef.enabled)
        assertEquals("k", toolDef.parameters.single().name)
        assertTrue(toolDef.parameters.single().required)
        assertTrue(ReasoningSchemaParser.parseReplayToolDefFromJson("""{"type":"function"}""", "t-2").isFailure)

        val enabledUser = created[1].copy(enabled = true)
        val disabledAssistant = created[2].copy(enabled = false)
        val reqObjs = ReasoningSchemaParser.buildReplayRequestJsonObjects(listOf(enabledUser, disabledAssistant))
        assertEquals(1, reqObjs.size)
        assertTrue(reqObjs.single().toString().contains("tpl-1"))
        assertFailsWith<IllegalArgumentException> {
            ReasoningSchemaParser.buildReplayRequestJsonObjects(listOf(disabledAssistant))
        }

        val customToolA = ReasoningSchemaParser.createTemplateReplayToolDef("a").copy(enabled = true)
        val customToolB = ReasoningSchemaParser.createTemplateReplayToolDef("b").copy(enabled = false)
        assertNull(ReasoningSchemaParser.buildReplayToolDefinitionObjects(ReplayToolMode.InheritSource, listOf(customToolA)))
        assertEquals(
            emptyList(),
            ReasoningSchemaParser.buildReplayToolDefinitionObjects(ReplayToolMode.Disabled, listOf(customToolA)),
        )
        val customObjs =
            ReasoningSchemaParser.buildReplayToolDefinitionObjects(
                ReplayToolMode.Custom,
                listOf(customToolA, customToolB),
            )
        assertNotNull(customObjs)
        assertEquals(1, customObjs.size)
        assertTrue(customObjs.single().toString().contains("custom_tool_a"))
    }

    @Test
    fun extractsStandaloneJsonForAssistantOutputsWithoutAffectingPlainText() {
        val compactEmotionJson = """{"emoji_index":4,"reason":"贴合语气"}"""
        val emotionPrompt =
            ReasoningSchemaParser.parseStructuredPrompt(
                """
                {
                  "request": {"kind": "emotion"},
                  "metadata": {"model_name": "m1"},
                  "request_items": [],
                  "output_items": [
                    {
                      "item_type": "AssistantMessageItem",
                      "meta": {"item_id": "a1"},
                      "parts": [{"type": "text", "text": "${compactEmotionJson.replace("\"", "\\\"")}"}]
                    }
                  ]
                }
                """.trimIndent(),
            )
        assertNotNull(emotionPrompt)
        val outDoc = emotionPrompt.outputItems.single().outputJsonDoc
        assertNotNull(outDoc)
        assertTrue(outDoc.prettyText.contains("  \"emoji_index\": 4"))
        assertTrue(outDoc.prettyText.contains("  \"reason\": \"贴合语气\""))

        val fenced = ReasoningSchemaParser.extractStandaloneJsonDocument("```json\n{\"is_similar\":false}\n```")
        assertNotNull(fenced)
        assertTrue(fenced.prettyText.contains("  \"is_similar\": false"))

        assertNull(ReasoningSchemaParser.extractStandaloneJsonDocument("普通自然语言回复文本"))
        assertNull(ReasoningSchemaParser.extractStandaloneJsonDocument("<message user=\"甲\">你好</message>"))
        assertNull(ReasoningSchemaParser.extractStandaloneJsonDocument("{broken json"))
    }

    @Test
    fun parsesCapturedRealReasoningFileEndToEnd() {
        val fileDto = ContractJson.decodeFromString<ReasoningFileDto>(Fixtures.read("reasoning", "file-real"))
        val parsed = assertNotNull(ReasoningSchemaParser.parseStructuredPrompt(fileDto.content))
        assertEquals(6, parsed.schemaVersion)
        assertTrue(parsed.requestItems.isNotEmpty(), "真实推理记录应包含 request_items")
        assertTrue(parsed.outputItems.isNotEmpty(), "真实推理记录应包含 output_items")
        assertTrue(parsed.toolDefinitions.isNotEmpty(), "真实推理记录应包含 tool_definitions")
        assertTrue(parsed.generationAttempts.isNotEmpty(), "真实推理记录应包含 generation_attempts")

        val editableItems = ReasoningSchemaParser.createEditableReplayItems(parsed.requestItems)
        assertEquals(parsed.requestItems.size, editableItems.size)
        val builtRequestObjects = ReasoningSchemaParser.buildReplayRequestJsonObjects(editableItems)
        assertEquals(editableItems.size, builtRequestObjects.size)
        val editableTools = ReasoningSchemaParser.createEditableReplayToolDefs(parsed.toolDefinitions)
        assertEquals(parsed.toolDefinitions.size, editableTools.size)
    }
}

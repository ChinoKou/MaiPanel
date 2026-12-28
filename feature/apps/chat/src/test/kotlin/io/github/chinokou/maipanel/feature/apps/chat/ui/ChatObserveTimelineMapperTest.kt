package io.github.chinokou.maipanel.feature.apps.chat.ui

import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveContextSectionStat
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveLearnerResult
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveStageStatus
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveToolStep
import io.github.chinokou.maipanel.feature.apps.chat.domain.extractObserveToolSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 聊天观察阶段显示、回合聚合与计数格式化的纯 JVM 单元测试。 */
class ChatObserveTimelineMapperTest {
    @Test
    fun `resolveObserveStageDisplay treats chinese idle payload as terminal idle without ticker`() {
        val idleStage =
            ChatObserveStageStatus(
                sessionId = "qq_group_1001",
                stage = "空闲",
                detail = "本轮处理结束",
                agentState = "stop",
                waitUntilEpochMillis = null,
                stageStartedAtMillis = 1_000L,
                updatedAtMillis = 2_000L,
            )

        val display: ObserveStageDisplayUi =
            resolveObserveStageDisplay(
                stage = idleStage,
                connectionStatus = ChatConnectionUiStatus.Connected,
                receivingActive = true,
                nowMillis = 50_000L,
            )

        assertEquals("空闲", display.shortLabel)
        assertEquals("本轮处理结束", display.fullDetail)
        assertTrue(display.isIdle)
        assertFalse(display.isActive)
        assertFalse(display.needsSecondTicker)
        assertFalse(isObserveStageRunning(idleStage))
        assertEquals("空闲" to ObservedStageBadgeTone.Idle, resolveRuntimeStageBadge(idleStage, 50_000L))
    }

    @Test
    fun `resolveObserveStageDisplay computes wait countdown and elapsed thinking time`() {
        val waitingStage =
            ChatObserveStageStatus(
                sessionId = "qq_group_1001",
                stage = "等待",
                detail = "等待新消息汇聚",
                agentState = "wait",
                waitUntilEpochMillis = 21_500L,
            )
        val waitUi: ObserveStageDisplayUi =
            resolveObserveStageDisplay(
                stage = waitingStage,
                connectionStatus = ChatConnectionUiStatus.Connected,
                receivingActive = true,
                nowMillis = 10_000L,
            )
        assertEquals("等待 12s", waitUi.shortLabel)
        assertTrue(waitUi.isActive)
        assertTrue(waitUi.isWarning)
        assertTrue(waitUi.needsSecondTicker)
        assertTrue(isObserveStageRunning(waitingStage))
        assertEquals("等待" to ObservedStageBadgeTone.Warning, resolveRuntimeStageBadge(waitingStage, 10_000L))

        val thinkingStage =
            ChatObserveStageStatus(
                sessionId = "qq_group_1001",
                stage = "thinking",
                detail = "正在思考下一动作",
                agentState = "running",
                stageStartedAtMillis = 10_000L,
            )
        val thinkUi: ObserveStageDisplayUi =
            resolveObserveStageDisplay(
                stage = thinkingStage,
                connectionStatus = ChatConnectionUiStatus.Connected,
                receivingActive = true,
                nowMillis = 14_200L,
            )
        assertEquals("Planner 4s", thinkUi.shortLabel)
        assertTrue(thinkUi.isActive)
        assertTrue(thinkUi.needsSecondTicker)
        assertEquals("Planner" to ObservedStageBadgeTone.Active, resolveRuntimeStageBadge(thinkingStage, 14_200L))

        val contextStage =
            ChatObserveStageStatus(
                sessionId = "qq_group_1001",
                stage = "组织上下文",
                detail = "载入黑话与记忆",
                agentState = "running",
            )
        assertEquals("组织上下文" to ObservedStageBadgeTone.Active, resolveRuntimeStageBadge(contextStage, 14_200L))

        val loopStage =
            ChatObserveStageStatus(
                sessionId = "qq_group_1001",
                stage = "启动循环",
                roundText = "第 1 轮",
                agentState = "running",
            )
        assertEquals("启动循环" to ObservedStageBadgeTone.Active, resolveRuntimeStageBadge(loopStage, 14_200L))
        assertEquals("未运行" to ObservedStageBadgeTone.Inactive, resolveRuntimeStageBadge(null, 14_200L))
    }

    @Test
    fun `resolveObserveStageDisplay maps connection states and paused status`() {
        val paused =
            resolveObserveStageDisplay(
                stage = null,
                connectionStatus = ChatConnectionUiStatus.Connected,
                receivingActive = false,
                nowMillis = 0L,
            )
        assertEquals("已暂停", paused.shortLabel)
        assertFalse(paused.needsSecondTicker)

        val offline =
            resolveObserveStageDisplay(
                stage = null,
                connectionStatus = ChatConnectionUiStatus.Disconnected,
                receivingActive = true,
                nowMillis = 0L,
            )
        assertEquals("离线", offline.shortLabel)
        assertTrue(offline.isError)
    }

    @Test
    fun `buildObserveTimelineEntries collapses noise steps and groups by runId while keeping context trimmed`() {
        val items: List<ChatObserveTimelineItem> =
            listOf(
                messageItem(id = "m1", ts = 1_000L, content = "有人在吗"),
                flowStep(id = "f-start", ts = 1_100L, runId = "run-1", step = "cycle.started", title = "开始第 1/16 轮思考"),
                flowStep(id = "f-req", ts = 1_150L, runId = "run-1", step = "planner.requested", title = "第 1/16 轮 · 请求模型"),
                flowStep(id = "f-merge", ts = 1_180L, runId = "run-1", step = "messages.merged", title = "接入新消息"),
                flowStep(id = "f-wait", ts = 1_190L, runId = "run-1", step = "wait.completed", title = "等待结束"),
                flowStep(id = "f-custom", ts = 1_195L, runId = "run-1", step = "custom.note", title = "注入提醒"),
                plannerCycle(
                    id = "p1",
                    ts = 1_200L,
                    runId = "run-1",
                    cycleId = 1,
                    toolName = "reply",
                    modelName = "demo/chat-model-pro",
                ),
                flowStep(id = "f-fin", ts = 1_300L, runId = "run-1", step = "cycle.finishing", title = "本轮结束"),
                plannerCycle(
                    id = "p2",
                    ts = 1_400L,
                    runId = "run-2",
                    cycleId = 1,
                    toolName = "stop",
                    modelName = "demo/chat-model-pro",
                ),
                ChatObserveTimelineItem.FlowTrimStep(
                    stableId = "trim-1",
                    sessionId = "s1",
                    serverEventId = 99L,
                    timestampMillis = 1_500L,
                    runId = "run-2",
                    cycleId = 1,
                    step = "context.trimmed",
                    title = "上下文裁剪",
                    detail = "移除 4 条早期消息",
                    removedCount = 4,
                    remainingCount = 20,
                    learningStatus = "done",
                    learners =
                        listOf(
                            ChatObserveLearnerResult(
                                name = "高频词学习",
                                status = "done",
                                detail = "提取词条",
                                contents = List(15) { idx -> "词条$idx" },
                            ),
                        ),
                ),
            )

        val entries: List<ObserveTimelineEntry> = buildObserveTimelineEntries(items)

        assertEquals(4, entries.size)
        assertTrue(entries[0] is ObserveTimelineEntry.MessageEntry)

        val firstLoop = entries[1] as ObserveTimelineEntry.AgentLoopGroup
        assertEquals("run-1", firstLoop.runId)
        assertEquals(1, firstLoop.cycles.size)
        assertEquals(1, firstLoop.totalToolCount)
        assertEquals(listOf("注入提醒"), firstLoop.flowNotes)
        assertEquals("chat-model-pro", firstLoop.primaryModelShortName)
        assertEquals("思考 1 轮 · reply", firstLoop.summaryHeadline)

        val secondLoop = entries[2] as ObserveTimelineEntry.AgentLoopGroup
        assertEquals("run-2", secondLoop.runId)

        val trimEntry = entries[3] as ObserveTimelineEntry.TrimEntry
        assertEquals(4, trimEntry.item.removedCount)
        assertEquals(
            15,
            trimEntry.item.learners
                .first()
                .contents.size,
        )
    }

    @Test
    fun `buildObserveTimelineEntries drops standalone noise flow steps without cycles or errors`() {
        val entries: List<ObserveTimelineEntry> =
            buildObserveTimelineEntries(
                listOf(
                    flowStep(id = "f-only", ts = 1_000L, runId = "run-empty", step = "cycle.started", title = "开始第 1/16 轮思考"),
                ),
            )

        assertTrue(entries.isEmpty())
    }

    @Test
    fun `formatting helpers produce compact readable strings`() {
        assertEquals("chat-model-pro", shortenModelName("demo/chat-model-pro"))
        assertEquals("gpt-5", shortenModelName("gpt-5"))
        assertEquals("", shortenModelName("   "))

        assertEquals("999", formatCompactCount(999L))
        assertEquals("1.2k", formatCompactCount(1_200L))
        assertEquals("12.3k", formatCompactCount(12_340L))
        assertEquals("1.50M", formatCompactCount(1_500_000L))

        assertEquals("系统提示", observeContextSectionLabel("system_prompt"))
        assertEquals("历史消息", observeContextSectionLabel("messages"))
        assertEquals("即时提醒", observeContextSectionLabel("instant_notice"))
        assertEquals("工具上下文", observeContextSectionLabel("other_tools"))
        assertEquals("custom_key", observeContextSectionLabel("custom_key"))
    }

    @Test
    fun `extractObserveToolSummary strips redundant prefix and extracts embedded json`() {
        val raw =
            """
            - web_search [正文调用] [成功]: 搜索: example topic
            [外部网页资料]
            {
              "query": "example topic",
              "results": [{"title": "Example"}]
            }
            """.trimIndent()
        val (lead, doc) = extractObserveToolSummary(raw)
        assertEquals("搜索: example topic", lead)
        assertNotNull(doc)
        assertTrue(doc?.hasStructuredTree == true)

        val pureJson = extractObserveToolSummary("""{"ok":true,"count":2}""")
        assertEquals("", pureJson.first)
        assertTrue(pureJson.second?.hasStructuredTree == true)

        val truncated = extractObserveToolSummary("- web_search [正文调用] [成功]: 搜索: test\n{\"query\": \"cut")
        assertTrue(truncated.first.startsWith("搜索: test"))
        assertNull(truncated.second)
    }

    private fun messageItem(
        id: String,
        ts: Long,
        content: String,
    ): ChatObserveTimelineItem.Message =
        ChatObserveTimelineItem.Message(
            stableId = id,
            sessionId = "s1",
            serverEventId = null,
            timestampMillis = ts,
            isBot = false,
            messageId = id,
            speakerName = "Tester",
            content = content,
        )

    private fun flowStep(
        id: String,
        ts: Long,
        runId: String,
        step: String,
        title: String,
    ): ChatObserveTimelineItem.FlowTrimStep =
        ChatObserveTimelineItem.FlowTrimStep(
            stableId = id,
            sessionId = "s1",
            serverEventId = null,
            timestampMillis = ts,
            runId = runId,
            cycleId = 1,
            step = step,
            title = title,
            detail = title,
            removedCount = 0,
            remainingCount = 0,
            learningStatus = "",
            learners = emptyList(),
        )

    private fun plannerCycle(
        id: String,
        ts: Long,
        runId: String,
        cycleId: Int,
        toolName: String,
        modelName: String,
    ): ChatObserveTimelineItem.PlannerCycle =
        ChatObserveTimelineItem.PlannerCycle(
            stableId = id,
            sessionId = "s1",
            serverEventId = null,
            timestampMillis = ts,
            runId = runId,
            cycleId = cycleId,
            finalized = true,
            interrupted = false,
            startedAtMillis = ts,
            endedAtMillis = ts + 1_200L,
            modelName = modelName,
            reasoning = "思考摘要",
            content = "",
            promptTokens = 2_000,
            completionTokens = 100,
            totalTokens = 2_100,
            cacheHitTokens = 1_500,
            cacheMissTokens = 500,
            durationMs = 1_200.0,
            selectedHistoryCount = 24,
            toolCount = 3,
            promptHtmlUri = null,
            activeToolCallId = null,
            endReason = null,
            endDetail = null,
            tools =
                listOf(
                    ChatObserveToolStep(
                        toolCallId = "call-$id",
                        toolName = toolName,
                        argsPreview = "{}",
                        success = true,
                        running = false,
                        durationMs = 15.0,
                    ),
                ),
            contextSections =
                listOf(
                    ChatObserveContextSectionStat(key = "messages", chars = 4_800, count = 24),
                ),
        )
}

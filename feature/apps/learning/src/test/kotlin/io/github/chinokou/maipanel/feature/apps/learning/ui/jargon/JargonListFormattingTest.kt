package io.github.chinokou.maipanel.feature.apps.learning.ui.jargon

import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCreatorKind
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import org.junit.Test
import kotlin.test.assertEquals

class JargonListFormattingTest {
    private fun sampleItem(
        sessionIds: List<String> = listOf("s1", "s2", "s3"),
        chatNames: List<String> = listOf("开发群", "示例交流群", "测试闲聊群"),
        isGlobal: Boolean = false,
    ): JargonItem =
        JargonItem(
            id = 1L,
            content = "示例词条",
            meaning = "示例释义",
            sessionId = sessionIds.firstOrNull().orEmpty(),
            sessionIds = sessionIds,
            chatName = chatNames.firstOrNull().orEmpty(),
            chatNames = chatNames,
            count = 5,
            isJargon = true,
            isLegacyEmptyMeaning = false,
            isComplete = true,
            isGlobal = isGlobal,
            creator = JargonCreatorKind.Ai,
            createdTimestamp = "2025-11-08 12:00:00",
            updatedTimestamp = "2025-11-08 12:00:00",
        )

    @Test
    fun prioritizesMatchedChatWhenFilteringBySingleChat() {
        val multiChatItem = sampleItem()
        assertEquals(
            "示例交流群 及另 2 个聊天",
            formatJargonChatScopeLabel(
                item = multiChatItem,
                scopeMode = LearningScopeMode.Chat,
                selectedSessionId = "s2",
                selectedChatName = "示例交流群",
                selectedGroupSessionIds = emptySet(),
            ),
        )

        val singleChatItem = sampleItem(sessionIds = listOf("s2"), chatNames = listOf("示例交流群"))
        assertEquals(
            "示例交流群",
            formatJargonChatScopeLabel(
                item = singleChatItem,
                scopeMode = LearningScopeMode.Chat,
                selectedSessionId = "s2",
                selectedChatName = "示例交流群",
                selectedGroupSessionIds = emptySet(),
            ),
        )
    }

    @Test
    fun prioritizesMatchedGroupMemberWhenFilteringByGroup() {
        val multiChatItem = sampleItem()
        assertEquals(
            "测试闲聊群 等 3 个",
            formatJargonChatScopeLabel(
                item = multiChatItem,
                scopeMode = LearningScopeMode.Group,
                selectedSessionId = null,
                selectedChatName = null,
                selectedGroupSessionIds = setOf("s3"),
            ),
        )
    }

    @Test
    fun keepsDefaultAndGlobalLabelsInAllScope() {
        val multiChatItem = sampleItem()
        assertEquals(
            "开发群 等 3 个",
            formatJargonChatScopeLabel(
                item = multiChatItem,
                scopeMode = LearningScopeMode.All,
                selectedSessionId = null,
                selectedChatName = null,
                selectedGroupSessionIds = emptySet(),
            ),
        )

        val globalItem = sampleItem(isGlobal = true)
        assertEquals(
            "全局",
            formatJargonChatScopeLabel(
                item = globalItem,
                scopeMode = LearningScopeMode.Chat,
                selectedSessionId = "s2",
                selectedChatName = "示例交流群",
                selectedGroupSessionIds = emptySet(),
            ),
        )
    }
}

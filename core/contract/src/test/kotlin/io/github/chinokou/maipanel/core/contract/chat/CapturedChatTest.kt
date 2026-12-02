package io.github.chinokou.maipanel.core.contract.chat

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CapturedChatTest {
    @Test
    fun chatInfoPlatformsAndHistoryDecodeRealResponses() {
        val info = ContractJson.decodeFromString<ChatInfoDto>(Fixtures.read("chat", "info-real"))
        assertTrue(info.botName.isNotBlank(), "机器人名称不能为空")
        assertEquals("internal", info.platform)

        val platforms =
            ContractJson.decodeFromString<ChatPlatformListResponseDto>(
                Fixtures.read("chat", "platforms-real"),
            )
        assertTrue(platforms.success)

        val history =
            ContractJson.decodeFromString<ChatHistoryResponseDto>(
                Fixtures.read("chat", "history-real"),
            )
        assertTrue(history.success)
        assertTrue(history.messages.isNotEmpty(), "真实对话后内置聊天历史应非空")
    }

    @Test
    fun sessionsListAdapterPolicyDetailAndDeleteDecodeRealResponses() {
        val sessions =
            ContractJson.decodeFromString<ChatSessionListResponseDto>(
                Fixtures.read("chat", "sessions-list-real"),
            )
        assertTrue(sessions.success)
        assertTrue(sessions.sessions.isNotEmpty(), "真实对话后会话列表应非空")

        val adapterStatus =
            ContractJson.decodeFromString<ChatAdapterStatusResponseDto>(
                Fixtures.read("chat", "adapter-status-real"),
            )
        assertTrue(adapterStatus.success)

        val policyDefaults =
            ContractJson.decodeFromString<ChatAdapterPolicyDefaultsResponseDto>(
                Fixtures.read("chat", "adapter-policy-defaults-real"),
            )
        assertTrue(policyDefaults.success)
        assertTrue(policyDefaults.defaults.group.isNotBlank())
        assertTrue(policyDefaults.defaults.privateSection.isNotBlank())

        val detail =
            ContractJson.decodeFromString<ChatSessionDetailResponseDto>(
                Fixtures.read("chat", "session-detail-real"),
            )
        assertTrue(detail.success)
        assertTrue(detail.detail.sessionId.isNotBlank())
        assertNotNull(detail.detail.privateReply, "内置私聊会话详情应包含 private_reply")

        val deleted =
            ContractJson.decodeFromString<ChatSessionDeleteResponseDto>(
                Fixtures.read("chat", "session-deleted-real"),
            )
        assertTrue(deleted.success)
        assertTrue(deleted.sessionId.isNotBlank())
        assertTrue(deleted.deletedTotal > 0, "删除真实测试会话应返回正向删除行数")
    }
}

package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AI 文档搜索流的 fixtures 解码（契约快照 `system.md` 的搜索一节）。 */
class SystemSearchStreamDtoTest {
    @Test
    fun requestWritesQueryAndCandidates() {
        val request: AiSearchRequestDto =
            AiSearchRequestDto(
                query = "如何配置模型",
                candidates =
                    listOf(
                        AiSearchCandidateDto(id = "model-config", title = "模型配置"),
                        AiSearchCandidateDto(
                            id = "provider",
                            title = "供应商",
                            description = "供应商设置",
                            category = "配置",
                            document = "在模型分区填写供应商。",
                        ),
                    ),
            )

        val json: String = ContractJson.encodeToString(request)

        assertEquals(
            """{"query":"如何配置模型","candidates":[""" +
                """{"id":"model-config","title":"模型配置"},""" +
                """{"id":"provider","title":"供应商","description":"供应商设置","category":"配置","document":"在模型分区填写供应商。"}""" +
                """]}""",
            json,
            "language 等于缺省值时不写出，服务端按 zh-CN 处理",
        )
    }

    @Test
    fun streamFixtureDecodesProgressAndResult() {
        val events: List<AiSearchStreamEventDto> = decodeStream("ai-search-stream")

        assertEquals(4, events.size)
        val start: AiSearchStreamEventDto.Progress = events.first() as AiSearchStreamEventDto.Progress
        assertEquals("start", start.stage)
        assertEquals("started", start.status)
        assertNull(start.round)
        assertTrue(start.targets.isEmpty())
        val planning: AiSearchStreamEventDto.Progress = events[1] as AiSearchStreamEventDto.Progress
        assertEquals(1, planning.round)
        assertEquals(listOf("模型配置"), planning.targets)
        assertEquals(1, planning.count)
        val completed: AiSearchStreamEventDto.Completed = events.last() as AiSearchStreamEventDto.Completed
        val response: AiSearchResponseDto = completed.response
        assertFalse(response.cached)
        assertEquals("deepseek-chat", response.modelName)
        assertTrue(response.answer.startsWith("在设置页"))
        assertEquals(listOf("如何测试模型连通性"), response.suggestions)
        assertEquals("https://docs.example.com/config/model", response.sources.single().url)
        assertEquals(listOf("模型", "供应商"), response.expandedTerms)
        assertEquals("model-config", response.results.single().id)
        assertEquals(512L, response.totalTokens)
        assertEquals("", response.groundingError)
        assertFalse(response.usedLocalConfig)
    }

    @Test
    fun failedProgressIsFollowedByErrorLine() {
        val events: List<AiSearchStreamEventDto> = decodeStream("ai-search-error-stream")

        assertEquals(2, events.size)
        val failedProgress: AiSearchStreamEventDto.Progress = events.first() as AiSearchStreamEventDto.Progress
        assertEquals("failed", failedProgress.stage)
        assertEquals("failed", failedProgress.status)
        assertEquals("模型调用失败", failedProgress.error)
        val error: AiSearchStreamEventDto.Failed = events.last() as AiSearchStreamEventDto.Failed
        assertEquals("模型输出解析失败", error.message)
        assertEquals(502, error.status)
    }

    @Test
    fun unknownLineFailsThenFollowingLineStillDecodes() {
        assertFailsWith<SerializationException> {
            ContractJson.decodeFromString<AiSearchStreamEventDto>(AiSearchStreamEndpoint.elementSerializer, """{"type":"notice"}""")
        }

        val event: AiSearchStreamEventDto =
            ContractJson.decodeFromString(AiSearchStreamEndpoint.elementSerializer, """{"type":"error","message":"请求失败","status":500}""")

        assertEquals(AiSearchStreamEventDto.Failed("请求失败", 500), event)
    }

    private fun decodeStream(name: String): List<AiSearchStreamEventDto> =
        Fixtures
            .read("system", name)
            .lines()
            .filter { line -> line.isNotBlank() }
            .map { line -> ContractJson.decodeFromString(AiSearchStreamEndpoint.elementSerializer, line) }
}

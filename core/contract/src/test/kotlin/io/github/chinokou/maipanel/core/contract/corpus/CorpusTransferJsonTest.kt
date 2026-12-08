package io.github.chinokou.maipanel.core.contract.corpus

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CorpusTransferJsonTest {
    @Test
    fun expressionExportAndImportRoundTripSupportsEnvelopeAndArray() {
        val exportPayload =
            ExpressionExportResponseDto(
                success = true,
                version = 1,
                type = "expression",
                exportedAt = "2026-12-01T10:00:00",
                sourceChatName = "测试群",
                count = 1,
                expressions =
                    listOf(
                        ExpressionExportItemDto(
                            situation = "打招呼",
                            style = "早安呀",
                            contentList = CorpusTransferJson.encodeExpressionContentList(listOf("大家早安呀")),
                            count = 3,
                            checked = true,
                            modifiedBy = "USER",
                        ),
                    ),
            )
        val encoded = CorpusTransferJson.encodeExpressionExport(exportPayload)
        val decodedFromEnvelope = CorpusTransferJson.decodeExpressionImportItems(encoded)
        assertNotNull(decodedFromEnvelope)
        assertEquals(1, decodedFromEnvelope.size)
        assertEquals("打招呼", decodedFromEnvelope.single().situation)
        assertEquals(listOf("大家早安呀"), CorpusTransferJson.decodeExpressionContentList(decodedFromEnvelope.single().contentList))

        val decodedFromArray =
            CorpusTransferJson.decodeExpressionImportItems("""[{"situation":"道别","style":"晚安"}]""")
        assertNotNull(decodedFromArray)
        assertEquals("道别", decodedFromArray.single().situation)
        assertNull(CorpusTransferJson.decodeExpressionImportItems("{invalid"))
    }

    @Test
    fun jargonExportAndImportRoundTripSupportsEnvelopeAndArray() {
        val exportPayload =
            JargonExportResponseDto(
                success = true,
                version = 1,
                type = "jargon",
                count = 1,
                jargons =
                    listOf(
                        JargonExportItemDto(
                            content = "麦麦",
                            meaning = "机器人昵称",
                            count = 5,
                            isJargon = true,
                            isComplete = true,
                            isGlobal = true,
                            createdBy = "MANUAL",
                        ),
                    ),
            )
        val encoded = CorpusTransferJson.encodeJargonExport(exportPayload)
        val decoded = CorpusTransferJson.decodeJargonImportItems(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded.size)
        assertEquals("麦麦", decoded.single().content)

        val decodedFromArray =
            CorpusTransferJson.decodeJargonImportItems("""[{"content":"摸鱼","meaning":"划水"}]""")
        assertNotNull(decodedFromArray)
        assertEquals("摸鱼", decodedFromArray.single().content)
        assertNull(CorpusTransferJson.decodeJargonImportItems("""{"unexpected":1}"""))
    }
}

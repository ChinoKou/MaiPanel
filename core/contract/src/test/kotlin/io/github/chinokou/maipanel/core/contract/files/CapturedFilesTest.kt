package io.github.chinokou.maipanel.core.contract.files

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CapturedFilesTest {
    @Test
    fun fileTextDecodesRealResponse() {
        val page = ContractJson.decodeFromString<FileTextPageDto>(Fixtures.read("files", "file-text-real"))
        assertTrue(page.fileRef.isNotBlank(), "file_ref 不能为空")
        assertTrue(page.text.isNotBlank(), "真实文本附件内容不能为空")
        assertEquals(0, page.offset)
        assertTrue(page.nextOffset >= page.text.length)
        assertTrue(page.totalCharacters >= page.text.length)
        assertTrue(page.untrustedContent, "文本读取结果应标记为不可信内容")
    }

    @Test
    fun downloadTicketExtractsTransferTokenSafely() {
        assertEquals(
            "tok-abc123",
            FileDownloadTicketDto(url = "/api/webui/files/transfers/tok-abc123?download=1").extractTransferToken(),
        )
        assertEquals(
            "tok-xyz",
            FileDownloadTicketDto(url = "http://127.0.0.1:8001/api/webui/files/transfers/tok-xyz/").extractTransferToken(),
        )
        assertNull(FileDownloadTicketDto(url = "").extractTransferToken())
        assertNull(FileDownloadTicketDto(url = "/api/webui/files/transfers/{token}").extractTransferToken())
    }
}

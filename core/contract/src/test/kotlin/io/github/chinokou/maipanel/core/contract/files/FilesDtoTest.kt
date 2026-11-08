package io.github.chinokou.maipanel.core.contract.files

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `files` 域 DTO 的 fixtures 解码用例（docs/ARCHITECTURE.md §2 第 6 条、§13 第 2 条）。 */
class FilesDtoTest {
    @Test
    fun filesList() {
        val list: FileListResponseDto = decode("files-list")

        assertEquals(2, list.items.size)
        assertEquals(2048L, list.usage.usedBytes)
        assertEquals(0L, list.usage.reservedBytes)
        assertEquals(10737418240L, list.usage.maxBytes)
        assertEquals(52428800L, list.usage.maxFileBytes)

        val local: FileAssetDto = list.items.first()
        assertEquals("0123456789abcdef0123456789abcdef", local.fileRef)
        assertEquals("示例文本.txt", local.name)
        assertEquals("text/plain", local.mimeType)
        assertEquals(2048L, local.size)
        assertEquals("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef", local.sha256)
        assertEquals("local", local.origin)
        assertEquals("ready", local.state)
        assertEquals("", local.error)
        assertEquals(1762266000.125, local.createdAt)
        assertEquals(1762269600.5, local.accessedAt)
        assertEquals(listOf("session-alpha"), local.sessionIds)
        assertEquals("session-alpha", local.chats.single().sessionId)
        assertEquals("示例聊天", local.chats.single().name)
        assertEquals("ready", local.parseState)
        assertEquals("", local.parseError)

        val remote: FileAssetDto = list.items.last()
        assertEquals("fedcba9876543210fedcba9876543210", remote.fileRef)
        assertEquals("remote", remote.origin)
        assertEquals(0L, remote.size)
        assertEquals("", remote.sha256)
        assertTrue(remote.sessionIds.isEmpty())
        assertEquals("已移除的聊天", remote.chats.single().name)
        assertEquals("pending", remote.parseState)
    }

    @Test
    fun filesListEmpty() {
        val list: FileListResponseDto = decode("files-list-empty")

        assertTrue(list.items.isEmpty())
        assertEquals(0L, list.usage.usedBytes)
        assertEquals(0L, list.usage.reservedBytes)
        assertEquals(10737418240L, list.usage.maxBytes)
    }

    @Test
    fun fileUpload() {
        val asset: FileAssetDto = decode("file-upload")

        assertEquals("示例上传.txt", asset.name)
        assertEquals("ready", asset.state)
        assertEquals(1024L, asset.size)
        assertEquals("0123456789abcdef0123456789abcdef", asset.fileRef)
        assertEquals(1762266000.25, asset.createdAt)
        assertEquals(1762266000.25, asset.accessedAt)
        assertTrue(asset.sessionIds.isEmpty(), "上传响应省略列表项附加字段，解码取缺省值")
        assertEquals("", asset.parseState)
        assertEquals("", asset.parseError)
    }

    @Test
    fun fileUploadFailedKeepsErrorText() {
        val asset: FileAssetDto = decode("file-upload-failed")

        assertEquals("failed", asset.state)
        assertEquals("文件传输超时", asset.error)
        assertEquals(0L, asset.size)
        assertEquals("", asset.sha256)
    }

    @Test
    fun filesChats() {
        val chats: List<FileChatDto> = decode("files-chats")

        assertEquals(2, chats.size)
        assertEquals("session-alpha", chats.first().sessionId)
        assertEquals("示例聊天", chats.first().name)
        assertEquals("session-beta", chats.last().sessionId)
        assertEquals("未命名聊天", chats.last().name)
    }

    @Test
    fun downloadTicket() {
        val ticket: FileDownloadTicketDto = decode("file-download-ticket")

        assertEquals("/api/files/transfers/fixture-token-not-a-credential", ticket.url)
    }

    @Test
    fun sendResult() {
        val result: FileSendResultDto = decode("file-send")

        assertEquals("0123456789abcdef0123456789abcdef", result.fileRef)
        assertEquals("sent", result.status)
        assertEquals("platform-message-fixture-0001", result.messageId)
        assertEquals(false, result.retryAutomatically)
    }

    @Test
    fun textPage() {
        val page: FileTextPageDto = decode("file-text")

        assertEquals("0123456789abcdef0123456789abcdef", page.fileRef)
        assertEquals("示例文本第一段。示例文本第二段。", page.text)
        assertEquals(0, page.offset)
        assertEquals(8, page.nextOffset)
        assertEquals(16, page.totalCharacters)
        assertEquals(true, page.untrustedContent)
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("files", name))
}

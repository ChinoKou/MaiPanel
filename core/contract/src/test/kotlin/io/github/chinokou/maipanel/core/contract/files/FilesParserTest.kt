package io.github.chinokou.maipanel.core.contract.files

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `files` 域的解析规则（docs/ARCHITECTURE.md §2 第 6 条、§11.9 第 2 条）。 */
class FilesParserTest {
    @Test
    fun originsAreNormalized() {
        assertEquals(FileOrigin.Local, parseFileOrigin("local"))
        assertEquals(FileOrigin.Remote, parseFileOrigin("remote"))
        assertEquals(FileOrigin.Remote, parseFileOrigin("REMOTE"))
    }

    @Test
    fun unknownOriginsBecomeUnknown() {
        assertEquals(FileOrigin.Unknown, parseFileOrigin("platform"))
        assertEquals(FileOrigin.Unknown, parseFileOrigin(null))
        assertEquals(FileOrigin.Unknown, parseFileOrigin(""))
    }

    @Test
    fun statesAreNormalized() {
        assertEquals(FileState.Remote, parseFileState("remote"))
        assertEquals(FileState.Downloading, parseFileState("downloading"))
        assertEquals(FileState.Uploading, parseFileState("uploading"))
        assertEquals(FileState.Ready, parseFileState("ready"))
        assertEquals(FileState.Failed, parseFileState("failed"))
        assertEquals(FileState.Deleted, parseFileState("deleted"))
    }

    @Test
    fun unknownStatesBecomeUnknown() {
        assertEquals(FileState.Unknown, parseFileState("quarantined"))
        assertEquals(FileState.Unknown, parseFileState(null))
    }

    @Test
    fun parseStatesAreNormalized() {
        assertEquals(FileParseState.Pending, parseFileParseState("pending"))
        assertEquals(FileParseState.Ready, parseFileParseState("ready"))
        assertEquals(FileParseState.Failed, parseFileParseState("failed"))
        assertEquals(FileParseState.Unknown, parseFileParseState(""))
        assertEquals(FileParseState.Unknown, parseFileParseState(null))
    }

    @Test
    fun sendStatusesAreNormalized() {
        assertEquals(FileSendStatus.Sent, parseFileSendStatus("sent"))
        assertEquals(FileSendStatus.Sent, parseFileSendStatus("SENT"))
        assertEquals(FileSendStatus.Unknown, parseFileSendStatus("unknown"))
        assertEquals(FileSendStatus.Unknown, parseFileSendStatus("retrying"))
        assertEquals(FileSendStatus.Unknown, parseFileSendStatus(null))
    }

    @Test
    fun textEncodingsUseTheirWireValues() {
        assertEquals("utf-8", FileTextEncoding.Utf8.wireValue)
        assertEquals("utf-8-sig", FileTextEncoding.Utf8Sig.wireValue)
        assertEquals("utf-16", FileTextEncoding.Utf16.wireValue)
        assertEquals("gb18030", FileTextEncoding.Gb18030.wireValue)
        FileTextEncoding.entries.forEach { encoding ->
            assertEquals(encoding, parseFileTextEncoding(encoding.wireValue))
        }
    }

    @Test
    fun textEncodingIgnoresAsciiCaseAndRejectsUnknownValues() {
        assertEquals(FileTextEncoding.Utf8Sig, parseFileTextEncoding("UTF-8-SIG"))
        assertNull(parseFileTextEncoding("utf-32"))
        assertNull(parseFileTextEncoding(null))
    }

    @Test
    fun fixtureAssetsUseTheParsers() {
        val list: FileListResponseDto = ContractJson.decodeFromString(Fixtures.read("files", "files-list"))

        assertEquals(FileOrigin.Local, list.items.first().originKind())
        assertEquals(FileState.Ready, list.items.first().stateKind())
        assertEquals(FileParseState.Ready, list.items.first().parseStateKind())
        assertEquals(FileOrigin.Remote, list.items.last().originKind())
        assertEquals(FileState.Remote, list.items.last().stateKind())
        assertEquals(FileParseState.Pending, list.items.last().parseStateKind())
    }

    @Test
    fun fixtureUploadAndSendResultsUseTheParsers() {
        val uploaded: FileAssetDto = ContractJson.decodeFromString(Fixtures.read("files", "file-upload"))
        assertEquals(FileState.Ready, uploaded.stateKind())
        assertEquals(FileParseState.Unknown, uploaded.parseStateKind(), "上传响应没有 parse_state，缺省为空串")

        val failed: FileAssetDto = ContractJson.decodeFromString(Fixtures.read("files", "file-upload-failed"))
        assertEquals(FileState.Failed, failed.stateKind())

        val sent: FileSendResultDto = ContractJson.decodeFromString(Fixtures.read("files", "file-send"))
        assertEquals(FileSendStatus.Sent, sent.statusKind())
    }
}

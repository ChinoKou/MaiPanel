package io.github.chinokou.maipanel.core.contract.dataTransfer

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `dataTransfer` 域的解析规则（docs/ARCHITECTURE.md §2 第 6 条、§11.9 第 2 条）。 */
class DataTransferParserTest {
    @Test
    fun jobKindsAreNormalized() {
        assertEquals(DataTransferJobKind.Export, parseDataTransferJobKind("export"))
        assertEquals(DataTransferJobKind.Import, parseDataTransferJobKind("import"))
        assertEquals(DataTransferJobKind.Import, parseDataTransferJobKind("IMPORT"))
    }

    @Test
    fun unknownJobKindsBecomeUnknown() {
        assertEquals(DataTransferJobKind.Unknown, parseDataTransferJobKind("backup"))
        assertEquals(DataTransferJobKind.Unknown, parseDataTransferJobKind(null))
        assertEquals(DataTransferJobKind.Unknown, parseDataTransferJobKind(""))
    }

    @Test
    fun jobStatusesAreNormalized() {
        assertEquals(DataTransferJobStatus.Pending, parseDataTransferJobStatus("pending"))
        assertEquals(DataTransferJobStatus.Running, parseDataTransferJobStatus("running"))
        assertEquals(DataTransferJobStatus.Completed, parseDataTransferJobStatus("completed"))
        assertEquals(DataTransferJobStatus.Failed, parseDataTransferJobStatus("failed"))
        assertEquals(DataTransferJobStatus.Cancelled, parseDataTransferJobStatus("cancelled"))
    }

    @Test
    fun unknownStatusesBecomeUnknownInsteadOfFailed() {
        assertEquals(DataTransferJobStatus.Unknown, parseDataTransferJobStatus("paused"))
        assertEquals(DataTransferJobStatus.Unknown, parseDataTransferJobStatus(null))
        assertFalse(DataTransferJobStatus.Unknown.isTerminal(), "未知阶段不折叠成失败，轮询继续")
    }

    @Test
    fun terminalStatuses() {
        assertTrue(DataTransferJobStatus.Completed.isTerminal())
        assertTrue(DataTransferJobStatus.Failed.isTerminal())
        assertTrue(DataTransferJobStatus.Cancelled.isTerminal())
        assertFalse(DataTransferJobStatus.Pending.isTerminal())
        assertFalse(DataTransferJobStatus.Running.isTerminal())
    }

    @Test
    fun sectionsAreNormalized() {
        assertEquals(DataTransferSection.Config, parseDataTransferSection("config"))
        assertEquals(DataTransferSection.Data, parseDataTransferSection("data"))
        assertEquals(DataTransferSection.Plugins, parseDataTransferSection("plugins"))
        assertEquals(DataTransferSection.Logs, parseDataTransferSection("logs"))
        assertEquals(DataTransferSection.Logs, parseDataTransferSection("LOGS"))
        assertEquals(DataTransferSection.Unknown, parseDataTransferSection("uploads"))
        assertEquals(DataTransferSection.Unknown, parseDataTransferSection(null))
    }

    @Test
    fun fixtureStatusesUseTheParsers() {
        val pending: DataTransferJobDto =
            ContractJson.decodeFromString(Fixtures.read("dataTransfer", "data-transfer-export-pending"))
        assertEquals(DataTransferJobKind.Export, pending.jobKind())
        assertEquals(DataTransferJobStatus.Pending, pending.jobStatus())
        assertFalse(pending.isTerminal())

        val running: DataTransferJobDto =
            ContractJson.decodeFromString(Fixtures.read("dataTransfer", "data-transfer-import-running"))
        assertEquals(DataTransferJobStatus.Running, running.jobStatus())
        assertFalse(running.isTerminal())

        val failed: DataTransferJobDto =
            ContractJson.decodeFromString(Fixtures.read("dataTransfer", "data-transfer-job-failed"))
        assertEquals(DataTransferJobStatus.Failed, failed.jobStatus())
        assertTrue(failed.isTerminal())
    }

    @Test
    fun fixtureManifestUsesSectionParser() {
        val job: DataTransferJobDto =
            ContractJson.decodeFromString(Fixtures.read("dataTransfer", "data-transfer-export-completed"))

        assertEquals(
            listOf(DataTransferSection.Config, DataTransferSection.Data, DataTransferSection.Logs),
            requireNotNull(job.manifest).includedSections(),
        )
    }
}

package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.testing.Fixtures
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 本地存储与数据库的 fixtures 解码（契约快照 `system.md` 的 local-cache 一节）。 */
class SystemLocalCacheDtoTest {
    @Test
    fun cleanupResultForDatabaseLogs() {
        val result: LocalCacheCleanupResultDto = decode("local-cache-cleanup")

        assertTrue(result.success)
        assertEquals("数据库记录已清理", result.message)
        assertEquals("database_logs", result.target)
        assertEquals(LocalCacheTarget.DatabaseLogs, result.targetKind())
        assertEquals(0L, result.removedFiles)
        assertEquals(1280L, result.removedRecords)
        assertTrue(result.vacuumed)
        assertEquals(6291456L, result.databaseSizeBefore)
        assertEquals(5242880L, result.databaseSizeAfter)
        assertEquals(1048576L, result.reclaimedBytes)
    }

    @Test
    fun cleanupResultForImagesKeepsNullDatabaseSizes() {
        val result: LocalCacheCleanupResultDto =
            ContractJson.decodeFromString(
                """{"success":true,"target":"images","removed_files":12,"removed_bytes":3456789}""",
            )

        assertEquals(LocalCacheTarget.Images, result.targetKind())
        assertFalse(result.vacuumed)
        assertNull(result.databaseSizeBefore)
        assertNull(result.databaseSizeAfter)
        assertEquals(0L, result.reclaimedBytes)
    }

    @Test
    fun cleanupRequestWritesOnlyChosenFields() {
        val json: String =
            ContractJson.encodeToString(
                LocalCacheCleanupRequestDto(
                    target = "database_logs",
                    tables = listOf("llm_usage"),
                    databaseMode = "older_than_days",
                    olderThanDays = 30,
                    vacuumAfterCleanup = false,
                ),
            )

        assertEquals(
            """{"target":"database_logs","tables":["llm_usage"],"database_mode":"older_than_days",""" +
                """"older_than_days":30,"vacuum_after_cleanup":false}""",
            json,
        )
    }

    @Test
    fun dataEntriesDecodeProtection() {
        val entries: DataEntriesDto = decode("data-entries")

        assertTrue(entries.success)
        assertEquals("D:/MaiBot/data", entries.rootPath)
        assertNull(entries.parentPath)
        assertEquals(42L, entries.fileCount)
        assertEquals(3L, entries.total)
        val images: DataEntryDto = entries.data.first()
        assertEquals(DataEntryKind.Directory, images.kindValue())
        assertTrue(images.protectedEntry)
        assertEquals("图片与表情缓存请使用专用清理入口", images.protectionReason)
        val note: DataEntryDto = entries.data.last()
        assertEquals(DataEntryKind.File, note.kindValue())
        assertFalse(note.protectedEntry)
        assertNull(note.protectionReason)
    }

    @Test
    fun dataEntryModifiedTimeUsesEpochSeconds() {
        val entries: DataEntriesDto = decode("data-entries")

        assertEquals(Instant.ofEpochSecond(1762552800L), entries.data.first().modifiedInstant())
        assertEquals(0.0, entries.data[1].modifiedTimeSeconds)
        assertNull(entries.data[1].modifiedInstant(), "空目录的修改时间为 0，按缺少时间处理")
    }

    @Test
    fun deleteDataEntryRequestWritesRelativePath() {
        val json: String = ContractJson.encodeToString(DeleteDataEntryRequestDto(relativePath = "emotion"))

        assertEquals("""{"relative_path":"emotion"}""", json)
    }

    @Test
    fun databaseStorageDecodesTables() {
        val storage: DatabaseStorageDto = decode("database")

        assertEquals(3, storage.files.size)
        assertEquals(2, storage.tables.size)
        val usage: DatabaseTableDto = storage.tables.first()
        assertEquals("llm_usage", usage.name)
        assertEquals(43210L, usage.rows)
        assertEquals(2097152L, usage.size)
        assertEquals(DatabaseSizeSource.Dbstat, usage.sizeSourceValue())
        assertEquals("模型调用记录", usage.label)
        assertEquals("统计", usage.category)
        assertTrue(usage.cleanupSupported)
        assertEquals("timestamp", usage.cleanupDateColumn)
        val other: DatabaseTableDto = storage.tables.last()
        assertFalse(other.cleanupSupported)
        assertNull(other.cleanupDateColumn)
        assertEquals(DatabaseSizeSource.Estimated, other.sizeSourceValue())
        assertEquals(49152L, storage.freeSize)
    }

    @Test
    fun unknownSizeSourceBecomesUnknown() {
        assertEquals(DatabaseSizeSource.Unknown, parseDatabaseSizeSource("sampling"))
        assertEquals(DatabaseSizeSource.Unknown, parseDatabaseSizeSource(null))
        assertEquals(DatabaseSizeSource.Dbstat, parseDatabaseSizeSource("DBSTAT"))
    }

    @Test
    fun vacuumResult() {
        val result: DatabaseVacuumDto = decode("database-vacuum")

        assertTrue(result.success)
        assertEquals("数据库 VACUUM 已完成", result.message)
        assertEquals(6291456L, result.databaseSizeBefore)
        assertEquals(1048576L, result.reclaimedBytes)
        assertEquals(128L, result.checkpointLog)
        assertEquals(128L, result.checkpointed)
        assertEquals(0L, result.checkpointBusy)
    }

    @Test
    fun cacheImagesDecodeRegisteredState() {
        val list: CacheImageListDto = decode("cache-images")

        assertTrue(list.success)
        assertEquals(LocalCacheTarget.Images, list.targetKind())
        assertEquals(2L, list.total)
        assertEquals(1, list.page)
        assertEquals(307200L, list.totalSize)
        val registered: CacheImageDto = list.data.first()
        assertEquals("0a1b2c3d.png", registered.fileName)
        assertEquals("png", registered.format)
        assertEquals(12L, registered.dbId)
        assertEquals("0a1b2c3d", registered.imageHash)
        assertEquals(true, registered.isRegistered)
        assertEquals(false, registered.isBanned)
        assertEquals(Instant.ofEpochSecond(1762570000L), registered.modifiedInstant())
        val unregistered: CacheImageDto = list.data.last()
        assertNull(unregistered.dbId)
        assertNull(unregistered.imageHash)
        assertEquals(false, unregistered.isRegistered)
        assertEquals(true, unregistered.noFileFlag)
        assertEquals("", unregistered.description)
        assertEquals(2, list.dateGroups.size)
        assertEquals(204800L, list.dateGroups.first().totalSize)
    }

    @Test
    fun deleteCacheImageRequestWritesBothFields() {
        val json: String =
            ContractJson.encodeToString(
                DeleteCacheImageRequestDto(target = "emoji", relativePath = "2026-11-08/abc.png"),
            )

        assertEquals("""{"target":"emoji","relative_path":"2026-11-08/abc.png"}""", json)
    }

    @Test
    fun bulkRequestOmitsUnusedFields() {
        val json: String =
            ContractJson.encodeToString(
                BulkDeleteCacheImagesRequestDto(target = "emoji", mode = "older_than_recent_days", keepRecentDays = 7),
            )

        assertEquals(
            """{"target":"emoji","mode":"older_than_recent_days","keep_recent_days":7}""",
            json,
        )
    }

    @Test
    fun logDirectoriesDecodeVirtualEntry() {
        val list: LogDirectoryListDto = decode("log-directories")

        assertTrue(list.success)
        assertEquals(2L, list.total)
        val root: LogDirectoryDto = list.data.first()
        assertEquals("", root.relativePath)
        assertEquals("根目录文件", root.name)
        assertEquals(0, root.depth)
        assertTrue(root.rootFilesOnly)
        assertEquals(Instant.ofEpochSecond(1762570000L), root.modifiedInstant())
        val directory: LogDirectoryDto = list.data.last()
        assertEquals("2026-11-08", directory.relativePath)
        assertFalse(directory.rootFilesOnly)
        assertEquals(1, directory.depth)
    }

    @Test
    fun unknownTargetsAndKindsBecomeUnknown() {
        assertEquals(LocalCacheTarget.Unknown, parseLocalCacheTarget("logs"))
        assertEquals(LocalCacheTarget.Unknown, parseLocalCacheTarget(null))
        assertEquals(LocalCacheTarget.LogFiles, parseLocalCacheTarget("LOG_FILES"))
        assertEquals(DataEntryKind.Unknown, parseDataEntryKind("symlink"))
        assertEquals(DataEntryKind.Unknown, parseDataEntryKind(null))
    }

    private inline fun <reified T> decode(name: String): T = ContractJson.decodeFromString(Fixtures.read("system", name))
}

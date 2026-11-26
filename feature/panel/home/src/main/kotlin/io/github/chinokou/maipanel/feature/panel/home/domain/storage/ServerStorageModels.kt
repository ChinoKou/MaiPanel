package io.github.chinokou.maipanel.feature.panel.home.domain.storage

import io.github.chinokou.maipanel.core.contract.system.LocalCacheDatabaseDto
import io.github.chinokou.maipanel.core.contract.system.LocalCacheDirectoryDto
import io.github.chinokou.maipanel.core.contract.system.LocalCacheStatsDto

/**
 * 服务端本地存储概览（契约快照 `system.md` 的 LocalCacheStatsResponse）。
 *
 * [totalBytes] 是接口给出内容的合计，不是磁盘容量；[DatabaseStorage.databaseFreePageBytes] 是 SQLite
 * 空闲页字节数，不能当磁盘剩余空间。
 */
internal data class ServerStorage(
    val totalBytes: Long,
    val directories: List<StorageDirectory>,
    val database: DatabaseStorage,
)

/** 一个缓存目录。 */
internal data class StorageDirectory(
    val key: String,
    val label: String,
    val exists: Boolean,
    val fileCount: Long,
    val totalBytes: Long,
    val dbRecords: Long,
)

/** 数据库文件级统计。 */
internal data class DatabaseStorage(
    val files: List<DatabaseFile>,
    val totalBytes: Long,
    val pageSize: Long,
    val pageCount: Long,
    val freelistCount: Long,
    val databaseFreePageBytes: Long,
)

/** 数据库目录下的一个文件。 */
internal data class DatabaseFile(
    val exists: Boolean,
    val sizeBytes: Long,
)

internal fun LocalCacheStatsDto.toDomain(): ServerStorage {
    val directories: List<StorageDirectory> = directories.map { directory -> directory.toDomain() }
    val database: DatabaseStorage = database.toDomain()
    return ServerStorage(
        totalBytes = directories.sumOf { directory -> directory.totalBytes } + database.totalBytes,
        directories = directories,
        database = database,
    )
}

private fun LocalCacheDirectoryDto.toDomain(): StorageDirectory =
    StorageDirectory(
        key = key,
        label = label,
        exists = exists,
        fileCount = fileCount,
        totalBytes = totalSize,
        dbRecords = dbRecords,
    )

private fun LocalCacheDatabaseDto.toDomain(): DatabaseStorage =
    DatabaseStorage(
        files = files.map { file -> DatabaseFile(exists = file.exists, sizeBytes = file.size) },
        totalBytes = totalSize,
        pageSize = pageSize,
        pageCount = pageCount,
        freelistCount = freelistCount,
        databaseFreePageBytes = freeSize,
    )

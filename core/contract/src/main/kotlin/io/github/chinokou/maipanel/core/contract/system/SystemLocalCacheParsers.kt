package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.contract.memory.parseEpochSeconds
import java.time.Instant

/** 本地缓存清理与删除的目标（契约快照 `system.md` 的 `target`）。 */
public enum class LocalCacheTarget(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 图片缓存。 */
    Images("images"),

    /** 表情包缓存，含缩略图。 */
    Emoji("emoji"),

    /** 日志文件。 */
    LogFiles("log_files"),

    /** 数据库中的记录。 */
    DatabaseLogs("database_logs"),

    /** data 目录中的单个条目。 */
    Data("data"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [LocalCacheTarget]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseLocalCacheTarget(value: String?): LocalCacheTarget {
    val normalized: String = value?.lowercase().orEmpty()
    return LocalCacheTarget.entries.firstOrNull { target -> target.wireValue == normalized && target != LocalCacheTarget.Unknown }
        ?: LocalCacheTarget.Unknown
}

/** [LocalCacheCleanupResultDto] 的清理目标。 */
public fun LocalCacheCleanupResultDto.targetKind(): LocalCacheTarget = parseLocalCacheTarget(target)

/** [CacheImageListDto] 的缓存目标，只可能是图片或表情包。 */
public fun CacheImageListDto.targetKind(): LocalCacheTarget = parseLocalCacheTarget(target)

/** data 目录条目的类型（契约快照的 `kind`）。 */
public enum class DataEntryKind(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** 文件。 */
    File("file"),

    /** 文件夹。 */
    Directory("directory"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [DataEntryKind]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseDataEntryKind(value: String?): DataEntryKind =
    when (value?.lowercase()) {
        DataEntryKind.File.wireValue -> DataEntryKind.File
        DataEntryKind.Directory.wireValue -> DataEntryKind.Directory
        else -> DataEntryKind.Unknown
    }

/** [DataEntryDto] 的条目类型。 */
public fun DataEntryDto.kindValue(): DataEntryKind = parseDataEntryKind(kind)

/** 表占用大小的来源（契约快照的 `size_source`）。 */
public enum class DatabaseSizeSource(
    /** 请求与响应里的取值。 */
    public val wireValue: String,
) {
    /** SQLite 的 dbstat 精确统计。 */
    Dbstat("dbstat"),

    /** 按最多 200 行采样外推的近似值。 */
    Estimated("estimated"),

    /** 服务端取值缺失或无法识别。 */
    Unknown(""),
}

/** 把服务端取值归一为 [DatabaseSizeSource]：忽略 ASCII 大小写，其余（含 null）为 Unknown。 */
public fun parseDatabaseSizeSource(value: String?): DatabaseSizeSource =
    when (value?.lowercase()) {
        DatabaseSizeSource.Dbstat.wireValue -> DatabaseSizeSource.Dbstat
        DatabaseSizeSource.Estimated.wireValue -> DatabaseSizeSource.Estimated
        else -> DatabaseSizeSource.Unknown
    }

/** [DatabaseTableDto] 的占用大小来源。 */
public fun DatabaseTableDto.sizeSourceValue(): DatabaseSizeSource = parseDatabaseSizeSource(sizeSource)

/** data 条目最后一次修改的时刻；空目录的 0 按缺少时间处理，返回 null。 */
public fun DataEntryDto.modifiedInstant(): Instant? = modifiedTimeSeconds.takeIf { seconds -> seconds > 0.0 }?.let(::parseEpochSeconds)

/** 缓存图片文件最后一次修改的时刻。 */
public fun CacheImageDto.modifiedInstant(): Instant? = parseEpochSeconds(modifiedTimeSeconds)

/** 日志目录内最新文件的修改时刻；空目录的 0 按缺少时间处理，返回 null。 */
public fun LogDirectoryDto.modifiedInstant(): Instant? = modifiedTimeSeconds.takeIf { seconds -> seconds > 0.0 }?.let(::parseEpochSeconds)

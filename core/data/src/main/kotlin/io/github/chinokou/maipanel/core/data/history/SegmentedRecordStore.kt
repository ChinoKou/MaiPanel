package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.common.logging.Logger
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.LocalDate
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/**
 * 通用按日分片的单行 JSONL 持久存储引擎（docs/ARCHITECTURE.md §8）。
 *
 * 供日志持久化与未来麦麦聊天记录等域共用：
 * - 文件命名：`segments/YYYY-MM-DD_0001.jsonl`（无法解析日期归入 `segments/undated_0001.jsonl`）；
 * - 按日期整片过期清理，按总条数从最旧分片削头裁剪，单个分片控制在 [maxRecordsPerShard] 条以内；
 * - 单行损坏时跳过坏行并记警告日志，保留同分片内其他完好记录。
 */
internal class SegmentedRecordStore<T>(
    private val domainDir: Path,
    private val serializer: KSerializer<T>,
    private val json: Json,
    private val logger: Logger,
    private val dateKeyOf: (T) -> LocalDate?,
    private val maxRecordsPerShard: Int = DEFAULT_MAX_RECORDS_PER_SHARD,
) {
    init {
        require(maxRecordsPerShard > 0) { "分片容量必须大于 0：$maxRecordsPerShard" }
    }

    private val segmentsDir: Path
        get() = domainDir.resolve(SEGMENTS_DIR_NAME)

    /** 按分片先后顺序读取全部有效记录；损坏的单行跳过并记日志。 */
    fun readAllOrdered(): List<T> {
        if (!segmentsDir.exists()) {
            return emptyList()
        }
        val shards: List<ShardFile> = listShardsOrdered()
        if (shards.isEmpty()) {
            return emptyList()
        }
        val result: MutableList<T> = mutableListOf()
        shards.forEach { shard ->
            result += readShard(shard.path)
        }
        return result
    }

    /** 把有序的新增记录追加到末尾对应日期的分片中；当前分片满时自动滚动生成下一分片。 */
    fun appendRecords(records: List<T>) {
        if (records.isEmpty()) {
            return
        }
        Files.createDirectories(segmentsDir)
        var currentShards: MutableList<ShardFile> = listShardsOrdered().toMutableList()
        var activeShard: ShardFile? = currentShards.lastOrNull()
        var activeLineCount: Int = if (activeShard != null) countLines(activeShard.path) else 0

        val grouped: MutableList<Pair<LocalDate?, MutableList<T>>> = mutableListOf()
        records.forEach { record ->
            val date: LocalDate? = dateKeyOf(record)
            val lastGroup: Pair<LocalDate?, MutableList<T>>? = grouped.lastOrNull()
            if (lastGroup != null && lastGroup.first == date) {
                lastGroup.second += record
            } else {
                grouped += date to mutableListOf(record)
            }
        }

        grouped.forEach { (date, groupRecords) ->
            var cursor: Int = 0
            while (cursor < groupRecords.size) {
                val targetShard: ShardFile =
                    if (activeShard != null &&
                        activeShard.date == date &&
                        activeLineCount < maxRecordsPerShard
                    ) {
                        activeShard
                    } else {
                        val nextIndex: Int =
                            (
                                currentShards
                                    .filter { candidate -> candidate.date == date }
                                    .maxOfOrNull { candidate -> candidate.shardIndex }
                                    ?: 0
                            ) + 1
                        val created =
                            ShardFile(
                                path = segmentsDir.resolve(formatShardName(date, nextIndex)),
                                date = date,
                                shardIndex = nextIndex,
                            )
                        currentShards += created
                        activeLineCount = 0
                        created
                    }
                val capacity: Int = (maxRecordsPerShard - activeLineCount).coerceAtLeast(1)
                val end: Int = (cursor + capacity).coerceAtMost(groupRecords.size)
                val slice: List<T> = groupRecords.subList(cursor, end)
                appendLines(targetShard.path, slice)
                activeShard = targetShard
                activeLineCount += slice.size
                cursor = end
            }
        }
    }

    /** 按给定的有序列表重建尾部分片，或整域重写并删除多余旧分片。 */
    fun replaceAll(records: List<T>) {
        clear()
        appendRecords(records)
    }

    /**
     * 按保留天数与总条数上限清理过期记录，并返回清理后的内存视图。
     *
     * 超过 [retentionDays] 的整片直接删除；仍超出 [maxCount] 时从最旧分片整片删除或裁掉前导行。
     */
    fun prune(
        retentionDays: Int,
        maxCount: Int,
        today: LocalDate,
    ): List<T> {
        if (!segmentsDir.exists()) {
            return emptyList()
        }
        val cutoffDate: LocalDate = today.minusDays((retentionDays - 1).coerceAtLeast(0).toLong())
        val surviving: MutableList<ShardFile> = mutableListOf()
        listShardsOrdered().forEach { shard ->
            val shardDate: LocalDate? = shard.date
            if (shardDate != null && shardDate < cutoffDate) {
                Files.deleteIfExists(shard.path)
            } else {
                surviving += shard
            }
        }
        if (surviving.isEmpty()) {
            return emptyList()
        }
        val loadedShards: MutableList<Pair<ShardFile, MutableList<T>>> =
            surviving.map { shard -> shard to readShard(shard.path).toMutableList() }.toMutableList()
        var total: Int = loadedShards.sumOf { (_, items) -> items.size }
        var excess: Int = (total - maxCount.coerceAtLeast(0)).coerceAtLeast(0)
        if (excess > 0) {
            val iterator = loadedShards.listIterator()
            while (iterator.hasNext() && excess > 0) {
                val (shard, items) = iterator.next()
                if (items.size <= excess) {
                    excess -= items.size
                    Files.deleteIfExists(shard.path)
                    iterator.remove()
                } else {
                    val trimmed: MutableList<T> = items.drop(excess).toMutableList()
                    rewriteShardAtomic(shard.path, trimmed)
                    iterator.set(shard to trimmed)
                    excess = 0
                }
            }
        }
        return loadedShards.flatMap { (_, items) -> items }
    }

    /** 删除全部分片和临时文件。 */
    fun clear() {
        if (!segmentsDir.exists()) {
            return
        }
        Files.newDirectoryStream(segmentsDir).use { stream ->
            stream.forEach { file ->
                if (file.isRegularFile()) {
                    Files.deleteIfExists(file)
                }
            }
        }
    }

    private fun readShard(path: Path): List<T> {
        val entries: MutableList<T> = mutableListOf()
        val lines: List<String> =
            try {
                Files.readAllLines(path, StandardCharsets.UTF_8)
            } catch (error: Exception) {
                logger.warn("读取历史分片失败，已跳过：${path.fileName}", error)
                return emptyList()
            }
        lines.forEachIndexed { lineNumber, rawLine ->
            val line: String = rawLine.trim()
            if (line.isEmpty()) {
                return@forEachIndexed
            }
            try {
                entries += json.decodeFromString(serializer, line)
            } catch (error: SerializationException) {
                logger.warn("历史分片 ${path.fileName} 第 ${lineNumber + 1} 行格式无效，已跳过", error)
            } catch (error: IllegalArgumentException) {
                logger.warn("历史分片 ${path.fileName} 第 ${lineNumber + 1} 行解码失败，已跳过", error)
            }
        }
        return entries
    }

    private fun countLines(path: Path): Int {
        if (!path.exists()) {
            return 0
        }
        return Files.newBufferedReader(path, StandardCharsets.UTF_8).useLines { lines ->
            lines.count { line -> line.isNotBlank() }
        }
    }

    private fun appendLines(
        path: Path,
        records: List<T>,
    ) {
        writeJsonLines(
            path = path,
            records = records,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE,
            StandardOpenOption.APPEND,
        )
    }

    private fun writeJsonLines(
        path: Path,
        records: List<T>,
        vararg options: StandardOpenOption,
    ) {
        val payload: String =
            buildString {
                records.forEach { record ->
                    append(json.encodeToString(serializer, record))
                    append('\n')
                }
            }
        // minSdk 29 环境下 Files.writeString 自 Android 14 起才提供，写入统一采用 UTF-8 字节数组。
        Files.write(path, payload.toByteArray(StandardCharsets.UTF_8), *options)
    }

    private fun rewriteShardAtomic(
        path: Path,
        records: List<T>,
    ) {
        if (records.isEmpty()) {
            Files.deleteIfExists(path)
            return
        }
        val parent: Path = path.parent
        Files.createDirectories(parent)
        val tempFile: Path = parent.resolve("${path.name}.tmp")
        writeJsonLines(
            path = tempFile,
            records = records,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        )
        try {
            Files.move(tempFile, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(tempFile, path, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun listShardsOrdered(): List<ShardFile> {
        if (!segmentsDir.exists()) {
            return emptyList()
        }
        val result: MutableList<ShardFile> = mutableListOf()
        Files.newDirectoryStream(segmentsDir, "*$SHARD_EXTENSION").use { stream ->
            stream.forEach { path ->
                if (path.isRegularFile()) {
                    parseShardName(path)?.let { parsed -> result += parsed }
                }
            }
        }
        return result.sortedWith(
            compareBy<ShardFile> { shard -> shard.date ?: LocalDate.MIN }
                .thenBy { shard -> shard.shardIndex },
        )
    }

    private fun parseShardName(path: Path): ShardFile? {
        val fileName: String = path.name
        if (!fileName.endsWith(SHARD_EXTENSION)) {
            return null
        }
        val stem: String = fileName.removeSuffix(SHARD_EXTENSION)
        val separatorIndex: Int = stem.lastIndexOf('_')
        if (separatorIndex <= 0) {
            return null
        }
        val dateText: String = stem.substring(0, separatorIndex)
        val shardIndex: Int = stem.substring(separatorIndex + 1).toIntOrNull() ?: return null
        val date: LocalDate? =
            if (dateText == UNDATED_PREFIX) {
                null
            } else {
                try {
                    LocalDate.parse(dateText)
                } catch (_: Exception) {
                    return null
                }
            }
        return ShardFile(path = path, date = date, shardIndex = shardIndex)
    }

    private fun formatShardName(
        date: LocalDate?,
        shardIndex: Int,
    ): String {
        val prefix: String = date?.toString() ?: UNDATED_PREFIX
        val suffix: String = shardIndex.toString().padStart(SHARD_INDEX_WIDTH, '0')
        return "${prefix}_$suffix$SHARD_EXTENSION"
    }

    private data class ShardFile(
        val path: Path,
        val date: LocalDate?,
        val shardIndex: Int,
    )

    internal companion object {
        internal const val DEFAULT_MAX_RECORDS_PER_SHARD: Int = 500
        private const val SEGMENTS_DIR_NAME: String = "segments"
        private const val UNDATED_PREFIX: String = "undated"
        private const val SHARD_EXTENSION: String = ".jsonl"
        private const val SHARD_INDEX_WIDTH: Int = 4
    }
}

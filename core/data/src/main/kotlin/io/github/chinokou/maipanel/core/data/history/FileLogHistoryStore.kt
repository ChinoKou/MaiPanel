package io.github.chinokou.maipanel.core.data.history

import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.data.LocalJson
import io.github.chinokou.maipanel.core.data.profile.ProfileId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.ConcurrentHashMap

/**
 * 基于 [SegmentedRecordStore] 的实例级本地日志历史仓库实现（docs/ARCHITECTURE.md §8）。
 *
 * 每个实例档案拥有独立的按日分片目录与内存缓冲状态流；读写与裁剪按实例串行加锁，
 * `snapshot` 与实时日志共用同一条顺序时间线并避免重复写入。
 */
public class FileLogHistoryStore(
    private val storageRoot: HistoryStorageRoot,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val maxRecordsPerShard: Int = SegmentedRecordStore.DEFAULT_MAX_RECORDS_PER_SHARD,
) : LogHistoryStore {
    private val buffers: ConcurrentHashMap<String, ProfileLogBuffer> = ConcurrentHashMap()

    override fun observeEntries(profileId: ProfileId): Flow<List<StoredLogEntry>> =
        flow {
            val buffer: ProfileLogBuffer = bufferFor(profileId)
            buffer.mutex.withLock {
                ensureLoadedLocked(buffer)
            }
            emitAll(buffer.state)
        }

    override suspend fun currentEntries(profileId: ProfileId): List<StoredLogEntry> {
        val buffer: ProfileLogBuffer = bufferFor(profileId)
        return buffer.mutex.withLock {
            ensureLoadedLocked(buffer)
            buffer.state.value
        }
    }

    override suspend fun appendLive(
        profileId: ProfileId,
        entry: StoredLogEntry,
        policy: LogRetentionPolicy,
    ): Boolean {
        val buffer: ProfileLogBuffer = bufferFor(profileId)
        return buffer.mutex.withLock {
            withContext(dispatchers.io) {
                val existing: List<StoredLogEntry> = ensureLoadedLocked(buffer)
                val normalized: StoredLogEntry =
                    if (entry.recordedAtEpochMillis > 0L) {
                        entry
                    } else {
                        entry.copy(recordedAtEpochMillis = clock.now().toEpochMilli())
                    }
                val duplicateId: Boolean =
                    normalized.id.isNotBlank() &&
                        existing.takeLast(RECENT_LIVE_ID_WINDOW).any { candidate ->
                            !candidate.fromSnapshot && candidate.id == normalized.id
                        }
                if (duplicateId) {
                    return@withContext false
                }
                buffer.store.appendRecords(listOf(normalized))
                val updated: List<StoredLogEntry> = existing + normalized
                val today: LocalDate = todayDate()
                val pruned: List<StoredLogEntry> =
                    if (updated.size > policy.maxCount || buffer.lastPrunedDate != today) {
                        buffer.lastPrunedDate = today
                        buffer.store.prune(
                            retentionDays = policy.retentionDays,
                            maxCount = policy.maxCount,
                            today = today,
                        )
                    } else {
                        updated
                    }
                buffer.state.value = pruned
                true
            }
        }
    }

    override suspend fun mergeSnapshot(
        profileId: ProfileId,
        entries: List<StoredLogEntry>,
        policy: LogRetentionPolicy,
    ): Int {
        val buffer: ProfileLogBuffer = bufferFor(profileId)
        return buffer.mutex.withLock {
            withContext(dispatchers.io) {
                val existing: List<StoredLogEntry> = ensureLoadedLocked(buffer)
                if (entries.isEmpty()) {
                    val today: LocalDate = todayDate()
                    val pruned: List<StoredLogEntry> =
                        buffer.store.prune(
                            retentionDays = policy.retentionDays,
                            maxCount = policy.maxCount,
                            today = today,
                        )
                    buffer.lastPrunedDate = today
                    buffer.state.value = pruned
                    return@withContext 0
                }
                val nowMillis: Long = clock.now().toEpochMilli()
                val normalizedIncoming: List<StoredLogEntry> =
                    entries.map { item ->
                        item.copy(
                            fromSnapshot = true,
                            recordedAtEpochMillis = if (item.recordedAtEpochMillis > 0L) item.recordedAtEpochMillis else nowMillis,
                        )
                    }
                val overlapStartIndex: Int = findOverlapStartIndex(existing, normalizedIncoming)
                val existingWindow: List<StoredLogEntry> = existing.subList(overlapStartIndex, existing.size)
                val existingCounts: MutableMap<String, Int> = HashMap()
                existingWindow.forEach { entry ->
                    val fp: String = contentFingerprint(entry)
                    existingCounts[fp] = (existingCounts[fp] ?: 0) + 1
                }
                val seenInSnapshot: MutableMap<String, Int> = HashMap()
                val missing: MutableList<StoredLogEntry> = mutableListOf()
                normalizedIncoming.forEach { candidate ->
                    val fp: String = contentFingerprint(candidate)
                    val occurrence: Int = (seenInSnapshot[fp] ?: 0) + 1
                    seenInSnapshot[fp] = occurrence
                    if (occurrence > (existingCounts[fp] ?: 0)) {
                        missing += candidate
                    }
                }
                if (missing.isEmpty()) {
                    return@withContext 0
                }
                val lastExistingTime: LocalDateTime? = existing.lastOrNull()?.let { last -> parseDateTime(last.timestamp) }
                val firstMissingTime: LocalDateTime? = parseDateTime(missing.first().timestamp)
                val canAppendAtEnd: Boolean =
                    existing.isEmpty() ||
                        lastExistingTime == null ||
                        firstMissingTime == null ||
                        firstMissingTime >= lastExistingTime
                if (canAppendAtEnd) {
                    buffer.store.appendRecords(missing)
                } else {
                    val mergedWindow: List<StoredLogEntry> =
                        (existingWindow + missing).sortedWith { left, right ->
                            compareTimestamp(left.timestamp, right.timestamp)
                        }
                    val combined: List<StoredLogEntry> = existing.subList(0, overlapStartIndex) + mergedWindow
                    buffer.store.replaceAll(combined)
                }
                val today: LocalDate = todayDate()
                buffer.lastPrunedDate = today
                val pruned: List<StoredLogEntry> =
                    buffer.store.prune(
                        retentionDays = policy.retentionDays,
                        maxCount = policy.maxCount,
                        today = today,
                    )
                buffer.state.value = pruned
                missing.size
            }
        }
    }

    override suspend fun applyPolicy(
        profileId: ProfileId,
        policy: LogRetentionPolicy,
    ) {
        val buffer: ProfileLogBuffer = bufferFor(profileId)
        buffer.mutex.withLock {
            withContext(dispatchers.io) {
                ensureLoadedLocked(buffer)
                val today: LocalDate = todayDate()
                buffer.lastPrunedDate = today
                val pruned: List<StoredLogEntry> =
                    buffer.store.prune(
                        retentionDays = policy.retentionDays,
                        maxCount = policy.maxCount,
                        today = today,
                    )
                buffer.state.value = pruned
            }
        }
    }

    override suspend fun clearProfileLogs(profileId: ProfileId) {
        val buffer: ProfileLogBuffer = bufferFor(profileId)
        buffer.mutex.withLock {
            withContext(dispatchers.io) {
                buffer.store.clear()
                buffer.loaded = true
                buffer.lastPrunedDate = null
                buffer.state.value = emptyList()
            }
        }
    }

    private fun ensureLoadedLocked(buffer: ProfileLogBuffer): List<StoredLogEntry> {
        if (!buffer.loaded) {
            buffer.state.value = buffer.store.readAllOrdered()
            buffer.loaded = true
        }
        return buffer.state.value
    }

    private fun bufferFor(profileId: ProfileId): ProfileLogBuffer =
        buffers.computeIfAbsent(profileId.value) {
            val domainDir = storageRoot.domainDir(profileId = profileId, domain = LOGS_DOMAIN_DIR)
            val store =
                SegmentedRecordStore(
                    domainDir = domainDir,
                    serializer = StoredLogEntry.serializer(),
                    json = LocalJson,
                    logger = logger,
                    dateKeyOf = { entry -> extractDate(entry) },
                    maxRecordsPerShard = maxRecordsPerShard,
                )
            ProfileLogBuffer(store = store)
        }

    private fun todayDate(): LocalDate = clock.now().atZone(zoneId).toLocalDate()

    private fun extractDate(entry: StoredLogEntry): LocalDate? {
        parseDateTime(entry.timestamp)?.let { dateTime -> return dateTime.toLocalDate() }
        val datePrefix: String = entry.timestamp.trim().take(DATE_PREFIX_LENGTH)
        if (datePrefix.length == DATE_PREFIX_LENGTH) {
            try {
                return LocalDate.parse(datePrefix)
            } catch (_: DateTimeParseException) {
                // 前缀不是合法日期时回退到记录时刻。
            }
        }
        return if (entry.recordedAtEpochMillis > 0L) {
            Instant.ofEpochMilli(entry.recordedAtEpochMillis).atZone(zoneId).toLocalDate()
        } else {
            null
        }
    }

    private fun findOverlapStartIndex(
        existing: List<StoredLogEntry>,
        incoming: List<StoredLogEntry>,
    ): Int {
        if (existing.isEmpty()) {
            return 0
        }
        val firstIncomingTime: LocalDateTime? = incoming.firstOrNull()?.let { entry -> parseDateTime(entry.timestamp) }
        if (firstIncomingTime == null) {
            return (existing.size - incoming.size * 2).coerceAtLeast(0)
        }
        var index: Int = existing.size - 1
        var seenUnparsed: Int = 0
        while (index >= 0) {
            val candidateTime: LocalDateTime? = parseDateTime(existing[index].timestamp)
            if (candidateTime != null) {
                if (candidateTime < firstIncomingTime) {
                    return index + 1
                }
            } else {
                seenUnparsed += 1
                if (seenUnparsed > incoming.size * 2) {
                    return index + 1
                }
            }
            index -= 1
        }
        return 0
    }

    private fun compareTimestamp(
        left: String,
        right: String,
    ): Int {
        val leftParsed: LocalDateTime? = parseDateTime(left)
        val rightParsed: LocalDateTime? = parseDateTime(right)
        return when {
            leftParsed != null && rightParsed != null -> leftParsed.compareTo(rightParsed)
            else -> 0
        }
    }

    private fun parseDateTime(raw: String): LocalDateTime? {
        val text: String = raw.trim()
        if (text.isEmpty()) {
            return null
        }
        return try {
            LocalDateTime.parse(text, LOG_TIMESTAMP_FORMAT)
        } catch (_: DateTimeParseException) {
            try {
                LocalDateTime.parse(text)
            } catch (_: DateTimeParseException) {
                try {
                    OffsetDateTime.parse(text).toLocalDateTime()
                } catch (_: DateTimeParseException) {
                    null
                }
            }
        }
    }

    private fun contentFingerprint(entry: StoredLogEntry): String =
        buildString {
            append(entry.timestamp)
            append('\u0000')
            append(entry.level.uppercase())
            append('\u0000')
            append(entry.module)
            append('\u0000')
            append(entry.message)
        }

    private class ProfileLogBuffer(
        val store: SegmentedRecordStore<StoredLogEntry>,
    ) {
        val mutex: Mutex = Mutex()
        val state: MutableStateFlow<List<StoredLogEntry>> = MutableStateFlow(emptyList())
        var loaded: Boolean = false
        var lastPrunedDate: LocalDate? = null
    }

    private companion object {
        private const val LOGS_DOMAIN_DIR: String = "logs"
        private const val DATE_PREFIX_LENGTH: Int = 10
        private const val RECENT_LIVE_ID_WINDOW: Int = 200
        private val LOG_TIMESTAMP_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}

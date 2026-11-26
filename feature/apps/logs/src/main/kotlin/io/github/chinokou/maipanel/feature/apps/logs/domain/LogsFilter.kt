package io.github.chinokou.maipanel.feature.apps.logs.domain

import io.github.chinokou.maipanel.core.common.time.TimeRangeBounds
import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.common.time.resolveBounds
import io.github.chinokou.maipanel.core.ui.log.LogLevelDisplay
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults
import io.github.chinokou.maipanel.feature.apps.logs.data.StoredLogEntry
import java.text.Collator
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** 当前激活的日志过滤条件。 */
internal data class LogsFilterCriteria(
    val minLevel: String = LogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
    val hiddenModules: Set<String> = emptySet(),
    val searchQuery: String = "",
    val timeRange: TimeRangeFilter = TimeRangeFilter.All,
)

/** 模块筛选列表中的单条模块汇总信息（[visible] 为 true 表示勾选展示）。 */
internal data class ModuleFilterSummary(
    val rawId: String,
    val displayName: String,
    val entryCount: Int,
    val visible: Boolean,
)

/** 用于仅清屏后定位边界的游标，不受队列滚动裁剪影响。 */
internal data class ScreenClearAnchor(
    val id: String,
    val timestamp: String,
    val level: String,
    val module: String,
    val message: String,
    val recordedAtEpochMillis: Long,
) {
    fun matches(entry: StoredLogEntry): Boolean =
        entry.id == id &&
            entry.timestamp == timestamp &&
            entry.level == level &&
            entry.module == module &&
            entry.message == message &&
            entry.recordedAtEpochMillis == recordedAtEpochMillis

    companion object {
        fun from(entry: StoredLogEntry): ScreenClearAnchor =
            ScreenClearAnchor(
                id = entry.id,
                timestamp = timestampOf(entry),
                level = entry.level,
                module = entry.module,
                message = entry.message,
                recordedAtEpochMillis = entry.recordedAtEpochMillis,
            )

        private fun timestampOf(entry: StoredLogEntry): String = entry.timestamp
    }
}

/** 仅清屏裁剪的结果。 */
internal data class ScreenCutoffResult(
    val visibleEntries: List<StoredLogEntry>,
    val hiddenCount: Int,
)

/** 纯函数日志过滤、统计与渲染项转换引擎。 */
internal object LogsFilterEngine {
    private val spaceDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val spaceFractionDateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS")
    private val severeLevels: Set<String> = setOf("ERROR", "CRITICAL")
    private const val LEVEL_PRIORITY_UNKNOWN: Int = 0
    private const val LEVEL_PRIORITY_DEBUG: Int = 10
    private const val LEVEL_PRIORITY_INFO: Int = 20
    private const val LEVEL_PRIORITY_WARNING: Int = 30
    private const val LEVEL_PRIORITY_ERROR: Int = 40
    private const val LEVEL_PRIORITY_CRITICAL: Int = 50

    fun levelPriority(level: String): Int =
        when (level.trim().uppercase()) {
            "DEBUG" -> LEVEL_PRIORITY_DEBUG
            "INFO" -> LEVEL_PRIORITY_INFO
            "WARNING" -> LEVEL_PRIORITY_WARNING
            "ERROR" -> LEVEL_PRIORITY_ERROR
            "CRITICAL" -> LEVEL_PRIORITY_CRITICAL
            else -> LEVEL_PRIORITY_UNKNOWN
        }

    fun isSevereLevel(level: String): Boolean = level.trim().uppercase() in severeLevels

    fun toLogLevelDisplay(level: String): LogLevelDisplay =
        when (level.trim().uppercase()) {
            "DEBUG" -> LogLevelDisplay.Debug
            "WARNING" -> LogLevelDisplay.Warning
            "ERROR" -> LogLevelDisplay.Error
            "CRITICAL" -> LogLevelDisplay.Critical
            else -> LogLevelDisplay.Info
        }

    /** 若存在清屏锚点且仍位于当前序列中，只展示其后的新增条目。 */
    fun applyScreenCutoff(
        entries: List<StoredLogEntry>,
        anchor: ScreenClearAnchor?,
    ): ScreenCutoffResult {
        if (anchor == null || entries.isEmpty()) {
            return ScreenCutoffResult(visibleEntries = entries, hiddenCount = 0)
        }
        val anchorIndex: Int = entries.indexOfLast { entry -> anchor.matches(entry) }
        if (anchorIndex < 0) {
            return ScreenCutoffResult(visibleEntries = entries, hiddenCount = 0)
        }
        val visibleCountStart: Int = anchorIndex + 1
        return ScreenCutoffResult(
            visibleEntries = entries.subList(visibleCountStart, entries.size),
            hiddenCount = visibleCountStart,
        )
    }

    /** 按级别、模块勾选状态、关键词与时间窗筛选日志；保持时间正序。 */
    fun filterEntries(
        entries: List<StoredLogEntry>,
        criteria: LogsFilterCriteria,
        nowEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<StoredLogEntry> {
        val minPriority: Int =
            when (criteria.minLevel) {
                LogsPreferenceDefaults.LEVEL_ALL -> LEVEL_PRIORITY_UNKNOWN
                else -> levelPriority(criteria.minLevel)
            }
        val bounds: TimeRangeBounds = criteria.timeRange.resolveBounds(nowEpochMillis, zoneId)
        val trimmedQuery: String = criteria.searchQuery.trim().lowercase()
        return entries.filter { entry ->
            matchesCriteria(
                entry = entry,
                minPriority = minPriority,
                criteria = criteria,
                trimmedQuery = trimmedQuery,
                bounds = bounds,
                zoneId = zoneId,
            )
        }
    }

    /** 汇总当前屏幕日志出现的模块及未勾选配置中保留的模块，按中文习惯排序。 */
    fun collectModuleSummaries(
        entries: List<StoredLogEntry>,
        hiddenModules: Set<String>,
    ): List<ModuleFilterSummary> {
        val counts: MutableMap<String, Int> = HashMap()
        val displayNames: MutableMap<String, String> = HashMap()
        entries.forEach { entry ->
            val moduleKey: String = entry.module.trim()
            if (moduleKey.isNotEmpty()) {
                counts[moduleKey] = (counts[moduleKey] ?: 0) + 1
                if (moduleKey !in displayNames) {
                    displayNames[moduleKey] =
                        LogsModuleAliases.resolveDisplayName(
                            module = moduleKey,
                            backendDisplayName = entry.moduleDisplayName,
                        )
                }
            }
        }
        hiddenModules.forEach { moduleKey ->
            val trimmed: String = moduleKey.trim()
            if (trimmed.isNotEmpty() && trimmed !in displayNames) {
                counts[trimmed] = counts[trimmed] ?: 0
                displayNames[trimmed] = LogsModuleAliases.resolveDisplayName(trimmed, backendDisplayName = null)
            }
        }
        val collator: Collator = Collator.getInstance(Locale.CHINA)
        return displayNames.entries
            .map { (moduleKey, displayName) ->
                ModuleFilterSummary(
                    rawId = moduleKey,
                    displayName = displayName,
                    entryCount = counts[moduleKey] ?: 0,
                    visible = moduleKey !in hiddenModules,
                )
            }.sortedWith { left, right ->
                val byName: Int = collator.compare(left.displayName, right.displayName)
                if (byName != 0) byName else left.rawId.compareTo(right.rawId)
            }
    }

    /** 为列表生成键值唯一且稳定的展示项，避免跨会话回放的序号键冲突。 */
    fun toRenderItems(entries: List<StoredLogEntry>): List<LogRenderItem> {
        val seenKeys: MutableMap<String, Int> = HashMap()
        return entries.map { entry ->
            val signature = "${entry.id}|${entry.timestamp}|${entry.recordedAtEpochMillis}|${entry.module}"
            val occurrence: Int = (seenKeys[signature] ?: 0) + 1
            seenKeys[signature] = occurrence
            val displayName: String =
                LogsModuleAliases.resolveDisplayName(
                    module = entry.module,
                    backendDisplayName = entry.moduleDisplayName,
                )
            LogRenderItem(
                key = "$signature#$occurrence",
                timeText = LogsModuleAliases.extractTimeOnly(entry.timestamp),
                fullTimestamp = entry.timestamp,
                level = toLogLevelDisplay(entry.level),
                moduleRaw = entry.module.trim(),
                moduleLabel = displayName,
                message = entry.message,
                moduleHexColor = LogsModuleAliases.resolveColorHex(entry.module, entry.moduleColor),
                moduleBold = LogsModuleAliases.resolveBold(entry.module, entry.moduleBold),
            )
        }
    }

    internal fun parseTimestampEpochMillis(
        timestamp: String,
        recordedAtEpochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val trimmed: String = timestamp.trim()
        if (trimmed.isNotEmpty()) {
            try {
                return LocalDateTime
                    .parse(trimmed, spaceDateTimeFormatter)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
            } catch (_: DateTimeParseException) {
                // 继续尝试其他时间格式。
            }
            try {
                return LocalDateTime
                    .parse(trimmed, spaceFractionDateTimeFormatter)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
            } catch (_: DateTimeParseException) {
                // 继续尝试其他时间格式。
            }
            try {
                return LocalDateTime
                    .parse(trimmed)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
            } catch (_: DateTimeParseException) {
                // 继续尝试偏移日期时间格式。
            }
            try {
                return OffsetDateTime.parse(trimmed).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                // 无法解析时回退至本地记录时间。
            }
        }
        return recordedAtEpochMillis.takeIf { value -> value > 0L }
    }

    private fun matchesCriteria(
        entry: StoredLogEntry,
        minPriority: Int,
        criteria: LogsFilterCriteria,
        trimmedQuery: String,
        bounds: TimeRangeBounds,
        zoneId: ZoneId,
    ): Boolean {
        if (levelPriority(entry.level) < minPriority) {
            return false
        }
        val moduleKey: String = entry.module.trim()
        if (moduleKey in criteria.hiddenModules) {
            return false
        }
        if (!bounds.isUnbounded) {
            val epochMillis: Long =
                parseTimestampEpochMillis(entry.timestamp, entry.recordedAtEpochMillis, zoneId)
                    ?: return false
            if (!bounds.contains(epochMillis)) {
                return false
            }
        }
        if (trimmedQuery.isNotEmpty()) {
            val messageMatches: Boolean = trimmedQuery in entry.message.lowercase()
            val rawModuleMatches: Boolean = trimmedQuery in entry.module.lowercase()
            val aliasMatches: Boolean =
                trimmedQuery in LogsModuleAliases.resolveDisplayName(entry.module, entry.moduleDisplayName).lowercase()
            if (!messageMatches && !rawModuleMatches && !aliasMatches) {
                return false
            }
        }
        return true
    }
}

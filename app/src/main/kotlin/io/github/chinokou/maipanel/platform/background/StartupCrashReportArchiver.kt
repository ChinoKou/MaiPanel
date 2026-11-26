package io.github.chinokou.maipanel.platform.background

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.R
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogRecord
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.storage.StorageRecordFilter
import io.github.chinokou.maipanel.core.data.storage.StorageStateFilters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** 崩溃游标，记录最近已归档至通知收件箱的崩溃记录，避免用户删除通知后重复弹出。 */
internal data class CrashArchiveCursor(
    val lastTimestampMillis: Long = 0L,
    val lastCrashId: String = "",
)

/**
 * 从按时间倒序排列的崩溃记录中筛出尚未归档的新崩溃，按时间正序返回（最多 [maxBatch] 条）。
 */
internal fun selectPendingCrashes(
    recentCrashesDesc: List<PanelLogEntry>,
    cursor: CrashArchiveCursor,
    maxBatch: Int = MAX_ARCHIVE_BATCH,
): List<PanelLogEntry> {
    if (recentCrashesDesc.isEmpty()) return emptyList()
    return recentCrashesDesc
        .asSequence()
        .filter { entry -> entry.isCrash }
        .filter { entry ->
            entry.timestampEpochMillis > cursor.lastTimestampMillis ||
                (
                    entry.timestampEpochMillis == cursor.lastTimestampMillis &&
                        entry.id.isNotBlank() &&
                        entry.id != cursor.lastCrashId
                )
        }.take(maxBatch.coerceAtLeast(1))
        .toList()
        .asReversed()
}

/** 将一条本地崩溃日志记录转为统一通知中心的崩溃报告事件。 */
internal fun buildCrashReportAlert(
    entry: PanelLogEntry,
    title: String,
    fallbackBody: String,
): RealtimeAlert {
    val summary: String = entry.message.trim().ifEmpty { fallbackBody }
    val detailText: String =
        buildString {
            if (entry.appVersion.isNotBlank()) {
                append("Version: ").appendLine(entry.appVersion)
            }
            if (entry.message.isNotBlank()) {
                appendLine(entry.message)
            }
            if (entry.stackTrace.isNotBlank()) {
                if (isNotEmpty()) appendLine()
                append(entry.stackTrace)
            }
        }.trim()
    return RealtimeAlert(
        id = "crash-report-${entry.id}",
        channelId = CoreAlertChannels.SYSTEM_CRASH,
        title = title,
        body = summary,
        timestampEpochMillis = entry.timestampEpochMillis,
        sourceModuleId = "system",
        importance = AlertImportance.High,
        systemRoute = SystemNotificationRoutes.PANEL_LOGS,
        details = detailText,
    )
}

/**
 * 冷启动崩溃归档器（docs/ARCHITECTURE.md §12）。
 *
 * 应用进程崩溃时由 `UncaughtExceptionHandler` 同步写入 `panel_logs_entries`；
 * 下次冷启动时经此类检查尚未归档的崩溃记录，并通过 [UnifiedAlertRouter] 写入通知收件箱与前台提示。
 */
@Singleton
internal class StartupCrashReportArchiver
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val panelLogStore: PanelLogStore,
        private val alertRouter: UnifiedAlertRouter,
        private val dispatchers: AppDispatchers,
        private val logger: Logger,
    ) {
        private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)

        private val prefs: SharedPreferences by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        fun archivePendingCrashes() {
            scope.launch {
                try {
                    val recentDesc: List<PanelLogRecord> =
                        panelLogStore.queryStored(
                            filter = StorageRecordFilter(stateFilter = StorageStateFilters.CRASH_ONLY),
                            limit = MAX_ARCHIVE_BATCH,
                            offset = 0,
                        )
                    if (recentDesc.isEmpty()) return@launch
                    val cursor =
                        CrashArchiveCursor(
                            lastTimestampMillis = prefs.getLong(KEY_LAST_TIMESTAMP, 0L),
                            lastCrashId = prefs.getString(KEY_LAST_ID, "").orEmpty(),
                        )
                    val pending: List<PanelLogEntry> =
                        selectPendingCrashes(
                            recentCrashesDesc = recentDesc.map { record -> record.entry },
                            cursor = cursor,
                        )
                    if (pending.isEmpty()) return@launch
                    val title: String = context.getString(R.string.crash_report_alert_title)
                    val fallbackBody: String = context.getString(R.string.crash_report_alert_fallback_body)
                    pending.forEach { entry ->
                        alertRouter.notify(
                            buildCrashReportAlert(
                                entry = entry,
                                title = title,
                                fallbackBody = fallbackBody,
                            ),
                        )
                    }
                    val latest: PanelLogEntry = pending.last()
                    prefs.edit {
                        putLong(KEY_LAST_TIMESTAMP, latest.timestampEpochMillis)
                        putString(KEY_LAST_ID, latest.id)
                    }
                } catch (error: java.io.IOException) {
                    logger.warn("启动阶段读取崩溃记录失败", error)
                }
            }
        }

        private companion object {
            const val PREFS_NAME: String = "maipanel_crash_report_cursor"
            const val KEY_LAST_TIMESTAMP: String = "last_archived_crash_timestamp"
            const val KEY_LAST_ID: String = "last_archived_crash_id"
        }
    }

private const val MAX_ARCHIVE_BATCH: Int = 3

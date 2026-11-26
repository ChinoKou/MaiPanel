package io.github.chinokou.maipanel.platform.background

import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.common.platform.SystemNotificationRoutes
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogEntry
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 启动阶段崩溃记录归档筛选与通知构造测试（docs/ARCHITECTURE.md §12）。 */
class StartupCrashReportArchiverTest {
    private fun crashEntry(
        id: String,
        timestampMillis: Long,
        message: String = "NullPointerException (thread-1)",
        isCrash: Boolean = true,
    ): PanelLogEntry =
        PanelLogEntry(
            id = id,
            level = if (isCrash) "CRITICAL" else "ERROR",
            timestampEpochMillis = timestampMillis,
            message = message,
            appVersion = "1.0.0",
            stackTrace = "at com.example.Demo.boom(Demo.kt:42)",
            isCrash = isCrash,
        )

    @Test
    fun selectsOnlyNewCrashesOrderedChronologically() {
        val recentDesc =
            listOf(
                crashEntry("c-3", 3_000L),
                crashEntry("log-2", 2_500L, isCrash = false),
                crashEntry("c-2", 2_000L),
                crashEntry("c-1", 1_000L),
            )

        val selected =
            selectPendingCrashes(
                recentCrashesDesc = recentDesc,
                cursor = CrashArchiveCursor(lastTimestampMillis = 1_000L, lastCrashId = "c-1"),
            )

        assertEquals(listOf("c-2", "c-3"), selected.map { it.id })
    }

    @Test
    fun includesDifferentCrashWithIdenticalTimestampButSkipsAlreadyArchivedId() {
        val recentDesc =
            listOf(
                crashEntry("c-2b", 2_000L),
                crashEntry("c-2a", 2_000L),
            )

        val selected =
            selectPendingCrashes(
                recentCrashesDesc = recentDesc,
                cursor = CrashArchiveCursor(lastTimestampMillis = 2_000L, lastCrashId = "c-2a"),
            )

        assertEquals(listOf("c-2b"), selected.map { it.id })
    }

    @Test
    fun buildsCrashAlertTargetingPanelLogsWithDetails() {
        val entry = crashEntry("c-9", 9_000L, message = "IllegalStateException (thread-2)")

        val alert =
            buildCrashReportAlert(
                entry = entry,
                title = "检测到上次运行发生崩溃",
                fallbackBody = "fallback",
            )

        assertEquals("crash-report-c-9", alert.id)
        assertEquals(CoreAlertChannels.SYSTEM_CRASH, alert.channelId)
        assertEquals(AlertImportance.High, alert.importance)
        assertEquals(SystemNotificationRoutes.PANEL_LOGS, alert.systemRoute)
        assertEquals("IllegalStateException (thread-2)", alert.body)
        assertTrue(alert.details.contains("Version: 1.0.0"))
        assertTrue(alert.details.contains("Demo.kt:42"))
    }
}

package io.github.chinokou.maipanel.feature.panel.settings.ui.logs

import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsConfig
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogsLayoutLimits
import io.github.chinokou.maipanel.core.ui.log.LogLevelDisplay
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.core.ui.log.LogTextWrapMode
import io.github.chinokou.maipanel.core.ui.log.LogViewerTypographyConfig

/** 将 [PanelLogsConfig.minLevel] 解析为界面展示用的日志等级阈值。 */
internal fun PanelLogsConfig.resolvedMinLevel(): PanelLogsLevel =
    PanelLogsLevel.entries.firstOrNull { candidate -> candidate.name == minLevel }
        ?: PanelLogsLevel.Debug

/** 将 [PanelLogsConfig] 解析为示波屏排版配置。 */
internal fun PanelLogsConfig.resolvedTypography(): LogViewerTypographyConfig =
    LogViewerTypographyConfig(
        fontSizeSp = PanelLogsLayoutLimits.clampFontSizeSp(fontSizeSp),
        lineSpacingDp = PanelLogsLayoutLimits.clampLineSpacingDp(lineSpacingDp),
        wrapMode =
            LogTextWrapMode.entries.firstOrNull { candidate -> candidate.name == wrapMode }
                ?: LogTextWrapMode.Wrap,
    )

/** 面板日志筛选用的最低日志等级阈值。 */
internal enum class PanelLogsLevel(
    val rank: Int,
    val display: LogLevelDisplay,
) {
    Debug(rank = 10, display = LogLevelDisplay.Debug),
    Info(rank = 20, display = LogLevelDisplay.Info),
    Warning(rank = 30, display = LogLevelDisplay.Warning),
    Error(rank = 40, display = LogLevelDisplay.Error),
    Critical(rank = 50, display = LogLevelDisplay.Critical),
    ;

    companion object {
        fun parse(rawLevel: String): PanelLogsLevel =
            when (rawLevel.trim().uppercase()) {
                "DEBUG", "DBG" -> Debug
                "WARN", "WARNING", "WRN" -> Warning
                "ERROR", "ERR" -> Error
                "CRITICAL", "CRT", "FATAL" -> Critical
                else -> Info
            }
    }
}

/** 供详情弹窗与大屏检视栏展示的完整面板日志条目模型。 */
internal data class PanelLogsDetailUiModel(
    val key: String,
    val id: String,
    val level: LogLevelDisplay,
    val fullTimestamp: String,
    val message: String,
    val appVersion: String,
    val stackTrace: String,
)

/** 顶部前置插页加载完毕后发给列表的滚动锚点补偿事件。 */
internal data class OlderEntriesPrependedNotice(
    val sequence: Long,
    val addedVisibleCount: Int,
)

/** 面板日志示波屏界面状态。 */
internal data class PanelLogsUiState(
    val loading: Boolean = true,
    val loadingOlder: Boolean = false,
    val hasMoreOlder: Boolean = false,
    val totalStoredCount: Int = 0,
    val loadedCount: Int = 0,
    val renderItems: List<LogRenderItem> = emptyList(),
    val minLevel: PanelLogsLevel = PanelLogsLevel.Debug,
    val searchQuery: String = "",
    val timeRange: TimeRangeFilter = TimeRangeFilter.All,
    val typography: LogViewerTypographyConfig = LogViewerTypographyConfig(),
    val autoScroll: Boolean = true,
    val scrollToBottomSignal: Int = 0,
    val pendingNewCount: Int = 0,
    val olderPrependedNotice: OlderEntriesPrependedNotice? = null,
    val selectedDetail: PanelLogsDetailUiModel? = null,
) {
    val visibleCount: Int
        get() = renderItems.size

    val hasLevelFilter: Boolean
        get() = minLevel != PanelLogsLevel.Debug

    val hasSheetFilter: Boolean
        get() = minLevel != PanelLogsLevel.Debug || timeRange != TimeRangeFilter.All

    val hasActiveFilters: Boolean
        get() = minLevel != PanelLogsLevel.Debug || searchQuery.isNotBlank() || timeRange != TimeRangeFilter.All
}

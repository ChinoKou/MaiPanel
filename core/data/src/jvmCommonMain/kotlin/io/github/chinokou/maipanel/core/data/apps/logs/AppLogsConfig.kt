package io.github.chinokou.maipanel.core.data.apps.logs

import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy
import io.github.chinokou.maipanel.core.data.storage.StoragePolicyDefaults
import kotlinx.serialization.Serializable

/** 实时日志正文排版与折行策略。 */
@Serializable
public enum class AppLogWrapMode {
    /** 自动折行完整显示正文。 */
    Wrap,

    /** 每条正文最多保留 3 行，点按详情查看完整内容。 */
    CompactPreview,

    /** 单行与原始换行不折行，支持横向平滑滚动查看宽内容。 */
    SingleLineScroll,
}

/** 实时日志筛选、渲染与存储配额的默认值及合法取值范围。 */
public object AppLogsPreferenceDefaults {
    public const val LEVEL_ALL: String = "ALL"
    public const val DEFAULT_MIN_LEVEL: String = "INFO"
    public const val DEFAULT_FONT_SIZE_SP: Int = 13
    public const val MIN_FONT_SIZE_SP: Int = 10
    public const val MAX_FONT_SIZE_SP: Int = 20
    public const val DEFAULT_LINE_SPACING_DP: Int = 4
    public const val MIN_LINE_SPACING_DP: Int = 0
    public const val MAX_LINE_SPACING_DP: Int = 12
    public const val DEFAULT_REPLAY_COUNT: Int = 200
    public const val MIN_REPLAY_COUNT: Int = 50
    public const val MAX_REPLAY_COUNT: Int = 500
    public const val DEFAULT_RETENTION_DAYS: Int = StoragePolicyDefaults.DEFAULT_RETENTION_DAYS
    public const val DEFAULT_RETENTION_MAX_COUNT: Int = StoragePolicyDefaults.DEFAULT_RETENTION_MAX_COUNT

    public val allowedLevels: List<String> = listOf(LEVEL_ALL, "DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL")
    public val replayChoices: List<Int> = listOf(50, 100, 200, 500)
    public val allowedRetentionDays: List<Int> = StoragePolicyDefaults.allowedRetentionDays
    public val allowedRetentionMaxCounts: List<Int> = listOf(1_000, 3_000, 5_000, 10_000, 20_000)

    public val defaultStoragePolicy: DomainStoragePolicy =
        DomainStoragePolicy(
            enabled = true,
            retentionDays = DEFAULT_RETENTION_DAYS,
            maxCount = DEFAULT_RETENTION_MAX_COUNT,
        )

    public fun normalizeLevel(raw: String): String? = raw.trim().uppercase().takeIf { candidate -> candidate in allowedLevels }
}

/**
 * 持久化在 `app_logs_config` 强类型列中的实时日志应用配置（docs/ARCHITECTURE.md §8）。
 *
 * [timeRange] 仅持久化 `All`、`Relative` 与 `CalendarPeriod` 三类动态范围；`Custom` 固定区间
 * 仅在当前页面会话内存生效，归一遇到 `Custom` 时回到 `All`。
 */
public data class AppLogsConfig(
    public val minLevel: String = AppLogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
    public val hiddenModules: Set<String> = emptySet(),
    public val timeRange: TimeRangeFilter = TimeRangeFilter.All,
    public val fontSizeSp: Int = AppLogsPreferenceDefaults.DEFAULT_FONT_SIZE_SP,
    public val lineSpacingDp: Int = AppLogsPreferenceDefaults.DEFAULT_LINE_SPACING_DP,
    public val wrapMode: AppLogWrapMode = AppLogWrapMode.Wrap,
    public val backgroundGapHintDismissed: Boolean = false,
    public val replayCount: Int = AppLogsPreferenceDefaults.DEFAULT_REPLAY_COUNT,
) {
    /** 归一参数取值，确保非法字号、级别、时间窗或回放条数不会破坏界面展示。 */
    public fun normalized(): AppLogsConfig =
        copy(
            minLevel = AppLogsPreferenceDefaults.normalizeLevel(minLevel) ?: AppLogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
            hiddenModules = hiddenModules.map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            timeRange =
                when (val range: TimeRangeFilter = timeRange) {
                    TimeRangeFilter.All -> range
                    is TimeRangeFilter.Relative -> range.copy(amount = range.amount.coerceAtLeast(1))
                    is TimeRangeFilter.CalendarPeriod -> range
                    is TimeRangeFilter.Custom -> TimeRangeFilter.All
                },
            fontSizeSp =
                fontSizeSp.coerceIn(
                    AppLogsPreferenceDefaults.MIN_FONT_SIZE_SP,
                    AppLogsPreferenceDefaults.MAX_FONT_SIZE_SP,
                ),
            lineSpacingDp =
                lineSpacingDp.coerceIn(
                    AppLogsPreferenceDefaults.MIN_LINE_SPACING_DP,
                    AppLogsPreferenceDefaults.MAX_LINE_SPACING_DP,
                ),
            replayCount =
                if (replayCount in AppLogsPreferenceDefaults.replayChoices) {
                    replayCount
                } else {
                    AppLogsPreferenceDefaults.DEFAULT_REPLAY_COUNT
                },
        )
}

package io.github.chinokou.maipanel.core.data.panel.logs

import kotlinx.serialization.Serializable

/** 带数据库自增序号的面板本体日志记录。 */
public data class PanelLogRecord(
    public val seq: Long,
    public val entry: PanelLogEntry,
)

/** 面板本体日志按序号游标往前分页的读取结果（条目按写入顺序升序排列）。 */
public data class PanelLogPage(
    public val records: List<PanelLogRecord>,
    public val totalCount: Int,
    public val hasMoreOlder: Boolean,
)

/** 存储在 `panel_logs_entries` 表中的结构化面板本体日志条目。 */
@Serializable
public data class PanelLogEntry(
    public val id: String,
    public val level: String,
    public val timestampEpochMillis: Long,
    public val message: String,
    public val appVersion: String = "",
    public val stackTrace: String = "",
    public val isCrash: Boolean = false,
)

/** 面板日志查看器的排版边界限制。 */
public object PanelLogsLayoutLimits {
    public const val MIN_FONT_SIZE_SP: Int = 9
    public const val MAX_FONT_SIZE_SP: Int = 18
    public const val MIN_LINE_SPACING_DP: Int = 0
    public const val MAX_LINE_SPACING_DP: Int = 14

    public fun clampFontSizeSp(sp: Int): Int = sp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)

    public fun clampLineSpacingDp(dp: Int): Int = dp.coerceIn(MIN_LINE_SPACING_DP, MAX_LINE_SPACING_DP)
}

/**
 * 持久化在 `panel_logs_config` 表中的面板日志查看器强类型配置（docs/ARCHITECTURE.md §8）。
 */
@Serializable
public data class PanelLogsConfig(
    public val minLevel: String = DEFAULT_MIN_LEVEL,
    public val wrapMode: String = DEFAULT_WRAP_MODE,
    public val fontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    public val lineSpacingDp: Int = DEFAULT_LINE_SPACING_DP,
) {
    /** 将字号与行距收窄至合法展示范围。 */
    public fun normalized(): PanelLogsConfig =
        copy(
            fontSizeSp = PanelLogsLayoutLimits.clampFontSizeSp(fontSizeSp),
            lineSpacingDp = PanelLogsLayoutLimits.clampLineSpacingDp(lineSpacingDp),
        )

    public companion object {
        public const val DEFAULT_MIN_LEVEL: String = "Debug"
        public const val DEFAULT_WRAP_MODE: String = "Wrap"
        public const val DEFAULT_FONT_SIZE_SP: Int = 12
        public const val DEFAULT_LINE_SPACING_DP: Int = 6
    }
}

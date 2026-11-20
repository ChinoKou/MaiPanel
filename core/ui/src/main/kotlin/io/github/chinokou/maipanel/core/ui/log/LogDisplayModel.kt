package io.github.chinokou.maipanel.core.ui.log

/** 日志展示的等级分类，独立于后端传输类型。 */
public enum class LogLevelDisplay(
    /** 列表中展示的紧凑徽章缩写。 */
    public val compactBadge: String,
    /** 完整等级名称。 */
    public val label: String,
) {
    /** 调试。 */
    Debug(compactBadge = "DBG", label = "DEBUG"),

    /** 信息。 */
    Info(compactBadge = "INF", label = "INFO"),

    /** 警告。 */
    Warning(compactBadge = "WRN", label = "WARNING"),

    /** 错误。 */
    Error(compactBadge = "ERR", label = "ERROR"),

    /** 严重错误。 */
    Critical(compactBadge = "CRT", label = "CRITICAL"),
}

/**
 * 供 [MaiLogViewer] 渲染的单条日志展示项（docs/ARCHITECTURE.md §11.5）。
 */
public data class LogRenderItem(
    public val key: String,
    public val timeText: String,
    public val fullTimestamp: String,
    public val level: LogLevelDisplay,
    public val moduleRaw: String,
    public val moduleLabel: String,
    public val message: String,
    public val moduleHexColor: String? = null,
    public val moduleBold: Boolean = false,
)

/**
 * 日志视图的正文排版与折行方式（docs/ARCHITECTURE.md §11.5）。
 */
public enum class LogTextWrapMode {
    /** 按屏幕宽度自动折行显示全文。 */
    Wrap,

    /** 每条正文最多折行 3 行并省略截断，点按查看全文。 */
    CompactPreview,

    /** 不按屏幕宽度自动折行并保留日志原始换行，超宽内容支持横向滑动查看。 */
    SingleLineScroll,
}

/**
 * 日志视图的排版设定。
 *
 * @param fontSizeSp 正文字号（sp）。
 * @param lineSpacingDp 条目之间的垂直间距（dp）。
 * @param wrapMode 正文折行与展示方式。
 */
public data class LogViewerTypographyConfig(
    public val fontSizeSp: Int = 12,
    public val lineSpacingDp: Int = 6,
    public val wrapMode: LogTextWrapMode = LogTextWrapMode.Wrap,
)

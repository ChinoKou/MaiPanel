package io.github.chinokou.maipanel.feature.settings.ui.diagnostics

/**
 * 性能基准页面的界面测试标记（docs/ARCHITECTURE.md §11.10）。
 *
 * 语义测试与截图测试按这些标记定位关键控件；标记不进入产品文案。
 */
internal object BenchmarkTestTags {
    /** 测试类型的选择栏。 */
    const val SCOPES: String = "benchmark-scopes"

    /** 当前构建与可用能力。 */
    const val BUILD: String = "benchmark-build"

    /** 运行器给出的说明，例如无法开始的原因。 */
    const val NOTICE: String = "benchmark-notice"

    /** 一次性结果，例如报告已复制。 */
    const val MESSAGE: String = "benchmark-message"

    /** 开始测试。 */
    const val START: String = "benchmark-start"

    /** 停止测试。 */
    const val STOP: String = "benchmark-stop"

    /** 当前运行阶段。 */
    const val PROGRESS: String = "benchmark-progress"

    /** 正式测量轮数的选择。 */
    const val ROUNDS: String = "benchmark-rounds"

    /** 固定内容主题的选择。 */
    const val THEME: String = "benchmark-theme"

    /** 固定内容明暗的选择。 */
    const val BRIGHTNESS: String = "benchmark-brightness"

    /** 查看全部历史结果的入口。 */
    const val ALL_HISTORY: String = "benchmark-all-history"

    /** 刷新历史列表。 */
    const val REFRESH: String = "benchmark-refresh"

    /** 报告状态。 */
    const val REPORT_STATUS: String = "benchmark-report-status"

    /** 复制可读报告。 */
    const val COPY_READABLE: String = "benchmark-copy-readable"

    /** 复制 JSON 报告。 */
    const val COPY_JSON: String = "benchmark-copy-json"

    /** 导出报告文件。 */
    const val SHARE: String = "benchmark-share"

    /** 选择比较记录的入口。 */
    const val CHOOSE_COMPARISON: String = "benchmark-choose-comparison"

    /** 比较结果。 */
    const val COMPARISON: String = "benchmark-comparison"

    /** 场景开关。 */
    fun scenario(id: String): String = "benchmark-scenario-$id"

    /** 历史报告的一行。 */
    fun historyRow(id: String): String = "benchmark-history-$id"

    /** 场景的阶段与每轮明细。 */
    fun details(id: String): String = "benchmark-details-$id"
}

package io.github.chinokou.maipanel.core.data.preferences

import java.time.Duration

/** 界面主题模式（docs/ARCHITECTURE.md §8）。 */
public enum class ThemeMode {
    /** 跟随系统。 */
    System,

    /** 浅色。 */
    Light,

    /** 深色。 */
    Dark,
}

/** 主题风格（docs/ARCHITECTURE.md §8、§11.4）。 */
public enum class ThemeStyle {
    /** 原版：Material3 观感。 */
    Original,

    /** 千禧：机壳、面板、下沉屏幕与键帽。 */
    Millennium,
}

/**
 * 应用锁超时的允许取值（docs/ARCHITECTURE.md §8）。
 *
 * 取值集合是文件格式的一部分：读到集合以外的秒数时该字段取默认值并记日志，写入集合以外的值属于
 * 编程错误。
 */
public object AppLockTimeouts {
    /** 立即锁定。 */
    public val immediate: Duration = Duration.ZERO

    /** 30 秒。 */
    public val thirtySeconds: Duration = Duration.ofSeconds(30)

    /** 1 分钟，默认值。 */
    public val oneMinute: Duration = Duration.ofMinutes(1)

    /** 5 分钟。 */
    public val fiveMinutes: Duration = Duration.ofMinutes(5)

    /** 15 分钟。 */
    public val fifteenMinutes: Duration = Duration.ofMinutes(15)

    /** 全部允许取值，顺序即设置页的排列顺序。 */
    public val allowed: List<Duration> =
        listOf(immediate, thirtySeconds, oneMinute, fiveMinutes, fifteenMinutes)

    /** 默认取值。 */
    public val default: Duration = oneMinute
}

/** 实时日志正文的排版与折行方式（docs/ARCHITECTURE.md §8、§11.5）。 */
public enum class LogWrapMode {
    /** 按屏幕宽度自动折行显示全文。 */
    Wrap,

    /** 每条正文最多折行 3 行并以省略号截断，点按查看全文。 */
    CompactPreview,

    /** 不自动折行，支持横向滑动查看原始单行排版。 */
    SingleLineScroll,
}

/** 实时连接与日志模块的默认设置与合法取值约束（docs/ARCHITECTURE.md §8）。 */
public object LogsPreferenceDefaults {
    /** 后端实时日志订阅回放最小有效条数（Core 把 0 视作默认 100，此处从 1 开始）。 */
    public const val MIN_REPLAY_COUNT: Int = 1

    /** 后端 `unified.py` 对 `logs` `replay` 的服务端硬上限。 */
    public const val MAX_REPLAY_COUNT: Int = 500

    /** 默认订阅回放条数。 */
    public const val DEFAULT_REPLAY_COUNT: Int = 200

    /** 供界面快速选择的回放条数档位。 */
    public val replayChoices: List<Int> = listOf(50, 100, 200, 500)

    /** 默认本地历史保留天数。 */
    public const val DEFAULT_RETENTION_DAYS: Int = 7

    /** 允许的本地历史保留天数。 */
    public val allowedRetentionDays: List<Int> = listOf(1, 3, 7, 14, 30)

    /** 默认单实例最大保留日志条数。 */
    public const val DEFAULT_RETENTION_MAX_COUNT: Int = 5_000

    /** 允许的单实例最大保留日志条数。 */
    public val allowedRetentionMaxCounts: List<Int> = listOf(1_000, 3_000, 5_000, 10_000, 20_000)

    /** 最小字号（sp）。 */
    public const val MIN_FONT_SIZE_SP: Int = 10

    /** 最大字号（sp）。 */
    public const val MAX_FONT_SIZE_SP: Int = 18

    /** 默认字号（sp）。 */
    public const val DEFAULT_FONT_SIZE_SP: Int = 12

    /** 最小行间距（dp）。 */
    public const val MIN_LINE_SPACING_DP: Int = 0

    /** 最大行间距（dp）。 */
    public const val MAX_LINE_SPACING_DP: Int = 16

    /** 默认行间距（dp）。 */
    public const val DEFAULT_LINE_SPACING_DP: Int = 6

    /** 默认正文排版与折行方式。 */
    public val DEFAULT_WRAP_MODE: LogWrapMode = LogWrapMode.Wrap

    /** 不过滤等级的保存值。 */
    public const val LEVEL_ALL: String = "ALL"

    /** 默认最低展示等级。 */
    public const val DEFAULT_MIN_LEVEL: String = "INFO"

    /** 允许持久化的最低等级选项（顺序即默认层级顺序）。 */
    public val allowedLevels: List<String> = listOf(LEVEL_ALL, "DEBUG", "INFO", "WARNING", "ERROR", "CRITICAL")

    /** 把持久化字符串归一为合法等级取值，空串视为 [LEVEL_ALL]，非法取值返回 null。 */
    public fun normalizeLevel(raw: String): String? {
        if (raw.isBlank()) {
            return LEVEL_ALL
        }
        val upper: String = raw.trim().uppercase()
        return upper.takeIf { candidate -> candidate in allowedLevels }
    }
}

/**
 * 应用设置（docs/ARCHITECTURE.md §8）。
 *
 * 主题风格默认千禧，明暗跟随系统；动态色彩只在原版生效。首页布局的四个字段保存模块与卡片的顺序和
 * 隐藏状态：列表为空表示按默认排序；集合中的标识是已隐藏的条目。读到未登记的标识时只在显示时忽略，
 * 写入时清除。[navModuleIds] 是底栏挂载的模块标识，[navModulesCustomized] 为 false 时忽略这份清单、
 * 挂载默认固定到导航栏的模块；自定义后按清单顺序取，最多四项。读到未登记、不可挂载、重复或超过上限的
 * 标识时同样忽略，写入时清除。[appLockTimeout] 使用 [Duration] 与 `Clock` 的时长表示一致。
 */
public data class AppPreferences(
    public val themeMode: ThemeMode = ThemeMode.System,
    public val themeStyle: ThemeStyle = ThemeStyle.Millennium,
    public val dynamicColor: Boolean = true,
    public val appLockEnabled: Boolean = false,
    public val appLockTimeout: Duration = AppLockTimeouts.default,
    public val homeModuleIds: List<String> = emptyList(),
    public val hiddenModuleIds: Set<String> = emptySet(),
    public val homeCardIds: List<String> = emptyList(),
    public val hiddenCardIds: Set<String> = emptySet(),
    public val navModuleIds: List<String> = emptyList(),
    public val navModulesCustomized: Boolean = false,
    public val realtimeBackgroundKeepAlive: Boolean = false,
    public val logsKeepReceivingOutsidePage: Boolean = true,
    public val logsErrorNotificationEnabled: Boolean = false,
    public val logsRetentionDays: Int = LogsPreferenceDefaults.DEFAULT_RETENTION_DAYS,
    public val logsRetentionMaxCount: Int = LogsPreferenceDefaults.DEFAULT_RETENTION_MAX_COUNT,
    public val logsReplayCount: Int = LogsPreferenceDefaults.DEFAULT_REPLAY_COUNT,
    public val logsBackgroundGapHintDismissed: Boolean = false,
    public val logsMinLevel: String = LogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
    public val logsHiddenModules: Set<String> = emptySet(),
    public val logsFontSizeSp: Int = LogsPreferenceDefaults.DEFAULT_FONT_SIZE_SP,
    public val logsLineSpacingDp: Int = LogsPreferenceDefaults.DEFAULT_LINE_SPACING_DP,
    public val logsWrapMode: LogWrapMode = LogsPreferenceDefaults.DEFAULT_WRAP_MODE,
)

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

/**
 * 应用设置（docs/ARCHITECTURE.md §8）。
 *
 * [pinnedAreaIds] 是功能目录的 `AreaDescriptor.id`；指向已不存在的区域时由概览页忽略，文件内容不改写。
 * [appLockTimeout] 使用 [Duration] 与 `Clock` 的时长表示一致。
 */
public data class AppPreferences(
    public val themeMode: ThemeMode = ThemeMode.System,
    public val dynamicColor: Boolean = true,
    public val appLockEnabled: Boolean = false,
    public val appLockTimeout: Duration = AppLockTimeouts.default,
    public val pinnedAreaIds: List<String> = emptyList(),
)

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

/**
 * 底栏挂载的默认模块标识：麦麦聊天与麦麦日志（docs/ARCHITECTURE.md §10.2）。
 *
 * 顺序即底栏顺序，首页固定在最前且不在列表中。标识与模块注册表的稳定标识一致，读取时由
 * `feature:home` 的布局仓库按注册表校验。
 */
public val DefaultNavModuleIds: List<String> = listOf("chat", "journal")

/**
 * 应用设置（docs/ARCHITECTURE.md §8）。
 *
 * 主题风格默认千禧，明暗跟随系统；动态色彩只在原版生效。首页布局的四个字段保存模块与卡片的顺序和
 * 隐藏状态：列表为空表示按默认排序；集合中的标识是已隐藏的条目。读到未登记的标识时只在显示时忽略，
 * 写入时清除。[navModuleIds] 是底栏挂载的模块标识，最多四项；读到未登记、不可挂载、重复或超过上限的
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
    public val navModuleIds: List<String> = DefaultNavModuleIds,
)

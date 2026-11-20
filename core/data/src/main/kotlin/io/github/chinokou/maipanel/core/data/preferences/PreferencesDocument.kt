package io.github.chinokou.maipanel.core.data.preferences

import kotlinx.serialization.Serializable
import java.time.Duration

/**
 * 应用设置文件的内容（docs/ARCHITECTURE.md §8）。
 *
 * 文件内容是带版本字段的 kotlinx.serialization JSON，版本低于 1 或高于当前版本按数据损坏处理并重置为
 * 默认设置；迁移链把旧版本逐级升级到当前版本：版本 1 升级到版本 2 时丢弃概览的固定入口字段，版本 2
 * 升级到版本 3 只改变版本号，底栏挂载字段在模型里取默认值（跟随注册表挂载全部可挂载模块）。主题模式与
 * 主题风格以字符串保存，读取时归一为枚举。超时以秒
 * 保存：读取时只有文件无法解析才整份重置，单个字段的非法取值只让该字段取默认值，其余字段照常读取。
 *
 * 开发期间新增的字段直接进入当前版本模型并取默认值，不新增迁移级（§8 第 9 条）。
 */
@Serializable
internal data class PreferencesDocument(
    val version: Int = PREFERENCES_DOCUMENT_VERSION,
    val themeMode: String = EmptyFileDefaults.themeMode.name.lowercase(),
    val themeStyle: String = EmptyFileDefaults.themeStyle.name.lowercase(),
    val dynamicColor: Boolean = EmptyFileDefaults.dynamicColor,
    val appLockEnabled: Boolean = EmptyFileDefaults.appLockEnabled,
    val appLockTimeoutSeconds: Long = EmptyFileDefaults.appLockTimeout.seconds,
    val homeModuleIds: List<String> = EmptyFileDefaults.homeModuleIds,
    val hiddenModuleIds: Set<String> = EmptyFileDefaults.hiddenModuleIds,
    val homeCardIds: List<String> = EmptyFileDefaults.homeCardIds,
    val hiddenCardIds: Set<String> = EmptyFileDefaults.hiddenCardIds,
    val navModuleIds: List<String> = EmptyFileDefaults.navModuleIds,
    val navModulesCustomized: Boolean = EmptyFileDefaults.navModulesCustomized,
    val realtimeBackgroundKeepAlive: Boolean = EmptyFileDefaults.realtimeBackgroundKeepAlive,
    val logsKeepReceivingOutsidePage: Boolean = EmptyFileDefaults.logsKeepReceivingOutsidePage,
    val logsErrorNotificationEnabled: Boolean = EmptyFileDefaults.logsErrorNotificationEnabled,
    val logsRetentionDays: Int = EmptyFileDefaults.logsRetentionDays,
    val logsRetentionMaxCount: Int = EmptyFileDefaults.logsRetentionMaxCount,
    val logsReplayCount: Int = EmptyFileDefaults.logsReplayCount,
    val logsBackgroundGapHintDismissed: Boolean = EmptyFileDefaults.logsBackgroundGapHintDismissed,
    val logsMinLevel: String = EmptyFileDefaults.logsMinLevel,
    val logsHiddenModules: Set<String> = EmptyFileDefaults.logsHiddenModules,
    val logsFontSizeSp: Int = EmptyFileDefaults.logsFontSizeSp,
    val logsLineSpacingDp: Int = EmptyFileDefaults.logsLineSpacingDp,
    val logsWrapMode: String = EmptyFileDefaults.logsWrapMode.name.lowercase(),
)

/** 空文件落到的设置；各字段的默认值来自 [AppPreferences]。 */
private val EmptyFileDefaults: AppPreferences = AppPreferences()

/** 文件格式的版本；迁移链把旧版本逐级升级到它。 */
internal const val PREFERENCES_DOCUMENT_VERSION: Int = 3

/** 文件读出的结果：归一后的设置与取到非法取值的字段名。 */
internal data class PreferencesRead(
    val preferences: AppPreferences,
    val invalidFields: List<String>,
)

/**
 * 把文件内容归一为设置；纯函数。
 *
 * 主题模式、主题风格与超时不在允许取值时只让该字段取默认值，其余字段照常读取。缺省值与非法取值的
 * 回退值都取自 [AppPreferences] 的默认值，两处只有一份定义。文件内容不改写：整份重置会同时丢掉主题、
 * 应用锁与首页布局。
 */
internal fun PreferencesDocument.toPreferences(): PreferencesRead {
    val invalidFields: MutableList<String> = mutableListOf()
    val mode: ThemeMode? =
        ThemeMode.entries.firstOrNull { candidate -> candidate.name.equals(themeMode, ignoreCase = true) }
    if (mode == null) {
        invalidFields += FIELD_THEME_MODE
    }
    val style: ThemeStyle? =
        ThemeStyle.entries.firstOrNull { candidate -> candidate.name.equals(themeStyle, ignoreCase = true) }
    if (style == null) {
        invalidFields += FIELD_THEME_STYLE
    }
    val timeout: Duration = Duration.ofSeconds(appLockTimeoutSeconds)
    val timeoutAllowed: Boolean = timeout in AppLockTimeouts.allowed
    if (!timeoutAllowed) {
        invalidFields += FIELD_APP_LOCK_TIMEOUT
    }
    val retentionDaysValid: Boolean = logsRetentionDays in LogsPreferenceDefaults.allowedRetentionDays
    if (!retentionDaysValid) {
        invalidFields += FIELD_LOGS_RETENTION_DAYS
    }
    val retentionMaxCountValid: Boolean = logsRetentionMaxCount in LogsPreferenceDefaults.allowedRetentionMaxCounts
    if (!retentionMaxCountValid) {
        invalidFields += FIELD_LOGS_RETENTION_MAX_COUNT
    }
    val replayCountValid: Boolean =
        logsReplayCount in LogsPreferenceDefaults.MIN_REPLAY_COUNT..LogsPreferenceDefaults.MAX_REPLAY_COUNT
    if (!replayCountValid) {
        invalidFields += FIELD_LOGS_REPLAY_COUNT
    }
    val normalizedMinLevel: String? = LogsPreferenceDefaults.normalizeLevel(logsMinLevel)
    if (normalizedMinLevel == null) {
        invalidFields += FIELD_LOGS_MIN_LEVEL
    }
    val fontSizeValid: Boolean =
        logsFontSizeSp in LogsPreferenceDefaults.MIN_FONT_SIZE_SP..LogsPreferenceDefaults.MAX_FONT_SIZE_SP
    if (!fontSizeValid) {
        invalidFields += FIELD_LOGS_FONT_SIZE_SP
    }
    val lineSpacingValid: Boolean =
        logsLineSpacingDp in LogsPreferenceDefaults.MIN_LINE_SPACING_DP..LogsPreferenceDefaults.MAX_LINE_SPACING_DP
    if (!lineSpacingValid) {
        invalidFields += FIELD_LOGS_LINE_SPACING_DP
    }
    val wrapMode: LogWrapMode? =
        LogWrapMode.entries.firstOrNull { candidate -> candidate.name.equals(logsWrapMode, ignoreCase = true) }
    if (wrapMode == null) {
        invalidFields += FIELD_LOGS_WRAP_MODE
    }
    return PreferencesRead(
        preferences =
            AppPreferences(
                themeMode = mode ?: EmptyFileDefaults.themeMode,
                themeStyle = style ?: EmptyFileDefaults.themeStyle,
                dynamicColor = dynamicColor,
                appLockEnabled = appLockEnabled,
                appLockTimeout = if (timeoutAllowed) timeout else EmptyFileDefaults.appLockTimeout,
                homeModuleIds = homeModuleIds,
                hiddenModuleIds = hiddenModuleIds,
                homeCardIds = homeCardIds,
                hiddenCardIds = hiddenCardIds,
                navModuleIds = navModuleIds,
                navModulesCustomized = navModulesCustomized,
                realtimeBackgroundKeepAlive = realtimeBackgroundKeepAlive,
                logsKeepReceivingOutsidePage = logsKeepReceivingOutsidePage,
                logsErrorNotificationEnabled = logsErrorNotificationEnabled,
                logsRetentionDays = if (retentionDaysValid) logsRetentionDays else EmptyFileDefaults.logsRetentionDays,
                logsRetentionMaxCount =
                    if (retentionMaxCountValid) logsRetentionMaxCount else EmptyFileDefaults.logsRetentionMaxCount,
                logsReplayCount = if (replayCountValid) logsReplayCount else EmptyFileDefaults.logsReplayCount,
                logsBackgroundGapHintDismissed = logsBackgroundGapHintDismissed,
                logsMinLevel = normalizedMinLevel ?: EmptyFileDefaults.logsMinLevel,
                logsHiddenModules = logsHiddenModules,
                logsFontSizeSp = if (fontSizeValid) logsFontSizeSp else EmptyFileDefaults.logsFontSizeSp,
                logsLineSpacingDp = if (lineSpacingValid) logsLineSpacingDp else EmptyFileDefaults.logsLineSpacingDp,
                logsWrapMode = wrapMode ?: EmptyFileDefaults.logsWrapMode,
            ),
        invalidFields = invalidFields,
    )
}

/** 把设置写成文件内容；纯函数，受约束字段不在允许取值时抛出 [IllegalArgumentException]。 */
internal fun AppPreferences.toDocument(): PreferencesDocument {
    require(appLockTimeout in AppLockTimeouts.allowed) {
        "应用锁超时只允许 ${AppLockTimeouts.allowed}：$appLockTimeout"
    }
    require(logsRetentionDays in LogsPreferenceDefaults.allowedRetentionDays) {
        "日志保留天数只允许 ${LogsPreferenceDefaults.allowedRetentionDays}：$logsRetentionDays"
    }
    require(logsRetentionMaxCount in LogsPreferenceDefaults.allowedRetentionMaxCounts) {
        "日志保留上限只允许 ${LogsPreferenceDefaults.allowedRetentionMaxCounts}：$logsRetentionMaxCount"
    }
    require(logsReplayCount in LogsPreferenceDefaults.MIN_REPLAY_COUNT..LogsPreferenceDefaults.MAX_REPLAY_COUNT) {
        "日志回放条数只允许 ${LogsPreferenceDefaults.MIN_REPLAY_COUNT}..${LogsPreferenceDefaults.MAX_REPLAY_COUNT}：$logsReplayCount"
    }
    val normalizedLevel: String =
        requireNotNull(LogsPreferenceDefaults.normalizeLevel(logsMinLevel)) {
            "日志最小等级只允许 ${LogsPreferenceDefaults.allowedLevels}：$logsMinLevel"
        }
    require(logsFontSizeSp in LogsPreferenceDefaults.MIN_FONT_SIZE_SP..LogsPreferenceDefaults.MAX_FONT_SIZE_SP) {
        "日志字号只允许 ${LogsPreferenceDefaults.MIN_FONT_SIZE_SP}..${LogsPreferenceDefaults.MAX_FONT_SIZE_SP}：$logsFontSizeSp"
    }
    require(logsLineSpacingDp in LogsPreferenceDefaults.MIN_LINE_SPACING_DP..LogsPreferenceDefaults.MAX_LINE_SPACING_DP) {
        "日志行距只允许 ${LogsPreferenceDefaults.MIN_LINE_SPACING_DP}..${LogsPreferenceDefaults.MAX_LINE_SPACING_DP}：$logsLineSpacingDp"
    }
    return PreferencesDocument(
        version = PREFERENCES_DOCUMENT_VERSION,
        themeMode = themeMode.name.lowercase(),
        themeStyle = themeStyle.name.lowercase(),
        dynamicColor = dynamicColor,
        appLockEnabled = appLockEnabled,
        appLockTimeoutSeconds = appLockTimeout.seconds,
        homeModuleIds = homeModuleIds,
        hiddenModuleIds = hiddenModuleIds,
        homeCardIds = homeCardIds,
        hiddenCardIds = hiddenCardIds,
        navModuleIds = navModuleIds,
        navModulesCustomized = navModulesCustomized,
        realtimeBackgroundKeepAlive = realtimeBackgroundKeepAlive,
        logsKeepReceivingOutsidePage = logsKeepReceivingOutsidePage,
        logsErrorNotificationEnabled = logsErrorNotificationEnabled,
        logsRetentionDays = logsRetentionDays,
        logsRetentionMaxCount = logsRetentionMaxCount,
        logsReplayCount = logsReplayCount,
        logsBackgroundGapHintDismissed = logsBackgroundGapHintDismissed,
        logsMinLevel = normalizedLevel,
        logsHiddenModules = logsHiddenModules,
        logsFontSizeSp = logsFontSizeSp,
        logsLineSpacingDp = logsLineSpacingDp,
        logsWrapMode = logsWrapMode.name.lowercase(),
    )
}

private const val FIELD_THEME_MODE: String = "themeMode"

private const val FIELD_THEME_STYLE: String = "themeStyle"

private const val FIELD_APP_LOCK_TIMEOUT: String = "appLockTimeout"

private const val FIELD_LOGS_RETENTION_DAYS: String = "logsRetentionDays"

private const val FIELD_LOGS_RETENTION_MAX_COUNT: String = "logsRetentionMaxCount"

private const val FIELD_LOGS_REPLAY_COUNT: String = "logsReplayCount"

private const val FIELD_LOGS_MIN_LEVEL: String = "logsMinLevel"

private const val FIELD_LOGS_FONT_SIZE_SP: String = "logsFontSizeSp"

private const val FIELD_LOGS_LINE_SPACING_DP: String = "logsLineSpacingDp"

private const val FIELD_LOGS_WRAP_MODE: String = "logsWrapMode"

package io.github.chinokou.maipanel.core.data.preferences

import kotlinx.serialization.Serializable
import java.time.Duration

/**
 * 应用设置文件的内容（docs/ARCHITECTURE.md §8）。
 *
 * 文件内容是带版本字段的 kotlinx.serialization JSON，版本与当前版本不一致时按数据损坏处理并重置为
 * 默认设置；文件格式只有版本 1，没有迁移表。超时以秒保存：读取时只有文件无法解析才整份重置，
 * 单个字段的非法取值只让该字段取默认值，其余字段照常读取。
 *
 * 字段默认值取自 [AppPreferences] 的默认设置，空文件的默认设置与内存中的默认设置只有一处事实来源。
 */
@Serializable
internal data class PreferencesDocument(
    val version: Int = PREFERENCES_DOCUMENT_VERSION,
    val themeMode: String = EmptyFileDefaults.themeMode.name.lowercase(),
    val dynamicColor: Boolean = EmptyFileDefaults.dynamicColor,
    val appLockEnabled: Boolean = EmptyFileDefaults.appLockEnabled,
    val appLockTimeoutSeconds: Long = EmptyFileDefaults.appLockTimeout.seconds,
    val pinnedAreaIds: List<String> = EmptyFileDefaults.pinnedAreaIds,
)

/** 空文件落到的设置；各字段的默认值来自 [AppPreferences]。 */
private val EmptyFileDefaults: AppPreferences = AppPreferences()

/** 文件格式的版本；读到其他版本按数据损坏处理。 */
internal const val PREFERENCES_DOCUMENT_VERSION: Int = 1

/** 文件读出的结果：归一后的设置与取到非法取值的字段名。 */
internal data class PreferencesRead(
    val preferences: AppPreferences,
    val invalidFields: List<String>,
)

/**
 * 把文件内容归一为设置；纯函数。
 *
 * 主题模式与超时不在允许取值时只让该字段取默认值，其余字段照常读取。文件内容不改写：
 * 整份重置会同时丢掉主题、应用锁与固定入口。
 */
internal fun PreferencesDocument.toPreferences(): PreferencesRead {
    val invalidFields: MutableList<String> = mutableListOf()
    val mode: ThemeMode? =
        ThemeMode.entries.firstOrNull { candidate -> candidate.name.equals(themeMode, ignoreCase = true) }
    if (mode == null) {
        invalidFields += FIELD_THEME_MODE
    }
    val timeout: Duration = Duration.ofSeconds(appLockTimeoutSeconds)
    val timeoutAllowed: Boolean = timeout in AppLockTimeouts.allowed
    if (!timeoutAllowed) {
        invalidFields += FIELD_APP_LOCK_TIMEOUT
    }
    return PreferencesRead(
        preferences =
            AppPreferences(
                themeMode = mode ?: ThemeMode.System,
                dynamicColor = dynamicColor,
                appLockEnabled = appLockEnabled,
                appLockTimeout = if (timeoutAllowed) timeout else AppLockTimeouts.default,
                pinnedAreaIds = pinnedAreaIds,
            ),
        invalidFields = invalidFields,
    )
}

/** 把设置写成文件内容；纯函数，超时不在允许取值时抛出 [IllegalArgumentException]。 */
internal fun AppPreferences.toDocument(): PreferencesDocument {
    require(appLockTimeout in AppLockTimeouts.allowed) {
        "应用锁超时只允许 ${AppLockTimeouts.allowed}：$appLockTimeout"
    }
    return PreferencesDocument(
        version = PREFERENCES_DOCUMENT_VERSION,
        themeMode = themeMode.name.lowercase(),
        dynamicColor = dynamicColor,
        appLockEnabled = appLockEnabled,
        appLockTimeoutSeconds = appLockTimeout.seconds,
        pinnedAreaIds = pinnedAreaIds,
    )
}

private const val FIELD_THEME_MODE: String = "themeMode"

private const val FIELD_APP_LOCK_TIMEOUT: String = "appLockTimeout"

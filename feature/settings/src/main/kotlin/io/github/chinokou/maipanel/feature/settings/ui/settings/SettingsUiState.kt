package io.github.chinokou.maipanel.feature.settings.ui.settings

import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.LogsPreferenceDefaults
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import java.time.Duration

/**
 * 设置页与关于页的状态。
 *
 * 偏好字段来自 `PreferencesStore`；[versionText] 与 [coreRangeText] 在 ViewModel 中由值类型转成文本，
 * 状态里不出现 `core:contract` 的类型。
 *
 * @param themeMode 主题模式。
 * @param themeStyle 主题风格。
 * @param dynamicColor 是否使用动态色彩。
 * @param appLockEnabled 应用锁是否开启。
 * @param appLockTimeout 应用锁超时。
 * @param lockAvailability 设备可用的解锁方式。
 * @param localeTags 当前应用语言标签；空列表表示跟随系统。
 * @param versionText 应用版本，形如“名称（构建号）”。
 * @param coreRangeText 支持的 Core 版本范围。
 */
internal data class SettingsUiState(
    val themeMode: ThemeMode,
    val themeStyle: ThemeStyle,
    val dynamicColor: Boolean,
    val appLockEnabled: Boolean,
    val appLockTimeout: Duration,
    val lockAvailability: LockAvailability,
    val localeTags: List<String>,
    val versionText: String,
    val coreRangeText: String,
    val realtimeBackgroundKeepAlive: Boolean = false,
    val logsKeepReceivingOutsidePage: Boolean = true,
    val logsErrorNotificationEnabled: Boolean = false,
    val logsRetentionDays: Int = LogsPreferenceDefaults.DEFAULT_RETENTION_DAYS,
    val logsRetentionMaxCount: Int = LogsPreferenceDefaults.DEFAULT_RETENTION_MAX_COUNT,
    val logsReplayCount: Int = LogsPreferenceDefaults.DEFAULT_REPLAY_COUNT,
)

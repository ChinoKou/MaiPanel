package io.github.chinokou.maipanel.feature.settings

import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.testing.fixedAppVersion
import io.github.chinokou.maipanel.feature.settings.ui.settings.SettingsUiState
import io.github.chinokou.maipanel.feature.settings.ui.settings.coreRangeText
import io.github.chinokou.maipanel.feature.settings.ui.settings.versionText
import java.time.Duration

/**
 * 设置页与关于页的测试样本。
 *
 * 应用版本用固定替身，样本里不写实际的应用版本号（docs/ARCHITECTURE.md R9）；Core 版本范围读兼容常量。
 */
internal object SettingsTestData {
    /** 应用版本的样本。 */
    val version: AppVersion = fixedAppVersion(name = "sample", code = 0L)

    /** 内容状态；每个字段可以单独覆盖。 */
    fun state(
        themeMode: ThemeMode = ThemeMode.System,
        themeStyle: ThemeStyle = ThemeStyle.Original,
        dynamicColor: Boolean = true,
        appLockEnabled: Boolean = true,
        appLockTimeout: Duration = AppLockTimeouts.oneMinute,
        lockAvailability: LockAvailability = LockAvailability.Available,
        localeTags: List<String> = emptyList(),
    ): SettingsUiState =
        SettingsUiState(
            themeMode = themeMode,
            themeStyle = themeStyle,
            dynamicColor = dynamicColor,
            appLockEnabled = appLockEnabled,
            appLockTimeout = appLockTimeout,
            lockAvailability = lockAvailability,
            localeTags = localeTags,
            versionText = versionText(version = version),
            coreRangeText = coreRangeText(),
        )
}

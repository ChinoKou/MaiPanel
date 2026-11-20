package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.ui.platform.LocalBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.platform.PreviewBackgroundKeepAliveController
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.PreviewUnlockGate

/** 预览与基准使用的固定状态；不写入应用设置。 */
internal fun settingsSampleState(
    lockAvailability: LockAvailability = LockAvailability.Available,
    appLockEnabled: Boolean = true,
    themeStyle: ThemeStyle = ThemeStyle.Original,
    localeTags: List<String> = emptyList(),
): SettingsUiState =
    SettingsUiState(
        themeMode = ThemeMode.System,
        themeStyle = themeStyle,
        dynamicColor = true,
        appLockEnabled = appLockEnabled,
        appLockTimeout = AppLockTimeouts.oneMinute,
        lockAvailability = lockAvailability,
        localeTags = localeTags,
        versionText = versionText(version = AppVersion(name = "MaiPanel", code = 0L)),
        coreRangeText = coreRangeText(),
    )

/** 设置页预览用的空回调。 */
internal val PreviewCallbacks: SettingsCallbacks = SettingsCallbacks(onNavigate = {})

/** 预览用的承载面；应用锁与后台保活页的预览需要平台入口替身。 */
@Composable
internal fun SettingsPreviewHost(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalUnlockGate provides PreviewUnlockGate,
        LocalBackgroundKeepAliveController provides PreviewBackgroundKeepAliveController(),
    ) {
        MaiPreviewSurface { content() }
    }
}

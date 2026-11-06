package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LocaleController
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
import io.github.chinokou.maipanel.core.contract.compat.CoreCompatibility
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.AppPreferences
import io.github.chinokou.maipanel.core.data.preferences.PreferencesStore
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import javax.inject.Inject

/**
 * 设置与关于的 ViewModel（docs/ARCHITECTURE.md §11.1）。
 *
 * 偏好经 `PreferencesStore` 读写；界面语言经 [localeController] 读写，不进入 Store（§8 第 2 条）。
 * 打开应用锁由页面先经解锁入口验证，成功后才调用 [enableLock]；本类不接触解锁入口。
 */
@HiltViewModel
internal class SettingsViewModel
    @Inject
    constructor(
        private val preferencesStore: PreferencesStore,
        private val localeController: LocaleController,
        private val lockAvailabilityProbe: LockAvailabilityProbe,
        appVersion: AppVersion,
    ) : ViewModel() {
        private val defaultPreferences: AppPreferences = AppPreferences()

        private val mutableState: MutableStateFlow<SettingsUiState> =
            MutableStateFlow(
                SettingsUiState(
                    themeMode = defaultPreferences.themeMode,
                    themeStyle = defaultPreferences.themeStyle,
                    dynamicColor = defaultPreferences.dynamicColor,
                    appLockEnabled = defaultPreferences.appLockEnabled,
                    appLockTimeout = defaultPreferences.appLockTimeout,
                    lockAvailability = lockAvailabilityProbe.availability(),
                    localeTags = localeController.current(),
                    versionText = versionText(appVersion),
                    coreRangeText = coreRangeText(),
                ),
            )

        /** 页面状态。 */
        val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

        init {
            viewModelScope.launch {
                preferencesStore.preferences.collect { preferences -> applyPreferences(preferences) }
            }
        }

        /** 写入主题模式。 */
        fun setThemeMode(mode: ThemeMode) {
            updatePreferences { preferences -> preferences.copy(themeMode = mode) }
        }

        /** 写入主题风格。 */
        fun setThemeStyle(style: ThemeStyle) {
            updatePreferences { preferences -> preferences.copy(themeStyle = style) }
        }

        /** 写入动态色彩开关。 */
        fun setDynamicColor(enabled: Boolean) {
            updatePreferences { preferences -> preferences.copy(dynamicColor = enabled) }
        }

        /** 写入应用锁超时；不在允许取值内属于编程错误。 */
        fun setAppLockTimeout(timeout: Duration) {
            require(timeout in AppLockTimeouts.allowed) { "应用锁超时只允许 ${AppLockTimeouts.allowed}：$timeout" }
            updatePreferences { preferences -> preferences.copy(appLockTimeout = timeout) }
        }

        /** 解锁入口验证成功后调用；设备没有可用凭据时不改变开关。 */
        fun enableLock() {
            if (mutableState.value.lockAvailability == LockAvailability.NoCredential) {
                return
            }
            updatePreferences { preferences -> preferences.copy(appLockEnabled = true) }
        }

        /** 关闭应用锁；可撤销写入，不需要确认。 */
        fun disableLock() {
            updatePreferences { preferences -> preferences.copy(appLockEnabled = false) }
        }

        /** 重新探测设备解锁能力；页面回到前台时调用，系统设置里改动锁屏后可用性与原因随之更新。 */
        fun refreshLockAvailability() {
            mutableState.update { current ->
                current.copy(lockAvailability = lockAvailabilityProbe.availability())
            }
        }

        /** 设置应用语言；空列表表示跟随系统。 */
        fun setLanguage(tags: List<String>) {
            localeController.apply(tags)
            mutableState.update { current -> current.copy(localeTags = localeController.current()) }
        }

        private fun applyPreferences(preferences: AppPreferences) {
            mutableState.update { current ->
                current.copy(
                    themeMode = preferences.themeMode,
                    themeStyle = preferences.themeStyle,
                    dynamicColor = preferences.dynamicColor,
                    appLockEnabled = preferences.appLockEnabled,
                    appLockTimeout = preferences.appLockTimeout,
                )
            }
        }

        private fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
            viewModelScope.launch { preferencesStore.update(transform) }
        }
    }

/** 应用版本的显示文本：名称加构建号。 */
internal fun versionText(version: AppVersion): String = "${version.name}（${version.code}）"

/** 支持的 Core 版本范围；具体版本号只来自兼容常量（docs/ARCHITECTURE.md §3 第 3 条）。 */
internal fun coreRangeText(): String = "${CoreCompatibility.MIN_SUPPORTED} - ${CoreCompatibility.MAX_SUPPORTED}"

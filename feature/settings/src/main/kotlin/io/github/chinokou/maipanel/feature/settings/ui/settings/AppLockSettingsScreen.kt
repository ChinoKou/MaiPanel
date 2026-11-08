package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import kotlinx.coroutines.launch
import java.time.Duration

/** 应用锁页的回调；由 Route 传给无状态的页面。 */
internal class AppLockSettingsCallbacks(
    val onEnableLock: () -> Unit,
    val onDisableLock: () -> Unit,
    val onLockTimeoutChange: (Duration) -> Unit,
)

/**
 * 应用锁页（docs/ARCHITECTURE.md §10.2）。
 *
 * 打开应用锁先经解锁入口验证，验证失败时开关保持关闭并说明；设备没有可用凭据时开关不可用并说明原因。
 * 锁定时长在开关下方选择。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param onBack 返回设置页。
 * @param modifier 修饰符。
 */
@Composable
internal fun AppLockSettingsScreen(
    state: SettingsUiState,
    callbacks: AppLockSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlockGate = LocalUnlockGate.current
    val scope = rememberCoroutineScope()
    var unlockFailed: Boolean by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_section_app_lock),
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        items = {
            item(key = "switch") {
                AppLockSwitch(
                    state = state,
                    unlockFailed = unlockFailed,
                    onCheckedChange = { checked ->
                        if (!checked) {
                            unlockFailed = false
                            callbacks.onDisableLock()
                        } else {
                            scope.launch {
                                if (unlockGate.unlock()) {
                                    unlockFailed = false
                                    callbacks.onEnableLock()
                                } else {
                                    unlockFailed = true
                                }
                            }
                        }
                    },
                )
            }
            item(key = "timeout") {
                Spacer(modifier = Modifier.height(MaiSpacing.field))
                TimeoutSetting(state = state, onChange = callbacks.onLockTimeoutChange)
            }
        },
    )
}

/** 应用锁开关、可用性原因与解锁失败的说明。 */
@Composable
private fun AppLockSwitch(
    state: SettingsUiState,
    unlockFailed: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val reason: String? =
        when (state.lockAvailability) {
            LockAvailability.NoCredential -> stringResource(R.string.settings_app_lock_no_credential)
            LockAvailability.Unknown -> stringResource(R.string.settings_app_lock_unknown)
            LockAvailability.Available, LockAvailability.DeviceCredentialOnly -> null
        }
    val stateText: String =
        stringResource(
            if (state.appLockEnabled) R.string.settings_app_lock_state_on else R.string.settings_app_lock_state_off,
        )
    val description: String =
        if (reason == null) {
            stateText
        } else {
            stringResource(R.string.settings_app_lock_state_with_reason, stateText, reason)
        }
    MaiSwitch(
        checked = state.appLockEnabled,
        onCheckedChange = onCheckedChange,
        label = stringResource(R.string.settings_app_lock_switch),
        enabled = state.lockAvailability != LockAvailability.NoCredential,
        modifier = Modifier.padding(horizontal = MaiSpacing.page).testTag(SettingsTestTags.APP_LOCK_SWITCH),
        stateDescription = description,
    )
    if (reason != null) {
        Spacer(modifier = Modifier.height(MaiSpacing.inline))
        MaiText(
            text = reason,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
        )
    }
    if (unlockFailed) {
        Spacer(modifier = Modifier.height(MaiSpacing.inline))
        MaiText(
            text = stringResource(R.string.settings_app_lock_unlock_failed),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Danger,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MaiSpacing.page)
                    .testTag(SettingsTestTags.UNLOCK_FAILED)
                    .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** 锁定时长的下拉选择。 */
@Composable
private fun TimeoutSetting(
    state: SettingsUiState,
    onChange: (Duration) -> Unit,
) {
    val options: List<MaiSelectOption> =
        AppLockTimeouts.allowed.map { timeout ->
            MaiSelectOption(id = timeout.seconds.toString(), label = timeoutLabel(timeout))
        }
    val selectedLabel: String = options.firstOrNull { option -> option.id == state.appLockTimeout.seconds.toString() }?.label.orEmpty()
    MaiSelectField(
        options = options,
        selectedId = state.appLockTimeout.seconds.toString(),
        onSelect = { id ->
            val timeout: Duration =
                AppLockTimeouts.allowed.firstOrNull { candidate -> candidate.seconds.toString() == id }
                    ?: throw IllegalArgumentException("未知的应用锁超时：$id")
            onChange(timeout)
        },
        label = stringResource(R.string.settings_app_lock_timeout_label),
        modifier =
            Modifier
                .padding(horizontal = MaiSpacing.page)
                .testTag(SettingsTestTags.LOCK_TIMEOUT),
        stateDescription = selectedLabel,
    )
}

@Composable
private fun timeoutLabel(timeout: Duration): String =
    when (timeout) {
        AppLockTimeouts.immediate -> stringResource(R.string.settings_timeout_immediate)
        AppLockTimeouts.thirtySeconds -> stringResource(R.string.settings_timeout_thirty_seconds)
        AppLockTimeouts.oneMinute -> stringResource(R.string.settings_timeout_one_minute)
        AppLockTimeouts.fiveMinutes -> stringResource(R.string.settings_timeout_five_minutes)
        AppLockTimeouts.fifteenMinutes -> stringResource(R.string.settings_timeout_fifteen_minutes)
        else -> throw IllegalArgumentException("应用锁超时不在允许取值内：$timeout")
    }

@MaiPreviews
@Composable
private fun AppLockSettingsScreenPreview() {
    SettingsPreviewHost {
        AppLockSettingsScreen(
            state = settingsSampleState(appLockEnabled = false),
            callbacks = AppLockPreviewCallbacks,
            onBack = {},
        )
    }
}

@MaiPreviews
@Composable
private fun AppLockSettingsNoCredentialPreview() {
    SettingsPreviewHost {
        AppLockSettingsScreen(
            state = settingsSampleState(appLockEnabled = false, lockAvailability = LockAvailability.NoCredential),
            callbacks = AppLockPreviewCallbacks,
            onBack = {},
        )
    }
}

private val AppLockPreviewCallbacks: AppLockSettingsCallbacks =
    AppLockSettingsCallbacks(
        onEnableLock = {},
        onDisableLock = {},
        onLockTimeoutChange = {},
    )

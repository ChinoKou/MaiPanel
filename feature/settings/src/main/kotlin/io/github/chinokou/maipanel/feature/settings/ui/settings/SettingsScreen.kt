package io.github.chinokou.maipanel.feature.settings.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LockAvailability
import io.github.chinokou.maipanel.core.data.preferences.AppLockTimeouts
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSelectOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.connection.ConnectionDestination
import io.github.chinokou.maipanel.core.navigation.settings.About
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkData
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkLazyListAction
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.PreviewUnlockGate
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import kotlinx.coroutines.launch
import java.time.Duration

/** 设置页的回调；由 Route 传给无状态的页面。 */
internal class SettingsCallbacks(
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onThemeStyleChange: (ThemeStyle) -> Unit,
    val onDynamicColorChange: (Boolean) -> Unit,
    val onLocaleChange: (List<String>) -> Unit,
    val onEnableLock: () -> Unit,
    val onDisableLock: () -> Unit,
    val onLockTimeoutChange: (Duration) -> Unit,
    val onNavigate: (Destination) -> Unit,
)

/**
 * 设置页（docs/ARCHITECTURE.md §10.2、§11.2 的集合模板）。
 *
 * 页面只保留应用级选项：主题、动态色彩、界面语言、应用锁与超时、实例管理与关于。首页应用区与底栏的
 * 配置在"全部应用"页，小组件的顺序与显示在首页底部的"编辑小组件"面板，本页不提供这两类入口。打开
 * 应用锁先经解锁入口验证，验证失败时开关保持关闭并说明；设备没有可用凭据时开关不可用并说明原因。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param onBack 返回首页。
 * @param modifier 修饰符。
 */
@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlockGate = LocalUnlockGate.current
    val scope = rememberCoroutineScope()
    var unlockFailed: Boolean by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    BenchmarkData("settings", "settings", true, mapOf("sectionCount" to "6", "input" to "production-settings"))
    BenchmarkLazyListAction(actionId = "settings.scroll", targetId = "settings", state = listState)
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_title),
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        items = {
            item(key = "appearance") {
                MaiSection(
                    title = stringResource(R.string.settings_section_appearance),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    ThemeSetting(state = state, onChange = callbacks.onThemeModeChange)
                    Spacer(modifier = Modifier.height(MaiSpacing.field))
                    ThemeStyleSetting(state = state, onChange = callbacks.onThemeStyleChange)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Spacer(modifier = Modifier.height(MaiSpacing.field))
                        MaiSwitch(
                            checked = state.dynamicColor,
                            onCheckedChange = callbacks.onDynamicColorChange,
                            label = stringResource(R.string.settings_dynamic_color),
                            enabled = state.themeStyle != ThemeStyle.Millennium,
                            modifier =
                                Modifier
                                    .padding(horizontal = MaiSpacing.page)
                                    .testTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH),
                            stateDescription =
                                if (state.themeStyle == ThemeStyle.Millennium) {
                                    stringResource(R.string.settings_dynamic_color_millennium_hint)
                                } else {
                                    null
                                },
                        )
                        if (state.themeStyle == ThemeStyle.Millennium) {
                            MaiText(
                                text = stringResource(R.string.settings_dynamic_color_millennium_hint),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = MaiSpacing.page)
                                        .testTag(SettingsTestTags.DYNAMIC_COLOR_HINT),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(MaiSpacing.field))
                    MaiText(
                        text = stringResource(R.string.settings_high_contrast_hint),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = MaiSpacing.page)
                                .testTag(SettingsTestTags.HIGH_CONTRAST_HINT),
                    )
                }
            }
            item(key = "language") {
                MaiSection(
                    title = stringResource(R.string.settings_section_language),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    LanguageSetting(state = state, onChange = callbacks.onLocaleChange)
                }
            }
            item(key = "app-lock") {
                MaiSection(
                    title = stringResource(R.string.settings_section_app_lock),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    AppLockSetting(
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
                    Spacer(modifier = Modifier.height(MaiSpacing.field))
                    TimeoutSetting(state = state, onChange = callbacks.onLockTimeoutChange)
                }
            }
            item(key = "instance") {
                MaiSection(
                    title = stringResource(R.string.settings_section_instance),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_instance_title),
                        subtitle = stringResource(R.string.settings_instance_subtitle),
                        leading = { MaiIcon(ref = MaiIcons.Domain.connection, contentDescription = null) },
                        trailing = { MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null) },
                        onClick = { callbacks.onNavigate(ConnectionDestination.ProfileList) },
                        modifier = Modifier.testTag(SettingsTestTags.INSTANCE_ROW),
                    )
                }
            }
            item(key = "about") {
                MaiSection(
                    title = stringResource(R.string.settings_section_about),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_about_title),
                        subtitle = stringResource(R.string.settings_about_subtitle),
                        leading = { MaiIcon(ref = MaiIcons.Status.info, contentDescription = null) },
                        trailing = { MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null) },
                        onClick = { callbacks.onNavigate(About) },
                        modifier = Modifier.testTag(SettingsTestTags.ABOUT_ROW),
                    )
                }
            }
            item(key = "developer-tools") {
                MaiSection(
                    title = stringResource(R.string.settings_developer_tools),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_developer_tools),
                        subtitle = stringResource(R.string.benchmark_entry_description),
                        leading = { MaiIcon(ref = MaiIcons.Navigation.settings, contentDescription = null) },
                        trailing = { MaiIcon(ref = MaiIcons.Navigation.expand, contentDescription = null) },
                        onClick = { callbacks.onNavigate(DeveloperTools) },
                        modifier = Modifier.testTag("settings-developer-tools"),
                    )
                }
            }
        },
    )
}

@Composable
private fun ThemeSetting(
    state: SettingsUiState,
    onChange: (ThemeMode) -> Unit,
) {
    ThemeMode.entries.forEach { mode ->
        MaiListRow(
            title = stringResource(themeLabelRes(mode)),
            trailing =
                if (state.themeMode == mode) {
                    {
                        MaiIcon(
                            ref = MaiIcons.Status.success,
                            contentDescription = stringResource(R.string.settings_selected),
                        )
                    }
                } else {
                    null
                },
            onClick = { onChange(mode) },
        )
    }
}

@Composable
private fun ThemeStyleSetting(
    state: SettingsUiState,
    onChange: (ThemeStyle) -> Unit,
) {
    MaiText(
        text = stringResource(R.string.settings_theme_style_label),
        role = MaiTextRole.Caption,
        tone = MaiTextTone.Secondary,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaiSpacing.page)
                .testTag(SettingsTestTags.THEME_STYLE_LABEL),
    )
    ThemeStyle.entries.forEach { style ->
        MaiListRow(
            title = stringResource(themeStyleLabelRes(style)),
            trailing =
                if (state.themeStyle == style) {
                    {
                        MaiIcon(
                            ref = MaiIcons.Status.success,
                            contentDescription = stringResource(R.string.settings_selected),
                        )
                    }
                } else {
                    null
                },
            onClick = { onChange(style) },
        )
    }
}

@Composable
private fun LanguageSetting(
    state: SettingsUiState,
    onChange: (List<String>) -> Unit,
) {
    val options: List<MaiSelectOption> =
        LanguageChoices.entries.map { choice ->
            MaiSelectOption(id = choice.name, label = stringResource(choice.labelRes))
        }
    val selectedId: String? =
        LanguageChoices.entries.firstOrNull { choice -> choice.tags == state.localeTags }?.name
    SettingSelect(
        options = options,
        selectedId = selectedId,
        label = stringResource(R.string.settings_language_label),
        onSelect = { id ->
            val choice: LanguageChoices =
                LanguageChoices.entries.firstOrNull { choice -> choice.name == id }
                    ?: throw IllegalArgumentException("未知的语言选项：$id")
            onChange(choice.tags)
        },
        tag = SettingsTestTags.LANGUAGE,
    )
}

@Composable
private fun AppLockSetting(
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

@Composable
private fun TimeoutSetting(
    state: SettingsUiState,
    onChange: (Duration) -> Unit,
) {
    val options: List<MaiSelectOption> =
        AppLockTimeouts.allowed.map { timeout ->
            MaiSelectOption(id = timeout.seconds.toString(), label = timeoutLabel(timeout))
        }
    SettingSelect(
        options = options,
        selectedId = state.appLockTimeout.seconds.toString(),
        label = stringResource(R.string.settings_app_lock_timeout_label),
        onSelect = { id ->
            val timeout: Duration =
                AppLockTimeouts.allowed.firstOrNull { candidate -> candidate.seconds.toString() == id }
                    ?: throw IllegalArgumentException("未知的应用锁超时：$id")
            onChange(timeout)
        },
        tag = SettingsTestTags.LOCK_TIMEOUT,
    )
}

/**
 * 下拉选择并播报当前取值。
 *
 * 控件以 `stateDescription` 播报当前取值，读屏软件选择该项时能听到当前设置。
 */
@Composable
private fun SettingSelect(
    options: List<MaiSelectOption>,
    selectedId: String?,
    label: String,
    onSelect: (String) -> Unit,
    tag: String,
) {
    val selectedLabel: String = options.firstOrNull { option -> option.id == selectedId }?.label.orEmpty()
    MaiSelectField(
        options = options,
        selectedId = selectedId,
        onSelect = onSelect,
        label = label,
        modifier = Modifier.padding(horizontal = MaiSpacing.page).testTag(tag),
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

private fun themeLabelRes(mode: ThemeMode): Int =
    when (mode) {
        ThemeMode.System -> R.string.settings_theme_system
        ThemeMode.Light -> R.string.settings_theme_light
        ThemeMode.Dark -> R.string.settings_theme_dark
    }

private fun themeStyleLabelRes(style: ThemeStyle): Int =
    when (style) {
        ThemeStyle.Original -> R.string.settings_theme_style_original
        ThemeStyle.Millennium -> R.string.settings_theme_style_millennium
    }

/** 界面语言的选项；空列表表示跟随系统（docs/ARCHITECTURE.md §8 第 2 条）。 */
private enum class LanguageChoices(
    val labelRes: Int,
    val tags: List<String>,
) {
    System(labelRes = R.string.settings_language_system, tags = emptyList()),
    SimplifiedChinese(labelRes = R.string.settings_language_zh_cn, tags = listOf("zh-CN")),
    English(labelRes = R.string.settings_language_en_us, tags = listOf("en-US")),
}

private fun settingsSampleState(
    lockAvailability: LockAvailability = LockAvailability.Available,
    appLockEnabled: Boolean = true,
    themeStyle: ThemeStyle = ThemeStyle.Original,
): SettingsUiState =
    SettingsUiState(
        themeMode = ThemeMode.System,
        themeStyle = themeStyle,
        dynamicColor = true,
        appLockEnabled = appLockEnabled,
        appLockTimeout = AppLockTimeouts.oneMinute,
        lockAvailability = lockAvailability,
        localeTags = emptyList(),
        versionText = versionText(version = AppVersion(name = "MaiPanel", code = 0L)),
        coreRangeText = coreRangeText(),
    )

private val PreviewCallbacks: SettingsCallbacks =
    SettingsCallbacks(
        onThemeModeChange = {},
        onThemeStyleChange = {},
        onDynamicColorChange = {},
        onLocaleChange = {},
        onEnableLock = {},
        onDisableLock = {},
        onLockTimeoutChange = {},
        onNavigate = {},
    )

/** 固定负载调用同一设置页面，输入稳定且不写入应用设置。 */
@Composable
public fun SettingsBenchmarkContent(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScreen(
        state = settingsSampleState(appLockEnabled = false),
        callbacks = PreviewCallbacks,
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun SettingsPreviewHost(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalUnlockGate provides PreviewUnlockGate) {
        MaiPreviewSurface { content() }
    }
}

@MaiPreviews
@Composable
private fun SettingsScreenPreview() {
    SettingsPreviewHost {
        SettingsScreen(state = settingsSampleState(), callbacks = PreviewCallbacks, onBack = {})
    }
}

@MaiPreviews
@Composable
private fun SettingsScreenNoCredentialPreview() {
    SettingsPreviewHost {
        SettingsScreen(
            state =
                settingsSampleState(
                    lockAvailability = LockAvailability.NoCredential,
                    appLockEnabled = false,
                ),
            callbacks = PreviewCallbacks,
            onBack = {},
        )
    }
}

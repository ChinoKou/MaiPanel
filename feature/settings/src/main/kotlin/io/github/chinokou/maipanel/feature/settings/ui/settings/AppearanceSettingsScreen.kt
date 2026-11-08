package io.github.chinokou.maipanel.feature.settings.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.data.preferences.ThemeMode
import io.github.chinokou.maipanel.core.data.preferences.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags

/** 外观页的回调；由 Route 传给无状态的页面。 */
internal class AppearanceSettingsCallbacks(
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onThemeStyleChange: (ThemeStyle) -> Unit,
    val onDynamicColorChange: (Boolean) -> Unit,
)

/**
 * 外观页（docs/ARCHITECTURE.md §10.2）。
 *
 * 主题模式与主题风格各自一行一个选项，当前选项行尾显示对勾；动态色彩跟随风格是否可用，高对比度说明
 * 始终显示。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param onBack 返回设置页。
 * @param modifier 修饰符。
 */
@Composable
internal fun AppearanceSettingsScreen(
    state: SettingsUiState,
    callbacks: AppearanceSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_section_appearance),
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        items = {
            item(key = "appearance") {
                MaiSection(
                    title = stringResource(R.string.settings_section_theme),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeRow(
                            mode = mode,
                            selected = state.themeMode == mode,
                            onClick = { callbacks.onThemeModeChange(mode) },
                        )
                    }
                }
            }
            item(key = "theme-style") {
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
                        onClick = { callbacks.onThemeStyleChange(style) },
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item(key = "dynamic-color") {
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
            }
            item(key = "high-contrast") {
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
        },
    )
}

/** 一行主题模式；当前模式行尾显示对勾。 */
@Composable
private fun ThemeModeRow(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    MaiListRow(
        title = stringResource(themeLabelRes(mode)),
        trailing =
            if (selected) {
                {
                    MaiIcon(
                        ref = MaiIcons.Status.success,
                        contentDescription = stringResource(R.string.settings_selected),
                    )
                }
            } else {
                null
            },
        onClick = onClick,
    )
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

@MaiPreviews
@Composable
private fun AppearanceSettingsScreenPreview() {
    SettingsPreviewHost {
        AppearanceSettingsScreen(
            state = settingsSampleState(),
            callbacks = AppearancePreviewCallbacks,
            onBack = {},
        )
    }
}

@MaiPreviews
@Composable
private fun AppearanceSettingsMillenniumPreview() {
    SettingsPreviewHost {
        AppearanceSettingsScreen(
            state = settingsSampleState(themeStyle = ThemeStyle.Millennium),
            callbacks = AppearancePreviewCallbacks,
            onBack = {},
        )
    }
}

private val AppearancePreviewCallbacks: AppearanceSettingsCallbacks =
    AppearanceSettingsCallbacks(
        onThemeModeChange = {},
        onThemeStyleChange = {},
        onDynamicColorChange = {},
    )

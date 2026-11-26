package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceGroup
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineSelect
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSettingSwitch
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/** 外观页的用户动作（docs/ARCHITECTURE.md §11.1）。 */
internal class AppearanceSettingsCallbacks(
    val onThemeModeChange: (ThemeMode) -> Unit,
    val onThemeStyleChange: (ThemeStyle) -> Unit,
    val onDynamicColorChange: (Boolean) -> Unit,
)

/**
 * 外观设置页（docs/ARCHITECTURE.md §11.2 第 10 条、§11.5）。
 *
 * 顶部以单级卡片实时预览当前色彩角色；深浅模式采用行内下拉选择框，主题风格采用平铺卡片单选组；
 * 动态色彩独立成卡并在千禧风格下直接通过副标题说明固定色板限制，系统高对比度说明沉底为轻量页脚提示。
 */
@Composable
internal fun AppearanceSettingsScreen(
    state: SettingsUiState,
    callbacks: AppearanceSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dynamicColorAvailable: Boolean = state.themeStyle == ThemeStyle.Original
    val modeOptions: List<MaiChoiceOption> =
        ThemeMode.entries.map { mode ->
            MaiChoiceOption(
                id = mode.name,
                label = stringResource(themeModeLabelRes(mode)),
                description =
                    stringResource(
                        when (mode) {
                            ThemeMode.System -> R.string.settings_theme_system_desc
                            ThemeMode.Light -> R.string.settings_theme_light_desc
                            ThemeMode.Dark -> R.string.settings_theme_dark_desc
                        },
                    ),
            )
        }
    val styleOptions: List<MaiChoiceOption> =
        ThemeStyle.entries.map { style ->
            val selected: Boolean = style == state.themeStyle
            MaiChoiceOption(
                id = style.name,
                label = stringResource(themeStyleLabelRes(style)),
                description =
                    stringResource(
                        when (style) {
                            ThemeStyle.Original -> R.string.settings_theme_style_original_desc
                            ThemeStyle.Millennium -> R.string.settings_theme_style_millennium_desc
                        },
                    ),
                icon = MaiIcons.Domain.theme,
                badge = if (selected) stringResource(R.string.settings_selected) else null,
            )
        }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_section_appearance),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.section),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "appearance-preview") {
                AppearancePreviewCard(
                    themeMode = state.themeMode,
                    themeStyle = state.themeStyle,
                )
            }
            item(key = "appearance-color-mode") {
                MaiCard {
                    MaiInlineSelect(
                        title = stringResource(R.string.settings_color_mode_label),
                        subtitle = stringResource(R.string.settings_appearance_theme_desc),
                        options = modeOptions,
                        selectedId = state.themeMode.name,
                        onSelect = { id ->
                            ThemeMode.entries.firstOrNull { entry -> entry.name == id }?.let(callbacks.onThemeModeChange)
                        },
                        modifier = Modifier.testTag(SettingsTestTags.COLOR_MODE_SELECT),
                    )
                }
            }
            item(key = "appearance-theme-style") {
                MaiCard(
                    title = stringResource(R.string.settings_theme_style_label),
                    subtitle = stringResource(R.string.settings_appearance_style_desc),
                    modifier = Modifier.testTag(SettingsTestTags.THEME_STYLE_LABEL),
                ) {
                    MaiChoiceGroup(
                        options = styleOptions,
                        selectedId = state.themeStyle.name,
                        onSelect = { id ->
                            ThemeStyle.entries
                                .firstOrNull { entry -> entry.name == id }
                                ?.let(callbacks.onThemeStyleChange)
                        },
                    )
                }
            }
            item(key = "appearance-dynamic-color") {
                MaiCard {
                    MaiSettingSwitch(
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle =
                            stringResource(
                                if (dynamicColorAvailable) {
                                    R.string.settings_dynamic_color_desc
                                } else {
                                    R.string.settings_dynamic_color_millennium_hint
                                },
                            ),
                        checked = state.dynamicColor,
                        onCheckedChange = callbacks.onDynamicColorChange,
                        enabled = dynamicColorAvailable,
                        contained = false,
                        modifier = Modifier.testTag(SettingsTestTags.DYNAMIC_COLOR_SWITCH),
                    )
                }
            }
            item(key = "appearance-high-contrast-caption") {
                MaiText(
                    text = stringResource(R.string.settings_high_contrast_hint),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaiSpacing.inline / 2)
                            .testTag(SettingsTestTags.HIGH_CONTRAST_HINT),
                )
            }
        }
    }
}

/** 视觉预览卡片：以单级面板直接展示当前生效外观组合与核心色板条。 */
@Composable
private fun AppearancePreviewCard(
    themeMode: ThemeMode,
    themeStyle: ThemeStyle,
) {
    val lineWidth: Dp = LocalMaiThemeTokens.current.depth.lineWidth
    val swatches: List<Color> =
        listOf(
            MaiColor.accent,
            MaiColor.success,
            MaiColor.warning,
            MaiColor.danger,
            MaiColor.surfaceSunken,
        )
    MaiCard(
        title = stringResource(R.string.settings_appearance_preview_title),
        subtitle =
            stringResource(
                R.string.settings_appearance_subtitle,
                stringResource(themeModeLabelRes(themeMode)),
                stringResource(themeStyleLabelRes(themeStyle)),
            ),
        icon = MaiIcons.Domain.theme,
        accentColor = MaiColor.accent,
        headerTrailing = {
            MaiTag(
                text = stringResource(R.string.settings_appearance_preview_badge),
                tone = MaiTagTone.Status(MaiStatus.Success),
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            swatches.forEach { swatchColor ->
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(MaiShape.pill)
                            .background(swatchColor)
                            .border(lineWidth, MaiColor.border.copy(alpha = 0.35f), MaiShape.pill),
                )
            }
        }
    }
}

@MaiPreviews
@Composable
private fun AppearanceSettingsMillenniumPreview() {
    SettingsPreviewHost {
        AppearanceSettingsScreen(
            state = settingsSampleState(themeStyle = ThemeStyle.Millennium),
            callbacks = AppearanceSettingsCallbacks({}, {}, {}),
            onBack = {},
        )
    }
}

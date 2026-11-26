package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import io.github.chinokou.maipanel.core.data.panel.settings.ThemeMode
import io.github.chinokou.maipanel.core.data.panel.settings.ThemeStyle
import io.github.chinokou.maipanel.feature.panel.settings.R

/** 主题模式的文案资源。 */
internal fun themeModeLabelRes(mode: ThemeMode): Int =
    when (mode) {
        ThemeMode.System -> R.string.settings_theme_system
        ThemeMode.Light -> R.string.settings_theme_light
        ThemeMode.Dark -> R.string.settings_theme_dark
    }

/** 主题风格的文案资源。 */
internal fun themeStyleLabelRes(style: ThemeStyle): Int =
    when (style) {
        ThemeStyle.Original -> R.string.settings_theme_style_original
        ThemeStyle.Millennium -> R.string.settings_theme_style_millennium
    }

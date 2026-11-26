package io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.FixedLabel
import io.github.chinokou.maipanel.feature.apps.botsettings.ui.bot.presentation.SettingsLabel
import io.github.chinokou.maipanel.feature.config.R

/** 解析一个导航文案；schema 页面标题直接使用，固定文案按键取字符串资源。 */
@Composable
internal fun settingsLabelText(label: SettingsLabel): String =
    when (label) {
        is SettingsLabel.Schema -> {
            label.text
        }

        is SettingsLabel.Fixed -> {
            fixedLabelText(label.key)
        }
    }

/** 解析固定文案键。 */
@Composable
internal fun fixedLabelText(key: FixedLabel): String =
    when (key) {
        FixedLabel.CommonSettings -> stringResource(R.string.config_bot_group_common)
        FixedLabel.AllSettings -> stringResource(R.string.config_bot_group_all)
        FixedLabel.AdvancedSettings -> stringResource(R.string.config_bot_group_advanced)
        FixedLabel.Overview -> stringResource(R.string.config_bot_tab_overview)
        FixedLabel.Identity -> stringResource(R.string.config_bot_tab_identity)
        FixedLabel.Chat -> stringResource(R.string.config_bot_tab_chat)
        FixedLabel.Memory -> stringResource(R.string.config_bot_tab_memory)
        FixedLabel.Messages -> stringResource(R.string.config_bot_tab_messages)
        FixedLabel.SharedGroups -> stringResource(R.string.config_bot_tab_shared_groups)
        FixedLabel.AllSections -> stringResource(R.string.config_bot_tab_all_sections)
        FixedLabel.Source -> stringResource(R.string.config_bot_tab_source)
    }

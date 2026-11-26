package io.github.chinokou.maipanel.feature.panel.settings.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceGroup
import io.github.chinokou.maipanel.core.designsystem.component.MaiChoiceOption
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/** 语言选择页的用户动作。 */
internal class LanguageSettingsCallbacks(
    val onLocaleChange: (List<String>) -> Unit,
)

/** 支持的界面语言选项（docs/ARCHITECTURE.md §8）。 */
internal enum class LanguageChoices(
    val tags: List<String>,
    @param:StringRes val labelRes: Int,
    @param:StringRes val descRes: Int,
) {
    /** 跟随系统语言。 */
    System(
        tags = emptyList(),
        labelRes = R.string.settings_language_system,
        descRes = R.string.settings_language_system_desc,
    ),

    /** 简体中文。 */
    SimplifiedChinese(
        tags = listOf("zh-CN"),
        labelRes = R.string.settings_language_zh_cn,
        descRes = R.string.settings_language_zh_cn_desc,
    ),

    /** English。 */
    English(
        tags = listOf("en-US"),
        labelRes = R.string.settings_language_en_us,
        descRes = R.string.settings_language_en_us_desc,
    ),
}

/** 根据系统语言标签匹配对应的可读名称资源。 */
@StringRes
internal fun languageLabelRes(tags: List<String>): Int =
    LanguageChoices.entries
        .firstOrNull { choice -> choice.tags == tags }
        ?.labelRes
        ?: R.string.settings_language_system

/**
 * 界面语言设置页（docs/ARCHITECTURE.md §11.5）。
 *
 * 采用卡片式单选列表直接比较各语言名称与格式说明，切换立即由应用框架接管生效。
 */
@Composable
internal fun LanguageSettingsScreen(
    state: SettingsUiState,
    callbacks: LanguageSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedChoice: LanguageChoices =
        LanguageChoices.entries.firstOrNull { choice -> choice.tags == state.localeTags }
            ?: LanguageChoices.System
    val options: List<MaiChoiceOption> =
        LanguageChoices.entries.map { choice ->
            val selected: Boolean = choice == selectedChoice
            MaiChoiceOption(
                id = choice.name,
                label = stringResource(choice.labelRes),
                description = stringResource(choice.descRes),
                icon = MaiIcons.Domain.language,
                badge = if (selected) stringResource(R.string.settings_selected) else null,
            )
        }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_section_language),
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
            item(key = "language-choices") {
                MaiCard(title = stringResource(R.string.settings_language_label)) {
                    MaiChoiceGroup(
                        options = options,
                        selectedId = selectedChoice.name,
                        onSelect = { id ->
                            LanguageChoices.entries
                                .firstOrNull { entry -> entry.name == id }
                                ?.let { entry -> callbacks.onLocaleChange(entry.tags) }
                        },
                        itemTag = { id -> SettingsTestTags.languageOption(id) },
                    )
                }
            }
        }
    }
}

@MaiPreviews
@Composable
private fun LanguageSettingsPreview() {
    SettingsPreviewHost {
        LanguageSettingsScreen(
            state = settingsSampleState(localeTags = listOf("zh-CN")),
            callbacks = LanguageSettingsCallbacks {},
            onBack = {},
        )
    }
}

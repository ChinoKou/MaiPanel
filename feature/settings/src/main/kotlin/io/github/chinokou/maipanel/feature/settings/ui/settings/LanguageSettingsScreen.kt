package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags

/** 语言页的回调；由 Route 传给无状态的页面。 */
internal class LanguageSettingsCallbacks(
    val onLocaleChange: (List<String>) -> Unit,
)

/** 界面语言的选项；空列表表示跟随系统（docs/ARCHITECTURE.md §8 第 2 条）。 */
internal enum class LanguageChoices(
    val labelRes: Int,
    val tags: List<String>,
) {
    System(labelRes = R.string.settings_language_system, tags = emptyList()),
    SimplifiedChinese(labelRes = R.string.settings_language_zh_cn, tags = listOf("zh-CN")),
    English(labelRes = R.string.settings_language_en_us, tags = listOf("en-US")),
}

/** 语言标签对应的文案资源；未知标签按跟随系统显示。 */
internal fun languageLabelRes(tags: List<String>): Int =
    LanguageChoices.entries.firstOrNull { choice -> choice.tags == tags }?.labelRes
        ?: R.string.settings_language_system

/**
 * 语言页（docs/ARCHITECTURE.md §10.2）。
 *
 * 页面是一个选项列表，一行一种语言，当前语言行尾显示对勾；选中即写入应用语言，页面留在原处。
 *
 * @param state 页面状态。
 * @param callbacks 页面回调。
 * @param onBack 返回设置页。
 * @param modifier 修饰符。
 */
@Composable
internal fun LanguageSettingsScreen(
    state: SettingsUiState,
    callbacks: LanguageSettingsCallbacks,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_section_language),
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        items = {
            item(key = "languages") {
                MaiSection(
                    title = stringResource(R.string.settings_language_label),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    LanguageChoices.entries.forEach { choice ->
                        MaiListRow(
                            title = stringResource(choice.labelRes),
                            trailing =
                                if (state.localeTags == choice.tags) {
                                    {
                                        MaiIcon(
                                            ref = MaiIcons.Status.success,
                                            contentDescription = stringResource(R.string.settings_selected),
                                        )
                                    }
                                } else {
                                    null
                                },
                            onClick = { callbacks.onLocaleChange(choice.tags) },
                            modifier =
                                Modifier.testTag(
                                    SettingsTestTags.languageOption(choice.name),
                                ),
                        )
                    }
                }
            }
        },
    )
}

@MaiPreviews
@Composable
private fun LanguageSettingsScreenPreview() {
    SettingsPreviewHost {
        LanguageSettingsScreen(
            state = settingsSampleState(localeTags = listOf("zh-CN")),
            callbacks = LanguagePreviewCallbacks,
            onBack = {},
        )
    }
}

private val LanguagePreviewCallbacks: LanguageSettingsCallbacks = LanguageSettingsCallbacks(onLocaleChange = {})

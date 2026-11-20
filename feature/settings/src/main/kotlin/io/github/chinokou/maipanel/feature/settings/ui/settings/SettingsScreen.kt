package io.github.chinokou.maipanel.feature.settings.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.settings.AppLockSettings
import io.github.chinokou.maipanel.core.navigation.settings.AppearanceSettings
import io.github.chinokou.maipanel.core.navigation.settings.DeveloperTools
import io.github.chinokou.maipanel.core.navigation.settings.LanguageSettings
import io.github.chinokou.maipanel.core.navigation.settings.RealtimeSettings
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkData
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkLazyListAction
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags

/** 设置页的回调；由 Route 传给无状态的页面。 */
internal class SettingsCallbacks(
    val onNavigate: (Destination) -> Unit,
)

/**
 * 设置页（docs/ARCHITECTURE.md §10.2、§11.2 的集合模板）。
 *
 * 页面只保留应用级入口：外观、语言、应用锁与开发者工具，每个入口打开一个独立页面，入口行显示当前取值。
 * 实例管理与关于由首页左上角的应用菜单直接进入，本页不重复这两个入口；首页应用区与底栏的配置在
 * "全部应用"页，小组件的顺序与显示在首页底部的"编辑小组件"面板。
 *
 * @param state 页面状态，用于在入口行上显示当前取值。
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
    val listState = rememberLazyListState()
    BenchmarkData("settings", "settings", true, mapOf("sectionCount" to "5", "input" to "production-settings"))
    BenchmarkLazyListAction(actionId = "settings.scroll", targetId = "settings", state = listState)
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_title),
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        items = {
            item(key = "appearance") {
                SettingsEntryRow(
                    title = stringResource(R.string.settings_section_appearance),
                    subtitle =
                        stringResource(
                            R.string.settings_appearance_subtitle,
                            stringResource(themeModeLabelRes(state.themeMode)),
                            stringResource(themeStyleLabelRes(state.themeStyle)),
                        ),
                    icon = MaiIcons.Domain.theme,
                    tag = SettingsTestTags.APPEARANCE_ROW,
                    onClick = { callbacks.onNavigate(AppearanceSettings) },
                )
            }
            item(key = "language") {
                SettingsEntryRow(
                    title = stringResource(R.string.settings_section_language),
                    subtitle = stringResource(languageLabelRes(state.localeTags)),
                    icon = MaiIcons.Domain.language,
                    tag = SettingsTestTags.LANGUAGE_ROW,
                    onClick = { callbacks.onNavigate(LanguageSettings) },
                )
            }
            item(key = "app-lock") {
                SettingsEntryRow(
                    title = stringResource(R.string.settings_section_app_lock),
                    subtitle =
                        stringResource(
                            if (state.appLockEnabled) {
                                R.string.settings_app_lock_state_on
                            } else {
                                R.string.settings_app_lock_state_off
                            },
                        ),
                    icon = MaiIcons.Domain.lock,
                    tag = SettingsTestTags.APP_LOCK_ROW,
                    onClick = { callbacks.onNavigate(AppLockSettings) },
                )
            }
            item(key = "realtime") {
                SettingsEntryRow(
                    title = stringResource(R.string.settings_section_realtime),
                    subtitle =
                        stringResource(
                            if (state.realtimeBackgroundKeepAlive) {
                                R.string.settings_realtime_subtitle_on
                            } else {
                                R.string.settings_realtime_subtitle_off
                            },
                        ),
                    icon = MaiIcons.Domain.connection,
                    tag = SettingsTestTags.REALTIME_ROW,
                    onClick = { callbacks.onNavigate(RealtimeSettings) },
                )
            }
            item(key = "developer-tools") {
                SettingsEntryRow(
                    title = stringResource(R.string.settings_developer_tools),
                    subtitle = stringResource(R.string.settings_developer_tools_section),
                    icon = MaiIcons.Navigation.settings,
                    tag = SettingsTestTags.DEVELOPER_TOOLS_ROW,
                    onClick = { callbacks.onNavigate(DeveloperTools) },
                )
            }
        },
    )
}

/** 一个设置入口；标题、当前取值与进入下一层的箭头。 */
@Composable
private fun SettingsEntryRow(
    title: String,
    subtitle: String,
    icon: MaiIconRef,
    tag: String,
    onClick: () -> Unit,
) {
    MaiListRow(
        title = title,
        subtitle = subtitle,
        leading = { MaiIcon(ref = icon, contentDescription = null) },
        trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
        onClick = onClick,
        modifier =
            Modifier
                .padding(horizontal = MaiSpacing.page)
                .testTag(tag),
    )
}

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

@MaiPreviews
@Composable
private fun SettingsScreenPreview() {
    MaiPreviewSurface {
        SettingsScreen(state = settingsSampleState(), callbacks = PreviewCallbacks, onBack = {})
    }
}

@MaiPreviews
@Composable
private fun SettingsScreenLockedPreview() {
    MaiPreviewSurface {
        SettingsScreen(state = settingsSampleState(appLockEnabled = true), callbacks = PreviewCallbacks, onBack = {})
    }
}

package io.github.chinokou.maipanel.feature.panel.settings.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.coreRangeText

/**
 * 关于页（docs/ARCHITECTURE.md §11.5）。
 *
 * 以信息卡片展示应用版本与 Core 兼容区间，并在资源卡片内集中提供项目文档外部链接与开源许可入口。
 */
@Composable
internal fun AboutScreen(
    versionText: String,
    coreRangeText: String,
    onBack: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDeveloperTools: () -> Unit = {},
) {
    val linkOpener: LinkOpener = LocalLinkOpener.current
    var linkFeedback: LinkResult? by remember { mutableStateOf(null) }
    val docsUrl: String = stringResource(R.string.settings_about_docs_url)

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_about_title),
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
            item(key = "about-app-info") {
                MaiCard(
                    title = stringResource(R.string.settings_about_section_app),
                    subtitle = stringResource(R.string.settings_about_hero_desc),
                    icon = MaiIcons.Navigation.settings,
                    headerTrailing = {
                        MaiTag(
                            text = stringResource(R.string.settings_about_build_tag),
                            tone = MaiTagTone.Status(MaiStatus.Info),
                        )
                    },
                    accentColor = MaiColor.accent,
                ) {
                    MaiKeyValueRow(
                        label = stringResource(R.string.settings_about_version_label),
                        value = versionText,
                        monospaceValue = true,
                    )
                    MaiDivider()
                    MaiKeyValueRow(
                        label = stringResource(R.string.settings_about_core_range_label),
                        value = coreRangeText,
                        monospaceValue = true,
                    )
                }
            }

            item(key = "about-resources") {
                MaiCard(title = stringResource(R.string.settings_about_resources_title)) {
                    MaiListRow(
                        title = stringResource(R.string.settings_about_docs_label),
                        subtitle = stringResource(R.string.settings_about_docs_subtitle),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Domain.config,
                                size = MaiIconBadgeSize.Small,
                                tone = MaiIconBadgeTone.Neutral,
                            )
                        },
                        trailing = {
                            MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null)
                        },
                        onClick = { linkFeedback = linkOpener.open(docsUrl) },
                        modifier = Modifier.testTag(SettingsTestTags.ABOUT_DOCS_ROW),
                    )
                    if (linkFeedback == LinkResult.NoBrowser) {
                        MaiBanner(
                            title = stringResource(R.string.settings_about_link_no_browser),
                            status = MaiStatus.Warning,
                            modifier = Modifier.padding(vertical = MaiSpacing.field),
                        )
                    } else if (linkFeedback == LinkResult.Unsupported) {
                        MaiBanner(
                            title = stringResource(R.string.settings_about_link_unsupported),
                            status = MaiStatus.Warning,
                            modifier = Modifier.padding(vertical = MaiSpacing.field),
                        )
                    }
                    MaiDivider()
                    MaiListRow(
                        title = stringResource(R.string.settings_about_license_label),
                        subtitle = stringResource(R.string.settings_about_license_subtitle),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Domain.plugins,
                                size = MaiIconBadgeSize.Small,
                                tone = MaiIconBadgeTone.Accent,
                            )
                        },
                        trailing = {
                            MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null)
                        },
                        onClick = onOpenLicense,
                        modifier = Modifier.testTag(SettingsTestTags.LICENSE_ROW),
                    )
                }
            }

            item(key = "about-developer-tools") {
                MaiCard(title = stringResource(R.string.settings_about_diagnostics_title)) {
                    MaiListRow(
                        title = stringResource(R.string.dev_tools_title),
                        subtitle = stringResource(R.string.dev_tools_entry_subtitle),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Domain.expert,
                                size = MaiIconBadgeSize.Small,
                                tone = MaiIconBadgeTone.Domain(MaiDomain.Monitor),
                            )
                        },
                        trailing = {
                            MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null)
                        },
                        onClick = onOpenDeveloperTools,
                        modifier = Modifier.testTag(SettingsTestTags.ABOUT_DEVELOPER_TOOLS_ROW),
                    )
                }
            }
        }
    }
}

@MaiPreviews
@Composable
private fun AboutScreenPreview() {
    val opener: LinkOpener = remember { LinkOpener { LinkResult.Opened } }
    CompositionLocalProvider(LocalLinkOpener provides opener) {
        MaiPreviewSurface {
            AboutScreen(
                versionText = "1.0.0（1）",
                coreRangeText = coreRangeText(),
                onBack = {},
                onOpenLicense = {},
            )
        }
    }
}

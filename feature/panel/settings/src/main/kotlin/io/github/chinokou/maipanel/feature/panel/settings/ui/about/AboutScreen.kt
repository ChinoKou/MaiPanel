package io.github.chinokou.maipanel.feature.panel.settings.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadge
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiIconBadgeTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiInlineFeedbackStrip
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags
import io.github.chinokou.maipanel.feature.panel.settings.ui.settings.coreRangeText

/**
 * 关于页（docs/ARCHITECTURE.md §11.5）。
 *
 * 顶部以单张应用信息卡承载品牌标识、下沉规格信息与检查更新按钮；
 * 下方合并为统一列表卡承载项目文档、开源许可与开发者工具入口。
 */
@Composable
internal fun AboutScreen(
    versionText: String,
    coreRangeText: String,
    onBack: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDeveloperTools: () -> Unit = {},
    checkingUpdate: Boolean = false,
    updateUpToDate: Boolean = false,
    updateFailedMessage: String? = null,
    onCheckUpdate: () -> Unit = {},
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
            contentPadding = PaddingValues(horizontal = MaiSpacing.page, vertical = MaiSpacing.field),
            verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
        ) {
            item(key = "about-app-info") {
                MaiCard(
                    accentColor = MaiColor.accent,
                    contentSpacing = MaiSpacing.field,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
                    ) {
                        MaiIconBadge(
                            icon = MaiIcons.Navigation.settings,
                            size = MaiIconBadgeSize.Large,
                            tone = MaiIconBadgeTone.Accent,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            MaiText(
                                text = stringResource(R.string.settings_about_app_name),
                                role = MaiTextRole.Title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MaiText(
                                text = stringResource(R.string.settings_about_hero_desc),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    MaiRecessedCard(
                        contentPadding = PaddingValues(horizontal = MaiSpacing.field, vertical = MaiSpacing.inline),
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

                    if (!updateFailedMessage.isNullOrBlank()) {
                        MaiInlineFeedbackStrip(
                            text = updateFailedMessage,
                            status = MaiStatus.Danger,
                            highlight = MaiHighlightState.Error,
                        )
                    } else if (updateUpToDate) {
                        MaiInlineFeedbackStrip(
                            text = stringResource(R.string.settings_about_check_update_up_to_date),
                            status = MaiStatus.Success,
                            highlight = MaiHighlightState.Success,
                            useStatusLed = true,
                        )
                    }

                    MaiButton(
                        text =
                            stringResource(
                                when {
                                    checkingUpdate -> R.string.settings_about_check_update_checking
                                    !updateFailedMessage.isNullOrBlank() -> R.string.settings_about_check_update_retry
                                    else -> R.string.settings_about_check_update_label
                                },
                            ),
                        onClick = onCheckUpdate,
                        style = MaiButtonStyle.Secondary,
                        size = MaiButtonSize.Medium,
                        loading = checkingUpdate,
                        icon = if (!updateFailedMessage.isNullOrBlank()) MaiIcons.Action.refresh else MaiIcons.Action.download,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag(SettingsTestTags.ABOUT_CHECK_UPDATE_ROW),
                    )
                }
            }

            item(key = "about-entries") {
                MaiCard(
                    contentPadding = PaddingValues(vertical = MaiSpacing.inline / 2),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_about_docs_label),
                        subtitle = stringResource(R.string.settings_about_docs_subtitle),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Domain.config,
                                size = MaiIconBadgeSize.Medium,
                                tone = MaiIconBadgeTone.Neutral,
                            )
                        },
                        trailing = {
                            MaiIcon(
                                ref = MaiIcons.Navigation.forward,
                                contentDescription = null,
                                tint = MaiColor.contentSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = { linkFeedback = linkOpener.open(docsUrl) },
                        modifier = Modifier.testTag(SettingsTestTags.ABOUT_DOCS_ROW),
                    )
                    if (linkFeedback == LinkResult.NoBrowser || linkFeedback == LinkResult.Unsupported) {
                        MaiInlineFeedbackStrip(
                            text =
                                stringResource(
                                    if (linkFeedback == LinkResult.NoBrowser) {
                                        R.string.settings_about_link_no_browser
                                    } else {
                                        R.string.settings_about_link_unsupported
                                    },
                                ),
                            status = MaiStatus.Warning,
                            modifier = Modifier.padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.inline),
                        )
                    }
                    MaiDivider(horizontalInset = MaiSpacing.page)
                    MaiListRow(
                        title = stringResource(R.string.settings_about_license_label),
                        subtitle = stringResource(R.string.settings_about_license_subtitle),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Domain.plugins,
                                size = MaiIconBadgeSize.Medium,
                                tone = MaiIconBadgeTone.Accent,
                            )
                        },
                        trailing = {
                            MaiIcon(
                                ref = MaiIcons.Navigation.forward,
                                contentDescription = null,
                                tint = MaiColor.contentSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = onOpenLicense,
                        modifier = Modifier.testTag(SettingsTestTags.LICENSE_ROW),
                    )
                    MaiDivider(horizontalInset = MaiSpacing.page)
                    MaiListRow(
                        title = stringResource(R.string.dev_tools_title),
                        subtitle = stringResource(R.string.dev_tools_entry_subtitle),
                        leading = {
                            MaiIconBadge(
                                icon = MaiIcons.Domain.expert,
                                size = MaiIconBadgeSize.Medium,
                                tone = MaiIconBadgeTone.Domain(MaiDomain.Monitor),
                            )
                        },
                        trailing = {
                            MaiIcon(
                                ref = MaiIcons.Navigation.forward,
                                contentDescription = null,
                                tint = MaiColor.contentSecondary,
                                modifier = Modifier.size(18.dp),
                            )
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
                versionText = "0.0.1（10000）",
                coreRangeText = coreRangeText(),
                onBack = {},
                onOpenLicense = {},
            )
        }
    }
}

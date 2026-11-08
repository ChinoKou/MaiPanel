package io.github.chinokou.maipanel.feature.settings.ui.about

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags
import io.github.chinokou.maipanel.feature.settings.ui.settings.coreRangeText
import io.github.chinokou.maipanel.feature.settings.ui.settings.versionText

/**
 * 关于页（docs/ARCHITECTURE.md §10.2、§11.2 的详情模板）。
 *
 * 显示应用版本、支持的 Core 版本范围与开源许可入口；项目文档经系统浏览器打开，没有可用浏览器或链接
 * 不受支持时在页面内说明。
 *
 * @param versionText 应用版本。
 * @param coreRangeText 支持的 Core 版本范围。
 * @param onBack 返回设置页。
 * @param onOpenLicense 打开开源许可页。
 * @param modifier 修饰符。
 */
@Composable
internal fun AboutScreen(
    versionText: String,
    coreRangeText: String,
    onBack: () -> Unit,
    onOpenLicense: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val linkOpener: LinkOpener = LocalLinkOpener.current
    var linkFeedback: LinkResult? by remember { mutableStateOf(null) }
    val docsUrl: String = stringResource(R.string.settings_about_docs_url)
    MaiDetailTemplate(
        title = stringResource(R.string.settings_about_title),
        modifier = modifier,
        onBack = onBack,
        sections = {
            item(key = "app-info") {
                MaiSection(
                    title = stringResource(R.string.settings_about_section_app),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_about_version_label),
                        subtitle = versionText,
                    )
                    MaiListRow(
                        title = stringResource(R.string.settings_about_core_range_label),
                        subtitle = coreRangeText,
                    )
                }
            }
            item(key = "legal") {
                MaiSection(
                    title = stringResource(R.string.settings_about_section_legal),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_about_license_label),
                        subtitle = stringResource(R.string.settings_about_license_subtitle),
                        leading = { MaiIcon(ref = MaiIcons.Action.notifications, contentDescription = null) },
                        trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
                        onClick = onOpenLicense,
                        modifier = Modifier.testTag(SettingsTestTags.LICENSE_ROW),
                    )
                }
            }
            item(key = "docs") {
                MaiSection(
                    title = stringResource(R.string.settings_about_section_docs),
                    titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
                ) {
                    MaiListRow(
                        title = stringResource(R.string.settings_about_docs_label),
                        subtitle = stringResource(R.string.settings_about_docs_subtitle),
                        trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
                        onClick = {
                            val result: LinkResult = linkOpener.open(docsUrl)
                            linkFeedback = result.takeIf { opened -> opened != LinkResult.Opened }
                        },
                        modifier = Modifier.testTag(SettingsTestTags.ABOUT_DOCS_ROW),
                    )
                    val feedback: LinkResult? = linkFeedback
                    val feedbackText: String? =
                        when (feedback) {
                            LinkResult.NoBrowser -> stringResource(R.string.settings_about_link_no_browser)
                            LinkResult.Unsupported -> stringResource(R.string.settings_about_link_unsupported)
                            LinkResult.Opened, null -> null
                        }
                    if (feedbackText != null) {
                        Spacer(modifier = Modifier.height(MaiSpacing.field))
                        MaiText(
                            text = feedbackText,
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Danger,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MaiSpacing.page)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        },
    )
}

private fun aboutSampleVersionText(): String = versionText(version = AppVersion(name = "MaiPanel", code = 0L))

@Composable
private fun AboutPreviewHost(content: @Composable () -> Unit) {
    val linkOpener: LinkOpener = remember { LinkOpener { LinkResult.Opened } }
    CompositionLocalProvider(LocalLinkOpener provides linkOpener) {
        MaiPreviewSurface { content() }
    }
}

@MaiPreviews
@Composable
private fun AboutScreenPreview() {
    AboutPreviewHost {
        AboutScreen(
            versionText = aboutSampleVersionText(),
            coreRangeText = coreRangeText(),
            onBack = {},
            onOpenLicense = {},
        )
    }
}

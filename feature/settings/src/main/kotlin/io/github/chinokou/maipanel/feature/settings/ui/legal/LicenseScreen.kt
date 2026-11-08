package io.github.chinokou.maipanel.feature.settings.ui.legal

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiCollectionTemplate
import io.github.chinokou.maipanel.feature.settings.R

/**
 * 开源许可页（docs/ARCHITECTURE.md §11.5）。
 *
 * 三类条目：运行时库（按许可分组）、字体与图标集；点开条目显示授权全文。
 *
 * @param state 页面状态。
 * @param onBack 返回关于页。
 * @param onOpenLicenseText 打开一份授权全文。
 * @param modifier 修饰符。
 */
@Composable
internal fun LicenseScreen(
    state: LicensePageUiState,
    onBack: () -> Unit,
    onOpenLicenseText: (textAsset: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiCollectionTemplate(
        title = stringResource(R.string.settings_license_title),
        modifier = modifier,
        onBack = onBack,
        items = {
            if (state.loadFailed) {
                item(key = "license-load-failed") {
                    MaiText(
                        text = stringResource(R.string.settings_license_load_failed),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Danger,
                        modifier = Modifier,
                    )
                }
            }
            item(key = "license-runtime") {
                LicenseSection(
                    title = stringResource(R.string.settings_license_section_runtime),
                    entries = state.runtime,
                    onOpenLicenseText = onOpenLicenseText,
                )
            }
            item(key = "license-fonts") {
                LicenseSection(
                    title = stringResource(R.string.settings_license_section_fonts),
                    entries = state.fonts,
                    onOpenLicenseText = onOpenLicenseText,
                )
            }
            item(key = "license-icons") {
                LicenseSection(
                    title = stringResource(R.string.settings_license_section_icons),
                    entries = state.icons,
                    onOpenLicenseText = onOpenLicenseText,
                )
            }
        },
    )
}

@Composable
private fun LicenseSection(
    title: String,
    entries: List<LegalEntryUi>,
    onOpenLicenseText: (String) -> Unit,
) {
    MaiSection(
        title = title,
        titleModifier = Modifier.padding(horizontal = MaiSpacing.page),
    ) {
        entries.forEach { entry ->
            MaiListRow(
                title = entry.name,
                subtitle = entry.licenseName,
                trailing = { MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null) },
                onClick =
                    if (entry.textAsset.isEmpty()) {
                        null
                    } else {
                        { onOpenLicenseText(entry.textAsset) }
                    },
            )
        }
    }
}

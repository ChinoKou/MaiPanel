package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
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
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.feature.panel.settings.R

/**
 * 开源许可清单页（docs/ARCHITECTURE.md §11.5）。
 *
 * 将运行时依赖库、内置字体与矢量图标集分卡整理，点击任一条目进入对应授权全文查阅页。
 */
@Composable
internal fun LicenseScreen(
    state: LicensePageUiState,
    onBack: () -> Unit,
    onOpenLicenseText: (textAsset: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_license_title),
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
            if (state.loadFailed) {
                item(key = "license-load-failed") {
                    MaiBanner(
                        title = stringResource(R.string.settings_license_load_failed),
                        status = MaiStatus.Danger,
                    )
                }
            } else {
                item(key = "license-hero") {
                    MaiCard(
                        title = stringResource(R.string.settings_license_hero_title),
                        subtitle = stringResource(R.string.settings_license_hero_desc),
                        icon = MaiIcons.Domain.plugins,
                        accentColor = MaiColor.accent,
                    ) {}
                }
                if (state.runtime.isNotEmpty()) {
                    item(key = "license-runtime") {
                        LicenseCategoryCard(
                            title = stringResource(R.string.settings_license_section_runtime),
                            subtitle = stringResource(R.string.settings_license_section_runtime_desc),
                            entries = state.runtime,
                            onOpenLicenseText = onOpenLicenseText,
                        )
                    }
                }
                if (state.fonts.isNotEmpty()) {
                    item(key = "license-fonts") {
                        LicenseCategoryCard(
                            title = stringResource(R.string.settings_license_section_fonts),
                            subtitle = stringResource(R.string.settings_license_section_fonts_desc),
                            entries = state.fonts,
                            onOpenLicenseText = onOpenLicenseText,
                        )
                    }
                }
                if (state.icons.isNotEmpty()) {
                    item(key = "license-icons") {
                        LicenseCategoryCard(
                            title = stringResource(R.string.settings_license_section_icons),
                            subtitle = stringResource(R.string.settings_license_section_icons_desc),
                            entries = state.icons,
                            onOpenLicenseText = onOpenLicenseText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LicenseCategoryCard(
    title: String,
    subtitle: String,
    entries: List<LegalEntryUi>,
    onOpenLicenseText: (String) -> Unit,
) {
    MaiCard(
        title = title,
        subtitle = subtitle,
        headerTrailing = {
            MaiTag(text = entries.size.toString(), tone = MaiTagTone.Neutral)
        },
    ) {
        entries.forEachIndexed { index, entry ->
            MaiListRow(
                title = entry.name,
                subtitle = entry.licenseName,
                trailing = {
                    MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null)
                },
                onClick = { onOpenLicenseText(entry.textAsset) },
            )
            if (index < entries.lastIndex) {
                MaiDivider()
            }
        }
    }
}

@MaiPreviews
@Composable
private fun LicenseScreenPreview() {
    MaiPreviewSurface {
        LicenseScreen(
            state =
                LicensePageUiState(
                    runtime =
                        listOf(
                            LegalEntryUi("12 个构件", "Apache License 2.0", "licenses/apache-2.0.txt"),
                            LegalEntryUi("2 个构件", "MIT License", "licenses/mit.txt"),
                        ),
                    fonts = listOf(LegalEntryUi("JetBrains Mono", "SIL Open Font License 1.1", "licenses/ofl.txt")),
                    icons = listOf(LegalEntryUi("Lucide Icons", "ISC License", "licenses/isc.txt")),
                ),
            onBack = {},
            onOpenLicenseText = {},
        )
    }
}

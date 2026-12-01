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
 * 将形象与字体图标资源、内嵌原生网络组件及运行时第三方开源库分卡展示，点击任一条目进入对应许可详情与全文页。
 */
@Composable
internal fun LicenseScreen(
    state: LicensePageUiState,
    onBack: () -> Unit,
    onOpenLibrary: (libraryId: String) -> Unit,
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
                if (state.assets.isNotEmpty()) {
                    item(key = "license-assets") {
                        LicenseCategoryCard(
                            title = stringResource(R.string.settings_license_section_assets),
                            subtitle = stringResource(R.string.settings_license_section_assets_desc),
                            entries = state.assets,
                            onOpenLibrary = onOpenLibrary,
                        )
                    }
                }
                if (state.nativeLibs.isNotEmpty()) {
                    item(key = "license-native") {
                        LicenseCategoryCard(
                            title = stringResource(R.string.settings_license_section_native),
                            subtitle = stringResource(R.string.settings_license_section_native_desc),
                            entries = state.nativeLibs,
                            onOpenLibrary = onOpenLibrary,
                        )
                    }
                }
                if (state.runtime.isNotEmpty()) {
                    item(key = "license-runtime") {
                        LicenseCategoryCard(
                            title = stringResource(R.string.settings_license_section_runtime),
                            subtitle = stringResource(R.string.settings_license_section_runtime_desc),
                            entries = state.runtime,
                            onOpenLibrary = onOpenLibrary,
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
    onOpenLibrary: (String) -> Unit,
) {
    MaiCard(
        title = title,
        subtitle = subtitle,
        headerTrailing = {
            MaiTag(text = entries.size.toString(), tone = MaiTagTone.Neutral)
        },
    ) {
        entries.forEachIndexed { index, entry ->
            val subtitleText: String =
                buildList {
                    entry.author?.let(::add)
                    entry.version?.let(::add)
                    add(entry.licenseName)
                }.joinToString(separator = " · ")
            MaiListRow(
                title = entry.name,
                subtitle = subtitleText,
                trailing = {
                    MaiIcon(ref = MaiIcons.Navigation.forward, contentDescription = null)
                },
                onClick = { onOpenLibrary(entry.libraryId) },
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
                    assets =
                        listOf(
                            LegalEntryUi(
                                libraryId = "maipanel.asset:maibot-character",
                                name = "麦麦形象",
                                version = "MaiBot",
                                author = "MaiBot 项目团队",
                                licenseName = "MaiBot 麦麦形象来源声明（GNU GPLv3）",
                            ),
                            LegalEntryUi(
                                libraryId = "maipanel.font:jetbrains-mono",
                                name = "JetBrains Mono",
                                version = "OFL-1.1",
                                author = "JetBrains s.r.o.",
                                licenseName = "SIL Open Font License 1.1",
                            ),
                        ),
                    nativeLibs =
                        listOf(
                            LegalEntryUi(
                                libraryId = "maipanel.native:easytier-android-jni",
                                name = "EasyTier Native Library",
                                version = "2.7.1",
                                author = "EasyTier Contributors",
                                licenseName = "GNU Lesser General Public License v3.0",
                            ),
                        ),
                    runtime =
                        listOf(
                            LegalEntryUi(
                                libraryId = "com.squareup.okhttp3:okhttp",
                                name = "OkHttp",
                                version = "5.5.1",
                                author = "Square, Inc.",
                                licenseName = "Apache License 2.0",
                            ),
                        ),
                ),
            onBack = {},
            onOpenLibrary = {},
        )
    }
}

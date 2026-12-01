package io.github.chinokou.maipanel.feature.panel.settings.ui.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiKeyValueRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiTag
import io.github.chinokou.maipanel.core.designsystem.component.MaiTagTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.link.LocalLinkOpener
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/**
 * 开源许可详情与全文页（docs/ARCHITECTURE.md §11.5）。
 */
@Composable
internal fun LicenseTextScreen(
    state: LicenseTextUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val linkOpener: LinkOpener = LocalLinkOpener.current
    val titleText: String =
        when (state) {
            is LicenseTextUiState.Content -> state.name
            LicenseTextUiState.Loading, is LicenseTextUiState.Missing -> stringResource(R.string.settings_license_text_title)
        }

    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = titleText,
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = MaiSpacing.page, vertical = MaiSpacing.section),
        ) {
            when (state) {
                LicenseTextUiState.Loading -> {
                    MaiLoadingState(modifier = Modifier.align(Alignment.Center))
                }

                is LicenseTextUiState.Missing -> {
                    MaiCard(
                        title = stringResource(R.string.settings_license_text_card_title),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                        ) {
                            MaiBanner(
                                title = stringResource(R.string.settings_license_text_missing),
                                status = MaiStatus.Warning,
                            )
                            MaiText(
                                text = state.libraryId,
                                role = MaiTextRole.Code,
                                tone = MaiTextTone.Secondary,
                            )
                            MaiButton(
                                text = stringResource(R.string.settings_license_text_retry),
                                onClick = onRetry,
                                style = MaiButtonStyle.Secondary,
                                size = MaiButtonSize.Small,
                            )
                        }
                    }
                }

                is LicenseTextUiState.Content -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
                    ) {
                        MaiCard(
                            title = stringResource(R.string.settings_license_detail_meta_title),
                            subtitle = state.description,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                state.version?.let { version ->
                                    MaiKeyValueRow(
                                        label = stringResource(R.string.settings_license_detail_version),
                                        value = version,
                                        monospaceValue = true,
                                    )
                                    MaiDivider()
                                }
                                state.author?.let { author ->
                                    MaiKeyValueRow(
                                        label = stringResource(R.string.settings_license_detail_author),
                                        value = author,
                                    )
                                    MaiDivider()
                                }
                                MaiKeyValueRow(
                                    label = stringResource(R.string.settings_license_detail_artifact),
                                    value = state.libraryId,
                                    monospaceValue = true,
                                )
                                state.website?.let { website ->
                                    MaiDivider()
                                    MaiButton(
                                        text = "${stringResource(
                                            R.string.settings_license_detail_website,
                                        )} · ${stringResource(R.string.settings_license_detail_open_link)}",
                                        onClick = { linkOpener.open(website) },
                                        style = MaiButtonStyle.Secondary,
                                        size = MaiButtonSize.Small,
                                    )
                                }
                            }
                        }

                        state.documents.forEachIndexed { index, doc ->
                            MaiCard(
                                title = doc.name,
                                headerTrailing =
                                    doc.spdxId?.let { spdx ->
                                        { MaiTag(text = spdx, tone = MaiTagTone.Neutral) }
                                    },
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                                    doc.url?.let { url ->
                                        MaiButton(
                                            text = stringResource(R.string.settings_license_detail_open_link),
                                            onClick = { linkOpener.open(url) },
                                            style = MaiButtonStyle.Text,
                                            size = MaiButtonSize.Small,
                                        )
                                    }
                                    val body: String? = doc.content
                                    if (body != null) {
                                        MaiSurface(
                                            kind = MaiSurfaceKind.Screen,
                                            shape = MaiShape.field,
                                            modifier = Modifier.fillMaxWidth(),
                                            contentPadding = PaddingValues(MaiSpacing.field),
                                        ) {
                                            SelectionContainer {
                                                MaiText(
                                                    text = body,
                                                    role = MaiTextRole.Code,
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .then(
                                                                if (index == 0) {
                                                                    Modifier.testTag(SettingsTestTags.LICENSE_TEXT_BODY)
                                                                } else {
                                                                    Modifier
                                                                },
                                                            ),
                                                )
                                            }
                                        }
                                    } else {
                                        MaiText(
                                            text = stringResource(R.string.settings_license_detail_no_inline_text),
                                            role = MaiTextRole.Body,
                                            tone = MaiTextTone.Secondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@MaiPreviews
@Composable
private fun LicenseTextScreenPreview() {
    val opener: LinkOpener = remember { LinkOpener { LinkResult.Opened } }
    CompositionLocalProvider(LocalLinkOpener provides opener) {
        MaiPreviewSurface {
            LicenseTextScreen(
                state =
                    LicenseTextUiState.Content(
                        libraryId = "maipanel.asset:maibot-character",
                        name = "麦麦形象",
                        version = "MaiBot",
                        author = "MaiBot 项目团队",
                        description = "应用图标与登录页使用的麦麦形象来自 MaiBot 项目团队。",
                        website = "https://github.com/Mai-with-u/MaiBot",
                        documents =
                            listOf(
                                LicenseDocumentUi(
                                    name = "MaiBot 麦麦形象来源声明（GNU GPLv3）",
                                    spdxId = "GPL-3.0-only",
                                    url = "https://github.com/Mai-with-u/MaiBot",
                                    content = "麦麦形象来自 MaiBot 项目团队，遵循 GNU GPLv3 开源协议。",
                                ),
                            ),
                    ),
                onBack = {},
                onRetry = {},
            )
        }
    }
}

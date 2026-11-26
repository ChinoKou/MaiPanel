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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.MaiTopBar
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurface
import io.github.chinokou.maipanel.core.designsystem.material.MaiSurfaceKind
import io.github.chinokou.maipanel.core.designsystem.token.MaiShape
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.settings.R
import io.github.chinokou.maipanel.feature.panel.settings.ui.SettingsTestTags

/**
 * 开源许可全文页（docs/ARCHITECTURE.md §11.5、§11.6）。
 *
 * 将授权声明文本装入下沉屏幕材质容器中支持自由选词复制；文件缺失时展示本地异常提示与重试动作。
 */
@Composable
internal fun LicenseTextScreen(
    state: LicenseTextUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiScaffold(
        modifier = modifier,
        topBar = {
            MaiTopBar(
                title = stringResource(R.string.settings_license_text_title),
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
                                text = state.textAsset,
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
                        MaiCard(title = stringResource(R.string.settings_license_text_card_title)) {
                            MaiSurface(
                                kind = MaiSurfaceKind.Screen,
                                shape = MaiShape.field,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(MaiSpacing.field),
                            ) {
                                SelectionContainer {
                                    MaiText(
                                        text = state.text,
                                        role = MaiTextRole.Code,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .testTag(SettingsTestTags.LICENSE_TEXT_BODY),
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

@MaiPreviews
@Composable
private fun LicenseTextScreenPreview() {
    MaiPreviewSurface {
        LicenseTextScreen(
            state = LicenseTextUiState.Content("Apache License\nVersion 2.0, January 2004"),
            onBack = {},
            onRetry = {},
        )
    }
}

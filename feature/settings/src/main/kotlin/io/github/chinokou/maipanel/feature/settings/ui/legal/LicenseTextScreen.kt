package io.github.chinokou.maipanel.feature.settings.ui.legal

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiEmptyState
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.settings.R
import io.github.chinokou.maipanel.feature.settings.ui.SettingsTestTags

/**
 * 许可全文页（docs/ARCHITECTURE.md §11.5、§11.9 第 5 条）。
 *
 * 文本按等宽字体显示，长文本随页面滚动；assets 缺少这份文本时显示本机文件缺失与重试。
 *
 * @param state 许可全文的状态。
 * @param onBack 返回许可页。
 * @param onRetry 重新读取。
 * @param modifier 修饰符。
 */
@Composable
internal fun LicenseTextScreen(
    state: LicenseTextUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaiDetailTemplate(
        title = stringResource(R.string.settings_license_text_title),
        modifier = modifier,
        onBack = onBack,
        sections = {
            item(key = "license-text") {
                when (state) {
                    LicenseTextUiState.Loading -> {
                        MaiLoadingState()
                    }

                    is LicenseTextUiState.Content -> {
                        MaiText(
                            text = state.text,
                            role = MaiTextRole.Code,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MaiSpacing.page)
                                    .testTag(SettingsTestTags.LICENSE_TEXT_BODY),
                        )
                    }

                    is LicenseTextUiState.Missing -> {
                        MaiEmptyState(
                            title = stringResource(R.string.settings_license_text_missing),
                            description = state.textAsset,
                            actionLabel = stringResource(R.string.settings_license_text_retry),
                            onAction = onRetry,
                        )
                    }
                }
            }
        },
    )
}

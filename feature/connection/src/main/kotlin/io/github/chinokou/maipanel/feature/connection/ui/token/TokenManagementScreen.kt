package io.github.chinokou.maipanel.feature.connection.ui.token

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.risk.LocalUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.PreviewUnlockGate
import io.github.chinokou.maipanel.core.ui.risk.RiskAction
import io.github.chinokou.maipanel.core.ui.risk.RiskConfirmation
import io.github.chinokou.maipanel.core.ui.risk.rememberRiskConfirmation
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.domain.TokenRejection
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.credential.CredentialReveal

/**
 * 访问令牌管理页（docs/ARCHITECTURE.md §6.3 第 5 条、§9.2、§11.7）。
 *
 * 三个操作都经 [RiskConfirmation]：修改令牌是不可撤销写入，显示确认面板；重新生成与重置首次配置是
 * 破坏性操作，应用锁开启时先要求解锁。整个页面包在 `SecureWindow` 中。重新生成成功后整页显示凭证，
 * 用户确认已保存后回到令牌管理。
 *
 * @param state 页面状态。
 * @param issuedCredential 需要展示的令牌；非空时整页显示凭证。
 * @param onNewTokenEdited 令牌输入发生变化。
 * @param onChangeToken 提交新令牌的原始文本。
 * @param onRegenerateToken 重新生成。
 * @param onResetTokenChange 切换重置时是否换新令牌。
 * @param onResetSetup 重置首次配置。
 * @param onCredentialSaved 确认凭证已保存。
 * @param onDismissFeedback 关闭提示。
 * @param onBack 返回。
 * @param modifier 修饰符。
 */
@Composable
internal fun TokenManagementScreen(
    state: TokenManagementUiState,
    issuedCredential: Secret?,
    onNewTokenEdited: () -> Unit,
    onChangeToken: (String) -> Unit,
    onRegenerateToken: () -> Unit,
    onResetTokenChange: (Boolean) -> Unit,
    onResetSetup: () -> Unit,
    onCredentialSaved: () -> Unit,
    onDismissFeedback: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SecureWindow {
        if (issuedCredential != null) {
            CredentialReveal(secret = issuedCredential, onSaved = onCredentialSaved, modifier = modifier)
            return@SecureWindow
        }
        val tokenState: TextFieldState = remember { TextFieldState() }
        val confirmation: RiskConfirmation = rememberRiskConfirmation()
        val changeAction: RiskAction =
            riskAction(
                level = MaiRiskLevel.Irreversible,
                title = R.string.connection_token_change_title,
                summary = R.string.connection_token_change_body,
                confirmLabel = R.string.connection_token_change_action,
            )
        val regenerateAction: RiskAction =
            riskAction(
                level = MaiRiskLevel.Destructive,
                title = R.string.connection_token_regenerate_title,
                summary = R.string.connection_token_regenerate_body,
                confirmLabel = R.string.connection_token_regenerate_action,
            )
        val resetAction: RiskAction =
            riskAction(
                level = MaiRiskLevel.Destructive,
                title = R.string.connection_token_reset_title,
                summary =
                    if (state.resetToken) {
                        R.string.connection_token_reset_with_token_note
                    } else {
                        R.string.connection_token_reset_body
                    },
                confirmLabel = R.string.connection_token_reset_action,
            )
        // 输入变化时清除上一次的预校验提示；MaiSecretField 的内部状态只能这样观察。
        LaunchedEffect(tokenState) {
            snapshotFlow { tokenState.text }.collect { onNewTokenEdited() }
        }
        MaiDetailTemplate(
            title = stringResource(R.string.connection_token_title),
            modifier = modifier,
            onBack = onBack,
            summary = {
                MaiText(
                    text = state.displayName.orEmpty(),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            },
            sections = {
                item {
                    MaiSubmitFeedback(state = state.submitState, onDismiss = onDismissFeedback)
                }
                item {
                    OperationResult(state = state.lastOperation)
                }
                item {
                    MaiSection(title = stringResource(R.string.connection_token_change_title)) {
                        MaiText(
                            text = stringResource(R.string.connection_token_change_body),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                        MaiSecretField(
                            state = tokenState,
                            label = stringResource(R.string.connection_token_new_label),
                            errorText = state.newTokenError?.let { reason -> stringResource(reason.textResource()) },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiButton(
                                text = stringResource(R.string.connection_token_change_action),
                                onClick = {
                                    if (tokenState.text.isNotEmpty()) {
                                        confirmation.request(
                                            action = changeAction,
                                            onConfirmed = { onChangeToken(tokenState.text.toString()) },
                                        )
                                    }
                                },
                                enabled = tokenState.text.isNotEmpty(),
                                modifier = Modifier.testTag(ConnectionTestTags.TOKEN_CHANGE),
                            )
                        }
                    }
                }
                item {
                    MaiSection(title = stringResource(R.string.connection_token_regenerate_title)) {
                        MaiText(
                            text = stringResource(R.string.connection_token_regenerate_body),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                        MaiButton(
                            text = stringResource(R.string.connection_token_regenerate_action),
                            onClick = {
                                confirmation.request(action = regenerateAction, onConfirmed = onRegenerateToken)
                            },
                            style = MaiButtonStyle.Secondary,
                            modifier = Modifier.testTag(ConnectionTestTags.TOKEN_REGENERATE),
                        )
                    }
                }
                item {
                    MaiSection(title = stringResource(R.string.connection_token_reset_title)) {
                        MaiText(
                            text = stringResource(R.string.connection_token_reset_body),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
                            MaiButton(
                                text = stringResource(R.string.connection_token_reset_keep),
                                onClick = { onResetTokenChange(false) },
                                style =
                                    if (state.resetToken) {
                                        MaiButtonStyle.Secondary
                                    } else {
                                        MaiButtonStyle.Primary
                                    },
                            )
                            MaiButton(
                                text = stringResource(R.string.connection_token_reset_with_token),
                                onClick = { onResetTokenChange(true) },
                                style =
                                    if (state.resetToken) {
                                        MaiButtonStyle.Primary
                                    } else {
                                        MaiButtonStyle.Secondary
                                    },
                            )
                        }
                        if (state.resetToken) {
                            MaiText(
                                text = stringResource(R.string.connection_token_reset_with_token_note),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Danger,
                            )
                        }
                        MaiButton(
                            text = stringResource(R.string.connection_token_reset_action),
                            onClick = { confirmation.request(action = resetAction, onConfirmed = onResetSetup) },
                            style = MaiButtonStyle.Secondary,
                        )
                    }
                }
            },
        )
        confirmation.Host()
    }
}

/** 由文案资源构造风险动作；资源在组合内解析，回调里只使用结果。 */
@Composable
private fun riskAction(
    level: MaiRiskLevel,
    title: Int,
    summary: Int,
    confirmLabel: Int,
): RiskAction =
    RiskAction(
        level = level,
        title = stringResource(title),
        summary = stringResource(summary),
        confirmLabel = stringResource(confirmLabel),
    )

@Composable
private fun OperationResult(state: TokenOperationUi?) {
    val message: String =
        when (state) {
            null -> {
                return
            }

            TokenOperationUi.ChangeToken -> {
                stringResource(R.string.connection_token_change_success)
            }

            TokenOperationUi.Regenerate -> {
                stringResource(R.string.connection_token_regenerate_success)
            }

            TokenOperationUi.ResetSetup -> {
                stringResource(R.string.connection_token_reset_success)
            }
        }
    Column(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiText(
            text = message,
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Content,
        )
    }
}

/** 预校验原因对应的文案资源。 */
private fun TokenRejection.textResource(): Int =
    when (this) {
        TokenRejection.TooShort -> R.string.connection_token_error_too_short
        TokenRejection.MissingUppercase -> R.string.connection_token_error_missing_uppercase
        TokenRejection.MissingLowercase -> R.string.connection_token_error_missing_lowercase
        TokenRejection.MissingSpecial -> R.string.connection_token_error_missing_special
        TokenRejection.NotCookieSafe -> R.string.connection_token_error_not_cookie_safe
    }

@MaiPreviews
@Composable
private fun TokenManagementScreenPreview() {
    // 预览没有应用外壳，用预览解锁入口满足确认流程对 LocalUnlockGate 的读取。
    CompositionLocalProvider(LocalUnlockGate provides PreviewUnlockGate) {
        MaiPreviewSurface {
            TokenManagementScreen(
                state = TokenManagementUiState(displayName = "家里的 MaiBot", resetToken = true),
                issuedCredential = null,
                onNewTokenEdited = {},
                onChangeToken = {},
                onRegenerateToken = {},
                onResetTokenChange = {},
                onResetSetup = {},
                onCredentialSaved = {},
                onDismissFeedback = {},
                onBack = {},
            )
        }
    }
}

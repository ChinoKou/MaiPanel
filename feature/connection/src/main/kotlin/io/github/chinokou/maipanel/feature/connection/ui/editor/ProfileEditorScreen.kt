package io.github.chinokou.maipanel.feature.connection.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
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
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiSection
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.connection.domain.TokenRejection
import io.github.chinokou.maipanel.feature.connection.domain.TokenRules
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.ConnectionMaintenanceState
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.MaintenanceAction
import io.github.chinokou.maipanel.feature.connection.ui.maintenance.MaintenanceFeedback
import io.github.chinokou.maipanel.feature.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.connection.ui.model.ConnectionTestUi
import io.github.chinokou.maipanel.feature.connection.ui.model.CoreSupportUi

/** 实例编辑页的维护动作回调；由 Route 接到稳定维护控制器。 */
internal class MaintenanceCallbacks(
    val onUpdateServerToken: (Secret) -> Unit,
    val onRegenerateServerToken: () -> Unit,
    val onResetSetupWizard: () -> Unit,
    val onRetryLocalSave: () -> Unit,
    val onReconnect: () -> Unit,
    val onDismiss: () -> Unit,
    val onContinueWizard: () -> Unit,
)

/**
 * 实例编辑页（docs/ARCHITECTURE.md §6.1 第 2 条、§6.3 第 5 条、§6.7、§11.2 的编辑器模板）。
 *
 * 连接信息包含名称、地址与访问令牌，令牌输入是安全输入，明文不进入页面状态；"测试连接"处理未保存的
 * 输入，证书不受信任时在要点区显示指纹与名称。服务器维护区在正在编辑当前实例且会话 `Ready`、连接信息
 * 已保存时提供三项操作；配置待完成时只提供"继续配置向导"。删除集中在页面底部。
 *
 * @param state 页面状态。
 * @param callbacks 维护动作回调。
 * @param onAddressChange 地址输入变化。
 * @param onDisplayNameChange 显示名称输入变化。
 * @param onTest 测试连接。
 * @param onSave 保存；参数为新填的连接令牌，为空表示保留已保存的值。
 * @param onDiscard 放弃并返回。
 * @param onRetryCredentialSave 重试写入本机凭证。
 * @param onDelete 请求删除。
 * @param onConfirmCleartext 确认明文连接。
 * @param onDismissCleartext 取消明文确认。
 * @param onConfirmCertificate 确认证书指纹。
 * @param onConfirmDelete 确认删除。
 * @param onDismissDelete 取消删除。
 * @param onDismissFeedback 关闭提示。
 * @param modifier 修饰符。
 */
@Composable
internal fun ProfileEditorScreen(
    state: ProfileEditorUiState,
    callbacks: MaintenanceCallbacks,
    onAddressChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onTest: () -> Unit,
    onSave: (Secret?) -> Unit,
    onDiscard: () -> Unit,
    onRetryCredentialSave: () -> Unit,
    onDelete: () -> Unit,
    onConfirmCleartext: () -> Unit,
    onDismissCleartext: () -> Unit,
    onConfirmCertificate: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.loading) {
        MaiLoadingState(modifier = modifier)
        return
    }
    val connectionToken: TextFieldState = rememberTextFieldState()
    val serverToken: TextFieldState = rememberTextFieldState()
    var connectionTokenError: TokenRejection? by remember { mutableStateOf(null) }
    var serverTokenError: TokenRejection? by remember { mutableStateOf(null) }
    var pendingMaintenance: MaintenanceAction? by remember { mutableStateOf(null) }
    val certificate: CertificateUi? = (state.testResult as? ConnectionTestUi.UntrustedCertificate)?.certificate
    SecureWindow {
        MaiEditorTemplate(
            title = stringResource(if (state.isNew) R.string.connection_editor_title_new else R.string.connection_editor_title_edit),
            saveState = state.submitState,
            dirty = state.dirty,
            saveLabel = stringResource(if (state.isNew) R.string.connection_action_save_and_connect else R.string.connection_action_save),
            onSave = {
                val text: String = connectionToken.text.toString()
                val rejection: TokenRejection? = if (text.isEmpty()) null else TokenRules.validateConnectionToken(text)
                connectionTokenError = rejection
                if (rejection == null) {
                    onSave(if (text.isEmpty()) null else Secret.of(text))
                }
            },
            onDiscard = onDiscard,
            modifier = modifier,
            diff = if (certificate == null) null else ({ CertificatePanel(certificate = certificate, onConfirm = onConfirmCertificate) }),
            editor = {
                ConnectionSection(
                    state = state,
                    connectionToken = connectionToken,
                    connectionTokenError = connectionTokenError,
                    onAddressChange = onAddressChange,
                    onDisplayNameChange = onDisplayNameChange,
                    onTest = onTest,
                    onDismissFeedback = onDismissFeedback,
                    onRetryCredentialSave = onRetryCredentialSave,
                )
                MaintenanceSection(
                    state = state,
                    serverToken = serverToken,
                    serverTokenError = serverTokenError,
                    onRequestAction = { action ->
                        if (action == MaintenanceAction.UpdateServerToken) {
                            val text: String = serverToken.text.toString()
                            val rejection: TokenRejection? = TokenRules.validateServerToken(text)
                            serverTokenError = rejection
                            if (rejection == null) {
                                pendingMaintenance = action
                            }
                        } else {
                            pendingMaintenance = action
                        }
                    },
                    callbacks = callbacks,
                )
                DeleteSection(state = state, onDelete = onDelete)
            },
        )
    }
    if (state.pendingCleartext) {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Irreversible,
            title = stringResource(R.string.connection_editor_cleartext_title),
            summary = stringResource(R.string.connection_editor_cleartext_body),
            confirmLabel = stringResource(R.string.connection_editor_cleartext_confirm),
            onConfirm = onConfirmCleartext,
            onDismiss = onDismissCleartext,
        )
    }
    val action: MaintenanceAction? = pendingMaintenance
    if (action != null) {
        MaintenanceConfirmPanel(
            action = action,
            state = state,
            onConfirm = {
                pendingMaintenance = null
                when (action) {
                    MaintenanceAction.UpdateServerToken -> callbacks.onUpdateServerToken(Secret.of(serverToken.text.toString()))
                    MaintenanceAction.RegenerateServerToken -> callbacks.onRegenerateServerToken()
                    MaintenanceAction.ResetSetup -> callbacks.onResetSetupWizard()
                }
            },
            onDismiss = { pendingMaintenance = null },
        )
    }
    if (state.showDeleteConfirmation) {
        MaiConfirmPanel(
            riskLevel = MaiRiskLevel.Irreversible,
            title = stringResource(R.string.connection_profile_delete_title),
            summary = stringResource(R.string.connection_profile_delete_summary),
            confirmLabel = stringResource(R.string.connection_profile_delete_confirm),
            onConfirm = onConfirmDelete,
            onDismiss = onDismissDelete,
        )
    }
}

/** 连接信息：名称、地址、访问令牌与测试连接。 */
@Composable
private fun ConnectionSection(
    state: ProfileEditorUiState,
    connectionToken: TextFieldState,
    connectionTokenError: TokenRejection?,
    onAddressChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onTest: () -> Unit,
    onDismissFeedback: () -> Unit,
    onRetryCredentialSave: () -> Unit,
) {
    MaiSection(title = stringResource(R.string.connection_editor_section_connection)) {
        MaiTextField(
            value = state.address,
            onValueChange = onAddressChange,
            label = stringResource(R.string.connection_editor_address),
            helperText = stringResource(R.string.connection_editor_address_helper),
            errorText = state.addressError?.let { error -> stringResource(error.textResource()) },
            modifier = Modifier.testTag(ConnectionTestTags.EDITOR_ADDRESS),
        )
        MaiTextField(
            value = state.displayName,
            onValueChange = onDisplayNameChange,
            label = stringResource(R.string.connection_editor_display_name),
            helperText = stringResource(R.string.connection_editor_display_name_helper),
            errorText =
                state.displayNameError?.let {
                    stringResource(R.string.connection_editor_error_name_too_long)
                },
        )
        MaiSecretField(
            state = connectionToken,
            label = stringResource(R.string.connection_editor_token),
            errorText = connectionTokenError?.textResource()?.let { resource -> stringResource(resource) },
            modifier = Modifier.testTag(ConnectionTestTags.EDITOR_TOKEN),
        )
        MaiText(
            text =
                stringResource(
                    if (state.hasSavedToken) {
                        R.string.connection_editor_token_saved
                    } else {
                        R.string.connection_editor_token_required
                    },
                ),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiButton(
            text = stringResource(R.string.connection_editor_test),
            onClick = onTest,
            style = MaiButtonStyle.Secondary,
            loading = state.testState == SubmitState.Submitting,
            modifier = Modifier.testTag(ConnectionTestTags.EDITOR_TEST),
        )
        TestResultText(result = state.testResult)
        MaiSubmitFeedback(state = state.testState, onDismiss = onDismissFeedback)
        if (state.localWriteFailed) {
            MaiText(
                text = stringResource(R.string.connection_editor_local_write_failed),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (state.credentialNotSaved) {
            MaiText(
                text = stringResource(R.string.connection_editor_credential_not_saved),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Danger,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag(ConnectionTestTags.EDITOR_CREDENTIAL_NOT_SAVED),
            )
            MaiButton(
                text = stringResource(R.string.connection_action_retry_save),
                onClick = onRetryCredentialSave,
                style = MaiButtonStyle.Secondary,
                modifier = Modifier.testTag(ConnectionTestTags.EDITOR_RETRY_CREDENTIAL),
            )
        }
    }
}

/** 服务器维护区：三项操作或不可用说明。 */
@Composable
private fun MaintenanceSection(
    state: ProfileEditorUiState,
    serverToken: TextFieldState,
    serverTokenError: TokenRejection?,
    onRequestAction: (MaintenanceAction) -> Unit,
    callbacks: MaintenanceCallbacks,
) {
    val maintenance: ConnectionMaintenanceState = state.maintenance ?: return
    if (!state.editingCurrentProfile) {
        return
    }
    val blocked: MaintenanceBlockedReason? = maintenanceBlockedReason(state)
    MaiSection(title = stringResource(R.string.connection_editor_section_maintenance)) {
        if (blocked != null) {
            MaiText(
                text = stringResource(blocked.textResource()),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
                modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_BLOCKED),
            )
            if (blocked == MaintenanceBlockedReason.SetupRequired) {
                MaiButton(
                    text = stringResource(R.string.connection_action_continue_setup),
                    onClick = callbacks.onContinueWizard,
                    modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_CONTINUE_SETUP),
                )
            }
            MaintenanceFeedbackBlock(state = maintenance, callbacks = callbacks)
            return@MaiSection
        }
        MaiSecretField(
            state = serverToken,
            label = stringResource(R.string.connection_maintenance_token_label),
            errorText = serverTokenError?.textResource()?.let { resource -> stringResource(resource) },
            modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_TOKEN),
        )
        MaiText(
            text = stringResource(R.string.connection_maintenance_token_helper),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        val submitting: Boolean = maintenance.submitting
        MaiButton(
            text = stringResource(R.string.connection_action_update_server_token),
            onClick = { onRequestAction(MaintenanceAction.UpdateServerToken) },
            style = MaiButtonStyle.Secondary,
            enabled = !submitting,
            loading = submitting && maintenance.action == MaintenanceAction.UpdateServerToken,
            modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_UPDATE),
        )
        MaiButton(
            text = stringResource(R.string.connection_action_regenerate_server_token),
            onClick = { onRequestAction(MaintenanceAction.RegenerateServerToken) },
            style = MaiButtonStyle.Secondary,
            enabled = !submitting,
            loading = submitting && maintenance.action == MaintenanceAction.RegenerateServerToken,
            modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_REGENERATE),
        )
        MaiButton(
            text = stringResource(R.string.connection_action_rerun_setup),
            onClick = { onRequestAction(MaintenanceAction.ResetSetup) },
            style = MaiButtonStyle.Secondary,
            enabled = !submitting,
            loading = submitting && maintenance.action == MaintenanceAction.ResetSetup,
            modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_RESET),
        )
        MaintenanceFeedbackBlock(state = maintenance, callbacks = callbacks)
    }
}

/** 维护结果：服务器结果、本机保存与重连分别显示。 */
@Composable
private fun MaintenanceFeedbackBlock(
    state: ConnectionMaintenanceState,
    callbacks: MaintenanceCallbacks,
) {
    val feedback: MaintenanceFeedback = state.feedback ?: return
    if (feedback is MaintenanceFeedback.Failed) {
        ServerFailureFeedback(error = feedback.error, onDismiss = callbacks.onDismiss)
        return
    }
    val text: String =
        when (feedback) {
            is MaintenanceFeedback.Succeeded -> {
                when {
                    feedback.localSaveFailed -> stringResource(R.string.connection_maintenance_local_save_failed)
                    feedback.reconnectFailed -> stringResource(R.string.connection_maintenance_reconnect_failed)
                    else -> stringResource(R.string.connection_maintenance_succeeded)
                }
            }

            MaintenanceFeedback.TargetChanged -> {
                stringResource(R.string.connection_maintenance_target_changed)
            }
        }
    val settled: Boolean =
        feedback is MaintenanceFeedback.Succeeded && !feedback.localSaveFailed && !feedback.reconnectFailed
    MaiText(
        text = text,
        role = MaiTextRole.Body,
        tone = if (settled) MaiTextTone.Content else MaiTextTone.Danger,
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(ConnectionTestTags.MAINTENANCE_FEEDBACK),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
        if (state.pendingLocalSave) {
            MaiButton(
                text = stringResource(R.string.connection_action_retry_save),
                onClick = callbacks.onRetryLocalSave,
                style = MaiButtonStyle.Secondary,
                modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_RETRY_SAVE),
            )
        }
        if (feedback is MaintenanceFeedback.Succeeded && feedback.reconnectFailed) {
            MaiButton(
                text = stringResource(R.string.connection_maintenance_reconnect),
                onClick = callbacks.onReconnect,
                style = MaiButtonStyle.Secondary,
                modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_RECONNECT),
            )
        }
        MaiButton(
            text = stringResource(R.string.connection_action_dismiss),
            onClick = callbacks.onDismiss,
            style = MaiButtonStyle.Text,
        )
    }
}

/** 服务器请求失败：说明与原因来自共用的错误映射。 */
@Composable
private fun ServerFailureFeedback(
    error: ApiError,
    onDismiss: () -> Unit,
) {
    MaiText(
        text = stringResource(R.string.connection_maintenance_failed_title),
        role = MaiTextRole.Body,
        tone = MaiTextTone.Danger,
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(ConnectionTestTags.MAINTENANCE_FEEDBACK),
    )
    MaiSubmitFeedback(state = SubmitState.Failed(error), onDismiss = onDismiss)
}

/** 删除实例：集中在编辑页底部。 */
@Composable
private fun DeleteSection(
    state: ProfileEditorUiState,
    onDelete: () -> Unit,
) {
    if (state.isNew) {
        return
    }
    MaiSection(title = stringResource(R.string.connection_editor_section_delete)) {
        MaiText(
            text = stringResource(R.string.connection_editor_delete_hint),
            role = MaiTextRole.Caption,
            tone = MaiTextTone.Secondary,
        )
        MaiButton(
            text = stringResource(R.string.connection_editor_delete),
            onClick = onDelete,
            style = MaiButtonStyle.Secondary,
            modifier = Modifier.testTag(ConnectionTestTags.EDITOR_DELETE),
        )
    }
}

/** 维护动作的确认面板：目标实例名、已保存地址与动作影响。 */
@Composable
private fun MaintenanceConfirmPanel(
    action: MaintenanceAction,
    state: ProfileEditorUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val titleResource: Int =
        when (action) {
            MaintenanceAction.UpdateServerToken -> R.string.connection_maintenance_confirm_update_title
            MaintenanceAction.RegenerateServerToken -> R.string.connection_maintenance_confirm_regenerate_title
            MaintenanceAction.ResetSetup -> R.string.connection_maintenance_confirm_reset_title
        }
    val bodyResource: Int =
        when (action) {
            MaintenanceAction.UpdateServerToken -> R.string.connection_maintenance_confirm_update_body
            MaintenanceAction.RegenerateServerToken -> R.string.connection_maintenance_confirm_regenerate_body
            MaintenanceAction.ResetSetup -> R.string.connection_maintenance_confirm_reset_body
        }
    val riskLevel: MaiRiskLevel =
        when (action) {
            MaintenanceAction.UpdateServerToken -> MaiRiskLevel.Irreversible
            MaintenanceAction.RegenerateServerToken, MaintenanceAction.ResetSetup -> MaiRiskLevel.Destructive
        }
    val confirmLabel: String = stringResource(titleResource)
    MaiConfirmPanel(
        riskLevel = riskLevel,
        title = confirmLabel,
        summary =
            stringResource(
                R.string.connection_maintenance_confirm_target,
                state.displayName,
                state.address,
            ) + " " + stringResource(bodyResource),
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** 维护区不可用的原因；可用时为 null。非当前实例不显示维护区。 */
internal fun maintenanceBlockedReason(state: ProfileEditorUiState): MaintenanceBlockedReason? =
    when {
        !state.editingCurrentProfile -> null
        state.dirty -> MaintenanceBlockedReason.UnsavedChanges
        else -> state.sessionBlockedReason
    }

/** 维护区不可用原因的文案资源。 */
internal fun MaintenanceBlockedReason.textResource(): Int =
    when (this) {
        MaintenanceBlockedReason.Connecting -> R.string.connection_editor_maintenance_blocked_connecting
        MaintenanceBlockedReason.NeedsLogin -> R.string.connection_editor_maintenance_blocked_needs_login
        MaintenanceBlockedReason.SetupRequired -> R.string.connection_editor_maintenance_blocked_setup
        MaintenanceBlockedReason.Unreachable -> R.string.connection_editor_maintenance_blocked_unreachable
        MaintenanceBlockedReason.UnsavedChanges -> R.string.connection_editor_maintenance_blocked_unsaved
    }

/** 令牌校验原因的文案资源。 */
internal fun TokenRejection.textResource(): Int =
    when (this) {
        TokenRejection.TooShort -> R.string.connection_token_error_too_short
        TokenRejection.MissingUppercase -> R.string.connection_token_error_missing_uppercase
        TokenRejection.MissingLowercase -> R.string.connection_token_error_missing_lowercase
        TokenRejection.MissingSpecial -> R.string.connection_token_error_missing_special
        TokenRejection.NotTransportable -> R.string.connection_token_error_not_transportable
    }

/** 证书要点与确认操作。 */
@Composable
private fun CertificatePanel(
    certificate: CertificateUi,
    onConfirm: () -> Unit,
) {
    val separator: String = stringResource(R.string.connection_list_separator)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiText(text = stringResource(R.string.connection_editor_certificate_title), role = MaiTextRole.Subtitle)
        MaiListRow(
            title = stringResource(R.string.connection_editor_certificate_fingerprint),
            subtitle = certificate.fingerprint,
        )
        MaiListRow(
            title = stringResource(R.string.connection_editor_certificate_subject),
            subtitle = certificate.subject,
        )
        MaiListRow(
            title = stringResource(R.string.connection_editor_certificate_issuer),
            subtitle = certificate.issuer,
        )
        MaiListRow(
            title = stringResource(R.string.connection_editor_certificate_expires),
            subtitle = certificate.notAfterText,
        )
        MaiListRow(
            title = stringResource(R.string.connection_editor_certificate_names),
            subtitle = certificate.subjectAltNames.joinToString(separator = separator),
        )
        if (certificate.hostMatches) {
            MaiButton(
                text = stringResource(R.string.connection_editor_certificate_confirm),
                onClick = onConfirm,
            )
        } else {
            MaiText(
                text = stringResource(R.string.connection_editor_certificate_host_mismatch),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Danger,
            )
        }
    }
}

/** 测试结论的说明文字。 */
@Composable
private fun TestResultText(result: ConnectionTestUi?) {
    val text: String =
        when (result) {
            null -> {
                return
            }

            is ConnectionTestUi.Reachable -> {
                when (result.compatibility) {
                    CoreSupportUi.Supported -> {
                        stringResource(R.string.connection_editor_test_reachable, result.versionText)
                    }

                    CoreSupportUi.Unverified -> {
                        stringResource(R.string.connection_editor_test_reachable_unverified, result.versionText)
                    }

                    CoreSupportUi.BelowMinimum -> {
                        stringResource(R.string.connection_editor_test_reachable_below_min, result.versionText)
                    }
                }
            }

            ConnectionTestUi.NotMaiBot -> {
                stringResource(R.string.connection_editor_test_not_maibot)
            }

            ConnectionTestUi.LocalNetworkPermissionRequired -> {
                stringResource(R.string.connection_editor_test_local_network)
            }

            is ConnectionTestUi.UntrustedCertificate -> {
                stringResource(R.string.connection_gate_unreachable_certificate)
            }
        }
    Row(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiText(text = text, role = MaiTextRole.Body)
    }
}

/** 地址字段错误对应的文案资源。 */
internal fun EndpointFieldError.textResource(): Int =
    when (this) {
        EndpointFieldError.Empty -> R.string.connection_editor_error_empty
        EndpointFieldError.InvalidFormat -> R.string.connection_editor_error_invalid
        EndpointFieldError.UnsupportedScheme -> R.string.connection_editor_error_scheme
        EndpointFieldError.HasQueryOrFragment -> R.string.connection_editor_error_query
        EndpointFieldError.HasUserInfo -> R.string.connection_editor_error_user_info
        EndpointFieldError.InvalidPort -> R.string.connection_editor_error_port
        EndpointFieldError.Ipv6Unsupported -> R.string.connection_editor_error_ipv6
    }

@MaiPreviews
@Composable
private fun ProfileEditorScreenPreview() {
    MaiPreviewSurface {
        ProfileEditorScreen(
            state =
                ProfileEditorUiState(
                    isNew = false,
                    address = "https://192.168.1.2:8001/maibot",
                    displayName = "家里的 MaiBot",
                    hasSavedToken = true,
                    editingCurrentProfile = true,
                    maintenance = ConnectionMaintenanceState(),
                    testResult =
                        ConnectionTestUi.UntrustedCertificate(
                            certificate =
                                CertificateUi(
                                    fingerprint = "3F:9C:1D:7A:52:B8:4E:60:A1:C9:D3:F7:0B:26:E8:5C",
                                    subject = "CN=maibot.local",
                                    issuer = "CN=maibot.local",
                                    notAfterText = "2027-06-30 12:00:00",
                                    subjectAltNames = listOf("maibot.local", "192.168.1.2"),
                                    hostMatches = true,
                                ),
                        ),
                ),
            callbacks =
                MaintenanceCallbacks(
                    onUpdateServerToken = {},
                    onRegenerateServerToken = {},
                    onResetSetupWizard = {},
                    onRetryLocalSave = {},
                    onReconnect = {},
                    onDismiss = {},
                    onContinueWizard = {},
                ),
            onAddressChange = {},
            onDisplayNameChange = {},
            onTest = {},
            onSave = {},
            onDiscard = {},
            onRetryCredentialSave = {},
            onDelete = {},
            onConfirmCleartext = {},
            onDismissCleartext = {},
            onConfirmCertificate = {},
            onConfirmDelete = {},
            onDismissDelete = {},
            onDismissFeedback = {},
        )
    }
}

/** 维护区不可用的预览：配置待完成时只提供继续配置向导。 */
@MaiPreviews
@Composable
private fun ProfileEditorScreenSetupRequiredPreview() {
    MaiPreviewSurface {
        ProfileEditorScreen(
            state =
                ProfileEditorUiState(
                    isNew = false,
                    address = "http://192.168.1.2:8001",
                    displayName = "家里的 MaiBot",
                    hasSavedToken = true,
                    editingCurrentProfile = true,
                    sessionBlockedReason = MaintenanceBlockedReason.SetupRequired,
                    maintenance = ConnectionMaintenanceState(),
                ),
            callbacks =
                MaintenanceCallbacks(
                    onUpdateServerToken = {},
                    onRegenerateServerToken = {},
                    onResetSetupWizard = {},
                    onRetryLocalSave = {},
                    onReconnect = {},
                    onDismiss = {},
                    onContinueWizard = {},
                ),
            onAddressChange = {},
            onDisplayNameChange = {},
            onTest = {},
            onSave = {},
            onDiscard = {},
            onRetryCredentialSave = {},
            onDelete = {},
            onConfirmCleartext = {},
            onDismissCleartext = {},
            onConfirmCertificate = {},
            onConfirmDelete = {},
            onDismissDelete = {},
            onDismissFeedback = {},
        )
    }
}

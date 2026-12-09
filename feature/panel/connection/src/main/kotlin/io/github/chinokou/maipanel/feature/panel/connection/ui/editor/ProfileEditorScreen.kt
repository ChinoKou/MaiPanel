package io.github.chinokou.maipanel.feature.panel.connection.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.designsystem.component.MaiBanner
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonSize
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCompactActionButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiDivider
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiHighlightState
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiRecessedCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiStatus
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.component.maiHighlightBorder
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorTemplate
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.domain.TokenRejection
import io.github.chinokou.maipanel.feature.panel.connection.domain.TokenRules
import io.github.chinokou.maipanel.feature.panel.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.panel.connection.ui.component.BridgeInstanceMetaPanel
import io.github.chinokou.maipanel.feature.panel.connection.ui.component.CertificateDetails
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.ConnectionMaintenanceState
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.MaintenanceAction
import io.github.chinokou.maipanel.feature.panel.connection.ui.maintenance.MaintenanceFeedback
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.ConnectionTestUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CoreSupportUi
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.textResource

/** 实例编辑页的维护动作回调；由 Route 接到稳定维护控制器。 */
internal class MaintenanceCallbacks(
    val onUpdateServerToken: (Secret) -> Unit,
    val onRegenerateServerToken: () -> Unit,
    val onResetSetupWizard: () -> Unit,
    val onReconnect: () -> Unit,
    val onDismiss: () -> Unit,
    val onContinueWizard: () -> Unit,
)

/**
 * 实例编辑页（docs/ARCHITECTURE.md §6.1 第 2 条、§6.3 第 5 条、§6.7、§11.2 的编辑器模板）。
 *
 * 延续登录页的字段顺序与置顶标签风格（显示名称 -> 实例地址 -> 访问令牌），在连接信息卡片标题栏右侧
 * 提供与模型管理一致的紧凑连通性测试按钮与卡片内脉冲动效反馈；下方分卡片收纳服务器维护与删除实例。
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
    MaiEditorTemplate(
        title = stringResource(R.string.connection_editor_title_edit),
        saveState = state.submitState,
        dirty = state.dirty,
        saveLabel = stringResource(R.string.connection_action_save),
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
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
            ) {
                ConnectionCard(
                    state = state,
                    connectionToken = connectionToken,
                    connectionTokenError = connectionTokenError,
                    onAddressChange = onAddressChange,
                    onDisplayNameChange = onDisplayNameChange,
                    onTest = onTest,
                    onDismissFeedback = onDismissFeedback,
                )
                MaintenanceCard(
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
                DeleteCard(onDelete = onDelete)
            }
        },
    )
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

/** 连接信息卡片：显示名称、实例地址、访问令牌，标题栏右侧提供行内连通性测试键帽与动效反馈。 */
@Composable
private fun ConnectionCard(
    state: ProfileEditorUiState,
    connectionToken: TextFieldState,
    connectionTokenError: TokenRejection?,
    onAddressChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onTest: () -> Unit,
    onDismissFeedback: () -> Unit,
) {
    val testHighlight: MaiHighlightState = resolveConnectionHighlight(state)
    val cardAccentColor: Color =
        when (testHighlight) {
            MaiHighlightState.Success -> MaiColor.success
            MaiHighlightState.Error -> MaiColor.danger
            MaiHighlightState.Modified -> MaiColor.warning
            MaiHighlightState.Running -> MaiColor.info
            MaiHighlightState.None -> if (state.dirty) MaiColor.warning else MaiColor.accent
        }
    val cardBorderHighlight: MaiHighlightState =
        when {
            testHighlight != MaiHighlightState.None -> testHighlight
            state.dirty -> MaiHighlightState.Modified
            else -> MaiHighlightState.None
        }
    val testButtonIcon: MaiIconRef =
        when (testHighlight) {
            MaiHighlightState.Success -> MaiIcons.Status.success
            MaiHighlightState.Error -> MaiIcons.Status.error
            else -> MaiIcons.Action.test
        }
    val testButtonTint: Color =
        when (testHighlight) {
            MaiHighlightState.Success -> MaiColor.success
            MaiHighlightState.Error -> MaiColor.danger
            MaiHighlightState.Modified -> MaiColor.warning
            else -> MaiColor.accentText
        }

    MaiCard(
        title = stringResource(R.string.connection_editor_section_connection),
        icon = MaiIcons.Domain.connection,
        accentColor = cardAccentColor,
        headerTrailing = {
            MaiCompactActionButton(
                icon = testButtonIcon,
                contentDescription = stringResource(R.string.connection_editor_test),
                onClick = onTest,
                loading = state.testState == SubmitState.Submitting,
                tint = testButtonTint,
                highlight = testHighlight,
                modifier = Modifier.testTag(ConnectionTestTags.EDITOR_TEST),
            )
        },
        contentSpacing = MaiSpacing.field,
        modifier = Modifier.fillMaxWidth().maiHighlightBorder(cardBorderHighlight),
    ) {
        if (state.isBridge) {
            BridgeInstanceMetaPanel(
                deviceId = state.bridgeDeviceId,
                peers = state.bridgePeers,
                showModeRow = true,
                publicKeyShort = state.bridgePublicKeyShort,
                certFingerprintShort = state.bridgeCertFingerprintShort,
            )
        }
        MaiTextField(
            value = state.displayName,
            onValueChange = onDisplayNameChange,
            label = stringResource(R.string.connection_editor_display_name),
            placeholder = stringResource(R.string.connection_login_name_placeholder),
            helperText =
                stringResource(
                    if (state.isBridge) {
                        R.string.connection_editor_display_name_helper_bridge
                    } else {
                        R.string.connection_editor_display_name_helper
                    },
                ),
            errorText =
                state.displayNameError?.let {
                    stringResource(R.string.connection_editor_error_name_too_long)
                },
            labelPlacement = MaiFieldLabelPlacement.Above,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!state.isBridge) {
            MaiTextField(
                value = state.address,
                onValueChange = onAddressChange,
                label = stringResource(R.string.connection_editor_address),
                placeholder = stringResource(R.string.connection_login_address_placeholder),
                helperText = stringResource(R.string.connection_editor_address_helper),
                errorText = state.addressError?.let { error -> stringResource(error.textResource()) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.EDITOR_ADDRESS),
            )
        }
        if (!state.isBridge) {
            Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
                MaiSecretField(
                    state = connectionToken,
                    label = stringResource(R.string.connection_editor_token),
                    placeholder = stringResource(R.string.connection_login_token_placeholder),
                    errorText = connectionTokenError?.textResource()?.let { resource -> stringResource(resource) },
                    labelPlacement = MaiFieldLabelPlacement.Above,
                    modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.EDITOR_TOKEN),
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
            }
        }

        val hasTestPanel: Boolean =
            state.testState == SubmitState.Submitting ||
                state.testResult != null ||
                state.testState is SubmitState.Failed
        AnimatedVisibility(
            visible = hasTestPanel,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            ConnectionTestFeedbackCard(
                testState = state.testState,
                testResult = state.testResult,
                highlight = testHighlight,
                onDismissFeedback = onDismissFeedback,
            )
        }

        if (state.localWriteFailed) {
            MaiBanner(
                title = stringResource(R.string.connection_editor_local_write_failed),
                status = MaiStatus.Danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

private fun resolveConnectionHighlight(state: ProfileEditorUiState): MaiHighlightState =
    when {
        state.testState == SubmitState.Submitting -> {
            MaiHighlightState.Running
        }

        state.testState is SubmitState.Failed -> {
            MaiHighlightState.Error
        }

        else -> {
            when (val result: ConnectionTestUi? = state.testResult) {
                null -> {
                    MaiHighlightState.None
                }

                is ConnectionTestUi.Reachable -> {
                    when (result.compatibility) {
                        CoreSupportUi.Supported -> MaiHighlightState.Success
                        CoreSupportUi.Unverified -> MaiHighlightState.Modified
                        CoreSupportUi.BelowMinimum, CoreSupportUi.Excluded -> MaiHighlightState.Error
                    }
                }

                ConnectionTestUi.NotMaiBot -> {
                    MaiHighlightState.Error
                }

                ConnectionTestUi.LocalNetworkPermissionRequired,
                is ConnectionTestUi.UntrustedCertificate,
                -> {
                    MaiHighlightState.Modified
                }
            }
        }
    }

@Composable
private fun ConnectionTestFeedbackCard(
    testState: SubmitState,
    testResult: ConnectionTestUi?,
    highlight: MaiHighlightState,
    onDismissFeedback: () -> Unit,
) {
    MaiRecessedCard(
        highlight = highlight,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        when {
            testState == SubmitState.Submitting -> {
                MaiText(
                    text = stringResource(R.string.connection_editor_testing),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }

            testResult != null -> {
                TestResultLine(result = testResult)
            }

            testState is SubmitState.Failed -> {
                MaiSubmitFeedback(
                    state = testState,
                    onDismiss = onDismissFeedback,
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }
    }
}

/** 服务器维护卡片：令牌轮换、重置与重跑配置向导。 */
@Composable
private fun MaintenanceCard(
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
    MaiCard(
        title = stringResource(R.string.connection_editor_section_maintenance),
        icon = MaiIcons.Navigation.settings,
        contentSpacing = MaiSpacing.field,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (blocked != null) {
            MaiBanner(
                title = stringResource(blocked.textResource()),
                status =
                    if (blocked == MaintenanceBlockedReason.SetupRequired ||
                        blocked == MaintenanceBlockedReason.Unreachable
                    ) {
                        MaiStatus.Warning
                    } else {
                        MaiStatus.Info
                    },
                modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_BLOCKED),
            )
            if (blocked == MaintenanceBlockedReason.SetupRequired) {
                MaiButton(
                    text = stringResource(R.string.connection_action_continue_setup),
                    onClick = callbacks.onContinueWizard,
                    modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.MAINTENANCE_CONTINUE_SETUP),
                )
            }
            MaintenanceFeedbackBlock(state = maintenance, callbacks = callbacks)
            return@MaiCard
        }
        val submitting: Boolean = maintenance.submitting
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
            MaiSecretField(
                state = serverToken,
                label = stringResource(R.string.connection_maintenance_token_label),
                placeholder = stringResource(R.string.connection_login_token_placeholder),
                errorText = serverTokenError?.textResource()?.let { resource -> stringResource(resource) },
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.MAINTENANCE_TOKEN),
            )
            MaiText(
                text = stringResource(R.string.connection_maintenance_token_helper),
                role = MaiTextRole.Caption,
                tone = MaiTextTone.Secondary,
            )
        }
        MaiButton(
            text = stringResource(R.string.connection_action_update_server_token),
            onClick = { onRequestAction(MaintenanceAction.UpdateServerToken) },
            style = MaiButtonStyle.Secondary,
            enabled = !submitting,
            loading = submitting && maintenance.action == MaintenanceAction.UpdateServerToken,
            modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.MAINTENANCE_UPDATE),
        )
        MaiDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
        ) {
            MaiButton(
                text = stringResource(R.string.connection_action_regenerate_server_token),
                onClick = { onRequestAction(MaintenanceAction.RegenerateServerToken) },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                enabled = !submitting,
                loading = submitting && maintenance.action == MaintenanceAction.RegenerateServerToken,
                modifier = Modifier.weight(1f).testTag(ConnectionTestTags.MAINTENANCE_REGENERATE),
            )
            MaiButton(
                text = stringResource(R.string.connection_action_rerun_setup),
                onClick = { onRequestAction(MaintenanceAction.ResetSetup) },
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                enabled = !submitting,
                loading = submitting && maintenance.action == MaintenanceAction.ResetSetup,
                modifier = Modifier.weight(1f).testTag(ConnectionTestTags.MAINTENANCE_RESET),
            )
        }
        MaintenanceFeedbackBlock(state = maintenance, callbacks = callbacks)
    }
}

/** 维护操作反馈横幅。 */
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
                if (feedback.reconnectFailed) {
                    stringResource(R.string.connection_maintenance_reconnect_failed)
                } else {
                    stringResource(R.string.connection_maintenance_succeeded)
                }
            }

            MaintenanceFeedback.TargetChanged -> {
                stringResource(R.string.connection_maintenance_target_changed)
            }
        }
    val settled: Boolean = feedback is MaintenanceFeedback.Succeeded && !feedback.reconnectFailed
    MaiBanner(
        title = text,
        status = if (settled) MaiStatus.Success else MaiStatus.Warning,
        actionLabel = stringResource(R.string.connection_action_dismiss),
        onAction = callbacks.onDismiss,
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(ConnectionTestTags.MAINTENANCE_FEEDBACK),
    )
    if (feedback is MaintenanceFeedback.Succeeded && feedback.reconnectFailed) {
        Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
            MaiButton(
                text = stringResource(R.string.connection_maintenance_reconnect),
                onClick = callbacks.onReconnect,
                style = MaiButtonStyle.Secondary,
                size = MaiButtonSize.Small,
                modifier = Modifier.testTag(ConnectionTestTags.MAINTENANCE_RECONNECT),
            )
        }
    }
}

/** 服务器请求失败：说明与原因来自共用的错误映射。 */
@Composable
private fun ServerFailureFeedback(
    error: ApiError,
    onDismiss: () -> Unit,
) {
    MaiBanner(
        title = stringResource(R.string.connection_maintenance_failed_title),
        status = MaiStatus.Danger,
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag(ConnectionTestTags.MAINTENANCE_FEEDBACK),
    )
    MaiSubmitFeedback(state = SubmitState.Failed(error), onDismiss = onDismiss)
}

/** 危险操作卡片：删除当前实例记录与访问令牌。 */
@Composable
private fun DeleteCard(onDelete: () -> Unit) {
    MaiCard(
        title = stringResource(R.string.connection_editor_section_danger),
        subtitle = stringResource(R.string.connection_editor_delete_hint),
        accentColor = MaiColor.danger,
        contentSpacing = MaiSpacing.inline,
        modifier = Modifier.fillMaxWidth(),
    ) {
        MaiButton(
            text = stringResource(R.string.connection_editor_delete),
            onClick = onDelete,
            icon = MaiIcons.Action.delete,
            style = MaiButtonStyle.Danger,
            modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.EDITOR_DELETE),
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

/** 证书要点与确认操作。 */
@Composable
private fun CertificatePanel(
    certificate: CertificateUi,
    onConfirm: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiText(text = stringResource(R.string.connection_editor_certificate_title), role = MaiTextRole.Subtitle)
        CertificateDetails(certificate = certificate)
        if (certificate.hostMatches) {
            MaiButton(
                text = stringResource(R.string.connection_editor_certificate_confirm),
                onClick = onConfirm,
            )
        } else {
            MaiBanner(
                title = stringResource(R.string.connection_editor_certificate_host_mismatch),
                status = MaiStatus.Danger,
            )
        }
    }
}

/** 连接测试结论行。 */
@Composable
private fun TestResultLine(result: ConnectionTestUi) {
    val (text: String, icon: MaiIconRef, iconTint: Color, textTone: MaiTextTone) =
        when (result) {
            is ConnectionTestUi.Reachable -> {
                when (result.compatibility) {
                    CoreSupportUi.Supported -> {
                        ResultVisual(
                            text = stringResource(R.string.connection_editor_test_reachable, result.versionText),
                            icon = MaiIcons.Status.success,
                            iconTint = MaiColor.success,
                            textTone = MaiTextTone.SuccessText,
                        )
                    }

                    CoreSupportUi.Unverified -> {
                        ResultVisual(
                            text = stringResource(R.string.connection_editor_test_reachable_unverified, result.versionText),
                            icon = MaiIcons.Status.warning,
                            iconTint = MaiColor.warning,
                            textTone = MaiTextTone.WarningText,
                        )
                    }

                    CoreSupportUi.BelowMinimum -> {
                        ResultVisual(
                            text = stringResource(R.string.connection_editor_test_reachable_below_min, result.versionText),
                            icon = MaiIcons.Status.error,
                            iconTint = MaiColor.danger,
                            textTone = MaiTextTone.DangerText,
                        )
                    }

                    CoreSupportUi.Excluded -> {
                        ResultVisual(
                            text = stringResource(R.string.connection_editor_test_reachable_excluded, result.versionText),
                            icon = MaiIcons.Status.error,
                            iconTint = MaiColor.danger,
                            textTone = MaiTextTone.DangerText,
                        )
                    }
                }
            }

            ConnectionTestUi.NotMaiBot -> {
                ResultVisual(
                    text = stringResource(R.string.connection_editor_test_not_maibot),
                    icon = MaiIcons.Status.error,
                    iconTint = MaiColor.danger,
                    textTone = MaiTextTone.DangerText,
                )
            }

            ConnectionTestUi.LocalNetworkPermissionRequired -> {
                ResultVisual(
                    text = stringResource(R.string.connection_editor_test_local_network),
                    icon = MaiIcons.Status.warning,
                    iconTint = MaiColor.warning,
                    textTone = MaiTextTone.WarningText,
                )
            }

            is ConnectionTestUi.UntrustedCertificate -> {
                ResultVisual(
                    text = stringResource(R.string.connection_gate_unreachable_certificate),
                    icon = MaiIcons.Status.warning,
                    iconTint = MaiColor.warning,
                    textTone = MaiTextTone.WarningText,
                )
            }
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiIcon(
            ref = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp),
        )
        MaiText(
            text = text,
            role = MaiTextRole.Caption,
            tone = textTone,
            modifier = Modifier.weight(1f),
        )
    }
}

private data class ResultVisual(
    val text: String,
    val icon: MaiIconRef,
    val iconTint: Color,
    val textTone: MaiTextTone,
)

@MaiPreviews
@Composable
private fun ProfileEditorScreenPreview() {
    MaiPreviewSurface {
        ProfileEditorScreen(
            state =
                ProfileEditorUiState(
                    address = "https://192.168.1.2:8001/maibot",
                    displayName = "家里的 MaiBot",
                    hasSavedToken = true,
                    editingCurrentProfile = true,
                    maintenance = ConnectionMaintenanceState(),
                    testResult =
                        ConnectionTestUi.Reachable(
                            versionText = "1.3.19",
                            compatibility = CoreSupportUi.Supported,
                        ),
                ),
            callbacks =
                MaintenanceCallbacks(
                    onUpdateServerToken = {},
                    onRegenerateServerToken = {},
                    onResetSetupWizard = {},
                    onReconnect = {},
                    onDismiss = {},
                    onContinueWizard = {},
                ),
            onAddressChange = {},
            onDisplayNameChange = {},
            onTest = {},
            onSave = {},
            onDiscard = {},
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

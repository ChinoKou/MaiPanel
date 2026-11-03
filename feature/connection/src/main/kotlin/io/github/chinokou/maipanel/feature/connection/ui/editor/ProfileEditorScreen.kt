package io.github.chinokou.maipanel.feature.connection.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiConfirmPanel
import io.github.chinokou.maipanel.core.designsystem.component.MaiListRow
import io.github.chinokou.maipanel.core.designsystem.component.MaiLoadingState
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.safe.MaiRiskLevel
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.template.MaiEditorTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.domain.EndpointFieldError
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.connection.ui.model.ConnectionTestUi
import io.github.chinokou.maipanel.feature.connection.ui.model.CoreSupportUi

/**
 * 实例编辑页（docs/ARCHITECTURE.md §6.1 第 2 条、§6.7、§11.2 的编辑器模板）。
 *
 * "测试连接"处理未保存的输入；证书不受信任时在要点区显示指纹与名称，`hostMatches` 为 true 时才提供
 * 确认；明文端点在使用前显示确认面板。删除按不可撤销写入确认。
 *
 * @param state 页面状态。
 * @param onAddressChange 地址输入变化。
 * @param onDisplayNameChange 显示名称输入变化。
 * @param onTest 测试连接。
 * @param onSave 保存。
 * @param onDiscard 放弃并返回。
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
    onAddressChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onTest: () -> Unit,
    onSave: () -> Unit,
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
    val certificate: CertificateUi? = (state.testResult as? ConnectionTestUi.UntrustedCertificate)?.certificate
    MaiEditorTemplate(
        title = stringResource(if (state.isNew) R.string.connection_editor_title_new else R.string.connection_editor_title_edit),
        saveState = state.submitState,
        dirty = state.dirty,
        saveLabel = stringResource(R.string.connection_action_save),
        onSave = onSave,
        onDiscard = onDiscard,
        modifier = modifier,
        diff = if (certificate == null) null else ({ CertificatePanel(certificate = certificate, onConfirm = onConfirmCertificate) }),
        editor = {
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
            if (!state.isNew) {
                MaiButton(
                    text = stringResource(R.string.connection_editor_delete),
                    onClick = onDelete,
                    style = MaiButtonStyle.Secondary,
                )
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

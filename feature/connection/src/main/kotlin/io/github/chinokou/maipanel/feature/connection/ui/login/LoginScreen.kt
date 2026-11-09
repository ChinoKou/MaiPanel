package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.isCredentialRejection
import io.github.chinokou.maipanel.core.designsystem.component.LocalMaiTopBarLeading
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiCheckbox
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiFieldLabelPlacement
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiScaffold
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextField
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcon
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiColor
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.state.rememberCountdown
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import io.github.chinokou.maipanel.feature.connection.ui.component.CertificateDetails
import io.github.chinokou.maipanel.feature.connection.ui.model.CertificateUi
import io.github.chinokou.maipanel.feature.connection.ui.model.NetworkFailureUi
import io.github.chinokou.maipanel.feature.connection.ui.model.messageResource
import io.github.chinokou.maipanel.feature.connection.ui.model.textResource
import java.time.Duration

/**
 * 登录页（docs/ARCHITECTURE.md §6.3 第 2 条、§9.2 第 1 条、§10.1）。
 *
 * 首次启动与需要登录时都显示这一页：填写名称、地址与访问令牌，可选启动自动连接与记住令牌。历史连接
 * 从底部面板选择，选中后只替换名称与地址。明文确认、证书确认、本地网络授权与连接失败都在这页展示；
 * 只有 `Ready` 交给应用外壳进入主界面，`SetupRequired` 交给首次配置向导。令牌只存在于本页的
 * `TextFieldState`，UiState 不含凭证。
 *
 * @param state 页面状态。
 * @param tokenState 令牌输入状态。
 * @param callbacks 交互回调。
 * @param modifier 修饰符。
 */
@Composable
internal fun LoginScreen(
    state: LoginUiState,
    tokenState: TextFieldState,
    callbacks: LoginCallbacks,
    modifier: Modifier = Modifier,
) {
    val countdown: Duration? by rememberCountdown(duration = state.retryAfter, restartKey = state.attempt)
    val tokenPresent: Boolean = tokenState.text.isNotEmpty()
    val canSubmit: Boolean =
        !state.connecting &&
            countdown == null &&
            state.address.isNotBlank() &&
            (state.hasSavedToken || tokenPresent) &&
            state.certificate == null &&
            !state.certificateLoading
    SecureWindow {
        MaiScaffold(modifier = modifier) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val availableHeight = maxHeight
                    val scrollState = rememberScrollState()
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = availableHeight)
                                    .padding(vertical = MaiSpacing.page),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(MaiSpacing.section),
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page)) {
                                    LoginHeader()
                                }
                                LoginFormCard(
                                    state = state,
                                    tokenState = tokenState,
                                    countdown = countdown,
                                    canSubmit = canSubmit,
                                    callbacks = callbacks,
                                )
                                if (
                                    state.submitState is SubmitState.Failed &&
                                    !state.submitState.isTokenFailure() &&
                                    !(state.submitState.isRateLimited() && state.retryAfter != null)
                                ) {
                                    MaiSubmitFeedback(state = state.submitState, onDismiss = callbacks.onDismissFeedback)
                                }
                                if (state.savedInstances.isNotEmpty()) {
                                    HistoryLink(onOpen = callbacks.onOpenHistory)
                                }
                            }
                        }
                    }
                }
                val leading: (@Composable () -> Unit)? = LocalMaiTopBarLeading.current
                if (leading != null) {
                    Box(modifier = Modifier.align(Alignment.TopStart).padding(MaiSpacing.page)) { leading() }
                }
            }
        }
        val notice: ConnectionNoticeUi? = state.notice
        when {
            state.certificateLoading || state.certificateFailed || state.certificate != null -> {
                CertificateDialog(state = state, callbacks = callbacks)
            }

            notice != null && notice !is ConnectionNoticeUi.Unreachable -> {
                NoticeDialog(notice = notice, callbacks = callbacks)
            }
        }
    }
}

/** 页头：连接图标与标题。 */
@Composable
private fun LoginHeader() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        MaiIcon(
            ref = MaiIcons.Domain.connection,
            contentDescription = null,
            tint = MaiColor.accent,
            modifier = Modifier.size(LOGIN_ICON_SIZE),
        )
        MaiText(text = stringResource(R.string.connection_login_headline), role = MaiTextRole.Title)
    }
}

/** 连接表单：名称、地址、访问令牌、自动登录与记住令牌，以及页面内提示。 */
@Composable
private fun LoginFormCard(
    state: LoginUiState,
    tokenState: TextFieldState,
    countdown: Duration?,
    canSubmit: Boolean,
    callbacks: LoginCallbacks,
) {
    LoginCard {
        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
            MaiTextField(
                value = state.displayName,
                onValueChange = callbacks.onDisplayNameChange,
                label = stringResource(R.string.connection_editor_display_name),
                helperText = stringResource(R.string.connection_editor_display_name_helper),
                errorText = state.displayNameError?.let { error -> stringResource(error.textResource()) },
                placeholder = stringResource(R.string.connection_login_name_placeholder),
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.testTag(ConnectionTestTags.LOGIN_NAME),
            )
            MaiTextField(
                value = state.address,
                onValueChange = callbacks.onAddressChange,
                label = stringResource(R.string.connection_editor_address),
                warningText = if (state.cleartext) stringResource(R.string.connection_login_cleartext_warning) else null,
                errorText = state.addressError?.let { error -> stringResource(error.textResource()) },
                placeholder = stringResource(R.string.connection_login_address_placeholder),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.testTag(ConnectionTestTags.LOGIN_ADDRESS),
            )
            val tokenFailure: String? =
                (state.submitState as? SubmitState.Failed)?.error?.let { error ->
                    when {
                        error.isCredentialRejection() && error.request.method != "LOCAL" -> {
                            (error as? ApiError.Business)?.message
                                ?: (error as? ApiError.Http)?.message
                                ?: stringResource(R.string.connection_login_token_invalid)
                        }

                        else -> {
                            null
                        }
                    }
                }
            val tokenMessage: String? =
                state.tokenError?.let { error -> stringResource(error.textResource()) }
                    ?: state.sessionMessage
                    ?: tokenFailure
            MaiSecretField(
                state = tokenState,
                label = stringResource(R.string.connection_login_token_label),
                errorText = tokenMessage,
                labelPlacement = MaiFieldLabelPlacement.Above,
                modifier = Modifier.testTag(ConnectionTestTags.LOGIN_TOKEN),
                revealable = !state.tokenPrefilled,
                placeholder = stringResource(R.string.connection_login_token_placeholder),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiCheckbox(
                    checked = state.autoLogin,
                    onCheckedChange = callbacks.onAutoLoginChange,
                    label = stringResource(R.string.connection_login_auto_login),
                    modifier = Modifier.weight(1f).testTag(ConnectionTestTags.LOGIN_AUTO_LOGIN),
                )
                MaiCheckbox(
                    checked = state.rememberToken,
                    onCheckedChange = callbacks.onRememberTokenChange,
                    label = stringResource(R.string.connection_login_remember_token),
                    enabled = !state.autoLogin,
                    alignEnd = true,
                    modifier = Modifier.weight(1f).testTag(ConnectionTestTags.LOGIN_REMEMBER_TOKEN),
                )
            }
            val remaining: Duration? = countdown
            if (remaining != null) {
                LoginMessage(
                    icon = MaiIcons.Status.warning,
                    text = stringResource(R.string.connection_login_rate_limited, countdownSeconds(remaining)),
                    tone = MaiTextTone.DangerText,
                )
            }
            val unreachable: ConnectionNoticeUi.Unreachable? =
                state.notice as? ConnectionNoticeUi.Unreachable
            if (unreachable != null) {
                LoginMessage(
                    icon = MaiIcons.Status.error,
                    text = stringResource(unreachable.failure?.messageResource() ?: R.string.connection_gate_unreachable_unknown),
                    tone = MaiTextTone.Danger,
                )
                if (unreachable.failure == NetworkFailureUi.UntrustedCertificate) {
                    MaiButton(
                        text = stringResource(R.string.connection_action_view_certificate),
                        onClick = callbacks.onShowCertificate,
                        style = MaiButtonStyle.Text,
                        modifier = Modifier.testTag(ConnectionTestTags.LOGIN_VIEW_CERTIFICATE),
                    )
                }
            }
            if (state.localWriteFailed) {
                LoginMessage(
                    icon = MaiIcons.Status.error,
                    text = stringResource(R.string.connection_editor_local_write_failed),
                    tone = MaiTextTone.Danger,
                )
            }
            if (state.connecting) {
                MaiText(
                    text = stringResource(R.string.connection_gate_connecting),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
            MaiButton(
                text =
                    stringResource(
                        if (state.needsLogin) {
                            R.string.connection_login_submit
                        } else {
                            R.string.connection_login_connect
                        },
                    ),
                onClick = callbacks.onConnect,
                enabled = canSubmit,
                loading = state.connecting,
                modifier = Modifier.fillMaxWidth().testTag(ConnectionTestTags.LOGIN_SUBMIT),
            )
        }
    }
}

/** 连接失败的浮层说明与可执行的操作。 */
@Composable
private fun NoticeDialog(
    notice: ConnectionNoticeUi,
    callbacks: LoginCallbacks,
) {
    val title: String =
        stringResource(
            when (notice) {
                is ConnectionNoticeUi.Unreachable -> R.string.connection_gate_unreachable_title
                ConnectionNoticeUi.NotMaiBot -> R.string.connection_gate_not_maibot_title
                is ConnectionNoticeUi.Incompatible -> R.string.connection_gate_incompatible_title
                ConnectionNoticeUi.LocalNetworkPermissionRequired -> R.string.connection_gate_local_network_title
            },
        )
    val body: String =
        when (notice) {
            is ConnectionNoticeUi.Unreachable -> {
                stringResource(notice.failure?.messageResource() ?: R.string.connection_gate_unreachable_unknown)
            }

            ConnectionNoticeUi.NotMaiBot -> {
                stringResource(R.string.connection_gate_not_maibot_body)
            }

            is ConnectionNoticeUi.Incompatible -> {
                stringResource(
                    R.string.connection_gate_incompatible_body,
                    notice.serverVersion,
                    notice.minSupported,
                    notice.maxSupported,
                )
            }

            ConnectionNoticeUi.LocalNetworkPermissionRequired -> {
                stringResource(R.string.connection_gate_local_network_body)
            }
        }
    MaiDialogContent(
        title = title,
        onDismiss = callbacks.onDismissNotice,
        body = { MaiText(text = body, role = MaiTextRole.Body, tone = MaiTextTone.Secondary) },
        buttons = {
            when (notice) {
                is ConnectionNoticeUi.Unreachable -> {
                }

                ConnectionNoticeUi.LocalNetworkPermissionRequired -> {
                    MaiButton(
                        text = stringResource(R.string.connection_action_close),
                        onClick = callbacks.onDismissNotice,
                        style = MaiButtonStyle.Text,
                    )
                    Spacer(modifier = Modifier.size(MaiSpacing.inline))
                    MaiButton(
                        text = stringResource(R.string.connection_gate_local_network_action),
                        onClick = callbacks.onRequestLocalNetworkPermission,
                        modifier = Modifier.testTag(ConnectionTestTags.LOGIN_LOCAL_NETWORK_ACTION),
                    )
                }

                ConnectionNoticeUi.NotMaiBot, is ConnectionNoticeUi.Incompatible -> {
                    MaiButton(
                        text = stringResource(R.string.connection_action_close),
                        onClick = callbacks.onDismissNotice,
                    )
                }
            }
        },
    )
}

/** 服务端证书的浮层确认。 */
@Composable
private fun CertificateDialog(
    state: LoginUiState,
    callbacks: LoginCallbacks,
) {
    val certificate: CertificateUi? = state.certificate
    MaiDialogContent(
        title = stringResource(R.string.connection_login_certificate_title),
        onDismiss = callbacks.onDismissCertificate,
        body = {
            Column(
                modifier =
                    Modifier
                        .heightIn(max = CERTIFICATE_BODY_MAX_HEIGHT)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                when {
                    state.certificateLoading -> {
                        MaiText(
                            text = stringResource(R.string.connection_login_certificate_loading),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Secondary,
                        )
                    }

                    state.certificateFailed -> {
                        MaiText(
                            text = stringResource(R.string.connection_login_certificate_failed),
                            role = MaiTextRole.Body,
                            tone = MaiTextTone.Danger,
                        )
                    }

                    certificate != null -> {
                        MaiText(
                            text = stringResource(R.string.connection_login_certificate_hint),
                            role = MaiTextRole.Caption,
                            tone = MaiTextTone.Secondary,
                        )
                        CertificateDetails(certificate = certificate)
                        if (!certificate.hostMatches) {
                            MaiText(
                                text = stringResource(R.string.connection_editor_certificate_host_mismatch),
                                role = MaiTextRole.Caption,
                                tone = MaiTextTone.Danger,
                            )
                        }
                    }
                }
            }
        },
        buttons = {
            when {
                state.certificateLoading -> {
                    MaiButton(
                        text = stringResource(R.string.connection_action_cancel),
                        onClick = callbacks.onDismissCertificate,
                        style = MaiButtonStyle.Text,
                        modifier = Modifier.testTag(ConnectionTestTags.LOGIN_CERTIFICATE_CANCEL),
                    )
                }

                state.certificateFailed -> {
                    MaiButton(
                        text = stringResource(R.string.connection_action_cancel),
                        onClick = callbacks.onDismissCertificate,
                        style = MaiButtonStyle.Text,
                        modifier = Modifier.testTag(ConnectionTestTags.LOGIN_CERTIFICATE_CANCEL),
                    )
                    Spacer(modifier = Modifier.size(MaiSpacing.inline))
                    MaiButton(
                        text = stringResource(R.string.connection_login_certificate_retry),
                        onClick = callbacks.onShowCertificate,
                        style = MaiButtonStyle.Secondary,
                        modifier = Modifier.testTag(ConnectionTestTags.LOGIN_CERTIFICATE_RETRY),
                    )
                }

                certificate != null -> {
                    MaiButton(
                        text = stringResource(R.string.connection_action_cancel),
                        onClick = callbacks.onDismissCertificate,
                        style = MaiButtonStyle.Text,
                        modifier = Modifier.testTag(ConnectionTestTags.LOGIN_CERTIFICATE_CANCEL),
                    )
                    if (certificate.hostMatches) {
                        Spacer(modifier = Modifier.size(MaiSpacing.inline))
                        MaiButton(
                            text = stringResource(R.string.connection_login_certificate_confirm),
                            onClick = callbacks.onConfirmCertificate,
                            modifier = Modifier.testTag(ConnectionTestTags.LOGIN_CERTIFICATE_CONFIRM),
                        )
                    }
                }
            }
        },
    )
}

/** 页面底部的历史连接入口。 */
@Composable
private fun HistoryLink(onOpen: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        MaiButton(
            text = stringResource(R.string.connection_history_title),
            onClick = onOpen,
            style = MaiButtonStyle.Text,
            modifier = Modifier.testTag(ConnectionTestTags.LOGIN_HISTORY),
        )
    }
}

/** 页面内的提示行：图标加文字，向读屏发布 live region。 */
private fun SubmitState.isTokenFailure(): Boolean = this is SubmitState.Failed && error.isCredentialRejection()

private fun SubmitState.isRateLimited(): Boolean = this is SubmitState.Failed && error is ApiError.RateLimited

@Composable
private fun LoginMessage(
    icon: MaiIconRef,
    text: String,
    tone: MaiTextTone,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
    ) {
        MaiIcon(ref = icon, contentDescription = null, tint = MaiColor.danger)
        MaiText(text = text, role = MaiTextRole.Body, tone = tone, modifier = Modifier.weight(1f))
    }
}

/** 页面卡片：宽窗口限制最大宽度并居中。 */
@Composable
private fun LoginCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = MaiSpacing.page),
        contentAlignment = Alignment.Center,
    ) {
        MaiCard(
            modifier = modifier.widthIn(max = FORM_MAX_WIDTH).fillMaxWidth(),
            content = content,
        )
    }
}

/** 倒计时文案的秒数，向上取整。 */
private fun countdownSeconds(duration: Duration): Long = (duration.toMillis() + 999L) / 1_000L

/** 表单卡片的最大宽度。 */
private val FORM_MAX_WIDTH: Dp = 480.dp

/** 证书对话框正文的最大高度；超出时正文滚动。 */
private val CERTIFICATE_BODY_MAX_HEIGHT: Dp = 320.dp

/** 页头图标的尺寸。 */
private val LOGIN_ICON_SIZE: Dp = 48.dp

@MaiPreviews
@Composable
private fun LoginScreenNewInstancePreview() {
    MaiPreviewSurface {
        LoginScreen(
            state = LoginUiState(),
            tokenState = remember { TextFieldState() },
            callbacks = previewCallbacks(),
        )
    }
}

@MaiPreviews
@Composable
private fun LoginScreenSavedInstancePreview() {
    MaiPreviewSurface {
        LoginScreen(
            state =
                LoginUiState(
                    savedInstances =
                        listOf(
                            SavedInstanceUi(id = "profile-1", displayName = "家里的 MaiBot", address = "http://192.168.1.2:8001"),
                            SavedInstanceUi(id = "profile-2", displayName = "办公室的 MaiBot", address = "https://maibot.example.com"),
                        ),
                    currentProfileId = "profile-1",
                    selectedProfileId = "profile-1",
                    displayName = "家里的 MaiBot",
                    address = "http://192.168.1.2:8001",
                    hasSavedToken = true,
                ),
            tokenState = remember { TextFieldState() },
            callbacks = previewCallbacks(),
        )
    }
}

@MaiPreviews
@Composable
private fun LoginScreenFailurePreview() {
    MaiPreviewSurface {
        LoginScreen(
            state =
                LoginUiState(
                    savedInstances =
                        listOf(
                            SavedInstanceUi(id = "profile-1", displayName = "家里的 MaiBot", address = "http://192.168.1.2:8001"),
                        ),
                    currentProfileId = "profile-1",
                    selectedProfileId = "profile-1",
                    displayName = "家里的 MaiBot",
                    address = "http://192.168.1.2:8001",
                    hasSavedToken = true,
                    notice = ConnectionNoticeUi.Unreachable(failure = NetworkFailureUi.UntrustedCertificate),
                ),
            tokenState = remember { TextFieldState() },
            callbacks = previewCallbacks(),
        )
    }
}

@MaiPreviews
@Composable
private fun LoginScreenConfirmationsPreview() {
    MaiPreviewSurface {
        LoginScreen(
            state =
                LoginUiState(
                    displayName = "家里的 MaiBot",
                    address = "https://192.168.1.2:8001",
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
            tokenState = remember { TextFieldState("temporary-token") },
            callbacks = previewCallbacks(),
        )
    }
}

private fun previewCallbacks(): LoginCallbacks =
    LoginCallbacks(
        onOpenHistory = {},
        onDisplayNameChange = {},
        onAddressChange = {},
        onAutoLoginChange = {},
        onRememberTokenChange = {},
        onConnect = {},
        onShowCertificate = {},
        onConfirmCertificate = {},
        onDismissCertificate = {},
        onRequestLocalNetworkPermission = {},
        onDismissNotice = {},
        onDismissFeedback = {},
    )

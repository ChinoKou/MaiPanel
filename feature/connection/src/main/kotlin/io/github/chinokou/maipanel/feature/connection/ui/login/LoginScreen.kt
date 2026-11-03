package io.github.chinokou.maipanel.feature.connection.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiSecretField
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.SecureWindow
import io.github.chinokou.maipanel.core.ui.state.MaiStateContainer
import io.github.chinokou.maipanel.core.ui.state.MaiSubmitFeedback
import io.github.chinokou.maipanel.core.ui.state.SubmitState
import io.github.chinokou.maipanel.core.ui.state.rememberCountdown
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import java.time.Duration

/**
 * 登录页（docs/ARCHITECTURE.md §6.3 第 2 条、§9.2 第 1 条）。
 *
 * 令牌只存在于本页的 `TextFieldState` 与提交瞬间构造的 [Secret] 中，UiState 不含凭证。提交按钮在输入为空、
 * 限流倒计时未结束或正在提交时不可用；业务失败显示服务端消息，其他失败交给状态容器。
 *
 * @param state 页面状态。
 * @param onSubmit 提交令牌。
 * @param onRetry 状态容器的重试。
 * @param onDismissFeedback 关闭提交结果提示。
 * @param modifier 修饰符。
 */
@Composable
internal fun LoginScreen(
    state: LoginUiState,
    onSubmit: (Secret) -> Unit,
    onRetry: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // remember 持有输入：rememberTextFieldState 会把令牌放进可保存状态，进程重建后仍然保留。
    val tokenState: TextFieldState = remember { TextFieldState() }
    val countdown: Duration? by rememberCountdown(duration = state.retryAfter, restartKey = state.attempt)
    // 业务失败的消息同时来自会话状态与提交结果；提交结果已经显示同一条文案时不再重复显示。
    val persistentMessage: String? =
        state.message?.takeIf { state.submitState !is SubmitState.Failed }
    SecureWindow {
        MaiDetailTemplate(
            title = stringResource(R.string.connection_login_title),
            modifier = modifier,
            summary = {
                MaiText(
                    text = stringResource(R.string.connection_login_hint),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
            },
            primaryAction = {
                MaiButton(
                    text = stringResource(R.string.connection_login_submit),
                    onClick = {
                        val text: String = tokenState.text.toString()
                        if (text.isNotEmpty()) {
                            onSubmit(Secret.of(text))
                            tokenState.setTextAndPlaceCursorAtEnd("")
                        }
                    },
                    enabled = tokenState.text.isNotEmpty() && countdown == null && state.submitState != SubmitState.Submitting,
                    loading = state.submitState == SubmitState.Submitting,
                    modifier = Modifier.testTag(ConnectionTestTags.LOGIN_SUBMIT),
                )
            },
            sections = {
                item {
                    MaiStateContainer(
                        state = state.contentState,
                        onRetry = onRetry,
                        empty = {},
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.field)) {
                            val remaining: Duration? = countdown
                            if (remaining != null) {
                                MaiText(
                                    text =
                                        stringResource(
                                            R.string.connection_login_rate_limited,
                                            countdownSeconds(remaining),
                                        ),
                                    role = MaiTextRole.Body,
                                    tone = MaiTextTone.Danger,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                            if (persistentMessage != null) {
                                MaiText(
                                    text = persistentMessage,
                                    role = MaiTextRole.Body,
                                    tone = MaiTextTone.Danger,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                            MaiSecretField(
                                state = tokenState,
                                label = stringResource(R.string.connection_login_token_label),
                            )
                            MaiSubmitFeedback(state = state.submitState, onDismiss = onDismissFeedback)
                        }
                    }
                }
            },
        )
    }
}

/** 倒计时文案的秒数，向上取整。 */
private fun countdownSeconds(duration: Duration): Long = (duration.toMillis() + 999L) / 1_000L

@MaiPreviews
@Composable
private fun LoginScreenPreview() {
    MaiPreviewSurface {
        LoginScreen(
            state = LoginUiState(retryAfter = Duration.ofSeconds(30), attempt = 1L),
            onSubmit = {},
            onRetry = {},
            onDismissFeedback = {},
        )
    }
}

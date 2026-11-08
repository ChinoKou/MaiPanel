package io.github.chinokou.maipanel.feature.connection.ui.credential

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.rememberSensitiveClipboard
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 新令牌的安全展示层（docs/ARCHITECTURE.md §9.2 第 1、2 条）。
 *
 * 由维护宿主放在页面之上的对话框里，跨过 `Connecting` 与会话 id 的变化：服务器重新生成令牌后即使页面
 * 已被替换，用户仍能看到并复制新值。令牌原值只在这里读取一次，复制经敏感剪贴板；用户确认已保存后由
 * 调用方清除展示值。
 *
 * @param secret 要显示的凭证。
 * @param profileName 目标实例的显示名称；为空时不显示目标说明。
 * @param onSaved 用户确认已保存，清除展示值。
 * @param onDismiss 用户关闭对话框，同样清除展示值。
 * @param modifier 修饰符。
 */
@Composable
internal fun CredentialReveal(
    secret: Secret,
    profileName: String?,
    onSaved: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = rememberSensitiveClipboard()
    val scope: CoroutineScope = rememberCoroutineScope()
    val tokenText: String = revealToken(secret)
    val clipboardLabel: String = stringResource(R.string.connection_credential_title)
    MaiDialogContent(
        title = stringResource(R.string.connection_credential_title),
        onDismiss = onDismiss,
        modifier = modifier,
        body = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
            ) {
                MaiText(
                    text = stringResource(R.string.connection_credential_body),
                    role = MaiTextRole.Body,
                    tone = MaiTextTone.Secondary,
                )
                if (profileName != null) {
                    MaiText(
                        text = stringResource(R.string.connection_credential_target, profileName),
                        role = MaiTextRole.Caption,
                        tone = MaiTextTone.Secondary,
                    )
                }
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = CredentialMaxHeight)
                            .verticalScroll(rememberScrollState()),
                ) {
                    MaiText(
                        text = tokenText,
                        role = MaiTextRole.Code,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.testTag(ConnectionTestTags.CREDENTIAL_VALUE),
                    )
                }
            }
        },
        buttons = {
            MaiButton(
                text = stringResource(R.string.connection_credential_copy),
                onClick = {
                    scope.launch {
                        clipboard.copy(label = clipboardLabel, text = tokenText)
                    }
                },
                style = MaiButtonStyle.Secondary,
                modifier = Modifier.testTag(ConnectionTestTags.CREDENTIAL_COPY),
            )
            MaiButton(
                text = stringResource(R.string.connection_credential_saved),
                onClick = onSaved,
                modifier = Modifier.testTag(ConnectionTestTags.CREDENTIAL_SAVED),
            )
        },
    )
}

/** 令牌文字的滚动区高度上限：长令牌在字号放大时仍在对话框内。 */
private val CredentialMaxHeight = 160.dp

/** 读取凭证原值；准入位置由架构测试检查（docs/ARCHITECTURE.md R5）。 */
@ExposedSecretApi
private fun revealToken(secret: Secret): String = secret.reveal()

@MaiPreviews
@Composable
private fun CredentialRevealPreview() {
    MaiPreviewSurface {
        CredentialReveal(
            secret = Secret.of("3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"),
            profileName = "家里的 MaiBot",
            onSaved = {},
            onDismiss = {},
        )
    }
}

/** 没有实例名称的展示，用于目标信息不可用的恢复场景。 */
@MaiPreviews
@Composable
private fun CredentialRevealWithoutTargetPreview() {
    MaiPreviewSurface {
        CredentialReveal(
            secret = Secret.of("Abcdefgh1!Abcdefgh1!"),
            profileName = null,
            onSaved = {},
            onDismiss = {},
        )
    }
}

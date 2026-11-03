package io.github.chinokou.maipanel.feature.connection.ui.credential

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.security.ExposedSecretApi
import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.ui.secure.rememberSensitiveClipboard
import io.github.chinokou.maipanel.core.ui.template.MaiDetailTemplate
import io.github.chinokou.maipanel.feature.connection.R
import io.github.chinokou.maipanel.feature.connection.ui.ConnectionTestTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 凭证展示（docs/ARCHITECTURE.md §9.2 第 1、2 条）。
 *
 * 由访问令牌管理页在重新生成成功后整页显示：令牌原值只在这里读取一次，复制经敏感剪贴板，用户确认
 * 已保存后由调用方清除展示值。整个令牌管理页包在 `SecureWindow` 中，本组件不重复施加。
 *
 * @param secret 要显示的凭证。
 * @param onSaved 用户确认已保存。
 * @param modifier 修饰符。
 */
@Composable
internal fun CredentialReveal(
    secret: Secret,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = rememberSensitiveClipboard()
    val scope: CoroutineScope = rememberCoroutineScope()
    val tokenText: String = revealToken(secret)
    val clipboardLabel: String = stringResource(R.string.connection_credential_title)
    MaiDetailTemplate(
        title = stringResource(R.string.connection_credential_title),
        modifier = modifier,
        summary = {
            MaiText(
                text = stringResource(R.string.connection_credential_body),
                role = MaiTextRole.Body,
            )
        },
        primaryAction = {
            Row(horizontalArrangement = Arrangement.spacedBy(MaiSpacing.inline)) {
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
            }
        },
        sections = {
            item {
                MaiText(
                    text = tokenText,
                    role = MaiTextRole.Code,
                    maxLines = Int.MAX_VALUE,
                    overflow = TextOverflow.Visible,
                )
            }
        },
    )
}

/** 读取凭证原值；准入位置由架构测试检查（docs/ARCHITECTURE.md R5）。 */
@ExposedSecretApi
private fun revealToken(secret: Secret): String = secret.reveal()

@MaiPreviews
@Composable
private fun CredentialRevealPreview() {
    MaiPreviewSurface {
        CredentialReveal(
            secret = Secret.of("3f9c1d7a52b84e60a1c9d3f70b26e85c4d18a7f902b6e3c5a01d8f47b29e63c0"),
            onSaved = {},
        )
    }
}

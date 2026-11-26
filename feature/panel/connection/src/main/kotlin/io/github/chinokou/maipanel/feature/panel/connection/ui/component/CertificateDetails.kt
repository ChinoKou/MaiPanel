package io.github.chinokou.maipanel.feature.panel.connection.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.feature.panel.connection.R
import io.github.chinokou.maipanel.feature.panel.connection.ui.model.CertificateUi

/**
 * 服务端证书的字段列表（docs/ARCHITECTURE.md §6.7 第 3 条）。
 *
 * 实例编辑页的测试结果与连接页的证书确认共用一组字段，证书与用户名只在用户确认时展示。
 *
 * @param certificate 证书的界面模型。
 * @param modifier 修饰符。
 */
@Composable
internal fun CertificateDetails(
    certificate: CertificateUi,
    modifier: Modifier = Modifier,
) {
    val separator: String = stringResource(R.string.connection_list_separator)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaiSpacing.field),
    ) {
        CertificateField(
            label = stringResource(R.string.connection_editor_certificate_fingerprint),
            value = certificate.fingerprint,
        )
        CertificateField(
            label = stringResource(R.string.connection_editor_certificate_subject),
            value = certificate.subject,
        )
        CertificateField(
            label = stringResource(R.string.connection_editor_certificate_issuer),
            value = certificate.issuer,
        )
        CertificateField(
            label = stringResource(R.string.connection_editor_certificate_expires),
            value = certificate.notAfterText,
        )
        CertificateField(
            label = stringResource(R.string.connection_editor_certificate_names),
            value = certificate.subjectAltNames.joinToString(separator = separator),
        )
    }
}

/** 证书的一项字段：标签在上、值在下。 */
@Composable
private fun CertificateField(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline / 2)) {
        MaiText(text = label, role = MaiTextRole.Caption, tone = MaiTextTone.Secondary)
        MaiText(text = value, role = MaiTextRole.Body)
    }
}

package io.github.chinokou.maipanel.core.ui.scanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiButton
import io.github.chinokou.maipanel.core.designsystem.component.MaiButtonStyle
import io.github.chinokou.maipanel.core.designsystem.component.MaiDialogContent
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * 相机二维码扫描宿主接口。
 *
 * 相机与图像解码实现位于应用平台层，功能模块通过该接口触发纯开源本地扫码浮层。
 */
public fun interface QrScannerHost {
    @Composable
    public fun Render(
        onScanned: (String) -> Unit,
        onDismiss: () -> Unit,
    )
}

/** 预览与测试环境使用的占位扫码宿主。 */
public object PreviewQrScannerHost : QrScannerHost {
    @Composable
    override fun Render(
        onScanned: (String) -> Unit,
        onDismiss: () -> Unit,
    ) {
        MaiDialogContent(
            title = stringResource(R.string.mai_qr_scanner_preview_title),
            onDismiss = onDismiss,
            body = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
                ) {
                    MaiText(
                        text = stringResource(R.string.mai_qr_scanner_preview_body),
                        role = MaiTextRole.Body,
                        tone = MaiTextTone.Secondary,
                    )
                }
            },
            buttons = {
                MaiButton(
                    text = stringResource(R.string.mai_lightbox_close),
                    onClick = onDismiss,
                    style = MaiButtonStyle.Secondary,
                )
            },
        )
    }
}

/** 当前组合使用的二维码扫码宿主，由应用外壳提供。 */
public val LocalQrScannerHost: ProvidableCompositionLocal<QrScannerHost> =
    staticCompositionLocalOf { PreviewQrScannerHost }

/** 显示全屏二维码扫描浮层。 */
@Composable
public fun MaiQrScannerOverlay(
    onScanned: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    LocalQrScannerHost.current.Render(
        onScanned = onScanned,
        onDismiss = onDismiss,
    )
}

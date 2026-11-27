package io.github.chinokou.maipanel.core.ui.webhost

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import io.github.chinokou.maipanel.core.designsystem.component.MaiCard
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.component.MaiTextTone
import io.github.chinokou.maipanel.core.designsystem.token.MaiSpacing
import io.github.chinokou.maipanel.core.designsystem.token.MaiTextRole
import io.github.chinokou.maipanel.core.ui.R

/**
 * 沙箱 HTML 文档渲染接口（docs/ARCHITECTURE.md §9.3、R8）。
 *
 * 浏览器内核类型只存在于 `app/platform/webview/`；feature 与 `core:ui` 仅通过本接口消费
 * 由应用外壳提供的沙箱网页宿主，实现无网络访问、无本地文件访问、无凭证注入的受控展示。
 */
public fun interface SandboxedHtmlRenderer {
    @Composable
    public fun Render(
        html: String,
        onExternalLink: (String) -> Unit,
        modifier: Modifier,
    )
}

/** 预览与纯测试环境使用的沙箱 HTML 占位渲染器。 */
public object PreviewSandboxedHtmlRenderer : SandboxedHtmlRenderer {
    @Composable
    override fun Render(
        html: String,
        onExternalLink: (String) -> Unit,
        modifier: Modifier,
    ) {
        MaiCard(modifier = modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(MaiSpacing.field),
                verticalArrangement = Arrangement.spacedBy(MaiSpacing.inline),
            ) {
                MaiText(
                    text = stringResource(R.string.mai_webhost_preview_title),
                    role = MaiTextRole.Label,
                )
                MaiText(
                    text = stringResource(R.string.mai_webhost_preview_size, html.length),
                    role = MaiTextRole.Caption,
                    tone = MaiTextTone.Secondary,
                )
            }
        }
    }
}

/** 当前组合的沙箱 HTML 渲染宿主，由应用外壳提供。 */
public val LocalSandboxedHtmlRenderer: ProvidableCompositionLocal<SandboxedHtmlRenderer> =
    staticCompositionLocalOf { PreviewSandboxedHtmlRenderer }

/** 渲染由会话原生拉取的只读 HTML 调试快照（如推理过程 HTML 预览）。 */
@Composable
public fun MaiSandboxedHtmlView(
    html: String,
    onExternalLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        PreviewSandboxedHtmlRenderer.Render(
            html = html,
            onExternalLink = onExternalLink,
            modifier = modifier,
        )
        return
    }
    LocalSandboxedHtmlRenderer.current.Render(
        html = html,
        onExternalLink = onExternalLink,
        modifier = modifier,
    )
}

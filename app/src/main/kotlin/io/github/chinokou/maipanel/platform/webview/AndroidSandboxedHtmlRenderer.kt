package io.github.chinokou.maipanel.platform.webview

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.github.chinokou.maipanel.core.ui.webhost.SandboxedHtmlRenderer
import java.io.ByteArrayInputStream

/**
 * 隔离沙箱网页宿主实现（AGENTS.md §6.5、docs/ARCHITECTURE.md §9.3、R8）。
 *
 * 严格约束：
 * - 仅存在于 `app/platform/webview` 包内，其他模块不接触 `android.webkit.*`。
 * - 禁止 file、content 与 intent scheme；拦截并拒绝全部外部网络请求。
 * - 永不注入 `maibot_session` 或任何 WebUI 凭证，也不开放任意 JS bridge。
 */
internal class AndroidSandboxedHtmlRenderer : SandboxedHtmlRenderer {
    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    override fun Render(
        html: String,
        onExternalLink: (String) -> Unit,
        modifier: Modifier,
    ) {
        val context = LocalContext.current
        val latestOnExternalLink = rememberUpdatedState(onExternalLink)
        val webView: WebView =
            remember(context) {
                WebView(context).apply {
                    settings.apply {
                        // 推理 HTML 调试快照依赖内联折叠脚本；仅允许运行在离线沙箱源下且不提供任何原生桥接。
                        javaScriptEnabled = true
                        domStorageEnabled = false
                        databaseEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        @Suppress("DEPRECATION")
                        allowFileAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        allowUniversalAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        saveFormData = false
                        setGeolocationEnabled(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        builtInZoomControls = true
                        displayZoomControls = false
                        loadWithOverviewMode = true
                        useWideViewPort = true
                    }
                    webViewClient =
                        object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): WebResourceResponse? {
                                val url: String = request?.url?.toString().orEmpty()
                                // 仅放行初始沙箱占位根地址本身，拒绝一切外部网络请求与本地路径访问。
                                if (url == SANDBOX_BASE_URL || url == "${SANDBOX_BASE_URL}index.html") {
                                    return null
                                }
                                return WebResourceResponse(
                                    "text/plain",
                                    "utf-8",
                                    403,
                                    "Blocked by sandbox",
                                    emptyMap(),
                                    ByteArrayInputStream(ByteArray(0)),
                                )
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme: String = uri.scheme?.lowercase().orEmpty()
                                if (scheme == "http" || scheme == "https") {
                                    val url: String = uri.toString()
                                    if (!url.startsWith(SANDBOX_BASE_URL)) {
                                        latestOnExternalLink.value(url)
                                    }
                                }
                                // 拒绝 file / content / intent 与任何站内跳转。
                                return true
                            }
                        }
                }
            }

        DisposableEffect(webView) {
            onDispose {
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.clearHistory()
                webView.removeAllViews()
                webView.destroy()
            }
        }

        AndroidView(
            factory = { webView },
            update = { view ->
                val tag: String? = view.tag as? String
                if (tag != html) {
                    view.tag = html
                    view.loadDataWithBaseURL(
                        SANDBOX_BASE_URL,
                        html,
                        "text/html",
                        "UTF-8",
                        null,
                    )
                }
            },
            modifier = modifier.fillMaxSize(),
        )
    }

    private companion object {
        const val SANDBOX_BASE_URL: String = "https://sandbox.invalid/"
    }
}

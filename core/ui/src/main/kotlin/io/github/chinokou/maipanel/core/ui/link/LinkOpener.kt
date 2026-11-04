package io.github.chinokou.maipanel.core.ui.link

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import io.github.chinokou.maipanel.core.common.platform.LinkOpener
import io.github.chinokou.maipanel.core.common.platform.LinkResult

/**
 * 当前组合的链接打开入口（docs/ARCHITECTURE.md §11.5）。
 *
 * 应用外壳以 [rememberLinkOpener] 的结果提供，测试与预览提供 `FakeLinkOpener`。读取默认值属于装配缺陷，
 * 抛出 [IllegalStateException]。
 */
public val LocalLinkOpener: ProvidableCompositionLocal<LinkOpener> =
    staticCompositionLocalOf {
        throw IllegalStateException("应用外壳必须提供 LinkOpener（docs/ARCHITECTURE.md §11.5）")
    }

/**
 * 打开网页链接的实现（docs/ARCHITECTURE.md §11.5）。
 *
 * 先用 `CustomTabsIntent`，捕获 [ActivityNotFoundException] 后改用 `Intent.ACTION_VIEW`，
 * 两次都没有处理方时返回 [LinkResult.NoBrowser]。只接受 `http` 与 `https`。
 */
@Composable
public fun rememberLinkOpener(): LinkOpener {
    val context: Context = LocalContext.current
    return remember(context) { AndroidLinkOpener(context = context) }
}

/**
 * 链接的 scheme 是否受支持：`http` 与 `https`；相对链接没有 scheme，不受支持。
 *
 * `MaiMarkdown` 与需要判断是否提供"打开链接"入口的页面共用这一条判定。
 */
public fun isHttpLink(url: String): Boolean {
    val scheme: String = url.toUri().scheme ?: return false
    return scheme.equals(SCHEME_HTTP, ignoreCase = true) || scheme.equals(SCHEME_HTTPS, ignoreCase = true)
}

private class AndroidLinkOpener(
    private val context: Context,
) : LinkOpener {
    override fun open(url: String): LinkResult {
        if (!isHttpLink(url)) {
            return LinkResult.Unsupported
        }
        val uri: Uri = url.toUri()
        return try {
            CustomTabsIntent.Builder().build().launchUrl(context, uri)
            LinkResult.Opened
        } catch (_: ActivityNotFoundException) {
            openWithView(uri)
        }
    }

    private fun openWithView(uri: Uri): LinkResult =
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            LinkResult.Opened
        } catch (_: ActivityNotFoundException) {
            LinkResult.NoBrowser
        }
}

private const val SCHEME_HTTP: String = "http"

private const val SCHEME_HTTPS: String = "https"

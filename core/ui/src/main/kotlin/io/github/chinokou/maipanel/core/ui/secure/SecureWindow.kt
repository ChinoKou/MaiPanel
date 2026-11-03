package io.github.chinokou.maipanel.core.ui.secure

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviewSurface
import io.github.chinokou.maipanel.core.designsystem.component.MaiPreviews
import io.github.chinokou.maipanel.core.designsystem.component.MaiText

/** 当前窗口的控制器；由 [ProvideSecureWindow] 提供。 */
internal val LocalSecureWindowController: ProvidableCompositionLocal<SecureWindowController?> =
    staticCompositionLocalOf { null }

/**
 * 用当前 Activity 的窗口建立控制器并提供给内容（docs/ARCHITECTURE.md §9.2 第 2 条）。
 *
 * 预览中没有 Activity，控制器为 null；预览里的 [SecureWindow] 只显示内容。
 */
@Composable
public fun ProvideSecureWindow(content: @Composable () -> Unit) {
    val activity = LocalActivity.current
    val controller: SecureWindowController? =
        remember(activity) {
            activity?.let { current -> SecureWindowController(current.window) }
        }
    CompositionLocalProvider(LocalSecureWindowController provides controller, content = content)
}

/**
 * 在组合期间申请 `FLAG_SECURE`，离开组合时释放（docs/ARCHITECTURE.md §9.2 第 2 条）。
 *
 * 预览中只显示内容；不在 [ProvideSecureWindow] 内且不在预览中时抛出 `IllegalStateException`。
 */
@Composable
public fun SecureWindow(content: @Composable () -> Unit) {
    if (LocalInspectionMode.current) {
        content()
        return
    }
    val controller: SecureWindowController =
        checkNotNull(LocalSecureWindowController.current) {
            "SecureWindow 必须放在 ProvideSecureWindow 内（docs/ARCHITECTURE.md §9.2）"
        }
    DisposableEffect(controller) {
        controller.acquire()
        onDispose { controller.release() }
    }
    content()
}

@MaiPreviews
@Composable
private fun SecureWindowPreview() {
    MaiPreviewSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            ProvideSecureWindow {
                SecureWindow {
                    MaiText(text = "凭证页面：内容受 FLAG_SECURE 保护。")
                }
            }
        }
    }
}

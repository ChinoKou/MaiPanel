package io.github.chinokou.maipanel.core.designsystem.theme

import android.app.UiModeManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * 读取系统对比度设置，变化时触发重组（docs/ARCHITECTURE.md §11.4 第 2 条）。
 *
 * 取值来自 `UiModeManager.getContrast()`：`0` 为默认对比度，`1` 为最高，`-1` 为最低。
 * 只有 Android 14 及以上提供该设置，更低的版本恒为 `0`。
 */
@Composable
public fun rememberSystemContrast(): Float =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        rememberSystemContrastApi34()
    } else {
        0f
    }

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun rememberSystemContrastApi34(): Float {
    val context = LocalContext.current
    val uiModeManager: UiModeManager =
        remember(context) {
            checkNotNull(context.getSystemService(UiModeManager::class.java)) {
                "UiModeManager 是系统服务，取不到说明运行环境异常"
            }
        }
    var contrast: Float by remember(uiModeManager) { mutableFloatStateOf(uiModeManager.contrast) }

    DisposableEffect(uiModeManager) {
        val listener = UiModeManager.ContrastChangeListener { newContrast -> contrast = newContrast }
        uiModeManager.addContrastChangeListener(context.mainExecutor, listener)
        onDispose { uiModeManager.removeContrastChangeListener(listener) }
    }

    return contrast
}

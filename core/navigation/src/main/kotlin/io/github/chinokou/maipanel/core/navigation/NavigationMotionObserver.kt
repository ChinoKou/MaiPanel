package io.github.chinokou.maipanel.core.navigation

import android.view.Window
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/** 浮层的运动状态由持有 SheetState 的场景提供，普通页面使用自己的生命周期。 */
public val LocalNavigationMotionSettled: ProvidableCompositionLocal<Boolean?> = staticCompositionLocalOf { null }

/** 独立窗口登记只传递窗口，不允许页面取得平台采集实现。 */
public fun interface NavigationWindowObserver {
    public fun attach(window: Window): AutoCloseable
}

/** 预览及普通测试不安装窗口观察器。 */
public val LocalNavigationWindowObserver: ProvidableCompositionLocal<NavigationWindowObserver?> = staticCompositionLocalOf { null }

package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable

/**
 * 运动令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 三个时长按作用范围划分：`short` 用于按键反馈等，`medium` 用于面板展开、内容切换与顶层切换，
 * `long` 用于页面级转场。每个时长配一条缓动曲线。
 */
public object MaiMotion {
    /** 短时长，毫秒。 */
    public val short: Int
        @Composable get() = LocalMaiThemeTokens.current.motion.shortMillis

    /** 中等时长，毫秒。 */
    public val medium: Int
        @Composable get() = LocalMaiThemeTokens.current.motion.mediumMillis

    /** 长时长，毫秒。 */
    public val long: Int
        @Composable get() = LocalMaiThemeTokens.current.motion.longMillis

    /** 短时长对应的缓动曲线，由当前主题指定。 */
    public val shortEasing: Easing
        @Composable get() = LocalMaiThemeTokens.current.motion.shortEasing

    /** 中等时长对应的缓动曲线，由当前主题指定。 */
    public val mediumEasing: Easing
        @Composable get() = LocalMaiThemeTokens.current.motion.mediumEasing

    /** 长时长对应的缓动曲线，由当前主题指定。 */
    public val longEasing: Easing
        @Composable get() = LocalMaiThemeTokens.current.motion.longEasing
}

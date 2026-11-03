package io.github.chinokou.maipanel.core.designsystem.token

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing

/**
 * 运动令牌（docs/ARCHITECTURE.md §11.4 第 1 条）。
 *
 * 三个时长按作用范围划分：`short` 用于按键反馈等，`medium` 用于面板展开与内容切换，
 * `long` 用于页面级转场。每个时长配一条缓动曲线。
 */
public object MaiMotion {
    /** 短时长，毫秒。 */
    public val short: Int = 100

    /** 中等时长，毫秒。 */
    public val medium: Int = 220

    /** 长时长，毫秒。 */
    public val long: Int = 400

    /** 短时长对应的曲线：先快后慢。 */
    public val shortEasing: Easing = FastOutLinearInEasing

    /** 中等时长对应的曲线：两端缓入缓出。 */
    public val mediumEasing: Easing = FastOutSlowInEasing

    /** 长时长对应的曲线：先慢后快。 */
    public val longEasing: Easing = LinearOutSlowInEasing
}

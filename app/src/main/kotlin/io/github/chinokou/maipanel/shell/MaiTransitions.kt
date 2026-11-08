package io.github.chinokou.maipanel.shell

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.navigation3.scene.Scene

/** 连接与主界面之间的整页运动（docs/ARCHITECTURE.md §11.4）。 */
internal object MaiShellMotion {
    /** 整页位移，单位 dp。 */
    const val SHIFT_DP: Int = 16

    /** 整页起始缩放。 */
    const val START_SCALE: Float = 0.98f
}

/**
 * 页面切换不带转场动画（docs/ARCHITECTURE.md §11.4）。
 *
 * 切换顶层与进出二级页只做内容替换，不做插值；预测式返回不在此配置，仍由导航库按手势推进。
 */
internal fun <T : Any> instantSceneTransition(): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform =
    {
        EnterTransition.None togetherWith ExitTransition.None
    }

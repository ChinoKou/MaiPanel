package io.github.chinokou.maipanel.shell

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.navigation.Destination

/** 一次页面转场使用的时长与曲线。 */
internal data class MaiTransitionTiming(
    val durationMillis: Int,
    val easing: Easing,
)

/** 页面级转场的移动关系（docs/ARCHITECTURE.md §11.4）。 */
internal object MaiPageMotion {
    /** 二级页进入时来源页后退的比例。 */
    const val SOURCE_PARALLAX: Float = -0.25f

    /** 顶层切换时两个页面的反向位移，单位 dp。 */
    const val TOP_LEVEL_SHIFT_DP: Int = 24

    /** 新页进入的起始横向位移：前进从内容宽度处进入，返回从四分之一宽度处回到原位。 */
    fun enterOffset(
        width: Int,
        forward: Boolean,
    ): Int = if (forward) width else (width * SOURCE_PARALLAX).toInt()

    /** 来源页退出的横向位移：前进后退四分之一宽度，返回时移出到内容宽度。 */
    fun exitOffset(
        width: Int,
        forward: Boolean,
    ): Int = if (forward) (width * SOURCE_PARALLAX).toInt() else width

    /** 顶层切换的位移：新页与旧页反向移动同一距离，方向按挂载顺序。 */
    fun topLevelOffset(
        shiftPx: Int,
        movingForward: Boolean,
        entering: Boolean,
    ): Int =
        when {
            movingForward && entering -> shiftPx
            movingForward -> -shiftPx
            entering -> -shiftPx
            else -> shiftPx
        }
}

/** 连接与主界面之间的整页运动（docs/ARCHITECTURE.md §11.4）。 */
internal object MaiShellMotion {
    /** 整页位移，单位 dp。 */
    const val SHIFT_DP: Int = 16

    /** 整页起始缩放。 */
    const val START_SCALE: Float = 0.98f
}

/**
 * 页面转场（docs/ARCHITECTURE.md §11.4、§10.3）。
 *
 * 按场景分类：两个场景的最后一项都是顶层目的地且不同时，按挂载顺序做固定反向位移加透明度；其余情况
 * 按二级页处理，新页从内容宽度处进入、来源页后退四分之一宽度。分类只看场景里的条目与其目的地类型，
 * 不比较 `Scene.key` 字符串。
 *
 * @param topLevels 顶层目的地列表，顺序即挂载顺序。
 * @param forward 是否为前进方向；pop 转场取 false。
 */
@Composable
internal fun <T : Any> maiScreenTransition(
    topLevels: List<Destination>,
    forward: Boolean = true,
): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val pageMillis: Int = MaiMotion.long
    val pageEasing: Easing = MaiMotion.longEasing
    val topMillis: Int = MaiMotion.medium
    val topEasing: Easing = MaiMotion.mediumEasing
    val shiftPx: Int = with(LocalDensity.current) { MaiPageMotion.TOP_LEVEL_SHIFT_DP.dp.roundToPx() }
    val order: List<Destination> = remember(topLevels) { topLevels.toList() }
    return remember(order, forward, pageMillis, pageEasing, topMillis, topEasing, shiftPx) {
        {
            val initialDestination: Destination? = destinationOf(initialState)
            val targetDestination: Destination? = destinationOf(targetState)
            if (isTopLevelSwitch(initialDestination, targetDestination, order)) {
                val movingForward: Boolean = order.indexOf(targetDestination) > order.indexOf(initialDestination)
                topLevelTransform(
                    timing = MaiTransitionTiming(durationMillis = topMillis, easing = topEasing),
                    movingForward = movingForward,
                    shiftPx = shiftPx,
                )
            } else {
                pageTransform(
                    timing = MaiTransitionTiming(durationMillis = pageMillis, easing = pageEasing),
                    forward = forward,
                )
            }
        }
    }
}

/**
 * 返回时的页面转场，方向与进入相反。
 *
 * @param topLevels 顶层目的地列表。
 */
@Composable
internal fun <T : Any> maiScreenPopTransition(
    topLevels: List<Destination>,
): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = maiScreenTransition(topLevels = topLevels, forward = false)

/** 起始与目标场景的最后一项都是顶层目的地且不同时，这是一次顶层切换。 */
internal fun isTopLevelSwitch(
    initialDestination: Destination?,
    targetDestination: Destination?,
    topLevels: List<Destination>,
): Boolean =
    initialDestination != null &&
        targetDestination != null &&
        initialDestination != targetDestination &&
        initialDestination in topLevels &&
        targetDestination in topLevels

/**
 * 二级页的移动：新页从内容宽度处进入，来源页后退四分之一宽度；返回时方向相反。
 *
 * @param timing 时长与曲线。
 * @param forward 是否为前进方向。
 */
internal fun pageTransform(
    timing: MaiTransitionTiming,
    forward: Boolean,
): ContentTransform {
    val slideSpec = tween<IntOffset>(durationMillis = timing.durationMillis, easing = timing.easing)
    val fadeSpec = tween<Float>(durationMillis = timing.durationMillis, easing = timing.easing)
    val enterFrom: (Int) -> Int = { width -> MaiPageMotion.enterOffset(width = width, forward = forward) }
    val exitTo: (Int) -> Int = { width -> MaiPageMotion.exitOffset(width = width, forward = forward) }
    return slideInHorizontally(animationSpec = slideSpec, initialOffsetX = enterFrom) + fadeIn(animationSpec = fadeSpec) togetherWith
        slideOutHorizontally(animationSpec = slideSpec, targetOffsetX = exitTo) + fadeOut(animationSpec = fadeSpec)
}

/**
 * 顶层切换的移动：按挂载顺序决定方向，新旧页反向移动固定距离并辅以透明度。
 *
 * @param timing 时长与曲线。
 * @param movingForward 是否移动到挂载顺序更靠后的顶层。
 * @param shiftPx 位移像素值。
 */
internal fun topLevelTransform(
    timing: MaiTransitionTiming,
    movingForward: Boolean,
    shiftPx: Int,
): ContentTransform {
    val slideSpec = tween<IntOffset>(durationMillis = timing.durationMillis, easing = timing.easing)
    val fadeSpec = tween<Float>(durationMillis = timing.durationMillis, easing = timing.easing)
    val enterFrom: (Int) -> Int = {
        MaiPageMotion.topLevelOffset(shiftPx = shiftPx, movingForward = movingForward, entering = true)
    }
    val exitTo: (Int) -> Int = {
        MaiPageMotion.topLevelOffset(shiftPx = shiftPx, movingForward = movingForward, entering = false)
    }
    return slideInHorizontally(animationSpec = slideSpec, initialOffsetX = enterFrom) + fadeIn(animationSpec = fadeSpec) togetherWith
        slideOutHorizontally(animationSpec = slideSpec, targetOffsetX = exitTo) + fadeOut(animationSpec = fadeSpec)
}

/** 场景最后一项登记的目的地；没有登记时返回 null。 */
internal fun destinationOf(scene: Scene<*>): Destination? = scene.entries.lastOrNull()?.sceneDestination()

/** 条目 metadata 中登记目的地用的键：场景分类只读这个有类型的值。 */
internal const val SCENE_DESTINATION_KEY: String = "mai-scene-destination"

/** 条目登记的目的地类型。 */
internal fun NavEntry<*>.sceneDestination(): Destination? = metadata[SCENE_DESTINATION_KEY] as? Destination

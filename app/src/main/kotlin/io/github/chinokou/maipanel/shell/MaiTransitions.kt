package io.github.chinokou.maipanel.shell

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.scene.Scene
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotion
import io.github.chinokou.maipanel.core.navigation.Destination

/** 一次转场使用的时长与曲线。 */
internal data class MaiTransitionTiming(
    val durationMillis: Int,
    val easing: Easing,
)

/**
 * 页面转场（docs/ARCHITECTURE.md §11.4）。
 *
 * 时长与曲线取自设计令牌：顶层目的地之间切换用 `MaiMotion.medium`，其余用 `MaiMotion.long`。
 * 转场仍是淡入淡出，过渡期间两个场景同时组合；这里只缩短时长。
 *
 * 单窗格场景的 `key` 就是最后一个条目的内容标识（navigation3 的 `SinglePaneScene` 取
 * `entries.last().contentKey`），所以顶层切换按场景标识判断。列表-详情等复合场景的标识是窗格
 * 标识，不属于顶层目的地，按普通页面使用长时长。
 *
 * @param topLevels 顶层目的地集合。
 */
@Composable
internal fun <T : Any> maiScreenTransition(topLevels: Set<Destination>): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val longMillis: Int = MaiMotion.long
    val longEasing: Easing = MaiMotion.longEasing
    val mediumMillis: Int = MaiMotion.medium
    val mediumEasing: Easing = MaiMotion.mediumEasing
    val longTiming = MaiTransitionTiming(durationMillis = longMillis, easing = longEasing)
    val mediumTiming = MaiTransitionTiming(durationMillis = mediumMillis, easing = mediumEasing)
    val topLevelKeys: Set<Any> = remember(topLevels) { topLevelContentKeys(topLevels) }
    return remember(topLevelKeys, longTiming, mediumTiming) {
        {
            val topLevelSwitch: Boolean = isTopLevelSwitch(initialState.key, targetState.key, topLevelKeys)
            val timing: MaiTransitionTiming = timingFor(topLevelSwitch = topLevelSwitch, long = longTiming, medium = mediumTiming)
            transitionContentTransform(timing = timing)
        }
    }
}

/**
 * 返回时的转场，取值规则与 [maiScreenTransition] 相同。
 *
 * @param topLevels 顶层目的地集合。
 */
@Composable
internal fun <T : Any> maiScreenPopTransition(
    topLevels: Set<Destination>,
): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = maiScreenTransition(topLevels = topLevels)

/** 顶层切换用中等时长，其余用长时长。 */
internal fun timingFor(
    topLevelSwitch: Boolean,
    long: MaiTransitionTiming,
    medium: MaiTransitionTiming,
): MaiTransitionTiming = if (topLevelSwitch) medium else long

/** 按给定时长与曲线构造淡入淡出的 [ContentTransform]。 */
internal fun transitionContentTransform(timing: MaiTransitionTiming): ContentTransform {
    val spec = tween<Float>(durationMillis = timing.durationMillis, easing = timing.easing)
    return fadeIn(animationSpec = spec) togetherWith fadeOut(animationSpec = spec)
}

/** 起始与目标场景都属于给定集合时，这是一次顶层切换。 */
internal fun isTopLevelSwitch(
    initialKey: Any,
    targetKey: Any,
    topLevelKeys: Set<Any>,
): Boolean = initialKey in topLevelKeys && targetKey in topLevelKeys

/** 顶层目的地的场景标识集合。 */
internal fun topLevelContentKeys(topLevels: Set<Destination>): Set<Any> =
    topLevels.mapTo(mutableSetOf()) { destination -> topLevelContentKey(destination) }

/** 条目内容标识的默认构造：`key.toString()` 与 `key::class` 的拼接。 */
internal fun topLevelContentKey(destination: Destination): Any = "$destination:${destination::class}"

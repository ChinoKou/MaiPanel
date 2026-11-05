package io.github.chinokou.maipanel.shell

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.designsystem.token.LocalMaiThemeTokens
import io.github.chinokou.maipanel.core.designsystem.token.MaiMotionTokens
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.overview.Overview
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 页面转场的时长与曲线（docs/ARCHITECTURE.md §11.4）。
 *
 * 顶层目的地之间切换用 `MaiMotion.medium` 与 `mediumEasing`，其余用 `MaiMotion.long` 与
 * `longEasing`；转场是淡入淡出，过渡期间两个场景同时组合。
 */
@RunWith(AndroidJUnit4::class)
class MaiTransitionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val topLevels: Set<Destination> = setOf(Overview, Settings)

    private fun setUpTheme() {
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                capturedMotion = LocalMaiThemeTokens.current.motion
            }
        }
        composeRule.waitForIdle()
    }

    private var capturedMotion: MaiMotionTokens? = null

    @Test
    fun motionTokensMatchTheDesignSystem() {
        setUpTheme()
        val motion = checkNotNull(capturedMotion)

        assertEquals(100, motion.shortMillis)
        assertEquals(220, motion.mediumMillis)
        assertEquals(400, motion.longMillis)
        assertEquals(FastOutSlowInEasing, motion.mediumEasing)
        assertEquals(LinearOutSlowInEasing, motion.longEasing)
        assertNotEquals(motion.mediumEasing, motion.longEasing)
    }

    @Test
    fun topLevelSwitchUsesMediumTiming() {
        setUpTheme()
        val motion = checkNotNull(capturedMotion)
        val long = MaiTransitionTiming(durationMillis = motion.longMillis, easing = motion.longEasing)
        val medium = MaiTransitionTiming(durationMillis = motion.mediumMillis, easing = motion.mediumEasing)

        val timing: MaiTransitionTiming = timingFor(topLevelSwitch = true, long = long, medium = medium)
        assertEquals(medium, timing)
        assertEquals(220, timing.durationMillis)
        assertEquals(motion.mediumEasing, timing.easing)
    }

    @Test
    fun nestedNavigationUsesLongTiming() {
        setUpTheme()
        val motion = checkNotNull(capturedMotion)
        val long = MaiTransitionTiming(durationMillis = motion.longMillis, easing = motion.longEasing)
        val medium = MaiTransitionTiming(durationMillis = motion.mediumMillis, easing = motion.mediumEasing)

        val timing: MaiTransitionTiming = timingFor(topLevelSwitch = false, long = long, medium = medium)
        assertEquals(long, timing)
        assertEquals(400, timing.durationMillis)
        assertEquals(motion.longEasing, timing.easing)
    }

    @Test
    fun contentTransformUsesTheSelectedTimings() {
        setUpTheme()
        val motion = checkNotNull(capturedMotion)

        val mediumTransform: ContentTransform =
            transitionContentTransform(
                MaiTransitionTiming(durationMillis = motion.mediumMillis, easing = motion.mediumEasing),
            )
        assertEquals(
            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            mediumTransform.targetContentEnter,
        )
        assertEquals(
            fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            mediumTransform.initialContentExit,
        )

        val longTransform: ContentTransform =
            transitionContentTransform(
                MaiTransitionTiming(durationMillis = motion.longMillis, easing = motion.longEasing),
            )
        assertEquals(
            fadeIn(animationSpec = tween(400, easing = LinearOutSlowInEasing)),
            longTransform.targetContentEnter,
        )
        assertEquals(
            fadeOut(animationSpec = tween(400, easing = LinearOutSlowInEasing)),
            longTransform.initialContentExit,
        )
    }

    @Test
    fun onlyBothTopLevelScenesCountAsTopLevelSwitch() {
        val keys: Set<Any> = topLevelContentKeys(topLevels)

        assertTrue(isTopLevelSwitch(topLevelContentKey(Overview), topLevelContentKey(Settings), keys))
        assertFalse(isTopLevelSwitch(topLevelContentKey(Overview), "nested-scene", keys))
        assertFalse(isTopLevelSwitch("nested-scene", topLevelContentKey(Overview), keys))
        assertEquals(2, keys.size)
    }

    /** 返回方向的转场工厂在顶层之间切换时用中等时长。 */
    @Test
    fun popBetweenTopLevelsUsesMediumTiming() {
        val initial = TestScene(sceneKey = topLevelContentKey(Settings), label = "设置页")
        val targetScene = TestScene(sceneKey = topLevelContentKey(Overview), label = "概览页")
        val produced: ContentTransform? = capturePopTransition(initial = initial, target = targetScene)

        val transform: ContentTransform = checkNotNull(produced) { "返回方向的转场工厂没有被调用" }
        assertEquals(
            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            transform.targetContentEnter,
        )
        assertEquals(
            fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)),
            transform.initialContentExit,
        )
    }

    /** 返回方向从普通页面回到顶层时用长时长。 */
    @Test
    fun popFromNestedPageUsesLongTiming() {
        val initial = TestScene(sceneKey = "nested-scene", label = "嵌套页")
        val targetScene = TestScene(sceneKey = topLevelContentKey(Overview), label = "概览页")
        val produced: ContentTransform? = capturePopTransition(initial = initial, target = targetScene)

        val transform: ContentTransform = checkNotNull(produced) { "返回方向的转场工厂没有被调用" }
        assertEquals(
            fadeIn(animationSpec = tween(400, easing = LinearOutSlowInEasing)),
            transform.targetContentEnter,
        )
        assertEquals(
            fadeOut(animationSpec = tween(400, easing = LinearOutSlowInEasing)),
            transform.initialContentExit,
        )
    }

    /** 在真实 AnimatedContent 范围内调用返回方向的转场工厂并取得它产出的规格。 */
    private fun capturePopTransition(
        initial: Scene<NavKey>,
        target: Scene<NavKey>,
    ): ContentTransform? {
        var current: Scene<NavKey> by mutableStateOf(initial)
        var produced: ContentTransform? = null
        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                val popSpec = maiScreenPopTransition<NavKey>(topLevels = topLevels)
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        popSpec(this).also { transform -> produced = transform }
                    },
                ) { scene -> scene.content() }
            }
        }
        composeRule.waitForIdle()
        current = target
        composeRule.waitForIdle()
        return produced
    }

    /** 真实组合里的 AnimatedContent 范围内调用转场工厂，转场结束后只保留目标场景。 */
    @Test
    fun transitionAppliesInsideARealAnimatedContentScope() {
        val overview = TestScene(sceneKey = topLevelContentKey(Overview), label = "概览页")
        val settings = TestScene(sceneKey = topLevelContentKey(Settings), label = "设置页")
        var target: Scene<NavKey> by mutableStateOf(overview)
        var produced: ContentTransform? = null

        composeRule.setContent {
            MaiTheme(dynamicColor = false) {
                val spec = maiScreenTransition<NavKey>(topLevels = topLevels)
                AnimatedContent(
                    targetState = target,
                    transitionSpec = {
                        spec(this).also { transform -> produced = transform }
                    },
                ) { scene -> scene.content() }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("概览页").assertExists()

        target = settings
        composeRule.waitForIdle()
        composeRule.onNodeWithText("概览页").assertDoesNotExist()
        composeRule.onNodeWithText("设置页").assertExists()
        assertNotNull("AnimatedContent 应当调用转场工厂", produced)
    }

    private data class TestScene(
        val sceneKey: Any,
        private val label: String,
    ) : Scene<NavKey> {
        override val key: Any
            get() = sceneKey

        override val entries: List<NavEntry<NavKey>> =
            listOf(NavEntry(key = Overview, content = { _ -> }))

        override val previousEntries: List<NavEntry<NavKey>>
            get() = entries

        override val content: @Composable () -> Unit = {
            Text(text = label)
        }
    }
}

package io.github.chinokou.maipanel.core.ui.template

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 窗口类别判定（docs/ARCHITECTURE.md §11.3 第 2 条）。
 *
 * `currentWindowAdaptiveInfoV2()` 读 `LocalWindowInfo.containerSize`，这里显式提供窗口尺寸与
 * 密度 1，断言按像素等于 dp 计算，避免真实窗口的密度换算影响断点。
 */
@RunWith(AndroidJUnit4::class)
class WindowClassTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun widthClassChangesAtBreakpoints() {
        var size: IntSize by mutableStateOf(IntSize(width = 599, height = 800))
        var captured: MaiWindowClass? = null
        composeRule.setContent {
            val baseWindowInfo: WindowInfo = LocalWindowInfo.current
            val currentSize: IntSize = size
            val windowInfo: WindowInfo =
                remember(currentSize, baseWindowInfo) {
                    object : WindowInfo by baseWindowInfo {
                        override val containerSize: IntSize
                            get() = currentSize
                    }
                }
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f),
                LocalWindowInfo provides windowInfo,
            ) {
                captured = currentMaiWindowClass()
            }
        }
        composeRule.waitForIdle()
        assertEquals(MaiWidthClass.Compact, checkNotNull(captured).width)

        composeRule.runOnIdle { size = IntSize(width = 600, height = 800) }
        composeRule.waitForIdle()
        assertEquals(MaiWidthClass.Medium, checkNotNull(captured).width)

        composeRule.runOnIdle { size = IntSize(width = 839, height = 800) }
        composeRule.waitForIdle()
        assertEquals(MaiWidthClass.Medium, checkNotNull(captured).width)

        composeRule.runOnIdle { size = IntSize(width = 840, height = 800) }
        composeRule.waitForIdle()
        assertEquals(MaiWidthClass.Expanded, checkNotNull(captured).width)
    }

    @Test
    fun compactHeightChangesAtHeightBreakpoint() {
        var size: IntSize by mutableStateOf(IntSize(width = 800, height = 479))
        var captured: MaiWindowClass? = null
        composeRule.setContent {
            val baseWindowInfo: WindowInfo = LocalWindowInfo.current
            val currentSize: IntSize = size
            val windowInfo: WindowInfo =
                remember(currentSize, baseWindowInfo) {
                    object : WindowInfo by baseWindowInfo {
                        override val containerSize: IntSize
                            get() = currentSize
                    }
                }
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f),
                LocalWindowInfo provides windowInfo,
            ) {
                captured = currentMaiWindowClass()
            }
        }
        composeRule.waitForIdle()
        assertTrue(checkNotNull(captured).compactHeight)

        composeRule.runOnIdle { size = IntSize(width = 800, height = 480) }
        composeRule.waitForIdle()
        assertFalse(checkNotNull(captured).compactHeight)
    }
}

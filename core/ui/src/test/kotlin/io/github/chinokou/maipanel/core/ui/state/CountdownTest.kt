package io.github.chinokou.maipanel.core.ui.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration

/** 限流倒计时（docs/ARCHITECTURE.md §11.6 第 1 条）。 */
@RunWith(AndroidJUnit4::class)
class CountdownTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun countsDownEachSecond() {
        var captured: Duration? = null
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            captured = rememberCountdown(duration = Duration.ofSeconds(3), restartKey = 0L).value
        }
        composeRule.waitForIdle()
        assertEquals(Duration.ofSeconds(3), captured)

        composeRule.mainClock.advanceTimeUntil(2_000L) { captured == Duration.ofSeconds(2) }
        assertEquals(Duration.ofSeconds(2), captured)

        composeRule.mainClock.advanceTimeUntil(2_000L) { captured == Duration.ofSeconds(1) }
        assertEquals(Duration.ofSeconds(1), captured)

        composeRule.mainClock.advanceTimeUntil(2_000L) { captured == null }
        assertNull(captured)
    }

    @Test
    fun nullDurationStaysNull() {
        var captured: Duration? = Duration.ofSeconds(3)
        composeRule.setContent {
            captured = rememberCountdown(duration = null, restartKey = 0L).value
        }
        composeRule.waitForIdle()
        assertNull(captured)
    }

    @Test
    fun recompositionDoesNotRestart() {
        var captured: Duration? = null
        var unrelated: Int by mutableStateOf(0)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            unrelated // 读取无关状态，改变时触发重组。
            captured = rememberCountdown(duration = Duration.ofSeconds(3), restartKey = 0L).value
        }
        composeRule.mainClock.advanceTimeUntil(2_000L) { captured == Duration.ofSeconds(2) }
        assertEquals(Duration.ofSeconds(2), captured)

        composeRule.runOnIdle { unrelated = 1 }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals(Duration.ofSeconds(2), captured)
    }

    @Test
    fun durationOrRestartKeyChangeRestarts() {
        var captured: Duration? = null
        var duration: Duration by mutableStateOf(Duration.ofSeconds(3))
        var restartKey: Long by mutableStateOf(0L)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            captured = rememberCountdown(duration = duration, restartKey = restartKey).value
        }
        composeRule.mainClock.advanceTimeUntil(2_000L) { captured == Duration.ofSeconds(2) }
        assertEquals(Duration.ofSeconds(2), captured)

        composeRule.runOnIdle { restartKey = 1L }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals(Duration.ofSeconds(3), captured)

        composeRule.runOnIdle { duration = Duration.ofSeconds(5) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals(Duration.ofSeconds(5), captured)
    }
}

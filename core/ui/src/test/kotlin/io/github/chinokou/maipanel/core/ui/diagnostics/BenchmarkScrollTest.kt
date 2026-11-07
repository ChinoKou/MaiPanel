package io.github.chinokou.maipanel.core.ui.diagnostics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCompletion
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class BenchmarkScrollTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun independentMainRunnerUsesFrameClockFromRegisteredProductionContainer() {
        val registry = BenchmarkActionRegistry()
        val state = LazyListState()
        val runnerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var result: BenchmarkStepResult? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkLazyListAction("list.scroll", "list", state)
                LazyColumn(state = state, modifier = Modifier.size(200.dp)) {
                    items(30) { Box(Modifier.height(80.dp)) }
                }
            }
        }
        try {
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                runnerScope.launch {
                    result = registry.execute(scrollStep("independent", BenchmarkActionParameter.Scroll("list", 500f, 200)))
                }
            }
            composeRule.waitForIdle()
            composeRule.waitUntil { result != null }
            assertEquals(BenchmarkStatus.Completed, requireNotNull(result).status)
            assertTrue(requireNotNull(result?.metadata?.get("consumedDistancePx")).toFloat() > 0f)
            composeRule.runOnIdle { assertTrue(state.firstVisibleItemIndex > 0) }
        } finally {
            runnerScope.cancel()
        }
    }

    @Test
    fun bottomClampedScrollRestoresExactOriginalIndexAndOffset() {
        val registry = BenchmarkActionRegistry()
        val state = LazyListState(firstVisibleItemIndex = 2, firstVisibleItemScrollOffset = 9)
        val results: MutableList<BenchmarkStepResult> = mutableListOf()
        lateinit var scope: CoroutineScope
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkLazyListAction("list.scroll", "list", state)
                LazyColumn(state = state, modifier = Modifier.size(200.dp)) {
                    items(8) { Box(Modifier.height(80.dp)) }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(2, state.firstVisibleItemIndex)
            assertEquals(9, state.firstVisibleItemScrollOffset)
            scope.launch { results += registry.execute(scrollStep("out", BenchmarkActionParameter.Scroll("list", 10_000f, 200))) }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil { results.size == 1 }
        val outward = results.single()
        assertEquals(BenchmarkStatus.Completed, outward.status)
        assertEquals("2", outward.metadata["startIndex"])
        assertEquals("9", outward.metadata["startOffsetPx"])
        assertTrue(requireNotNull(outward.metadata["consumedDistancePx"]).toFloat() in 1f..9999f)
        composeRule.runOnIdle { assertFalse(state.canScrollForward) }

        composeRule.runOnIdle {
            scope.launch { results += registry.execute(scrollStep("restore", BenchmarkActionParameter.RestoreScroll("list"))) }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil { results.size == 2 }
        val restored = results.last()
        assertEquals(BenchmarkStatus.Completed, restored.status)
        assertEquals("2", restored.metadata["endIndex"])
        assertEquals("9", restored.metadata["endOffsetPx"])
        composeRule.runOnIdle {
            assertEquals(2, state.firstVisibleItemIndex)
            assertEquals(9, state.firstVisibleItemScrollOffset)
        }
    }

    @Test
    fun cancellationDuringScrollRestoresOriginalPositionThroughRegisteredRestoration() {
        val registry = BenchmarkActionRegistry()
        val state = LazyListState(firstVisibleItemIndex = 2, firstVisibleItemScrollOffset = 9)
        lateinit var scope: CoroutineScope
        var job: Job? = null
        var result: BenchmarkStepResult? = null
        var restored = false
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkLazyListAction("list.scroll", "list", state)
                LazyColumn(state = state, modifier = Modifier.size(200.dp)) {
                    items(30) { Box(Modifier.height(80.dp)) }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle {
            job = scope.launch { result = registry.execute(scrollStep("out", BenchmarkActionParameter.Scroll("list", 1200f, 2000))) }
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.runOnIdle {
            assertTrue(state.isScrollInProgress)
            requireNotNull(job).cancel()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            scope.launch {
                registry.restoreChanges()
                restored = true
            }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil { restored }
        assertEquals(BenchmarkStatus.Cancelled, requireNotNull(result).status)
        composeRule.runOnIdle {
            assertEquals(2, state.firstVisibleItemIndex)
            assertEquals(9, state.firstVisibleItemScrollOffset)
        }
    }

    private fun scrollStep(
        id: String,
        parameter: BenchmarkActionParameter,
    ): BenchmarkStep = BenchmarkStep(id, "list.scroll", parameter, BenchmarkCompletion("list", setOf(BenchmarkSignalKind.SceneSettled)))
}

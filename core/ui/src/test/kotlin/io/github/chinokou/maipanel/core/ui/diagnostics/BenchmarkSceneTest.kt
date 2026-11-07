package io.github.chinokou.maipanel.core.ui.diagnostics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEventKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepResult
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class BenchmarkSceneTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun alreadyResumedSceneWaitsForActionAcceptanceAndNewLayout() {
        val registry = BenchmarkActionRegistry()
        val acceptance = CompletableDeferred<Unit>()
        var result: BenchmarkStepResult? = null
        lateinit var scope: CoroutineScope
        registry.register("settings.open") { _, invocation ->
            acceptance.await()
            invocation.accept()
        }
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkScene(targetId = "settings") { Box(Modifier.fillMaxSize()) }
            }
        }
        composeRule.runOnIdle {
            scope.launch { result = registry.execute(BenchmarkTestData.scenario().measureSteps.single()) }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertNull(result) }
        composeRule.runOnIdle { acceptance.complete(Unit) }
        composeRule.waitUntil { result != null }

        val completed = requireNotNull(result)
        val accepted = completed.events.single { event -> event.kind == BenchmarkEventKind.ActionAccepted }
        val layout = completed.events.single { event -> event.signal == BenchmarkSignalKind.TargetLaidOut }
        assertEquals(BenchmarkStatus.Completed, completed.status)
        assertTrue(layout.timeNanos >= accepted.timeNanos)
        assertEquals(completed.generation, layout.generation)
    }

    @Test
    fun motionAndDataOwnersBothHaveToConfirmReadiness() {
        val registry = BenchmarkActionRegistry()
        val dataReady = mutableStateOf(false)
        val motionSettled = mutableStateOf(false)
        var result: BenchmarkStepResult? = null
        lateinit var scope: CoroutineScope
        registry.register("settings.open") { _, invocation -> invocation.accept() }
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkScene(targetId = "settings", dataReady = dataReady.value, motionSettled = motionSettled.value) {
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        composeRule.runOnIdle {
            scope.launch { result = registry.execute(BenchmarkTestData.scenario().measureSteps.single()) }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertNull(result) }
        composeRule.runOnIdle { dataReady.value = true }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertNull(result) }
        composeRule.runOnIdle { motionSettled.value = true }
        composeRule.waitForIdle()
        composeRule.waitUntil { result != null }

        assertEquals(BenchmarkStatus.Completed, requireNotNull(result).status)
    }

    @Test
    fun differentSceneCannotSatisfyTargetReadiness() {
        val registry = BenchmarkActionRegistry()
        val target = mutableStateOf("unrelated")
        var result: BenchmarkStepResult? = null
        lateinit var scope: CoroutineScope
        registry.register("settings.open") { _, invocation -> invocation.accept() }
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkScene(targetId = target.value, motionSettled = true) { Box(Modifier.fillMaxSize()) }
            }
        }
        composeRule.runOnIdle {
            scope.launch { result = registry.execute(BenchmarkTestData.scenario().measureSteps.single()) }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertNull(result) }
        composeRule.runOnIdle { target.value = "settings" }
        composeRule.waitForIdle()
        composeRule.waitUntil { result != null }

        assertEquals(BenchmarkStatus.Completed, requireNotNull(result).status)
    }

    @Test
    fun registeredDataWaitsForActualProducerAndPreservesFailure() {
        val registry = BenchmarkActionRegistry()
        val producerVisible = mutableStateOf(false)
        val producerReady = mutableStateOf(false)
        val failure = mutableStateOf<String?>(null)
        var result: BenchmarkStepResult? = null
        lateinit var scope: CoroutineScope
        registry.register("settings.open") { _, invocation -> invocation.accept() }
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                BenchmarkScene(targetId = "settings", registeredDataRequired = true, motionSettled = true) {
                    if (producerVisible.value) {
                        BenchmarkData("settings", "content", producerReady.value, mapOf("count" to "3"), failure.value)
                    }
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        composeRule.runOnIdle {
            scope.launch { result = registry.execute(BenchmarkTestData.scenario().measureSteps.single()) }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertNull(result) }
        composeRule.runOnIdle { producerVisible.value = true }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertNull(result) }
        composeRule.runOnIdle {
            failure.value = "content unavailable"
            producerReady.value = true
        }
        composeRule.waitForIdle()
        composeRule.waitUntil { result != null }

        assertEquals(BenchmarkStatus.Failed, requireNotNull(result).status)
        assertEquals("content unavailable", requireNotNull(result).reason)
        assertEquals(mapOf("content.count" to "3"), registry.contentMetadata("settings"))
    }
}

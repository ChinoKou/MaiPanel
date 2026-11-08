package io.github.chinokou.maipanel.diagnostics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkActionParameter
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkCompletion
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStep
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStepResult
import io.github.chinokou.maipanel.core.designsystem.theme.MaiTheme
import io.github.chinokou.maipanel.core.navigation.home.Home
import io.github.chinokou.maipanel.core.navigation.settings.Settings
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkActionRegistry
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkScene
import io.github.chinokou.maipanel.core.ui.diagnostics.LocalBenchmarkActions
import io.github.chinokou.maipanel.shell.maiScreenPopTransition
import io.github.chinokou.maipanel.shell.maiScreenTransition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** 直接运行 Navigation 3，确认进入与返回均等待目标场景生命周期。 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "zh-rCN-w360dp-h900dp-mdpi")
class BenchmarkNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun enteringAndReturningWaitForActualNavDisplaySceneResumed() {
        val registry = BenchmarkActionRegistry()
        val keys = mutableStateListOf<NavKey>(Home)
        val resumedAt: MutableMap<String, Long> = mutableMapOf()
        val transitionStates: MutableList<Pair<String, Lifecycle.State>> = mutableListOf()
        val results: MutableList<BenchmarkStepResult> = mutableListOf()
        lateinit var scope: CoroutineScope
        registry.register("open-settings") { _, invocation -> invocation.accept { keys += Settings } }
        registry.register("return-home") { _, invocation -> invocation.accept { keys.removeLast() } }
        composeRule.setContent {
            val currentScope = rememberCoroutineScope()
            SideEffect { scope = currentScope }
            val provider =
                remember {
                    entryProvider<NavKey> {
                        entry<Home> {
                            ObservedScene("home", registry, resumedAt, transitionStates) { Box(Modifier.fillMaxSize()) }
                        }
                        entry<Settings> {
                            ObservedScene("settings", registry, resumedAt, transitionStates) { Box(Modifier.fillMaxSize()) }
                        }
                    }
                }
            CompositionLocalProvider(LocalBenchmarkActions provides registry) {
                MaiTheme(dynamicColor = false) {
                    NavDisplay(
                        entries = keys.map(provider),
                        onBack = { keys.removeLast() },
                        transitionSpec = maiScreenTransition(topLevels = listOf(Home)),
                        popTransitionSpec = maiScreenPopTransition(topLevels = listOf(Home)),
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            scope.launch { results += registry.execute(navigateStep("forward", "open-settings", "settings")) }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil { results.size == 1 }
        val forward = results.single()
        assertEquals(BenchmarkStatus.Completed, forward.status)
        assertTrue(transitionStates.any { (id, state) -> id == "settings" && state == Lifecycle.State.STARTED })
        assertTrue(
            forward.events.single { event -> event.signal == BenchmarkSignalKind.SceneSettled }.timeNanos >= resumedAt.getValue("settings"),
        )

        composeRule.runOnIdle {
            scope.launch { results += registry.execute(navigateStep("back", "return-home", "home")) }
        }
        composeRule.waitForIdle()
        composeRule.waitUntil { results.size == 2 }
        val backward = results.last()
        assertEquals(BenchmarkStatus.Completed, backward.status)
        assertTrue(backward.generation > forward.generation)
        assertTrue(
            backward.events.single { event -> event.signal == BenchmarkSignalKind.SceneSettled }.timeNanos >= resumedAt.getValue("home"),
        )
        assertEquals(listOf(Home), keys.toList())
        assertNull(registry.invocation.value)
    }

    @Composable
    private fun ObservedScene(
        id: String,
        registry: BenchmarkActionRegistry,
        resumedAt: MutableMap<String, Long>,
        transitions: MutableList<Pair<String, Lifecycle.State>>,
        content: @Composable () -> Unit,
    ) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        DisposableEffect(lifecycle, id) {
            val observer =
                LifecycleEventObserver { owner, event ->
                    transitions += id to owner.lifecycle.currentState
                    if (event == Lifecycle.Event.ON_RESUME) resumedAt[id] = System.nanoTime()
                    if (event == Lifecycle.Event.ON_START && registry.invocation.value?.targetId == id) {
                        assertEquals(Lifecycle.State.STARTED, owner.lifecycle.currentState)
                    }
                }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
        BenchmarkScene(targetId = id, content = content)
    }

    private fun navigateStep(
        id: String,
        action: String,
        target: String,
    ): BenchmarkStep = BenchmarkStep(id, action, BenchmarkActionParameter.Navigate(target), BenchmarkCompletion(target))
}

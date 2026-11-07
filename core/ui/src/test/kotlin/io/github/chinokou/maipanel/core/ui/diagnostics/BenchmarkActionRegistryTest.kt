package io.github.chinokou.maipanel.core.ui.diagnostics

import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkEventKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkSignalKind
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkStatus
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.diagnostics.BenchmarkTestData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class) // 测试使用协程虚拟时间触发超时与取消。
class BenchmarkActionRegistryTest {
    @Test
    fun signalsBeforeAcceptanceDoNotSatisfyTheStep() =
        runTest {
            val clock = FakeMonotonicClock()
            val registry = BenchmarkActionRegistry { clock.elapsed().toNanos() }
            val allowAcceptance = CompletableDeferred<Unit>()
            var invocation: BenchmarkInvocation? = null
            registry.register("settings.open") { _, current ->
                invocation = current
                current.signal(BenchmarkSignalKind.TargetLaidOut)
                current.signal(BenchmarkSignalKind.DataReady)
                current.signal(BenchmarkSignalKind.SceneSettled)
                allowAcceptance.await()
                clock.advance(Duration.ofNanos(10L))
                current.accept()
            }
            val result = async { registry.execute(BenchmarkTestData.scenario().measureSteps.single()) }
            runCurrent()
            assertNull(registry.invocation.value)
            allowAcceptance.complete(Unit)
            runCurrent()
            assertFalse(result.isCompleted)

            clock.advance(Duration.ofNanos(20L))
            BenchmarkSignalKind.entries.forEach { kind -> requireNotNull(invocation).signal(kind) }
            runCurrent()

            val completed = result.await()
            assertEquals(BenchmarkStatus.Completed, completed.status)
            val signals = completed.events.filter { event -> event.kind == BenchmarkEventKind.ReadySignal }
            assertEquals(3, signals.size)
            assertTrue(signals.all { event -> event.timeNanos == 30L })
        }

    @Test
    fun previousGenerationSignalsCannotCompleteNewAction() =
        runTest {
            val registry = BenchmarkActionRegistry()
            val calls: MutableList<BenchmarkInvocation> = mutableListOf()
            registry.register("settings.open") { _, invocation ->
                invocation.accept()
                calls += invocation
            }
            val step = BenchmarkTestData.scenario().measureSteps.single()
            val first = async { registry.execute(step) }
            runCurrent()
            BenchmarkSignalKind.entries.forEach { kind -> calls.first().signal(kind) }
            assertEquals(BenchmarkStatus.Completed, first.await().status)
            val second = async { registry.execute(step) }
            runCurrent()
            BenchmarkSignalKind.entries.forEach { kind -> calls.first().signal(kind) }
            runCurrent()
            assertFalse(second.isCompleted)

            BenchmarkSignalKind.entries.forEach { kind -> calls.last().signal(kind) }
            val result = second.await()

            assertTrue(result.generation > calls.first().generation)
            assertEquals(3, result.events.count { event -> event.kind == BenchmarkEventKind.ReadySignal })
            assertTrue(result.events.all { event -> event.generation == result.generation })
        }

    @Test
    fun timeoutReportsFailureAndClearsActiveInvocation() =
        runTest {
            val registry = BenchmarkActionRegistry()
            registry.register("settings.open") { _, invocation -> invocation.accept() }
            val step =
                BenchmarkTestData
                    .scenario()
                    .measureSteps
                    .single()
                    .copy(timeoutMillis = 100L)
            val result = async { registry.execute(step) }
            runCurrent()

            advanceTimeBy(101L)
            runCurrent()

            assertEquals(BenchmarkStatus.Failed, result.await().status)
            assertNull(registry.invocation.value)
        }

    @Test
    fun cancellationCleansInvocationAndAllowsFollowingAction() =
        runTest {
            val registry = BenchmarkActionRegistry()
            val registration =
                registry.register("settings.open") { _, invocation ->
                    invocation.accept()
                    awaitCancellation()
                }
            val step = BenchmarkTestData.scenario().measureSteps.single()
            val pending = launch { registry.execute(step) }
            runCurrent()
            pending.cancel()
            runCurrent()

            assertNull(registry.invocation.value)
            registration.close()
            registry.register("settings.open") { _, invocation ->
                invocation.accept()
                BenchmarkSignalKind.entries.forEach(invocation::signal)
            }
            assertEquals(BenchmarkStatus.Completed, registry.execute(step).status)
        }

    @Test
    fun unregisteringOldHandleKeepsNewRegistrationAndUnavailableIsExplicit() =
        runTest {
            val registry = BenchmarkActionRegistry()
            val first = registry.register("settings.open") { _, _ -> error("旧登记不能执行") }
            val second =
                registry.register("settings.open") { _, invocation ->
                    invocation.accept()
                    BenchmarkSignalKind.entries.forEach(invocation::signal)
                }
            first.close()
            val step = BenchmarkTestData.scenario().measureSteps.single()
            assertEquals(BenchmarkStatus.Completed, registry.execute(step).status)
            second.close()

            assertFalse(registry.hasAction("settings.open"))
            assertEquals(BenchmarkStatus.Unavailable, registry.execute(step).status)
        }
}

package io.github.chinokou.maipanel.feature.home.domain

import io.github.chinokou.maipanel.core.security.Secret
import io.github.chinokou.maipanel.core.testing.FakeMonotonicClock
import io.github.chinokou.maipanel.core.testing.FakeResponse
import io.github.chinokou.maipanel.core.testing.Fixtures
import io.github.chinokou.maipanel.core.testing.TestSessionEnvironment
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 实例链路心跳的探测结果、快速失败与退避间隔（docs/ARCHITECTURE.md §11.2）。 */
class InstancePulseRepositoryTest {
    @Test
    fun reachableProbeReportsLatencyAndThreeSeconds() =
        runTest {
            val clock = FakeMonotonicClock()
            val environment = FakePulseEnvironment(clock = clock)
            try {
                environment.health = {
                    clock.advance(Duration.ofMillis(12))
                    FakeResponse(body = Fixtures.read("auth", "health-ok"))
                }
                val repository = environment.repository()

                val interval: Duration = repository.probe()

                val pulse: InstancePulse = repository.pulse.value
                assertEquals(InstancePulseStatus.Reachable, pulse.status)
                assertEquals(12L, pulse.latencyMillis, "往返时延取探测前后的时钟差")
                assertEquals(Duration.ofSeconds(3), interval)
            } finally {
                environment.close()
            }
        }

    @Test
    fun singleFailureMarksUnreachableImmediatelyAndRetriesFast() =
        runTest {
            val environment = FakePulseEnvironment()
            try {
                val repository = environment.repository()
                repository.probe()
                assertEquals(InstancePulseStatus.Reachable, repository.pulse.value.status)

                environment.health = { FakeResponse(status = 503, body = """{"detail": "服务不可用"}""") }
                assertEquals(Duration.ofSeconds(1), repository.probe(), "首次失败即刻重试")
                assertEquals(InstancePulseStatus.Unreachable, repository.pulse.value.status, "单次失败即判定不可达")
                assertNull(repository.pulse.value.latencyMillis, "失败后清除旧时延")
                assertEquals(1, repository.pulse.value.consecutiveFailures)

                assertEquals(Duration.ofSeconds(2), repository.probe())
                assertEquals(InstancePulseStatus.Unreachable, repository.pulse.value.status)
                assertEquals(2, repository.pulse.value.consecutiveFailures)

                assertEquals(Duration.ofSeconds(3), repository.probe())
                assertEquals(Duration.ofSeconds(3), repository.probe(), "退避上限保持 3 秒以快速感知恢复")

                environment.health = { FakeResponse(body = Fixtures.read("auth", "health-ok")) }
                assertEquals(Duration.ofSeconds(3), repository.probe())
                assertEquals(InstancePulseStatus.Reachable, repository.pulse.value.status)
                assertEquals(0, repository.pulse.value.consecutiveFailures)
            } finally {
                environment.close()
            }
        }

    @Test
    fun differentServiceIdentityIsReportedSeparately() =
        runTest {
            val environment = FakePulseEnvironment()
            try {
                val repository = environment.repository()
                repository.probe()

                environment.health = { FakeResponse(body = Fixtures.read("auth", "health-other-service")) }
                val interval: Duration = repository.probe()

                assertEquals(InstancePulseStatus.WrongService, repository.pulse.value.status)
                assertNull(repository.pulse.value.latencyMillis)
                assertEquals(0, repository.pulse.value.consecutiveFailures)
                assertEquals(Duration.ofSeconds(3), interval)
            } finally {
                environment.close()
            }
        }

    @Test
    fun noActiveSessionIsTreatedAsUnreachable() =
        runTest {
            val environment = TestSessionEnvironment()
            try {
                val repository = InstancePulseRepository(environment.controller, FakeMonotonicClock())

                val interval: Duration = repository.probe()

                assertEquals(InstancePulseStatus.Unreachable, repository.pulse.value.status)
                assertEquals(Duration.ofSeconds(2), interval)
            } finally {
                environment.close()
            }
        }
}

/** 首页心跳测试用的已连接会话：health 响应可由用例替换。 */
private class FakePulseEnvironment(
    private val clock: FakeMonotonicClock = FakeMonotonicClock(),
) : AutoCloseable {
    private val environment: TestSessionEnvironment = TestSessionEnvironment()

    /** 当前 health 路由的响应。 */
    var health: () -> FakeResponse = { FakeResponse(body = Fixtures.read("auth", "health-ok")) }

    init {
        runBlocking {
            environment.server.on("GET", "/api/webui/health") { health() }
            environment.routeHandshake()
            val profile = environment.seedProfile()
            environment.tokenVault.write(ref = profile.credential, secret = Secret.of("token-1"))
            environment.controller.connect()
        }
    }

    fun repository(): InstancePulseRepository = InstancePulseRepository(environment.controller, clock)

    override fun close() {
        environment.close()
    }
}

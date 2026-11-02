package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals

/** [FakeLocalNetworkGate] 的结果切换（docs/ARCHITECTURE.md §13 第 2 条）。 */
class FakeLocalNetworkGateTest {
    @Test
    fun switchableAccess() =
        runTest {
            val gate: FakeLocalNetworkGate = FakeLocalNetworkGate()
            val endpoint: ServerEndpoint = ServerEndpoint(Scheme.Https, "maibot.example", 8000, "")

            assertEquals(LocalNetworkAccess.Allowed, gate.check(endpoint), "默认结果应为 Allowed")

            gate.access = LocalNetworkAccess.PermissionRequired
            assertEquals(LocalNetworkAccess.PermissionRequired, gate.check(endpoint), "改变结果后应返回新值")
        }
}

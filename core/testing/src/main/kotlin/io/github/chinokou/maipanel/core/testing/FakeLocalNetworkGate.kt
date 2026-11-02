package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import io.github.chinokou.maipanel.core.session.LocalNetworkGate

/** 结果可切换的 [LocalNetworkGate] 替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class FakeLocalNetworkGate(
    public var access: LocalNetworkAccess = LocalNetworkAccess.Allowed,
) : LocalNetworkGate {
    override suspend fun check(endpoint: ServerEndpoint): LocalNetworkAccess = access
}

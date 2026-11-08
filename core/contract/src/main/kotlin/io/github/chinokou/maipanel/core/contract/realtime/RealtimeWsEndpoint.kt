package io.github.chinokou.maipanel.core.contract.realtime

import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint

/**
 * 统一 WebSocket 的类型化声明（契约快照 `websocket.md` 第 1 节、`docs/ARCHITECTURE.md` §6.5）。
 *
 * 一条连接复用于全部实时域；[subscriptionDomains] 是协议允许 `op=subscribe` 的四个域，`chat` 与
 * `system` 不经过订阅。执行方是 `core:network` 的 `RealtimeChannel`，各域的 DTO 与解码器见
 * `RealtimeDomains.kt` 与 `core:network` 的同名包。
 */
public object RealtimeWsEndpoint : RealtimeEndpoint {
    public override val pathTemplate: String = "/api/webui/ws"

    public override val subscriptionDomains: Set<String> = RealtimeDomainNames.subscriptionDomains
}

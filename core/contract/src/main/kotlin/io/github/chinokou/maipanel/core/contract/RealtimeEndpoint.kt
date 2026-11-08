package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * WebSocket 端点的类型化声明（docs/ARCHITECTURE.md §2、§6.5）。
 *
 * 执行方是 `core:network` 的 `RealtimeChannel`。实现必须是 Kotlin `object`；方法与路径模板与
 * `Endpoints.kt` 逐字相同。每个会话共用一条连接，[subscriptionDomains] 列出允许订阅的域，
 * 推送型域（例如 `chat`）不经过订阅，域事件按连接下发。
 */
public interface RealtimeEndpoint : EndpointDeclaration {
    /** 一律为 [EndpointMethod.WEBSOCKET]；声明不自行给出其他方法。 */
    public override val method: EndpointMethod
        get() = EndpointMethod.WEBSOCKET

    /** 端点索引中的路径模板。 */
    public override val pathTemplate: String

    /** 订阅域清单：websocket 协议允许 `op=subscribe` 的域名称。 */
    public val subscriptionDomains: Set<String>
}

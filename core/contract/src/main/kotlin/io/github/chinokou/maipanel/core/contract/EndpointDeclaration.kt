package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 非 Api 类型化声明的公共形态（docs/ARCHITECTURE.md §2）。
 *
 * `RealtimeEndpoint`、`StreamEndpoint`、`TransferEndpoint` 与 `ImageEndpoint` 实现它，
 * 并且都是 Kotlin `object`；方法的取值与 `Endpoints.kt` 相同，路径与路径模板逐字相同。
 */
public interface EndpointDeclaration {
    /** 声明使用的方法：HTTP 方法名或 `WEBSOCKET`。 */
    public val method: EndpointMethod

    /** 端点索引中的路径模板。 */
    public val pathTemplate: String
}

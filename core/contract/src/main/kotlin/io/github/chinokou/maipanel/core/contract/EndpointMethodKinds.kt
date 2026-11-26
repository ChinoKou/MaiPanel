package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 端点方法的传输形态判断（docs/ARCHITECTURE.md §2 第 3 条、§6.5）。
 *
 * 判定端点是否属于由实时通道执行的 WebSocket 入口。
 */
public fun EndpointMethod.isWebSocket(): Boolean = this == EndpointMethod.WEBSOCKET

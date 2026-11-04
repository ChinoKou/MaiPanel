package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 端点方法的传输形态判断（docs/ARCHITECTURE.md §2 第 2 条、§6.5）。
 *
 * WebSocket 端点由实时通道执行，不能经原始请求访问；专家模式的端点目录与全局搜索共用这一判定。
 */
public fun EndpointMethod.isWebSocket(): Boolean = this == EndpointMethod.WEBSOCKET

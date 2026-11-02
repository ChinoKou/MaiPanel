package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint

/** 目标端点是否因本地网络权限而未获授权（docs/ARCHITECTURE.md §6.7 第 1 条）。 */
public enum class LocalNetworkAccess {
    /** 可以连接：目标不属于本地网络，或系统版本没有该权限，或已授权。 */
    Allowed,

    /** 目标属于本地网络且未授权：连接会表现为超时。 */
    PermissionRequired,
}

/**
 * 本地网络授权门禁（docs/ARCHITECTURE.md §6.7 第 1 条）。
 *
 * 门禁只回答一个问题：目标端点是否因本地网络权限而未获授权。目标不属于本地网络、或系统版本没有
 * 该权限时返回 [LocalNetworkAccess.Allowed]。实现位于 `app/platform/network`，依据系统网络信息
 * （`LinkProperties` 的链路地址与路由）判定；域名解析失败的地址返回 `Allowed`，连接结果由握手给出。
 */
public fun interface LocalNetworkGate {
    /** 检查 [endpoint] 是否可用。 */
    public suspend fun check(endpoint: ServerEndpoint): LocalNetworkAccess
}

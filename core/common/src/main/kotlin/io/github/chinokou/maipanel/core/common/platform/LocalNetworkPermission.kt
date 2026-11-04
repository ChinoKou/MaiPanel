package io.github.chinokou.maipanel.core.common.platform

/**
 * Android 17 引入的本地网络权限名（docs/ARCHITECTURE.md §6.7 第 1 条）。
 *
 * 权限名以字符串常量保存：`core:common` 是 JVM 模块，不依赖 Android 的 `Manifest` 类型。系统版本
 * 低于 Android 17 时 `LocalNetworkGate` 判定为已授权，不会使用这个权限请求。
 */
public object LocalNetworkPermission {
    /** 权限名；与 `Manifest.permission.ACCESS_LOCAL_NETWORK` 相同。 */
    public const val NAME: String = "android.permission.ACCESS_LOCAL_NETWORK"
}

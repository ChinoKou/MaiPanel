package io.github.chinokou.maipanel.platform.network

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import io.github.chinokou.maipanel.core.session.LocalNetworkGate
import kotlinx.coroutines.withContext
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException

/**
 * 依据系统网络信息判定本地网络授权（docs/ARCHITECTURE.md §6.7 第 1 条）。
 *
 * 系统版本没有 `ACCESS_LOCAL_NETWORK` 时恒为已授权；有该权限且已授予时为已授权；未授予时按目标
 * 地址判定：`.local` 主机名的解析本身需要该权限，直接要求授权；其余地址解析失败按"不在本地网络"
 * 处理，连接结果由握手给出。
 *
 * 本地网络按三项任一判定：当前网络的路由覆盖目标地址、IPv6 唯一本地地址（`fc00::/7`）、
 * `InetAddress.isSiteLocalAddress` 命中的地址。只看接口链路前缀会漏掉同一网段的跨子网地址。
 * 判定只在 Wi-Fi 与以太网一类的本地链路上进行；活动网络为 VPN 或蜂窝时视为不在本地网络。
 */
internal class AndroidLocalNetworkGate(
    private val context: Context,
    private val dispatchers: AppDispatchers,
    private val logger: Logger,
) : LocalNetworkGate {
    override suspend fun check(endpoint: ServerEndpoint): LocalNetworkAccess =
        withContext(dispatchers.io) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) {
                return@withContext LocalNetworkAccess.Allowed
            }
            if (context.checkSelfPermission(ACCESS_LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
                return@withContext LocalNetworkAccess.Allowed
            }
            if (endpoint.host.endsWith(MDNS_SUFFIX, ignoreCase = true)) {
                return@withContext LocalNetworkAccess.PermissionRequired
            }
            val address: InetAddress =
                try {
                    InetAddress.getByName(endpoint.host)
                } catch (error: UnknownHostException) {
                    logger.warn("无法解析实例地址 ${endpoint.host}，按不在本地网络处理", error)
                    return@withContext LocalNetworkAccess.Allowed
                }
            if (isLocalNetworkAddress(address)) {
                LocalNetworkAccess.PermissionRequired
            } else {
                LocalNetworkAccess.Allowed
            }
        }

    private fun isLocalNetworkAddress(address: InetAddress): Boolean {
        val connectivity: ConnectivityManager =
            context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network: Network = connectivity.activeNetwork ?: return false
        val capabilities: NetworkCapabilities = connectivity.getNetworkCapabilities(network) ?: return false
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        ) {
            return false
        }
        val routes = connectivity.getLinkProperties(network)?.routes ?: return false
        val coveredByRoute: Boolean = routes.any { route -> !route.isDefaultRoute && route.matches(address) }
        return coveredByRoute || address.isUniqueLocalAddress() || address.isSiteLocalAddress
    }
}

/** IPv6 唯一本地地址（ULA，`fc00::/7`）按第一个字节的前七位判定。 */
private fun InetAddress.isUniqueLocalAddress(): Boolean {
    val ipv6: Inet6Address = this as? Inet6Address ?: return false
    return ipv6.address[0].toInt() and ULA_MASK == ULA_PREFIX
}

/** 权限名在 API 37 才有常量；低版本判定为已授权，不会走到这里。 */
@Suppress("InlinedApi")
private val ACCESS_LOCAL_NETWORK_PERMISSION: String = Manifest.permission.ACCESS_LOCAL_NETWORK

private const val MDNS_SUFFIX: String = ".local"

private const val ULA_MASK: Int = 0xFE

private const val ULA_PREFIX: Int = 0xFC

package io.github.chinokou.maipanel.platform.network

import android.Manifest
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.net.RouteInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.session.LocalNetworkAccess
import io.github.chinokou.maipanel.core.testing.FakeAppDispatchers
import io.github.chinokou.maipanel.core.testing.RecordingLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowNetworkInfo
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.net.InetAddress

/**
 * 本地网络授权门禁（docs/ARCHITECTURE.md §6.7 第 1 条）。
 *
 * API 36 没有该权限；API 37 按授权状态与目标地址判定。测试用 Robolectric 的网络 Shadow 设置活动
 * 网络的链路地址与路由，用 `grantPermissions` 控制授权状态；平台隐藏的构造与写入方法经
 * Robolectric 的反射工具调用。
 */
@RunWith(AndroidJUnit4::class)
class AndroidLocalNetworkGateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    @Config(sdk = [36])
    fun api36AlwaysAllowed() {
        configureWifiNetwork(linkAddress = "192.168.1.0/24")
        assertEquals(LocalNetworkAccess.Allowed, check(host = "10.5.5.5"))
    }

    @Test
    @Config(sdk = [37])
    fun api37GrantedIsAllowed() {
        grantLocalNetworkPermission()
        configureWifiNetwork(linkAddress = "192.168.1.0/24")
        assertEquals(LocalNetworkAccess.Allowed, check(host = "10.5.5.5"))
    }

    @Test
    @Config(sdk = [37])
    fun api37DeniedAndAddressInsideLinkPrefixRequiresPermission() {
        configureWifiNetwork(linkAddress = "192.168.1.0/24")
        assertEquals(LocalNetworkAccess.PermissionRequired, check(host = "192.168.1.20"))
    }

    @Test
    @Config(sdk = [37])
    fun api37DeniedAndSiteLocalAddressOutsideLinkPrefixRequiresPermission() {
        configureWifiNetwork(linkAddress = "192.168.1.0/24")
        // 10.5.5.5 不在接口前缀内，但属于站点本地地址，经默认路由可达。
        assertEquals(LocalNetworkAccess.PermissionRequired, check(host = "10.5.5.5"))
    }

    @Test
    @Config(sdk = [37])
    fun api37DeniedAndPublicAddressIsAllowed() {
        configureWifiNetwork(linkAddress = "192.168.1.0/24")
        assertEquals(LocalNetworkAccess.Allowed, check(host = "203.0.113.5"))
    }

    @Test
    @Config(sdk = [37])
    fun api37DeniedAndMdnsNameRequiresPermission() {
        configureWifiNetwork(linkAddress = "192.168.1.0/24")
        assertEquals(LocalNetworkAccess.PermissionRequired, check(host = "maibot.local"))
    }

    @Test
    @Config(sdk = [37])
    fun api37DeniedAndVpnNetworkIsAllowed() {
        configureWifiNetwork(
            linkAddress = "192.168.1.0/24",
            transports = intArrayOf(NetworkCapabilities.TRANSPORT_VPN),
        )
        assertEquals(LocalNetworkAccess.Allowed, check(host = "10.5.5.5"))
    }

    @Test
    @Config(sdk = [37])
    fun api37DeniedAndCellularNetworkIsAllowed() {
        configureWifiNetwork(
            linkAddress = "192.168.1.0/24",
            transports = intArrayOf(NetworkCapabilities.TRANSPORT_CELLULAR),
        )
        assertEquals(LocalNetworkAccess.Allowed, check(host = "10.5.5.5"))
    }

    private fun check(host: String): LocalNetworkAccess {
        val gate =
            AndroidLocalNetworkGate(
                context = context,
                dispatchers = FakeAppDispatchers(io = Dispatchers.Unconfined, default = Dispatchers.Unconfined),
                logger = RecordingLogger(),
            )
        val endpoint = ServerEndpoint(scheme = Scheme.Http, host = host, port = 8001, basePath = "")
        return runBlocking { gate.check(endpoint) }
    }

    private fun grantLocalNetworkPermission() {
        val application: Application = ApplicationProvider.getApplicationContext()
        shadowOf(application).grantPermissions(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    @Suppress("DEPRECATION") // Robolectric 的活动网络 Shadow 只接受已废弃的 NetworkInfo。
    private fun configureWifiNetwork(
        linkAddress: String,
        transports: IntArray = intArrayOf(NetworkCapabilities.TRANSPORT_WIFI),
    ) {
        val connectivity: ConnectivityManager = context.getSystemService(ConnectivityManager::class.java)
        val shadow = shadowOf(connectivity)
        val networkInfo =
            ShadowNetworkInfo.newInstance(
                NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI,
                0,
                true,
                true,
            )
        shadow.setActiveNetworkInfo(networkInfo)
        val network: Network = requireNotNull(connectivity.activeNetwork) { "测试网络没有激活" }
        val capabilities: NetworkCapabilities = ShadowNetworkCapabilities.newInstance()
        val capabilitiesShadow: ShadowNetworkCapabilities = Shadow.extract(capabilities)
        transports.forEach { transport -> capabilitiesShadow.addTransportType(transport) }
        shadow.setNetworkCapabilities(network, capabilities)
        shadow.setLinkProperties(network, linkProperties(linkAddress = linkAddress))
    }

    private fun linkProperties(linkAddress: String): LinkProperties {
        val host: String = linkAddress.substringBefore('/')
        val prefixLength: Int = linkAddress.substringAfter('/').toInt()
        val address: LinkAddress =
            ReflectionHelpers.callConstructor(
                LinkAddress::class.java,
                ClassParameter.from(InetAddress::class.java, InetAddress.getByName(host)),
                ClassParameter.from(Int::class.javaPrimitiveType, prefixLength),
            )
        val route: RouteInfo =
            ReflectionHelpers.callConstructor(
                RouteInfo::class.java,
                ClassParameter.from(LinkAddress::class.java, address),
                ClassParameter.from(InetAddress::class.java, null),
                ClassParameter.from(String::class.java, null),
            )
        val properties = LinkProperties()
        ReflectionHelpers.callInstanceMethod<Any?>(
            properties,
            "addLinkAddress",
            ClassParameter.from(LinkAddress::class.java, address),
        )
        ReflectionHelpers.callInstanceMethod<Any?>(
            properties,
            "addRoute",
            ClassParameter.from(RouteInfo::class.java, route),
        )
        return properties
    }
}

package io.github.chinokou.maipanel.platform.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 监听系统默认网络变化并在网络恢复可用时唤醒 [RealtimeCoordinator] 立即重连。
 */
@Singleton
internal class AndroidNetworkConnectivityMonitor
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val realtimeCoordinator: RealtimeCoordinator,
        private val logger: Logger,
    ) {
        private var started: Boolean = false
        private var lastNetwork: Network? = null

        fun start() {
            if (started) {
                return
            }
            val manager: ConnectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            started = true
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        val changed: Boolean = lastNetwork != network
                        lastNetwork = network
                        if (changed) {
                            realtimeCoordinator.onNetworkAvailable()
                        }
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                            if (lastNetwork == null || lastNetwork != network) {
                                lastNetwork = network
                                realtimeCoordinator.onNetworkAvailable()
                            }
                        }
                    }

                    override fun onLost(network: Network) {
                        if (lastNetwork == network) {
                            lastNetwork = null
                        }
                    }
                }
            try {
                manager.registerDefaultNetworkCallback(callback)
            } catch (error: SecurityException) {
                logger.warn("注册系统网络状态监听失败", error)
            }
        }
    }

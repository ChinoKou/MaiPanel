package io.github.chinokou.maipanel

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.platform.network.AndroidNetworkConnectivityMonitor
import io.github.chinokou.maipanel.shell.AppLockObserver
import io.github.chinokou.maipanel.shell.RealtimeLifecycleObserver
import javax.inject.Inject

/** 应用入口：Hilt 组件在这里初始化，应用锁观察者与实时通道协调器随之开始工作（docs/ARCHITECTURE.md §9.2）。 */
@HiltAndroidApp
public class MaiPanelApplication : Application() {
    @Inject
    public lateinit var appLockObserver: AppLockObserver

    @Inject
    public lateinit var realtimeCoordinator: RealtimeCoordinator

    @Inject
    public lateinit var realtimeLifecycleObserver: RealtimeLifecycleObserver

    @Inject
    internal lateinit var networkConnectivityMonitor: AndroidNetworkConnectivityMonitor

    override fun onCreate() {
        super.onCreate()
        appLockObserver.start()
        realtimeCoordinator.start()
        realtimeLifecycleObserver.start()
        networkConnectivityMonitor.start()
    }
}

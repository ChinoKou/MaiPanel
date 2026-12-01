package io.github.chinokou.maipanel

import android.app.Application
import android.content.Context
import android.os.Build
import dagger.hilt.android.HiltAndroidApp
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.data.database.MaiPanelDatabase
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.data.panel.logs.RoomPanelLogStore
import io.github.chinokou.maipanel.core.session.RealtimeCoordinator
import io.github.chinokou.maipanel.platform.background.AndroidRealtimeAlertNotifier
import io.github.chinokou.maipanel.platform.background.StartupCrashReportArchiver
import io.github.chinokou.maipanel.platform.network.AndroidNetworkConnectivityMonitor
import io.github.chinokou.maipanel.shell.RealtimeLifecycleObserver
import javax.inject.Inject

/** 应用入口：Hilt 组件在这里初始化，统一数据库、实时连接、通知渠道与崩溃捕获随之启动（docs/ARCHITECTURE.md §8、§12）。 */
@HiltAndroidApp
public class MaiPanelApplication : Application() {
    internal val database: MaiPanelDatabase by lazy { openDatabase(this) }
    internal val logStore: PanelLogStore by lazy { RoomPanelLogStore(database) }

    @Inject
    public lateinit var realtimeCoordinator: RealtimeCoordinator

    @Inject
    public lateinit var realtimeLifecycleObserver: RealtimeLifecycleObserver

    @Inject
    internal lateinit var networkConnectivityMonitor: AndroidNetworkConnectivityMonitor

    @Inject
    internal lateinit var logger: io.github.chinokou.maipanel.core.common.logging.Logger

    @Inject
    internal lateinit var androidAlertNotifier: AndroidRealtimeAlertNotifier

    @Inject
    internal lateinit var startupCrashReportArchiver: StartupCrashReportArchiver

    override fun onCreate() {
        val previous: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            try {
                logStore.capture(failure, BuildConfig.VERSION_NAME, thread.compatThreadId())
            } catch (_: Throwable) {
                // 捕获过程本身发生磁盘或内存异常时不覆盖原异常退出链路。
            } finally {
                previous?.uncaughtException(thread, failure)
            }
        }
        super.onCreate()
        androidAlertNotifier.ensureChannelsCreated()
        startupCrashReportArchiver.archivePendingCrashes()
        realtimeCoordinator.start()
        realtimeLifecycleObserver.start()
        networkConnectivityMonitor.start()
    }

    internal companion object {
        fun openDatabase(context: Context): MaiPanelDatabase =
            MaiPanelDatabase.openFile(
                path = context.getDatabasePath(MaiPanelDatabase.DEFAULT_FILE_NAME).toPath(),
                dispatchers = DefaultAppDispatchers,
            )
    }
}

private fun Thread.compatThreadId(): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        threadId()
    } else {
        @Suppress("DEPRECATION") // Android 15 及以下不存在 Thread.threadId()，回退到 Thread.id（minSdk 29）。
        id
    }

internal fun maiPanelDatabase(context: Context): MaiPanelDatabase {
    val app: Context = context.applicationContext
    return if (app is MaiPanelApplication) {
        app.database
    } else {
        MaiPanelApplication.openDatabase(app)
    }
}

internal fun panelLogStore(context: Context): PanelLogStore {
    val app: Context = context.applicationContext
    return if (app is MaiPanelApplication) {
        app.logStore
    } else {
        RoomPanelLogStore(maiPanelDatabase(app))
    }
}

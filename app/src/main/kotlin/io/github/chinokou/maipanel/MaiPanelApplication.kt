package io.github.chinokou.maipanel

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import io.github.chinokou.maipanel.shell.AppLockObserver
import javax.inject.Inject

/** 应用入口：Hilt 组件在这里初始化，应用锁观察者随之开始工作（docs/ARCHITECTURE.md §9.2）。 */
@HiltAndroidApp
public class MaiPanelApplication : Application() {
    @Inject
    public lateinit var appLockObserver: AppLockObserver

    override fun onCreate() {
        super.onCreate()
        appLockObserver.start()
    }
}

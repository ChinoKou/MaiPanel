package io.github.chinokou.maipanel.di

import android.content.Context
import android.os.SystemClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.BuildConfig
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.data.panel.logs.PanelLogStore
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.platform.logging.AndroidLogger
import java.time.Duration
import javax.inject.Singleton

/**
 * 应用级的基础装配（docs/ARCHITECTURE.md §5.1）。
 *
 * 调度器、时钟、日志、应用版本与鉴权事件通道都是进程级单例。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object CoreModule {
    /** 协程调度器。 */
    @Provides
    @Singleton
    fun appDispatchers(): AppDispatchers = DefaultAppDispatchers

    /** 系统时钟。 */
    @Provides
    @Singleton
    fun clock(): Clock = io.github.chinokou.maipanel.core.common.time.SystemClock

    /** 单调时钟：运行信息缓存节流与耗时统计使用 `SystemClock.elapsedRealtime()`。 */
    @Provides
    @Singleton
    fun monotonicClock(): MonotonicClock = MonotonicClock { Duration.ofMillis(SystemClock.elapsedRealtime()) }

    /** 日志入口。 */
    @Provides
    @Singleton
    fun logger(store: PanelLogStore): Logger = AndroidLogger(store)

    @Provides
    @Singleton
    fun panelLogStore(
        @ApplicationContext context: Context,
    ): PanelLogStore =
        io.github.chinokou.maipanel
            .panelLogStore(context)

    /** 应用版本，读取构建生成的 `BuildConfig`。 */
    @Provides
    @Singleton
    fun appVersion(): AppVersion = AppVersion(name = BuildConfig.VERSION_NAME, code = BuildConfig.VERSION_CODE.toLong())

    /** 会话之间的鉴权事件通道；进程内只有一个活动会话。 */
    @Provides
    @Singleton
    fun authEvents(): AuthEvents = AuthEvents()
}

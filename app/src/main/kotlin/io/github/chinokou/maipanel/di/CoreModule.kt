package io.github.chinokou.maipanel.di

import android.os.SystemClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.BuildConfig
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DefaultAppDispatchers
import io.github.chinokou.maipanel.core.common.coroutines.DraftScope
import io.github.chinokou.maipanel.core.common.lock.AppLockState
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.AppVersion
import io.github.chinokou.maipanel.core.common.time.Clock
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.network.auth.AuthEvents
import io.github.chinokou.maipanel.platform.logging.AndroidLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.time.Duration
import javax.inject.Singleton

/**
 * 应用级的基础装配（docs/ARCHITECTURE.md §5.1、§9.2）。
 *
 * 调度器、时钟、日志、应用版本、鉴权事件通道与应用锁状态都是进程级单例。`AppLockState` 只有一个
 * 实例：应用锁观察者、解锁实现与设置页的验证路径共用它。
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

    /** 单调时钟：应用锁的前后台判定使用 `SystemClock.elapsedRealtime()`。 */
    @Provides
    @Singleton
    fun monotonicClock(): MonotonicClock = MonotonicClock { Duration.ofMillis(SystemClock.elapsedRealtime()) }

    /** 日志入口。 */
    @Provides
    @Singleton
    fun logger(): Logger = AndroidLogger()

    /** 应用版本，读取构建生成的 `BuildConfig`。 */
    @Provides
    @Singleton
    fun appVersion(): AppVersion = AppVersion(name = BuildConfig.VERSION_NAME, code = BuildConfig.VERSION_CODE.toLong())

    /** 会话之间的鉴权事件通道；进程内只有一个活动会话。 */
    @Provides
    @Singleton
    fun authEvents(): AuthEvents = AuthEvents()

    /** 应用锁状态。 */
    @Provides
    @Singleton
    fun appLockState(monotonicClock: MonotonicClock): AppLockState = AppLockState(monotonicClock)

    /** 编辑器草稿写入使用的应用级作用域（docs/ARCHITECTURE.md §8）。 */
    @Provides
    @Singleton
    @DraftScope
    fun draftScope(dispatchers: AppDispatchers): CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)
}

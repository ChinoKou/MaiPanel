package io.github.chinokou.maipanel.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.LocaleController
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.platform.background.AndroidBackgroundKeepAliveController
import io.github.chinokou.maipanel.platform.background.AndroidRealtimeAlertNotifier
import io.github.chinokou.maipanel.platform.locale.AppCompatLocaleController
import io.github.chinokou.maipanel.platform.lock.BiometricLockAvailability
import javax.inject.Singleton

/** 界面平台能力的装配（docs/ARCHITECTURE.md §5.1、§12）。 */
@Module
@InstallIn(SingletonComponent::class)
internal object PlatformModule {
    /** 设备解锁能力探测。 */
    @Provides
    @Singleton
    fun lockAvailabilityProbe(
        @ApplicationContext context: Context,
    ): LockAvailabilityProbe = BiometricLockAvailability(context = context)

    /** 按应用语言。 */
    @Provides
    @Singleton
    fun localeController(): LocaleController = AppCompatLocaleController()

    /** 后台保活与系统权限引导控制器。 */
    @Provides
    @Singleton
    fun backgroundKeepAliveController(controller: AndroidBackgroundKeepAliveController): BackgroundKeepAliveController = controller

    /** 实时异常与消息推送系统通知发送器。 */
    @Provides
    @Singleton
    fun realtimeAlertNotifier(notifier: AndroidRealtimeAlertNotifier): RealtimeAlertNotifier = notifier
}

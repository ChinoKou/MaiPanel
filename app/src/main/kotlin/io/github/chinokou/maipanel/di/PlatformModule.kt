package io.github.chinokou.maipanel.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.core.common.platform.LocaleController
import io.github.chinokou.maipanel.core.common.platform.LockAvailabilityProbe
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
}

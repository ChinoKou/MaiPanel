package io.github.chinokou.maipanel.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.common.platform.BackgroundKeepAliveController
import io.github.chinokou.maipanel.core.common.platform.InAppAlertBus
import io.github.chinokou.maipanel.core.common.platform.LocaleController
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import io.github.chinokou.maipanel.core.common.update.AppUpdateChecker
import io.github.chinokou.maipanel.core.common.update.AppUpdateCoordinator
import io.github.chinokou.maipanel.core.common.update.AppUpdateInstaller
import io.github.chinokou.maipanel.core.network.update.GitHubReleaseUpdateClient
import io.github.chinokou.maipanel.platform.background.AndroidBackgroundKeepAliveController
import io.github.chinokou.maipanel.platform.background.AndroidRealtimeAlertNotifier
import io.github.chinokou.maipanel.platform.background.InAppAlertBusImpl
import io.github.chinokou.maipanel.platform.background.SystemAlertDispatcher
import io.github.chinokou.maipanel.platform.background.UnifiedAlertRouter
import io.github.chinokou.maipanel.platform.locale.AppCompatLocaleController
import io.github.chinokou.maipanel.platform.update.AndroidAppUpdateInstaller
import io.github.chinokou.maipanel.platform.update.DefaultAppUpdateCoordinator
import javax.inject.Singleton

/** 平台能力接口与 Android 实现的 Hilt 绑定（docs/ARCHITECTURE.md §4.4、§12）。 */
@Module
@InstallIn(SingletonComponent::class)
internal object PlatformModule {
    @Provides
    @Singleton
    fun localeController(): LocaleController = AppCompatLocaleController()

    @Provides
    @Singleton
    fun backgroundKeepAliveController(controller: AndroidBackgroundKeepAliveController): BackgroundKeepAliveController = controller

    @Provides
    @Singleton
    fun inAppAlertBus(bus: InAppAlertBusImpl): InAppAlertBus = bus

    @Provides
    @Singleton
    fun systemAlertDispatcher(notifier: AndroidRealtimeAlertNotifier): SystemAlertDispatcher = notifier

    @Provides
    @Singleton
    fun realtimeAlertNotifier(router: UnifiedAlertRouter): RealtimeAlertNotifier = router

    @Provides
    @Singleton
    fun appUpdateChecker(
        dispatchers: AppDispatchers,
        logger: Logger,
    ): AppUpdateChecker = GitHubReleaseUpdateClient(dispatchers = dispatchers, logger = logger)

    @Provides
    @Singleton
    fun appUpdateInstaller(installer: AndroidAppUpdateInstaller): AppUpdateInstaller = installer

    @Provides
    @Singleton
    fun appUpdateCoordinator(coordinator: DefaultAppUpdateCoordinator): AppUpdateCoordinator = coordinator
}

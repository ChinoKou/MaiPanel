package io.github.chinokou.maipanel.feature.home.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.home.domain.InstancePulseRepository
import io.github.chinokou.maipanel.feature.home.navigation.homeEntries
import io.github.chinokou.maipanel.feature.home.ui.cards.instanceStatusPresentation
import io.github.chinokou.maipanel.feature.home.ui.cards.newsPresentation
import io.github.chinokou.maipanel.feature.home.ui.cards.updateNoticePresentation
import java.util.Locale
import javax.inject.Singleton

/**
 * 首页的依赖注入（docs/ARCHITECTURE.md §10.3、§11.5）。
 *
 * 条目、卡片与布局计算以 multibinding 或单例提供；`PreferencesStore`、`SessionController` 与
 * `AppDispatchers` 由应用级装配提供。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object HomeModule {
    /** 首页顶层的条目。 */
    @Provides
    @IntoSet
    fun entries(): EntryInstaller = EntryInstaller { scope -> scope.homeEntries() }

    /** 首页卡片的领域入口。 */
    @Provides
    @Singleton
    fun homeRepository(sessionController: SessionController): HomeRepository = HomeRepository(sessionController = sessionController)

    /** 运行信息与功能状态的共享入口。 */
    @Provides
    @Singleton
    fun homeRuntimeRepository(
        sessionController: SessionController,
        clock: MonotonicClock,
    ): HomeRuntimeRepository = HomeRuntimeRepository(sessionController = sessionController, clock = clock)

    /** 实例链路心跳的共享入口。 */
    @Provides
    @Singleton
    fun instancePulseRepository(
        sessionController: SessionController,
        clock: MonotonicClock,
    ): InstancePulseRepository = InstancePulseRepository(sessionController = sessionController, clock = clock)

    /** 布局的纯计算；模块标题取应用资源，组内按当前界面语言排序。 */
    @Provides
    @Singleton
    fun homeLayoutController(
        @ApplicationContext context: Context,
    ): HomeLayoutController {
        val locale: Locale =
            context.resources.configuration.locales
                .get(0)
        return HomeLayoutController(
            titleOf = { module -> context.resources.getString(module.title) },
            locale = locale,
        )
    }

    /** 运行状态卡片；内容由共享运行来源提供。 */
    @Provides
    @IntoSet
    fun instanceStatusCard(): HomeCard =
        HomeCard(
            id = "instance-status",
            title = R.string.home_status_title,
            icon = null,
            defaultOrder = 10,
            defaultVisible = true,
            prepare = { scope -> instanceStatusPresentation(scope) },
        )

    /** 公告卡片。 */
    @Provides
    @IntoSet
    fun newsCard(): HomeCard =
        HomeCard(
            id = "news",
            title = R.string.home_news_title,
            icon = null,
            defaultOrder = 60,
            defaultVisible = true,
            prepare = { scope -> newsPresentation(scope) },
        )

    /** 更新提示卡片；没有待展示内容时不创建卡片项。 */
    @Provides
    @IntoSet
    fun updateNoticeCard(): HomeCard =
        HomeCard(
            id = "update-notice",
            title = R.string.home_update_title,
            icon = null,
            defaultOrder = 70,
            defaultVisible = true,
            prepare = { scope -> updateNoticePresentation(scope) },
        )
}

/**
 * 首页的空集合声明。
 *
 * 模块与卡片在后续计划里由更多 feature 提供；空集合声明让注入点在还没有提供方时也能成立。
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class HomeBindings {
    /** 模块描述集合。 */
    @Multibinds
    abstract fun moduleDescriptors(): Set<ModuleDescriptor>

    /** 首页卡片集合。 */
    @Multibinds
    abstract fun homeCards(): Set<HomeCard>
}

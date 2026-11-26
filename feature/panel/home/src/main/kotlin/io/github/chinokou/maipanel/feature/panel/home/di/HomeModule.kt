package io.github.chinokou.maipanel.feature.panel.home.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.designsystem.token.MaiDomain
import io.github.chinokou.maipanel.core.navigation.EntryInstaller
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.panel.home.R
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeLayoutController
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.HomeRuntimeRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.InstancePulseRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.statistics.StatisticsRepository
import io.github.chinokou.maipanel.feature.panel.home.domain.storage.SystemStorageRepository
import io.github.chinokou.maipanel.feature.panel.home.navigation.homeEntries
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.instanceStatusPresentation
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.newsPresentation
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.statistics.modelUsagePresentation
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.statistics.overviewPresentation
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.statistics.usageTrendPresentation
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.storage.storagePresentation
import io.github.chinokou.maipanel.feature.panel.home.ui.cards.updateNoticePresentation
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

    /** 服务端存储仓库。 */
    @Provides
    @Singleton
    fun systemStorageRepository(sessionController: SessionController): SystemStorageRepository =
        SystemStorageRepository(sessionController = sessionController)

    /** 跨卡片共享的统计仓库。 */
    @Provides
    @Singleton
    fun statisticsRepository(
        sessionController: SessionController,
        clock: MonotonicClock,
    ): StatisticsRepository = StatisticsRepository(sessionController = sessionController, clock = clock)

    /** 更新提示卡片；有可用更新时自动置顶提示，无更新时不创建卡片项。 */
    @Provides
    @IntoSet
    fun updateNoticeCard(): HomeCard =
        HomeCard(
            id = "update-notice",
            title = R.string.home_update_title,
            icon = MaiIcons.Status.warning,
            defaultOrder = 10,
            defaultVisible = true,
            prepare = { scope -> updateNoticePresentation(scope) },
            accentDomain = MaiDomain.Connection,
        )

    /** 运行状态卡片；内容由共享运行来源提供。 */
    @Provides
    @IntoSet
    fun instanceStatusCard(): HomeCard =
        HomeCard(
            id = "instance-status",
            title = R.string.home_status_title,
            icon = MaiIcons.Domain.monitor,
            defaultOrder = 20,
            defaultVisible = true,
            prepare = { scope -> instanceStatusPresentation(scope) },
            accentDomain = MaiDomain.Monitor,
        )

    /** 统计总览卡片（内置总览与 Prompt 缓存双视图切换）。 */
    @Provides
    @IntoSet
    fun overviewCard(): HomeCard =
        HomeCard(
            id = "statistics-overview",
            title = R.string.statistics_card_overview_title,
            icon = MaiIcons.Domain.statistics,
            defaultOrder = 30,
            defaultVisible = true,
            prepare = { scope -> overviewPresentation(scope) },
            accentDomain = MaiDomain.Statistics,
        )

    /** 模型用量卡片（内置模型分布与模型明细双视图切换）。 */
    @Provides
    @IntoSet
    fun modelUsageCard(): HomeCard =
        HomeCard(
            id = "model-usage",
            title = R.string.statistics_card_model_usage_title,
            icon = MaiIcons.Domain.models,
            defaultOrder = 40,
            defaultVisible = true,
            prepare = { scope -> modelUsagePresentation(scope) },
            accentDomain = MaiDomain.Plugins,
        )

    /** 用量趋势卡片（内置请求折线图、Token 柱状图与费用柱状图切换）。 */
    @Provides
    @IntoSet
    fun usageTrendCard(): HomeCard =
        HomeCard(
            id = "usage-trend",
            title = R.string.statistics_card_usage_trend_title,
            icon = MaiIcons.BotSettings.telemetry,
            defaultOrder = 50,
            defaultVisible = true,
            prepare = { scope -> usageTrendPresentation(scope) },
            accentDomain = MaiDomain.Statistics,
        )

    /** 服务端存储卡片。 */
    @Provides
    @IntoSet
    fun storageCard(): HomeCard =
        HomeCard(
            id = "server-storage",
            title = R.string.system_card_storage_title,
            icon = MaiIcons.BotSettings.files,
            defaultOrder = 60,
            defaultVisible = true,
            prepare = { scope -> storagePresentation(scope) },
            accentDomain = MaiDomain.Memory,
        )

    /** 官方公告卡片（默认隐藏，通知中心已有独立公告页签）。 */
    @Provides
    @IntoSet
    fun newsCard(): HomeCard =
        HomeCard(
            id = "news",
            title = R.string.home_news_title,
            icon = MaiIcons.Status.info,
            defaultOrder = 70,
            defaultVisible = false,
            prepare = { scope -> newsPresentation(scope) },
            accentDomain = MaiDomain.Chat,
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

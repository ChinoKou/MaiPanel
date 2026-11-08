package io.github.chinokou.maipanel.feature.statistics.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.common.time.MonotonicClock
import io.github.chinokou.maipanel.core.session.SessionController
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.feature.statistics.R
import io.github.chinokou.maipanel.feature.statistics.domain.StatisticsRepository
import io.github.chinokou.maipanel.feature.statistics.ui.cards.costTrendPresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.dailyStatisticsPresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.modelDetailsPresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.modelDistributionPresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.overviewPresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.promptCachePresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.requestTrendPresentation
import io.github.chinokou.maipanel.feature.statistics.ui.cards.tokenTrendPresentation
import javax.inject.Singleton

/**
 * 统计领域的依赖注入。
 *
 * 仓库以单例提供；八张统计卡以 multibinding 加入首页注册表（docs/ARCHITECTURE.md §11.2、§11.5）。
 */
@Module
@InstallIn(SingletonComponent::class)
internal object StatisticsModule {
    /** 跨卡片共享的统计仓库。 */
    @Provides
    @Singleton
    fun statisticsRepository(
        sessionController: SessionController,
        clock: MonotonicClock,
    ): StatisticsRepository = StatisticsRepository(sessionController = sessionController, clock = clock)

    /** 统计总览。 */
    @Provides
    @IntoSet
    fun overviewCard(): HomeCard =
        HomeCard(
            id = "statistics-overview",
            title = R.string.statistics_card_overview_title,
            icon = null,
            defaultOrder = 20,
            defaultVisible = true,
            prepare = { scope -> overviewPresentation(scope) },
        )

    /** 请求趋势。 */
    @Provides
    @IntoSet
    fun requestTrendCard(): HomeCard =
        HomeCard(
            id = "request-trend",
            title = R.string.statistics_card_request_trend_title,
            icon = null,
            defaultOrder = 40,
            defaultVisible = true,
            prepare = { scope -> requestTrendPresentation(scope) },
        )

    /** Token 趋势。 */
    @Provides
    @IntoSet
    fun tokenTrendCard(): HomeCard =
        HomeCard(
            id = "token-trend",
            title = R.string.statistics_card_token_trend_title,
            icon = null,
            defaultOrder = 50,
            defaultVisible = true,
            prepare = { scope -> tokenTrendPresentation(scope) },
        )

    /** Prompt 缓存。 */
    @Provides
    @IntoSet
    fun promptCacheCard(): HomeCard =
        HomeCard(
            id = "prompt-cache",
            title = R.string.statistics_card_prompt_cache_title,
            icon = null,
            defaultOrder = 80,
            defaultVisible = false,
            prepare = { scope -> promptCachePresentation(scope) },
        )

    /** 费用趋势。 */
    @Provides
    @IntoSet
    fun costTrendCard(): HomeCard =
        HomeCard(
            id = "cost-trend",
            title = R.string.statistics_card_cost_trend_title,
            icon = null,
            defaultOrder = 90,
            defaultVisible = false,
            prepare = { scope -> costTrendPresentation(scope) },
        )

    /** 模型分布。 */
    @Provides
    @IntoSet
    fun modelDistributionCard(): HomeCard =
        HomeCard(
            id = "model-distribution",
            title = R.string.statistics_card_model_distribution_title,
            icon = null,
            defaultOrder = 100,
            defaultVisible = false,
            prepare = { scope -> modelDistributionPresentation(scope) },
        )

    /** 模型明细。 */
    @Provides
    @IntoSet
    fun modelDetailsCard(): HomeCard =
        HomeCard(
            id = "model-details",
            title = R.string.statistics_card_model_details_title,
            icon = null,
            defaultOrder = 110,
            defaultVisible = false,
            prepare = { scope -> modelDetailsPresentation(scope) },
        )

    /** 按日统计。 */
    @Provides
    @IntoSet
    fun dailyStatisticsCard(): HomeCard =
        HomeCard(
            id = "daily-statistics",
            title = R.string.statistics_card_daily_title,
            icon = null,
            defaultOrder = 120,
            defaultVisible = false,
            prepare = { scope -> dailyStatisticsPresentation(scope) },
        )
}

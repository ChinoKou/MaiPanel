package io.github.chinokou.maipanel.feature.home.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.common.diagnostics.BenchmarkWorkloadSource
import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.config.FeatureSwitchState
import io.github.chinokou.maipanel.core.contract.system.NewsDto
import io.github.chinokou.maipanel.core.contract.system.SystemStatusDto
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.diagnostics.BenchmarkWorkload
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import io.github.chinokou.maipanel.core.ui.state.ContentState
import io.github.chinokou.maipanel.feature.home.R
import io.github.chinokou.maipanel.feature.home.domain.HomeRuntime
import io.github.chinokou.maipanel.feature.home.domain.toDomain
import io.github.chinokou.maipanel.feature.home.ui.cards.InstanceStatusBody
import io.github.chinokou.maipanel.feature.home.ui.cards.NewsBody
import io.github.chinokou.maipanel.feature.home.ui.home.HomeCallbacks
import io.github.chinokou.maipanel.feature.home.ui.home.HomeCompatibility
import io.github.chinokou.maipanel.feature.home.ui.home.HomeConnection
import io.github.chinokou.maipanel.feature.home.ui.home.HomeScreen
import io.github.chinokou.maipanel.feature.home.ui.home.HomeUiState

/** 固定数据经生产 DTO 与领域映射，卡片及模板沿用首页自身内容。 */
internal class HomeBenchmarkWorkload(
    private val source: BenchmarkWorkloadSource,
    modules: Set<ModuleDescriptor>,
) : BenchmarkWorkload {
    private val modules: List<ModuleDescriptor> = modules.filter { module -> module.id in setOf("chat", "journal") }.sortedBy { it.id }
    private val status by lazy { ContractJson.decodeFromString<SystemStatusDto>(source.read("system/system-status")).toDomain() }
    private val news by lazy { ContractJson.decodeFromString<NewsDto>(source.read("system/news")).items.map { it.toDomain() } }
    override val id: String = "home"
    override val contentMetadata: Map<String, String>
        get() =
            if (source.available) {
                mapOf(
                    "fixtureId" to source.contentId,
                    "newsCount" to news.size.toString(),
                    "cardCount" to "2",
                    "moduleCount" to modules.size.toString(),
                )
            } else {
                emptyMap()
            }

    @Composable
    override fun Content(
        onBack: () -> Unit,
        onNavigate: (String) -> Unit,
    ) {
        val runtime =
            remember(status) {
                HomeRuntime(
                    status = status,
                    memoryEnabled = FeatureSwitchState.Unknown,
                    vlmEnabled = FeatureSwitchState.Disabled,
                )
            }
        val cards =
            remember(runtime) {
                listOf(
                    HomeCard(
                        id = "instance-status",
                        title = R.string.home_status_title,
                        icon = null,
                        defaultOrder = 10,
                        defaultVisible = true,
                        prepare = {
                            HomeCardPresentation(
                                visible = true,
                                content = {
                                    InstanceStatusBody(
                                        state = ContentState.Content(runtime),
                                        onRetry = {},
                                        onViewRawData = null,
                                    )
                                },
                            )
                        },
                    ),
                    HomeCard(
                        id = "news",
                        title = R.string.home_news_title,
                        icon = null,
                        defaultOrder = 60,
                        defaultVisible = true,
                        prepare = {
                            HomeCardPresentation(
                                visible = true,
                                content = {
                                    NewsBody(
                                        state = ContentState.Content(news),
                                        onRetry = {},
                                        onViewRawData = null,
                                        onOpenNotice = {},
                                        onOpenAll = {},
                                    )
                                },
                            )
                        },
                    ),
                )
            }
        HomeScreen(
            state =
                HomeUiState(
                    moduleOrder = modules,
                    cards = cards,
                    instanceName = stringResource(R.string.home_benchmark_instance),
                    connection = HomeConnection.Connected,
                    runtime = ContentState.Content(runtime),
                    compatibility = HomeCompatibility.Supported,
                ),
            callbacks =
                HomeCallbacks(
                    onOpenMenu = {},
                    onOpenSearch = {},
                    onOpenNotifications = {},
                    onOpenModule = { destination -> onNavigate(modules.first { module -> module.entry == destination }.id) },
                    onOpenCatalog = { onNavigate("catalog") },
                    onOpenCards = {},
                    onOpenProfileSwitcher = { onNavigate("instances") },
                    onRefresh = {},
                ),
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object HomeBenchmarkModule {
    @Provides
    @IntoSet
    fun catalogWorkload(modules: Set<@JvmSuppressWildcards ModuleDescriptor>): BenchmarkWorkload = CatalogBenchmarkWorkload(modules)

    @Provides
    @IntoSet
    fun workload(
        source: BenchmarkWorkloadSource,
        modules: Set<@JvmSuppressWildcards ModuleDescriptor>,
    ): BenchmarkWorkload = HomeBenchmarkWorkload(source, modules)
}

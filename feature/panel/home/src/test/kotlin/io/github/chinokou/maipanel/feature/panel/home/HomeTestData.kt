package io.github.chinokou.maipanel.feature.panel.home

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.system.SystemStatusDto
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.apps.ApplicationRoot
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.HomeCardPresentation
import kotlinx.serialization.Serializable

/** 测试用的模块入口；测试只比较 NavKey 本身。 */
@Serializable
internal data class TestModuleDestination(
    val moduleId: String,
) : ApplicationRoot

/**
 * 测试用的模块描述。
 *
 * 应用名与小组件名取自 `src/debug/res` 的中性夹具文案，不使用真实页面标题；测试夹具需要挂载的模块
 * 显式写 `mountable = true`（docs/ARCHITECTURE.md §10.2）。
 */
internal object HomeTestModules {
    /** 一个测试模块。 */
    fun module(
        id: String,
        group: AreaGroup,
        title: Int = R.string.test_app_title_alpha,
        shortTitle: Int = R.string.test_app_short_title_alpha,
        keywords: Int = 1,
        defaultHomeVisible: Boolean = true,
        mountable: Boolean = true,
    ): ModuleDescriptor =
        ModuleDescriptor(
            id = id,
            group = group,
            title = title,
            shortTitle = shortTitle,
            icon = MaiIcons.Domain.statistics,
            keywords = keywords,
            entry = TestModuleDestination(moduleId = id),
            defaultHomeVisible = defaultHomeVisible,
            mountable = mountable,
        )

    val system: ModuleDescriptor =
        module(
            id = "system",
            group = AreaGroup.Run,
            title = R.string.test_app_title_alpha,
            shortTitle = R.string.test_app_short_title_alpha,
        )

    val monitor: ModuleDescriptor =
        module(
            id = "monitor",
            group = AreaGroup.Run,
            title = R.string.test_app_title_beta,
            shortTitle = R.string.test_app_short_title_beta,
        )

    val config: ModuleDescriptor =
        module(
            id = "config",
            group = AreaGroup.Configure,
            title = R.string.test_app_title_gamma,
            shortTitle = R.string.test_app_short_title_gamma,
        )

    val plugins: ModuleDescriptor =
        module(
            id = "plugins",
            group = AreaGroup.Configure,
            title = R.string.test_app_title_delta,
            shortTitle = R.string.test_app_short_title_delta,
        )

    /** 默认顺序里可预期的四个模块。 */
    val four: List<ModuleDescriptor> = listOf(system, monitor, config, plugins)
}

/** 测试用的卡片；默认可见，正文显示标识。 */
internal fun testCard(
    id: String,
    order: Int,
    title: Int = R.string.test_widget_title_status,
    defaultVisible: Boolean = true,
): HomeCard =
    HomeCard(
        id = id,
        title = title,
        icon = null,
        defaultOrder = order,
        defaultVisible = defaultVisible,
        prepare = {
            HomeCardPresentation(
                visible = true,
                content = { MaiText(text = id) },
            )
        },
    )

/** 测试用的两张卡片；标题取自 debug 源集的中性小组件文案。 */
internal val testCards: List<HomeCard> =
    listOf(
        testCard(id = "status", order = 1, title = R.string.test_widget_title_status),
        testCard(id = "news", order = 2, title = R.string.test_widget_title_news),
    )

/** 构造实例状态的响应体；[uptimeSeconds] 用来区分每次轮询的响应。 */
internal fun statusBody(uptimeSeconds: Long): String =
    ContractJson.encodeToString(
        SystemStatusDto.serializer(),
        SystemStatusDto(
            running = true,
            uptime = uptimeSeconds.toDouble(),
            version = "1.2.4",
            startTime = "2026-11-03T08:12:45",
        ),
    )

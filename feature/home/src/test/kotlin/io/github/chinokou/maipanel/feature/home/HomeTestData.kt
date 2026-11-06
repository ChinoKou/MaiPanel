package io.github.chinokou.maipanel.feature.home

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.system.SystemStatusDto
import io.github.chinokou.maipanel.core.designsystem.component.MaiText
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import io.github.chinokou.maipanel.core.navigation.module.ModuleDescriptor
import io.github.chinokou.maipanel.core.ui.home.HomeCard
import io.github.chinokou.maipanel.core.ui.home.HomeCardSpan
import kotlinx.serialization.Serializable

/** 测试用的模块入口；测试只比较 NavKey 本身。 */
@Serializable
internal data class TestModuleDestination(
    val moduleId: String,
) : Destination

/** 测试用的模块描述。 */
internal object HomeTestModules {
    /** 一个测试模块；标题与简称取系统字符串资源，关键词传 0 表示测试不读取。 */
    fun module(
        id: String,
        group: AreaGroup,
        title: Int = android.R.string.ok,
        shortTitle: Int = android.R.string.cancel,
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

    val system: ModuleDescriptor = module(id = "system", group = AreaGroup.Run)

    val monitor: ModuleDescriptor = module(id = "monitor", group = AreaGroup.Run)

    val config: ModuleDescriptor = module(id = "config", group = AreaGroup.Configure)

    val plugins: ModuleDescriptor = module(id = "plugins", group = AreaGroup.Configure)

    /** 默认顺序里可预期的四个模块。 */
    val four: List<ModuleDescriptor> = listOf(system, monitor, config, plugins)
}

/** 测试用的卡片。 */
internal fun testCard(
    id: String,
    order: Int,
    span: HomeCardSpan = HomeCardSpan.Half,
    title: Int = android.R.string.ok,
): HomeCard =
    HomeCard(
        id = id,
        title = title,
        defaultOrder = order,
        defaultSpan = span,
        content = { MaiText(text = id) },
    )

/** 测试用的两张卡片；标题取不同的系统字符串，界面测试按标题定位。 */
internal val testCards: List<HomeCard> =
    listOf(
        testCard(id = "status", order = 1, title = android.R.string.copy),
        testCard(id = "news", order = 2, span = HomeCardSpan.Full, title = android.R.string.paste),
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

package io.github.chinokou.maipanel.feature.overview

import io.github.chinokou.maipanel.core.contract.ContractJson
import io.github.chinokou.maipanel.core.contract.system.SystemStatusDto
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.AreaDescriptor
import io.github.chinokou.maipanel.core.navigation.AreaGroup
import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 测试用的能力区域目的地；测试只比较 NavKey 本身。 */
@Serializable
internal data class TestAreaDestination(
    val areaId: String,
) : Destination

/**
 * 测试用的功能目录条目。
 *
 * 标题使用系统字符串资源，`keywords` 传 0：概览不读取关键词资源，选择面板只用标题与图标。
 */
internal object OverviewTestAreas {
    val system: AreaDescriptor =
        AreaDescriptor(
            id = "system",
            group = AreaGroup.Run,
            title = android.R.string.ok,
            icon = MaiIcons.Domain.statistics,
            keywords = 0,
            entry = TestAreaDestination(areaId = "system"),
        )

    val monitor: AreaDescriptor =
        AreaDescriptor(
            id = "monitor",
            group = AreaGroup.Run,
            title = android.R.string.cancel,
            icon = MaiIcons.Domain.monitor,
            keywords = 0,
            entry = TestAreaDestination(areaId = "monitor"),
        )

    val config: AreaDescriptor =
        AreaDescriptor(
            id = "config",
            group = AreaGroup.Configure,
            title = android.R.string.copy,
            icon = MaiIcons.Domain.connection,
            keywords = 0,
            entry = TestAreaDestination(areaId = "config"),
        )
}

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

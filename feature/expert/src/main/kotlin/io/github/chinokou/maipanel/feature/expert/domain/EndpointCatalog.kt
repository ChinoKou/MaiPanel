package io.github.chinokou.maipanel.feature.expert.domain

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.EndpointDispositions
import io.github.chinokou.maipanel.core.contract.generated.Endpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import io.github.chinokou.maipanel.core.contract.generated.Endpoints
import io.github.chinokou.maipanel.core.contract.isWebSocket

/** 端点目录中一个端点的处置显示状态；没有登记的端点为 Pending（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal enum class EndpointStatus {
    /** 有类型化声明。 */
    Typed,

    /** 只经原始请求访问。 */
    Raw,

    /** 旧路径别名。 */
    Alias,

    /** 尚未施工的端点。 */
    Pending,
}

/**
 * 端点目录的一条记录。
 *
 * @param method 方法。
 * @param pathTemplate 路径模板。
 * @param domain 所属领域。
 * @param status 处置状态。
 */
internal data class EndpointCatalogEntry(
    val method: EndpointMethod,
    val pathTemplate: String,
    val domain: EndpointDomain,
    val status: EndpointStatus,
) {
    /** 目录与搜索中显示的一行标题。 */
    val title: String
        get() = "${method.name} $pathTemplate"

    /** Websocket 端点需要实时通道，本阶段不能打开请求编辑器。 */
    val openable: Boolean
        get() = !method.isWebSocket()
}

/** 按领域分组后的端点。 */
internal data class EndpointDomainGroup(
    val domain: EndpointDomain,
    val entries: List<EndpointCatalogEntry>,
)

/**
 * 由生成的全部端点与手写处置生成目录条目。
 *
 * 处置登记与端点索引对不上（方法或路径模板不同）时该端点保持 Pending，由契约覆盖测试报告这类不一致。
 */
internal fun catalogEntries(
    endpoints: List<Endpoint> = Endpoints.all,
    dispositions: List<DispositionEntry> = EndpointDispositions.entries,
): List<EndpointCatalogEntry> {
    val dispositionByEndpoint: Map<Pair<EndpointMethod, String>, EndpointDisposition> =
        dispositions.associate { entry -> (entry.method to entry.pathTemplate) to entry.disposition }
    return endpoints.map { endpoint ->
        EndpointCatalogEntry(
            method = endpoint.method,
            pathTemplate = endpoint.pathTemplate,
            domain = endpoint.domain,
            status = dispositionByEndpoint[endpoint.method to endpoint.pathTemplate].toStatus(),
        )
    }
}

/** 按领域分组，组内按路径与方法排序；组的顺序与 [EndpointDomain] 的声明顺序一致。 */
internal fun domainGroups(entries: List<EndpointCatalogEntry>): List<EndpointDomainGroup> =
    EndpointDomain.entries.mapNotNull { domain ->
        entries
            .filter { entry -> entry.domain == domain }
            .sortedWith(compareBy({ entry -> entry.pathTemplate }, { entry -> entry.method.name }))
            .takeIf { grouped -> grouped.isNotEmpty() }
            ?.let { grouped -> EndpointDomainGroup(domain = domain, entries = grouped) }
    }

/** 按方法与路径过滤条目；空查询返回全部条目。 */
internal fun filterCatalogEntries(
    entries: List<EndpointCatalogEntry>,
    query: String,
): List<EndpointCatalogEntry> {
    val trimmed: String = query.trim()
    if (trimmed.isEmpty()) {
        return entries
    }
    return entries.filter { entry ->
        entry.method.name.contains(trimmed, ignoreCase = true) || entry.pathTemplate.contains(trimmed, ignoreCase = true)
    }
}

private fun EndpointDisposition?.toStatus(): EndpointStatus =
    when (this) {
        null -> EndpointStatus.Pending
        EndpointDisposition.Typed -> EndpointStatus.Typed
        EndpointDisposition.Raw -> EndpointStatus.Raw
        is EndpointDisposition.Alias -> EndpointStatus.Alias
    }

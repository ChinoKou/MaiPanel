package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 资产页域：服务端渲染页、robots 与 SPA 回退，只经专家模式访问（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val assetsStatisticsPageDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/maibot_statistics.html",
            disposition = EndpointDisposition.Raw,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/robots.txt",
            disposition = EndpointDisposition.Raw,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/{full_path:path}",
            disposition = EndpointDisposition.Raw,
        ),
    )

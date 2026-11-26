package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 资产页域：服务端渲染页、robots 与 SPA 回退，面板不接入（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val assetsStatisticsPageDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/maibot_statistics.html",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/robots.txt",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/{full_path:path}",
            disposition = EndpointDisposition.Ignored,
        ),
    )

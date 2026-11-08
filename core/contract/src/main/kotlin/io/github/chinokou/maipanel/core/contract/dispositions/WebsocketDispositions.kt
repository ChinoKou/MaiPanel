package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 实时通道域的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val websocketDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.WEBSOCKET,
            pathTemplate = "/api/webui/ws",
            disposition = EndpointDisposition.Typed,
        ),
    )

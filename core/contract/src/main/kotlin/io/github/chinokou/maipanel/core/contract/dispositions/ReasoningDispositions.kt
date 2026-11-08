package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 推理过程域的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val reasoningDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/active-context",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/file",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/files",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/html",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/image",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/reasoning-process/replay",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/stages",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/reasoning-process/stages/{stage}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/tool-call-records",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/reasoning-process/tool-call-source",
            disposition = EndpointDisposition.Typed,
        ),
    )

package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 聊天域的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val chatDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/adapters/plugins/{plugin_id}/policy",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/adapters/plugins/{plugin_id}/policy",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/adapters/policy/defaults",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/adapters/policy/defaults",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/history",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/chat/history",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/info",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/persons",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/platforms",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/resolve-target",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/chat/resolve-targets",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/sessions",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/chat/sessions/adapter-status",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/chat/sessions/{session_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/chat/sessions/{session_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/sessions/{session_id}/adapters/policy",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/sessions/{session_id}/learning/{kind}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/sessions/{session_id}/private-reply-pause",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/sessions/{session_id}/prompts",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/chat/sessions/{session_id}/prompts/{index}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/chat/sessions/{session_id}/talk-frequency",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/chat/sessions/{session_id}/talk-frequency",
            disposition = EndpointDisposition.Typed,
        ),
    )

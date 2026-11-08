package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 系统域的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val systemDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/bot-accounts",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/bot-accounts/{account_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/bot-accounts/{account_id}/disable",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/bot-accounts/{account_id}/restore",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/news",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/search/ai/stream",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/local-cache/cleanup",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache/data-entries",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/system/local-cache/data-entries",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache/database",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/local-cache/database/vacuum",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache/images",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/system/local-cache/images",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/system/local-cache/images/bulk",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache/images/preview",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/local-cache/log-directories",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/system/local-cache/log-directories",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/maisaka-monitor/media/{media_kind}/{media_hash}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/reload-config",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/restart",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/self-update/apply",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/self-update/check",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/self-update/check-stream",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/self-update/status",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/status",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/update-history",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/system/update-notice",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/system/update-notice/ack",
            disposition = EndpointDisposition.Typed,
        ),
    )

package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 整机数据导出导入域的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val dataTransferDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/data-transfer/export",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/data-transfer/export/{job_id}/cancel",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/data-transfer/export/{job_id}/download",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/data-transfer/exports",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/data-transfer/import",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/data-transfer/jobs/{job_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/data-transfer/jobs/{job_id}",
            disposition = EndpointDisposition.Typed,
        ),
    )

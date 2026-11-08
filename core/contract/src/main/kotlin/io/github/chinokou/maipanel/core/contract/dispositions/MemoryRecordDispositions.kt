package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 记忆域第一施工单元（记录、来源、画像、反馈、模糊修正）的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。 */
internal val memoryRecordDispositions: List<DispositionEntry> =
    listOf(
        // §1 记录搜索与事实账本
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/facts",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/facts",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/facts/{claim_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PATCH,
            pathTemplate = "/api/webui/memory/facts/{claim_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/facts/{claim_id}/restore",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/facts/{claim_id}/retract",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/query/aggregate",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/records/search",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/records/{record_type}/{record_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/timeline",
            disposition = EndpointDisposition.Typed,
        ),
        // §3 来源管理
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/sources",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/sources/batch-delete",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/sources/delete",
            disposition = EndpointDisposition.Typed,
        ),
        // §5 人物画像
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/profiles",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/profiles/override",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/memory/profiles/override/{person_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/profiles/query",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/profiles/search",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/profiles/{person_id}/aliases",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/webui/memory/profiles/{person_id}/aliases",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/memory/profiles/{person_id}/aliases",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/profiles/{person_id}/evidence",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/profiles/{person_id}/evidence/correct",
            disposition = EndpointDisposition.Typed,
        ),
        // §6 反馈纠错
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/feedback-corrections",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/feedback-corrections/{task_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/feedback-corrections/{task_id}/rollback",
            disposition = EndpointDisposition.Typed,
        ),
        // §7 模糊修正（/corrections 与 /fuzzy-modify 是同一实现，两套路径都建声明）
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/corrections/execute",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/corrections/plans",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/corrections/plans/{plan_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/corrections/plans/{plan_id}/rollback",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/corrections/preview",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/fuzzy-modify/execute",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/fuzzy-modify/plans",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/memory/fuzzy-modify/plans/{plan_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/fuzzy-modify/plans/{plan_id}/rollback",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/memory/fuzzy-modify/preview",
            disposition = EndpointDisposition.Typed,
        ),
    )

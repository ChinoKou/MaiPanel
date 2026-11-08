package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 语料资源域的处置登记（docs/ARCHITECTURE.md §2 第 2 条）。
 *
 * 47 个端点全部登记为 `Typed`：46 个 JSON 端点在 `CorpusApi`，旧库文件上传预览在
 * `LegacyExpressionImportPreviewFileEndpoint`。
 */
internal val corpusDispositions: List<DispositionEntry> =
    listOf(
        // 表达方式与审核、导入与导出
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/batch/delete",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/chat-targets",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/chats",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/clear",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/clusters",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/clusters/{cluster_id}/members",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/export",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/groups",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/import",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/legacy-import/import",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/legacy-import/preview",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/legacy-import/preview-file",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/list",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/review/batch",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/review/list",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/review/logs",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/expression/review/logs/{review_log_id}/approve",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/review/stats",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/runtime/vectors/spaces",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/expression/runtime/vectors/spaces/{space_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/stats/summary",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/vector-build-progress",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/expression/{expression_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PATCH,
            pathTemplate = "/api/webui/expression/{expression_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/expression/{expression_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PATCH,
            pathTemplate = "/api/webui/expression/{expression_id}/review-status",
            disposition = EndpointDisposition.Typed,
        ),
        // 黑话
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/jargon/",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/jargon/batch/delete",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/jargon/batch/set-jargon",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/jargon/chats",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/jargon/export",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/jargon/groups",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/jargon/import",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/jargon/list",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/jargon/stats/summary",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/jargon/{jargon_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PATCH,
            pathTemplate = "/api/webui/jargon/{jargon_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/jargon/{jargon_id}",
            disposition = EndpointDisposition.Typed,
        ),
        // 文本学习
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/learning/text/extract",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/learning/text/prepare",
            disposition = EndpointDisposition.Typed,
        ),
        // 人物与画像
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/person/batch/delete",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/person/list",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/person/stats/summary",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/person/{person_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PATCH,
            pathTemplate = "/api/webui/person/{person_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/person/{person_id}",
            disposition = EndpointDisposition.Typed,
        ),
    )

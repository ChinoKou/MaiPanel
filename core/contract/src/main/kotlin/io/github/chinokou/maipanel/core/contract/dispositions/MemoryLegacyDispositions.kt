package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 记忆域第四施工单元（旧前缀兼容族）的处置登记（docs/ARCHITECTURE.md §2 第 3 条、第 6 条）。
 *
 * 75 条 = 71 条 `Alias` + 4 条 `Ignored`。旧前缀（路径以 `/api/` 开头）的端点与主端点
 * （路径以 `/api/webui/memory/` 开头）由同一套 handler 提供：请求参数、响应形状与错误形态逐字段同构，
 * 旧前缀只用于与旧脚本、旧客户端互通。
 *
 * 判定顺序（docs/ARCHITECTURE.md §2 第 6 条）：
 * 1. 旧路径能找到同能力主端点的登记 `Alias`，指向已登记 `Typed` 的主端点，不建第二份声明；
 *    旧前缀的下划线拼写与主端点的连字符拼写、`/tasks/` 路径段变体都按能力配对。
 * 2. 主端点路径没有对应写法、能力也已被主端点覆盖的四个旧写法登记 `Ignored`。
 *    这四条与既有主端点是同一 handler 的另一种路径写法，没有独有能力，因此本单元不建类型化声明。
 */
internal val memoryLegacyDispositions: List<DispositionEntry> =
    listOf(
        // 运行时配置与持久化：旧前缀用下划线 auto_save / self_check，主端点用连字符。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/config",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/runtime/config",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/config/auto_save",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/runtime/auto-save",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/config/auto_save",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/runtime/auto-save",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/runtime/self_check",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/runtime/self-check",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/runtime/self_check/refresh",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/runtime/self-check/refresh",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/runtime/vectors/rebuild",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/runtime/vectors/rebuild",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/save",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/runtime/save",
                ),
        ),
        // 图谱：整图快照、关系边与节点。旧前缀把资源段提到 /api/ 下，主端点在 /graph/ 下。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/graph",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/graph",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/edge",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/graph/edge",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/edge",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.DELETE,
                    primaryPathTemplate = "/api/webui/memory/graph/edge",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/edge/weight",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/graph/edge/weight",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/node",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/graph/node",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/node",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.DELETE,
                    primaryPathTemplate = "/api/webui/memory/graph/node",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/node/rename",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/graph/node/rename",
                ),
        ),
        // Episode：migration_backfill 与 process_pending 在主端点是连字符写法。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/episodes",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/episodes",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/episodes/migration_backfill",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/episodes/migration-backfill",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/episodes/migration_backfill/discard",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/episodes/migration-backfill/discard",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/episodes/process_pending",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/episodes/process-pending",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/episodes/rebuild",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/episodes/rebuild",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/episodes/status",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/episodes/status",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/episodes/{episode_id}",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/episodes/{episode_id}",
                ),
        ),
        // 来源管理：batch_delete 在主端点是连字符写法。
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/source/batch_delete",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/sources/batch-delete",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/source/delete",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/sources/delete",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/source/list",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/sources",
                ),
        ),
        // 人物画像：list / query / search 与主端点的 profiles 族一一对应。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/person_profile/list",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/profiles",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/person_profile/override",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/profiles/override",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/person_profile/override/{person_id}",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.DELETE,
                    primaryPathTemplate = "/api/webui/memory/profiles/override/{person_id}",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/person_profile/query",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/profiles/query",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/person_profile/search",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/profiles/search",
                ),
        ),
        // 聚合检索与时间线。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/query/aggregate",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/query/aggregate",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/timeline",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/timeline",
                ),
        ),
        // 关系维护与回收：主端点在 /maintenance/ 下，旧前缀收在 /api/memory/ 下。
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/memory/freeze",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/maintenance/freeze",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/memory/protect",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/maintenance/protect",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/memory/recycle_bin",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/maintenance/recycle-bin",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/memory/reinforce",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/maintenance/reinforce",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/memory/restore",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/maintenance/restore",
                ),
        ),
        // 导入：下划线通道名对应连字符主端点；/tasks/<通道名> 是同一 handler 的第二条路径。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/guide",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/import/guide",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/lpmm_convert",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/lpmm-convert",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/lpmm_openie",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/lpmm-openie",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/maibot_migration",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/maibot-migration",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/paste",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/paste",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/path_aliases",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/import/path-aliases",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/raw_scan",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/raw-scan",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/resolve_path",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/resolve-path",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/settings",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/import/settings",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/tasks",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/import/tasks",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/lpmm_convert",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/lpmm-convert",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/lpmm_openie",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/lpmm-openie",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/maibot_migration",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/maibot-migration",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/paste",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/paste",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/raw_scan",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/raw-scan",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/temporal_backfill",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/temporal-backfill",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/upload",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/upload",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/tasks/{task_id}",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/import/tasks/{task_id}",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/{task_id}/cancel",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/tasks/{task_id}/cancel",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/tasks/{task_id}/chunks/{file_id}",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/import/tasks/{task_id}/chunks/{file_id}",
                ),
        ),
        // files/ 路径变体与 /chunks/{file_id} 是同一 handler，能力已被主端点覆盖，主端点没有对应路径写法，
        // 面板不接入，登记 Ignored。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/import/tasks/{task_id}/files/{file_id}/chunks",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/{task_id}/retry",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/tasks/{task_id}/retry",
                ),
        ),
        // retry_failed 与 /retry 是同一 handler，主端点没有 retry_failed 路径写法，能力已被主端点覆盖，
        // 只给旧脚本使用，面板不接入，登记 Ignored。
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/tasks/{task_id}/retry_failed",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/temporal_backfill",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/temporal-backfill",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/import/upload",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/import/upload",
                ),
        ),
        // 检索调优：任务族路径与主端点逐段对应，两处下划线写法另有说明。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/profile",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/profile",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/retrieval_tuning/profile/apply",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/profile/apply",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/profile/export",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/profile/export",
                ),
        ),
        // export_toml 与 /profile/export 是同一 handler（响应仍是 JSON 信封），主端点没有这个名字，
        // 能力已被导出主端点覆盖，登记 Ignored。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/profile/export_toml",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/retrieval_tuning/profile/rollback",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/profile/rollback",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/settings",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/settings",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/tasks",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/retrieval_tuning/tasks",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/tasks/{task_id}",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks/{task_id}",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/retrieval_tuning/tasks/{task_id}/apply-best",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks/{task_id}/apply-best",
                ),
        ),
        // apply_best 与 apply-best 是同一 handler，主端点只有连字符写法，能力已被主端点覆盖，登记 Ignored。
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/retrieval_tuning/tasks/{task_id}/apply_best",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/retrieval_tuning/tasks/{task_id}/cancel",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks/{task_id}/cancel",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/tasks/{task_id}/report",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks/{task_id}/report",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/retrieval_tuning/tasks/{task_id}/rounds",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/memory/retrieval_tuning/tasks/{task_id}/rounds",
                ),
        ),
    )

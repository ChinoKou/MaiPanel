package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 配置域的处置登记（docs/ARCHITECTURE.md §2 第 2 条、§7.1 的配置行）。
 *
 * 36 条 = 32 条 `Typed` + 4 条 `Alias`。四个 `/api/config` 旧路径与对应主端点由同一个
 * 服务端 handler 处理，登记为 `Alias`，客户端统一调用主端点，不为旧路径建第二份声明。
 */
internal val configDispositions: List<DispositionEntry> =
    listOf(
        // 旧版兼容别名：主端点在 /api/webui/config/**，参数、响应与错误码完全一致。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/config/raw",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/config/bot/raw",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/config/raw",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.POST,
                    primaryPathTemplate = "/api/webui/config/bot/raw",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/config/schema",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/config/schema/bot",
                ),
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/config/schema/bot",
            disposition =
                EndpointDisposition.Alias(
                    primaryMethod = EndpointMethod.GET,
                    primaryPathTemplate = "/api/webui/config/schema/bot",
                ),
        ),
        // 适配器配置：路径偏好与原文读写，不在热重载监视列表内。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/adapter-config",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/adapter-config",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/adapter-config/path",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/adapter-config/path",
            disposition = EndpointDisposition.Typed,
        ),
        // 主配置：整树读取、整树写入、原文读写与分节写入。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/bot",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/bot",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/bot/raw",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/bot/raw",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/bot/section/{section_name}",
            disposition = EndpointDisposition.Typed,
        ),
        // 监控页的 Prompt 预览文件下载（文本响应）。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/maisaka-prompt-preview",
            disposition = EndpointDisposition.Typed,
        ),
        // 模型配置：整树、分节、副本管理与副本切换。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/model",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/model",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/model/section/{section_name}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/model/versions",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/model/versions",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PATCH,
            pathTemplate = "/api/webui/config/model/versions/{version_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/config/model/versions/{version_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/model/versions/{version_id}/activate",
            disposition = EndpointDisposition.Typed,
        ),
        // Prompt 模板：目录、生效内容、版本库与内置模板。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/prompts",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.PUT,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}/default",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}/versions",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}/versions/{version_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.DELETE,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}/versions/{version_id}",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/config/prompts/{language}/{filename}/versions/{version_id}/activate",
            disposition = EndpointDisposition.Typed,
        ),
        // 主配置与模型配置的表单 schema。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/schema/bot",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/schema/model",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/config/schema/section/{section_name}",
            disposition = EndpointDisposition.Typed,
        ),
        // MCP 共享服务：状态快照与一次性连通性测试。
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/mcp/status",
            disposition = EndpointDisposition.Typed,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/mcp/test",
            disposition = EndpointDisposition.Typed,
        ),
    )

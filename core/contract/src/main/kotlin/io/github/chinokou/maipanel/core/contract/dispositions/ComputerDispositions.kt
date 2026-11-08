package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 远程电脑域的处置登记（docs/ARCHITECTURE.md §2 第 2 条、§7.1 的远程电脑行）。
 *
 * 本轮明确不做该域的类型化接口：画面帧、输入事件与操作进度都属于远程桌面会话，
 * 等 `feature:agent` 的远程桌面页面施工时再建声明，现在全部登记为 `Raw`，只经专家模式的原始请求访问。
 */
internal val computerDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/computer",
            disposition = EndpointDisposition.Raw,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/computer/control",
            disposition = EndpointDisposition.Raw,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/computer/frame",
            disposition = EndpointDisposition.Raw,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/computer/input",
            disposition = EndpointDisposition.Raw,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/computer/operations/{operation_id}",
            disposition = EndpointDisposition.Raw,
        ),
    )

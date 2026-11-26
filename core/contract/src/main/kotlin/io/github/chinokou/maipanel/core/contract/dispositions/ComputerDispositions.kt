package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 远程电脑域的处置登记（docs/ARCHITECTURE.md §2 第 2 条、§7.1 的远程电脑行）。
 *
 * 当前明确不接入该域的类型化接口：画面帧、输入事件与操作进度都属于远程桌面会话，
 * 等后续对应业务页面施工时再建声明，当前全部登记为 `Ignored`。
 */
internal val computerDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/computer",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/computer/control",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/computer/frame",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/computer/input",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/computer/operations/{operation_id}",
            disposition = EndpointDisposition.Ignored,
        ),
    )

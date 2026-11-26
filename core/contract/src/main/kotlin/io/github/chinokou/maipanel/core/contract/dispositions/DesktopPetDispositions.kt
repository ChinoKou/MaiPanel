package io.github.chinokou.maipanel.core.contract.dispositions

import io.github.chinokou.maipanel.core.contract.DispositionEntry
import io.github.chinokou.maipanel.core.contract.EndpointDisposition
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 桌宠皮肤域的处置登记（docs/ARCHITECTURE.md §2 第 2 条、§7.1 的桌宠皮肤行）。
 *
 * 当前明确不接入该域的类型化接口：皮肤包上传是原始字节上传，皮肤清单的展示依赖桌宠页面，
 * 等后续对应业务页面施工时再建声明，当前全部登记为 `Ignored`。
 */
internal val desktopPetDispositions: List<DispositionEntry> =
    listOf(
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/desktop-pet/skins",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.POST,
            pathTemplate = "/api/webui/desktop-pet/skins",
            disposition = EndpointDisposition.Ignored,
        ),
        DispositionEntry(
            method = EndpointMethod.GET,
            pathTemplate = "/api/webui/desktop-pet/skins/{skin_id}",
            disposition = EndpointDisposition.Ignored,
        ),
    )

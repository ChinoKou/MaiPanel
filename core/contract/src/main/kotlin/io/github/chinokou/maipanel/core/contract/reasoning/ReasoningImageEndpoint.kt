package io.github.chinokou.maipanel.core.contract.reasoning

import io.github.chinokou.maipanel.core.contract.ImageEndpoint
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 推理日志引用的本地图片（契约快照 第 1 节；`docs/ARCHITECTURE.md` §6.6 第 5 条）。
 *
 * 响应是图片字节，服务端按文件后缀推断内容类型，未知后缀回落 `application/octet-stream`；
 * `path` 相对实例根解析，只允许 `data/images`、`data/emoji`、`data/prompt_imgs`、`data/html_imgs`
 * 四个缓存目录。执行方是 `app/platform/image`，页面经 `MediaSource.SessionPath` 装载。
 */
public object ReasoningImageEndpoint : ImageEndpoint {
    public override val method: EndpointMethod = EndpointMethod.GET

    public override val pathTemplate: String = "/api/webui/reasoning-process/image"

    public override val contentType: String = "application/octet-stream"

    /** 构造推理图片端点的查询参数列表。 */
    public fun queryParameters(path: String): List<Pair<String, String>> = listOf("path" to path)
}

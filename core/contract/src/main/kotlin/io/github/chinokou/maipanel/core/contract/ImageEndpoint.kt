package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 图片与媒体端点的类型化声明（docs/ARCHITECTURE.md §2、§6.6 第 5 条）。
 *
 * 执行方是 `app/platform/image`：`core:ui` 的 `MediaSource.SessionPath` 由 feature 从本声明生成，
 * 经当前会话加载。实现必须是 Kotlin `object`；方法与路径模板与 `Endpoints.kt` 逐字相同。
 */
public interface ImageEndpoint : EndpointDeclaration {
    /** 端点方法，与 `Endpoints.kt` 相同。 */
    public override val method: EndpointMethod

    /** 端点索引中的路径模板。 */
    public override val pathTemplate: String

    /** 内容类型提示：服务端按文件后缀推断，推不出时回落到该值。 */
    public val contentType: String
}

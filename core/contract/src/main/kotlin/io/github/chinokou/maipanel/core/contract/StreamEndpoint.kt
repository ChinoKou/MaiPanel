package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod
import kotlinx.serialization.KSerializer

/**
 * NDJSON 流式响应的类型化声明（docs/ARCHITECTURE.md §2、§6.6 第 1 条）。
 *
 * 执行方是 `core:network` 的 `StreamReader`。实现必须是 Kotlin `object`；方法与路径模板与
 * `Endpoints.kt` 逐字相同。响应按行解码为 [Element]：每行一个紧凑 JSON 对象，单行解码失败只发出
 * 一次 `Contract` 失败后继续读取；连接或 HTTP 错误发出失败并结束流。
 *
 * @param Payload 请求体类型；没有请求体的流用 `Unit`。
 * @param Element 单行元素类型。
 */
public interface StreamEndpoint<Payload : Any, Element : Any> : EndpointDeclaration {
    /** 端点方法，与 `Endpoints.kt` 相同。 */
    public override val method: EndpointMethod

    /** 端点索引中的路径模板。 */
    public override val pathTemplate: String

    /** 请求体的序列化器。 */
    public val requestSerializer: KSerializer<Payload>

    /** 单行元素的序列化器。 */
    public val elementSerializer: KSerializer<Element>
}

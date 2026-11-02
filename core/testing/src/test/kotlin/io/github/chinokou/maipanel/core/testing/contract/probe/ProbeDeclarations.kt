package io.github.chinokou.maipanel.core.testing.contract.probe

import io.github.chinokou.maipanel.core.contract.EndpointDeclaration
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 实现 [EndpointDeclaration] 的 Kotlin `object` 探针。 */
object ProbeDeclaration : EndpointDeclaration {
    override val method: EndpointMethod = EndpointMethod.GET
    override val pathTemplate: String = "/p/e"
}

/** 访问级别为 private 的 `object` 探针。 */
private object PrivateProbeDeclaration : EndpointDeclaration {
    override val method: EndpointMethod = EndpointMethod.GET
    override val pathTemplate: String = "/p/f"
}

/** 继承 [EndpointDeclaration] 的接口探针。 */
interface ProbeEndpoint : EndpointDeclaration

/** 经 [ProbeEndpoint] 间接实现 [EndpointDeclaration] 的 `object` 探针。 */
object IndirectProbeDeclaration : ProbeEndpoint {
    override val method: EndpointMethod = EndpointMethod.DELETE
    override val pathTemplate: String = "/p/g"
}

/** 实现 [EndpointDeclaration] 的抽象类探针。 */
abstract class AbstractProbeDeclaration : EndpointDeclaration

/** 实现 [EndpointDeclaration] 的普通类探针。 */
class ProbeClassDeclaration : EndpointDeclaration {
    override val method: EndpointMethod = EndpointMethod.POST
    override val pathTemplate: String = "/p/h"
}

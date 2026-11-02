package io.github.chinokou.maipanel.core.testing.contract.probe.rejected

import io.github.chinokou.maipanel.core.contract.EndpointDeclaration
import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/** 位于排除子包中的 `object` 探针。 */
object RejectedProbeDeclaration : EndpointDeclaration {
    override val method: EndpointMethod = EndpointMethod.GET
    override val pathTemplate: String = "/p/i"
}

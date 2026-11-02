package io.github.chinokou.maipanel.core.contract

import io.github.chinokou.maipanel.core.contract.generated.EndpointMethod

/**
 * 回归防线：测试源码中的契约声明不得进入产品代码的扫描结果
 * （docs/ARCHITECTURE.md §2 第 3 条）。
 *
 * 这个 `object` 位于测试源集的根包；扫描只读取产品代码输出时不会读到它。
 */
internal object UnscannedContractProbe : EndpointDeclaration {
    override val method: EndpointMethod = EndpointMethod.GET
    override val pathTemplate: String = "/api/webui/unscanned-contract-probe"
}

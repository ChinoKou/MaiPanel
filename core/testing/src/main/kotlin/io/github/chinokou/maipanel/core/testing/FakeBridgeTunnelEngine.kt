package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelEngine
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 远程隧道引擎测试替身。
 *
 * 记录全部启停记录，供网络层与会话层单元测试核对隧道实例生命周期。
 */
public class FakeBridgeTunnelEngine : BridgeTunnelEngine {
    public val startedInstances: CopyOnWriteArrayList<StartedInstance> = CopyOnWriteArrayList()
    public val stoppedInstances: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

    /** 设置为非空时，[startInstance] 会立即抛出该异常。 */
    @Volatile
    public var startFailure: IOException? = null

    /** [collectNetworkInfos] 返回的原始 JSON 文本。 */
    @Volatile
    public var networkInfosJson: String = """{"map":{}}"""

    override fun startInstance(
        instanceName: String,
        tomlConfig: String,
    ) {
        startFailure?.let { failure -> throw failure }
        startedInstances += StartedInstance(instanceName = instanceName, tomlConfig = tomlConfig)
    }

    override fun stopInstance(instanceName: String) {
        stoppedInstances += instanceName
    }

    override fun collectNetworkInfos(maxLength: Int): String = networkInfosJson

    public data class StartedInstance(
        public val instanceName: String,
        public val tomlConfig: String,
    )
}

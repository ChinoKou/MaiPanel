package io.github.chinokou.maipanel.platform.bridge

import com.easytier.jni.EasyTierJNI
import io.github.chinokou.maipanel.core.common.logging.Logger
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelEngine
import java.io.IOException

/** 基于内嵌 EasyTier JNI 原生库的远程隧道引擎实现。 */
internal class EasyTierBridgeTunnelEngine(
    private val logger: Logger,
) : BridgeTunnelEngine {
    override fun startInstance(
        instanceName: String,
        tomlConfig: String,
    ) {
        try {
            val parseCode: Int = EasyTierJNI.parseConfig(tomlConfig)
            if (parseCode != 0) {
                throw IOException("隧道配置校验失败：${EasyTierJNI.getLastError() ?: "错误码 $parseCode"}")
            }
            val runCode: Int = EasyTierJNI.runNetworkInstance(tomlConfig)
            if (runCode != 0) {
                throw IOException("隧道实例启动失败：${EasyTierJNI.getLastError() ?: "错误码 $runCode"}")
            }
        } catch (error: UnsatisfiedLinkError) {
            throw IOException("未能加载远程隧道原生库", error)
        } catch (error: RuntimeException) {
            throw IOException(error.message ?: EasyTierJNI.getLastError() ?: "隧道实例运行异常", error)
        }
    }

    override fun stopInstance(instanceName: String) {
        try {
            val code: Int = EasyTierJNI.deleteNetworkInstance(instanceName)
            if (code != 0) {
                logger.warn("停止隧道实例 $instanceName 返回非零状态：${EasyTierJNI.getLastError() ?: code}")
            }
        } catch (error: UnsatisfiedLinkError) {
            logger.warn("卸载隧道实例时原生库不可用：${error.message}")
        } catch (error: RuntimeException) {
            logger.warn("停止隧道实例 $instanceName 异常：${error.message}")
        }
    }

    override fun collectNetworkInfos(maxLength: Int): String? =
        try {
            EasyTierJNI.collectNetworkInfos(maxLength)
        } catch (error: UnsatisfiedLinkError) {
            logger.warn("读取隧道状态时原生库不可用：${error.message}")
            null
        } catch (error: RuntimeException) {
            logger.warn("读取隧道状态失败：${error.message}")
            null
        }
}

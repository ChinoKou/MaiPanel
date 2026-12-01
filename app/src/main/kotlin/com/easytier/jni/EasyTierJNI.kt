package com.easytier.jni

/** EasyTier 原生配置服务事件回调。 */
public fun interface ConfigServerEventCallback {
    public fun onEvent(eventJson: String)
}

/** EasyTier 原生库 JNI 接口桥接。 */
public object EasyTierJNI {
    init {
        System.loadLibrary("easytier_android_jni")
    }

    @JvmStatic
    public external fun setTunFd(
        instanceName: String,
        fd: Int,
    ): Int

    @JvmStatic
    public external fun parseConfig(config: String): Int

    @JvmStatic
    public external fun runNetworkInstance(config: String): Int

    @JvmStatic
    public external fun startConfigServerClient(
        url: String,
        hostname: String?,
        machineId: String,
        secureMode: Boolean,
        callback: ConfigServerEventCallback?,
    ): Int

    @JvmStatic
    public external fun stopConfigServerClient(): Int

    @JvmStatic
    public external fun isConfigServerClientConnected(): Boolean

    @JvmStatic
    public external fun retainNetworkInstance(instanceNames: Array<String>?): Int

    @JvmStatic
    public external fun deleteNetworkInstance(instanceName: String): Int

    @JvmStatic
    public external fun collectNetworkInfos(maxLength: Int): String?

    @JvmStatic
    public external fun listInstances(maxLength: Int): String?

    @JvmStatic
    public external fun callJsonRpc(
        serviceName: String,
        methodName: String,
        domainName: String?,
        payloadJson: String,
    ): String?

    @JvmStatic
    public external fun getLastError(): String?
}

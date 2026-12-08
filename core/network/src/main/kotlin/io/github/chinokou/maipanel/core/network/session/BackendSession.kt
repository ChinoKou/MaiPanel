package io.github.chinokou.maipanel.core.network.session

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.RealtimeEndpoint
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryReportDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeClientTelemetryResponseDto
import io.github.chinokou.maipanel.core.contract.bridge.BridgeRuntimeProfileDto
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelHandle
import io.github.chinokou.maipanel.core.network.bridge.BridgeTunnelTelemetry
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.realtime.RealtimeTiming
import io.github.chinokou.maipanel.core.network.realtime.WsTokenSource
import io.github.chinokou.maipanel.core.network.stream.StreamReader
import io.github.chinokou.maipanel.core.network.transfer.TransferChannel
import kotlin.reflect.KClass

/** 运行期会话的标识；每次构建都不同（docs/ARCHITECTURE.md §6.1 第 4 条）。 */
@JvmInline
public value class SessionId(
    public val value: String,
)

/**
 * 一个实例的运行期会话（docs/ARCHITECTURE.md §6.1）。
 *
 * 会话持有一套 OkHttp 客户端与 Retrofit 实例。[api] 按接口类型返回 Retrofit 生成的实现，
 * [streams] 读取 NDJSON 流，[transfers] 执行上传与下载，[realtime] 给出实时通道。
 * 会话关闭后不得再调用任何成员；[close] 释放连接池与调度器。
 */
public interface BackendSession : AutoCloseable {
    /** 会话标识。 */
    public val id: SessionId

    /** 会话的端点。 */
    public val endpoint: ServerEndpoint

    /** NDJSON 流读取（docs/ARCHITECTURE.md §6.6 第 1 条）。 */
    public val streams: StreamReader

    /** 上传与下载通道（docs/ARCHITECTURE.md §6.6 第 2、3 条）。 */
    public val transfers: TransferChannel

    /**
     * 实时通道（docs/ARCHITECTURE.md §6.5）。
     *
     * 一个会话只有一条 WebSocket：首次调用创建通道，之后返回同一个通道，参数与首次不一致属于
     * 编程错误。通道的连接在第一个订阅或调用时建立，会话关闭时一并关闭。
     */
    public fun realtime(
        endpoint: RealtimeEndpoint,
        tokenSource: WsTokenSource,
        timing: RealtimeTiming = RealtimeTiming(),
    ): RealtimeChannel

    /**
     * 实时通道；握手 token 由会话经 `ws-token` 端点换取（docs/ARCHITECTURE.md §6.5 第 2 条）。
     *
     * 与带 [tokenSource] 的重载共用同一个通道；首次建立的参数必须一致。
     */
    public fun realtime(
        endpoint: RealtimeEndpoint,
        timing: RealtimeTiming = RealtimeTiming(),
    ): RealtimeChannel

    /** 取得 [service] 的 Retrofit 实现。 */
    public fun <T : Any> api(service: KClass<T>): T

    /**
     * 读取远程隧道桥网关下发的最新运行参数（`GET /_bridge/v1/profile`）。
     *
     * 直连会话返回 `null`；远程隧道桥会话返回网关当前节点列表与 EasyTier 传输 Flag。
     */
    public suspend fun fetchBridgeRuntimeProfile(): ApiResult<BridgeRuntimeProfileDto>? = null

    /**
     * 向宿主机远程隧道桥网关上报本机直连隧道遥测（`POST /_bridge/v1/telemetry`）。
     *
     * 直连会话返回 `null`；远程隧道桥会话经 ECDSA 验签上报后返回网关响应（含融合后的全网拓扑）。
     */
    public suspend fun reportBridgeTelemetry(report: BridgeClientTelemetryReportDto): ApiResult<BridgeClientTelemetryResponseDto>? = null

    /** 当前会话是否经由 EasyTier 远程隧道桥建立。 */
    public val isBridgeSession: Boolean
        get() = false

    /** 读取当前远程隧道桥的 EasyTier 实时遥测快照；直连会话返回 `null`。 */
    public fun readBridgeTunnelTelemetry(): BridgeTunnelTelemetry? = null

    /**
     * 剥离并移交当前会话持有的活跃 EasyTier 隧道句柄；仅用于登录完成重建会话时免重启隧道。
     *
     * 移交成功后当前会话关闭时不再终止该隧道实例；直连会话或未持有活跃句柄时返回 `null`。
     */
    public fun detachBridgeTunnelHandle(): BridgeTunnelHandle? = null

    /** 关闭会话：取消全部调用并释放连接池与调度器。 */
    override fun close()
}

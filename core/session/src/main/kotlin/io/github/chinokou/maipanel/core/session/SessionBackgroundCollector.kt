package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.data.panel.connection.BackendProfile
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.session.BackendSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * 面向实时采集器的统一前后台与后台订阅门控策略（docs/ARCHITECTURE.md §6.5）。
 *
 * 应用位于前台时默认保持跨页面持续接收；退入后台后仅当系统就绪、底层通道保活生效且
 * 对应模块的后台订阅开关处于开启状态时继续保持订阅。
 */
public interface RealtimeBackgroundPolicy {
    /** 当前应用是否处于前台。 */
    public val isForeground: StateFlow<Boolean>

    /** 系统后台就绪且通道保活前台服务当前正在生效。 */
    public val backgroundKeepAliveEffective: StateFlow<Boolean>

    /** 观察指定模块订阅标识在当前时刻是否应当维持活跃订阅。 */
    public fun observeSubscriptionActive(
        subscriptionId: String,
        defaultEnabled: Boolean = false,
    ): Flow<Boolean>
}

/**
 * 随已就绪实例会话运行的后台实时采集任务（docs/ARCHITECTURE.md §6.2、§6.5）。
 *
 * 各功能模块经 Hilt 多重绑定登记实现，由 [RealtimeCoordinator] 在会话进入 [SessionState.Ready]
 * 时启动并在离开该状态、切换实例或登出时取消。
 */
public interface SessionBackgroundCollector {
    /** 采集任务唯一标识，用于诊断日志。 */
    public val id: String

    /**
     * 在当前活动会话生命周期内运行采集任务。
     *
     * 调用将在会话离开 [SessionState.Ready] 或协调器关闭时取消。
     */
    public suspend fun run(
        profile: BackendProfile,
        session: BackendSession,
        channel: RealtimeChannel,
        backgroundPolicy: RealtimeBackgroundPolicy,
    )
}

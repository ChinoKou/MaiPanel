package io.github.chinokou.maipanel.core.session

import io.github.chinokou.maipanel.core.data.profile.BackendProfile
import io.github.chinokou.maipanel.core.network.realtime.RealtimeChannel
import io.github.chinokou.maipanel.core.network.session.BackendSession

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
    )
}

package io.github.chinokou.maipanel.core.testing

import io.github.chinokou.maipanel.core.common.platform.RealtimeAlert
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertChannel
import io.github.chinokou.maipanel.core.common.platform.RealtimeAlertNotifier
import java.util.concurrent.CopyOnWriteArrayList

/** 记录全部发出通知的 [RealtimeAlertNotifier] 测试替身（docs/ARCHITECTURE.md §13 第 2 条）。 */
public class RecordingRealtimeAlertNotifier : RealtimeAlertNotifier {
    private val mutableAlerts: CopyOnWriteArrayList<RealtimeAlert> = CopyOnWriteArrayList()

    /** 按时间顺序记录的已发送通知。 */
    public val alerts: List<RealtimeAlert>
        get() = mutableAlerts.toList()

    /** 记录调用 `clearChannel` 的渠道顺序。 */
    public val clearedChannels: CopyOnWriteArrayList<RealtimeAlertChannel> = CopyOnWriteArrayList()

    override fun notify(alert: RealtimeAlert) {
        mutableAlerts += alert
    }

    override fun clearChannel(channel: RealtimeAlertChannel) {
        clearedChannels += channel
    }
}

package io.github.chinokou.maipanel.core.ui.notifications

import androidx.annotation.StringRes
import io.github.chinokou.maipanel.core.common.icon.MaiIconRef
import io.github.chinokou.maipanel.core.common.platform.AlertImportance

/**
 * 实时提醒与系统通知渠道的元数据描述（docs/ARCHITECTURE.md §12）。
 *
 * 宿主按此集合创建 Android 系统 `NotificationChannel` 并在通知设置页渲染各渠道开关，
 * 避免核心或设置页对各个具体功能模块写死布尔字段。
 */
public data class NotificationChannelUiSpec(
    public val channelId: String,
    @param:StringRes public val titleRes: Int,
    @param:StringRes public val descriptionRes: Int,
    public val icon: MaiIconRef,
    public val importance: AlertImportance = AlertImportance.Default,
    public val defaultEnabled: Boolean = false,
    public val order: Int = 100,
    public val showInSettings: Boolean = true,
)

package io.github.chinokou.maipanel.feature.apps.memory.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.apps.panelApplication
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import io.github.chinokou.maipanel.feature.apps.memory.R
import io.github.chinokou.maipanel.feature.apps.memory.data.MemoryConstants
import io.github.chinokou.maipanel.feature.apps.memory.ui.MemoryRoute

/** 长期记忆应用模块的依赖注入与通知渠道声明（docs/ARCHITECTURE.md §7.2、§12）。 */
@Module
@InstallIn(SingletonComponent::class)
public object MemoryModule {
    /** 向应用注册表提供「长期记忆」应用。 */
    @Provides
    @IntoSet
    public fun memoryApplication(): PanelApplication = memoryPanelApplication

    /** 向通知系统登记长期记忆后台任务完成/失败提醒渠道。 */
    @Provides
    @IntoSet
    public fun memoryTaskNotificationChannel(): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = MemoryConstants.TASK_NOTIFICATION_CHANNEL_ID,
            titleRes = R.string.memory_notif_tasks_title,
            descriptionRes = R.string.memory_notif_tasks_desc,
            icon = MaiIcons.Domain.memory,
            importance = AlertImportance.Default,
            defaultEnabled = true,
            order = 50,
        )
}

private val memoryPanelApplication: PanelApplication =
    panelApplication(
        id = MemoryConstants.APP_ID,
        group = AreaGroup.Data,
        title = R.string.memory_area_title,
        shortTitle = R.string.memory_area_short_title,
        icon = MaiIcons.Domain.memory,
        keywords = R.array.memory_area_keywords,
        defaultOrder = 6,
        defaultHomeVisible = true,
        defaultNavPinned = false,
        storageDomainId = null,
    ) { onBack ->
        MemoryRoute(onBack = onBack)
    }

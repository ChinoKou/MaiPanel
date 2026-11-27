package io.github.chinokou.maipanel.feature.apps.logs.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.data.storage.StorageDomainHandler
import io.github.chinokou.maipanel.core.designsystem.icon.MaiIcons
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.apps.AreaGroup
import io.github.chinokou.maipanel.core.navigation.apps.PanelApplication
import io.github.chinokou.maipanel.core.navigation.apps.panelApplication
import io.github.chinokou.maipanel.core.session.SessionBackgroundCollector
import io.github.chinokou.maipanel.core.ui.notifications.NotificationChannelUiSpec
import io.github.chinokou.maipanel.core.ui.platform.BackgroundSubscriptionUiSpec
import io.github.chinokou.maipanel.core.ui.storage.StorageDomainUiSpec
import io.github.chinokou.maipanel.feature.apps.logs.R
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsConstants
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsStorageDomainHandler
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsAlertFormatter
import io.github.chinokou.maipanel.feature.apps.logs.domain.LogsCollector
import io.github.chinokou.maipanel.feature.apps.logs.ui.LogsRoute
import javax.inject.Singleton

/**
 * 实时日志模块的依赖注入与核心注册声明（docs/ARCHITECTURE.md §7.2、§8、§10.2、§12）。
 */
@Module
@InstallIn(SingletonComponent::class)
public abstract class LogsBindingsModule {
    @Binds
    @IntoSet
    internal abstract fun bindLogsStorageDomainHandler(impl: LogsStorageDomainHandler): StorageDomainHandler
}

@Module
@InstallIn(SingletonComponent::class)
public object LogsModule {
    /** 向模块注册表提供“实时日志”应用、统一应用入口与存储域绑定。 */
    @Provides
    @IntoSet
    public fun logsApplication(): PanelApplication = logsPanelApplication

    /** 向会话实时协调器登记 `logs` 域采集器。 */
    @Provides
    @IntoSet
    public fun logsBackgroundCollector(collector: LogsCollector): SessionBackgroundCollector = collector

    /** 向统一存储注册表登记 `app_logs` 存储域的可读名称与图标。 */
    @Provides
    @IntoSet
    public fun logsStorageUiSpec(): StorageDomainUiSpec =
        StorageDomainUiSpec(
            domainId = LogsConstants.STORAGE_DOMAIN_ID,
            titleRes = R.string.logs_storage_domain_title,
            summaryRes = R.string.logs_storage_domain_summary,
            icon = MaiIcons.Domain.logs,
            order = 30,
        )

    /** 向统一后台保活设置中心登记 `logs` 域的后台持续订阅开关。 */
    @Provides
    @IntoSet
    public fun logsBackgroundSubscriptionUiSpec(): BackgroundSubscriptionUiSpec =
        BackgroundSubscriptionUiSpec(
            subscriptionId = LogsConstants.BACKGROUND_SUBSCRIPTION_ID,
            titleRes = R.string.logs_bg_subscription_title,
            descriptionRes = R.string.logs_bg_subscription_desc,
            icon = MaiIcons.Domain.logs,
            defaultEnabled = false,
            order = 10,
        )

    /** 向统一通知系统与设置中心登记错误日志告警渠道。 */
    @Provides
    @IntoSet
    public fun logsNotificationChannelUiSpec(): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = LogsConstants.ALERT_CHANNEL_ID,
            titleRes = R.string.logs_channel_error_title,
            descriptionRes = R.string.logs_channel_error_desc,
            icon = MaiIcons.Domain.logs,
            importance = AlertImportance.High,
            defaultEnabled = false,
            order = 30,
        )

    /** 提供基于应用多语言资源的错误通知文案格式化器。 */
    @Provides
    @Singleton
    public fun logsAlertFormatter(
        @ApplicationContext context: Context,
    ): LogsAlertFormatter =
        object : LogsAlertFormatter {
            override fun formatTitle(instanceName: String): String = context.getString(R.string.logs_alert_error_title, instanceName)

            override fun formatSummary(
                level: String,
                moduleDisplayName: String,
                message: String,
                extraErrorCount: Int,
            ): String =
                if (extraErrorCount > 0) {
                    context.getString(
                        R.string.logs_alert_error_summary,
                        level,
                        moduleDisplayName,
                        message,
                        extraErrorCount,
                    )
                } else {
                    context.getString(
                        R.string.logs_alert_error_single,
                        level,
                        moduleDisplayName,
                        message,
                    )
                }
        }
}

private val logsPanelApplication: PanelApplication =
    panelApplication(
        id = LogsConstants.APP_ID,
        group = AreaGroup.Run,
        title = R.string.logs_title,
        shortTitle = R.string.logs_short_title,
        icon = MaiIcons.Domain.logs,
        keywords = R.array.logs_keywords,
        defaultOrder = 3,
        defaultHomeVisible = true,
        defaultNavPinned = true,
        storageDomainId = LogsConstants.STORAGE_DOMAIN_ID,
    ) { onBack ->
        val navigator = LocalMaiNavigator.current
        LogsRoute(onBack = onBack, onNavigate = navigator::navigate)
    }

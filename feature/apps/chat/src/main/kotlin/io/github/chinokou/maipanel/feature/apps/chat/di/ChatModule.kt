package io.github.chinokou.maipanel.feature.apps.chat.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.chinokou.maipanel.core.common.platform.AlertImportance
import io.github.chinokou.maipanel.core.data.apps.chat.ChatMediaEvictionListener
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
import io.github.chinokou.maipanel.feature.apps.chat.R
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatMediaCacheStore
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatObserveStorageDomainHandler
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatStorageDomainHandler
import io.github.chinokou.maipanel.feature.apps.chat.data.FileChatMediaCacheStore
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatAlertFormatter
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatCollector
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveAlertFormatter
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveCollector
import io.github.chinokou.maipanel.feature.apps.chat.ui.ChatRoute
import java.io.File
import javax.inject.Singleton

/** 麦麦聊天应用模块的依赖注入与核心注册声明（docs/ARCHITECTURE.md §7.2、§8、§10.2、§12）。 */
@Module
@InstallIn(SingletonComponent::class)
public abstract class ChatBindingsModule {
    @Binds
    @IntoSet
    internal abstract fun bindChatStorageDomainHandler(impl: ChatStorageDomainHandler): StorageDomainHandler

    @Binds
    @IntoSet
    internal abstract fun bindChatObserveStorageDomainHandler(impl: ChatObserveStorageDomainHandler): StorageDomainHandler
}

@Module
@InstallIn(SingletonComponent::class)
public object ChatModule {
    /** 向模块注册表提供“麦麦聊天”应用：默认固定在导航栏第 2 位（首页之后、实时日志之前）。 */
    @Provides
    @IntoSet
    public fun chatApplication(): PanelApplication = chatPanelApplication

    /** 向会话实时协调器登记 `chat` 域后台采集器。 */
    @Provides
    @IntoSet
    public fun chatBackgroundCollector(collector: ChatCollector): SessionBackgroundCollector = collector

    /** 向会话实时协调器登记 `maisaka_monitor` 聊天流实时观察后台采集器。 */
    @Provides
    @IntoSet
    public fun chatObserveBackgroundCollector(collector: ChatObserveCollector): SessionBackgroundCollector = collector

    /** 提供实例私有的大体积聊天内联媒体缓存目录。 */
    @Provides
    @Singleton
    public fun chatMediaCacheStore(
        @ApplicationContext context: Context,
    ): ChatMediaCacheStore = FileChatMediaCacheStore(File(context.filesDir, "app_media"))

    /** 向底层聊天存储注册实例清理时的媒体缓存回调。 */
    @Provides
    @IntoSet
    public fun chatMediaEvictionListener(store: ChatMediaCacheStore): ChatMediaEvictionListener =
        ChatMediaEvictionListener(store::clearProfile)

    /** 向统一存储注册表登记 `app_chat` 存储域的可读名称与图标。 */
    @Provides
    @IntoSet
    public fun chatStorageUiSpec(): StorageDomainUiSpec =
        StorageDomainUiSpec(
            domainId = ChatConstants.STORAGE_DOMAIN_ID,
            titleRes = R.string.chat_storage_domain_title,
            summaryRes = R.string.chat_storage_domain_summary,
            icon = MaiIcons.Domain.chat,
            order = 40,
        )

    /** 向统一存储注册表登记 `app_chat_observe` 实时观察事件存储域。 */
    @Provides
    @IntoSet
    public fun chatObserveStorageUiSpec(): StorageDomainUiSpec =
        StorageDomainUiSpec(
            domainId = ChatConstants.OBSERVE_STORAGE_DOMAIN_ID,
            titleRes = R.string.chat_observe_storage_domain_title,
            summaryRes = R.string.chat_observe_storage_domain_summary,
            icon = MaiIcons.Domain.monitor,
            order = 45,
        )

    /** 向统一后台保活设置中心登记 `app_chat` 域的后台持续订阅开关。 */
    @Provides
    @IntoSet
    public fun chatBackgroundSubscriptionUiSpec(): BackgroundSubscriptionUiSpec =
        BackgroundSubscriptionUiSpec(
            subscriptionId = ChatConstants.BACKGROUND_SUBSCRIPTION_ID,
            titleRes = R.string.chat_bg_subscription_title,
            descriptionRes = R.string.chat_bg_subscription_desc,
            icon = MaiIcons.Domain.chat,
            defaultEnabled = false,
            order = 20,
        )

    /** 向统一后台保活设置中心登记 `app_chat_observe` 域的独立后台持续订阅开关。 */
    @Provides
    @IntoSet
    public fun chatObserveBackgroundSubscriptionUiSpec(): BackgroundSubscriptionUiSpec =
        BackgroundSubscriptionUiSpec(
            subscriptionId = ChatConstants.OBSERVE_BACKGROUND_SUBSCRIPTION_ID,
            titleRes = R.string.chat_observe_bg_subscription_title,
            descriptionRes = R.string.chat_observe_bg_subscription_desc,
            icon = MaiIcons.Domain.monitor,
            defaultEnabled = false,
            order = 25,
        )

    /** 通知渠道 1：麦麦聊天新消息提醒。 */
    @Provides
    @IntoSet
    public fun chatNotificationChannelUiSpec(): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = ChatConstants.ALERT_CHANNEL_ID,
            titleRes = R.string.chat_channel_message_title,
            descriptionRes = R.string.chat_channel_message_desc,
            icon = MaiIcons.Domain.chat,
            importance = AlertImportance.High,
            defaultEnabled = true,
            order = 20,
        )

    /** 通知渠道 2：聊天流推理模型调用异常。 */
    @Provides
    @IntoSet
    public fun chatObserveLlmErrorChannelUiSpec(): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = ChatConstants.ALERT_CHANNEL_LLM_ERROR,
            titleRes = R.string.chat_observe_channel_llm_error_title,
            descriptionRes = R.string.chat_observe_channel_llm_error_desc,
            icon = MaiIcons.Domain.brain,
            importance = AlertImportance.High,
            defaultEnabled = false,
            order = 40,
        )

    /** 通知渠道 3：聊天流子代理任务完成提醒。 */
    @Provides
    @IntoSet
    public fun chatObserveSubagentChannelUiSpec(): NotificationChannelUiSpec =
        NotificationChannelUiSpec(
            channelId = ChatConstants.ALERT_CHANNEL_SUBAGENT,
            titleRes = R.string.chat_observe_channel_subagent_title,
            descriptionRes = R.string.chat_observe_channel_subagent_desc,
            icon = MaiIcons.Domain.tools,
            importance = AlertImportance.Default,
            defaultEnabled = false,
            order = 45,
        )

    /** 提供基于多语言资源的新消息系统通知文案格式化器。 */
    @Provides
    @Singleton
    public fun chatAlertFormatter(
        @ApplicationContext context: Context,
    ): ChatAlertFormatter =
        object : ChatAlertFormatter {
            override fun formatTitle(
                senderName: String,
                instanceName: String,
            ): String = context.getString(R.string.chat_alert_message_title, senderName, instanceName)

            override fun formatBody(
                preview: String,
                hiddenPreview: Boolean,
                extraCount: Int,
            ): String =
                if (hiddenPreview) {
                    if (extraCount > 0) {
                        context.getString(R.string.chat_alert_hidden_multi, extraCount + 1)
                    } else {
                        context.getString(R.string.chat_alert_hidden_single)
                    }
                } else if (extraCount > 0) {
                    context.getString(R.string.chat_alert_preview_multi, preview, extraCount)
                } else {
                    preview
                }
        }

    /** 提供基于多语言资源的聊天流实时观察告警文案格式化器。 */
    @Provides
    @Singleton
    public fun chatObserveAlertFormatter(
        @ApplicationContext context: Context,
    ): ChatObserveAlertFormatter =
        object : ChatObserveAlertFormatter {
            override fun formatLlmErrorTitle(instanceName: String): String =
                context.getString(R.string.chat_observe_alert_llm_error_title, instanceName)

            override fun formatLlmErrorBody(
                sessionName: String,
                modelName: String,
                message: String,
            ): String = context.getString(R.string.chat_observe_alert_llm_error_body, sessionName, modelName, message)

            override fun formatSubagentTitle(instanceName: String): String =
                context.getString(R.string.chat_observe_alert_subagent_title, instanceName)

            override fun formatSubagentBody(
                description: String,
                status: String,
                summary: String,
            ): String = context.getString(R.string.chat_observe_alert_subagent_body, description, status, summary)
        }
}

private val chatPanelApplication: PanelApplication =
    panelApplication(
        id = ChatConstants.APP_ID,
        group = AreaGroup.Interact,
        title = R.string.chat_title,
        shortTitle = R.string.chat_short_title,
        icon = MaiIcons.Domain.chat,
        keywords = R.array.chat_keywords,
        defaultOrder = 2,
        defaultHomeVisible = true,
        defaultNavPinned = true,
        storageDomainId = ChatConstants.STORAGE_DOMAIN_ID,
    ) { onBack ->
        val navigator = LocalMaiNavigator.current
        ChatRoute(onBack = onBack, onNavigate = navigator::navigate)
    }

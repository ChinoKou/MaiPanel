package io.github.chinokou.maipanel.feature.apps.chat.data

import io.github.chinokou.maipanel.core.common.platform.CoreAlertChannels
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatPreferenceDefaults
import io.github.chinokou.maipanel.core.data.database.StorageDomainIds
import io.github.chinokou.maipanel.core.data.storage.DomainStoragePolicy

/** 麦麦聊天应用模块稳定标识、默认策略与限制常量（含互动聊天室与聊天流实时观察）。 */
public object ChatConstants {
    public const val APP_ID: String = "chat"
    public const val REASONING_APP_ID: String = "reasoning"

    public const val STORAGE_DOMAIN_ID: String = StorageDomainIds.APP_CHAT
    public const val OBSERVE_STORAGE_DOMAIN_ID: String = StorageDomainIds.APP_CHAT_OBSERVE

    public const val BACKGROUND_SUBSCRIPTION_ID: String = "app_chat"
    public const val OBSERVE_BACKGROUND_SUBSCRIPTION_ID: String = "app_chat_observe"

    public const val ALERT_CHANNEL_ID: String = CoreAlertChannels.CHAT_MESSAGE
    public const val ALERT_CHANNEL_LLM_ERROR: String = "chat_observe_llm_error"
    public const val ALERT_CHANNEL_SUBAGENT: String = "chat_observe_subagent"

    public const val DEFAULT_TAB_ID: String = AppChatPreferenceDefaults.DEFAULT_TAB_ID

    /** 单条内联媒体超过此字节数时分离写入实例私有目录，避免写入 SQLite 触发行大小上限。 */
    public const val INLINE_MEDIA_OFFLOAD_THRESHOLD_BYTES: Int = 32 * 1024

    public const val MAX_IMAGES_PER_MESSAGE: Int = 8
    public const val MAX_FILES_PER_MESSAGE: Int = 6
    public const val MAX_IMAGE_BYTES: Long = 10L * 1024L * 1024L
    public const val MAX_AVATAR_BYTES: Long = 5L * 1024L * 1024L
    public const val MAX_USER_EMOJI_BYTES: Long = 2L * 1024L * 1024L
    public const val MAX_TRANSIENT_MESSAGES: Int = 500
    public const val NOTIFICATION_AGGREGATION_WINDOW_MILLIS: Long = 3_000L

    public const val MAX_OBSERVE_TIMELINE_ENTRIES: Int = 3_000
    public const val MAX_ORPHAN_MESSAGE_UPDATES: Int = 500
    public const val MAX_SUBAGENT_LOG_EVENTS: Int = 2_000
    public const val MAX_SUBAGENT_TASKS_PER_SESSION: Int = 50
    public const val LLM_ERROR_ALERT_COOLDOWN_MILLIS: Long = 10_000L
    public const val ACTIVE_CONTEXT_POLL_MILLIS: Long = 10_000L

    public val defaultStoragePolicy: DomainStoragePolicy =
        DomainStoragePolicy(
            enabled = true,
            retentionDays = 30,
            maxCount = 5_000,
        )

    public val defaultObserveStoragePolicy: DomainStoragePolicy =
        DomainStoragePolicy(
            enabled = true,
            retentionDays = 7,
            maxCount = 5_000,
        )

    public val allowedRetentionDays: List<Int> = listOf(7, 14, 30, 90)
    public val allowedRetentionMaxCounts: List<Int> = listOf(1_000, 2_000, 5_000, 10_000)

    public val allowedObserveRetentionDays: List<Int> = listOf(1, 3, 7, 14, 30)
    public val allowedObserveRetentionMaxCounts: List<Int> = listOf(1_000, 2_000, 5_000, 10_000)
}

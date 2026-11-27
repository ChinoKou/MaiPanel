package io.github.chinokou.maipanel.core.data.apps.chat

/** 麦麦聊天消息角色常量（也是存储域 `app_chat` 的筛选徽章值）。 */
public object AppChatMessageRoles {
    public const val USER: String = "USER"
    public const val BOT: String = "BOT"
    public const val SYSTEM: String = "SYSTEM"
    public const val ERROR: String = "ERROR"

    public val all: List<String> = listOf(USER, BOT, SYSTEM, ERROR)
}

/** 麦麦聊天配置默认值与边界常量。 */
public object AppChatPreferenceDefaults {
    public const val DEFAULT_TAB_ID: String = "webui-default"
    public const val DEFAULT_AUTO_LOAD_HISTORY_LIMIT: Int = 50
    public const val MIN_HISTORY_LIMIT: Int = 10
    public const val MAX_HISTORY_LIMIT: Int = 200
    public const val DEFAULT_OBSERVE_HISTORY_PAGE_SIZE: Int = 100
    public const val MIN_OBSERVE_HISTORY_PAGE_SIZE: Int = 20
    public const val MAX_OBSERVE_HISTORY_PAGE_SIZE: Int = 200
}

/** 一条持久化在 `app_chat_messages` 中的聊天记录。 */
public data class AppChatMessageEntry(
    public val tabId: String = AppChatPreferenceDefaults.DEFAULT_TAB_ID,
    public val serverMessageId: String = "",
    public val role: String,
    public val senderName: String = "",
    public val senderId: String = "",
    public val content: String = "",
    public val messageType: String = "text",
    public val segmentsJson: String? = null,
    public val eventTimeEpochMillis: Long,
    public val recordedAtEpochMillis: Long = eventTimeEpochMillis,
    public val fromHistory: Boolean = false,
    public val dedupKey: String = "",
) {
    /** 构造去重身份键：优先使用服务端消息 ID，缺省时按会话、角色、发送者与内容构造稳定键。 */
    public fun effectiveDedupKey(): String {
        if (dedupKey.isNotBlank()) return dedupKey
        if (serverMessageId.isNotBlank()) return "id:$serverMessageId"
        val normalizedRole: String = role.trim().uppercase()
        val timeBucketSec: Long = eventTimeEpochMillis / 1000L
        return "sig:$tabId|$normalizedRole|$senderId|$senderName|$timeBucketSec|${content.hashCode()}|${segmentsJson.orEmpty().hashCode()}"
    }
}

/** 带数据库自增序号的聊天消息记录，供存储空间分页、选择删除与导出使用。 */
public data class StoredAppChatMessage(
    public val seq: Long,
    public val entry: AppChatMessageEntry,
)

/** 持久化在 `app_chat_virtual_tabs` 中的虚拟身份模拟群聊标签页。 */
public data class AppChatVirtualTab(
    public val id: String,
    public val label: String,
    public val platform: String,
    public val personId: String,
    public val userId: String,
    public val userName: String,
    public val groupId: String? = null,
    public val groupName: String = "",
    public val createdAtEpochMillis: Long = 0L,
    public val sortOrder: Int = 0,
)

/** 麦麦聊天应用设备全局配置（`app_chat_config`，同时包含聊天室与实时观察偏好）。 */
public data class AppChatConfig(
    public val userName: String = "",
    public val userAvatarVersion: Long = 0L,
    public val autoLoadHistoryLimit: Int = AppChatPreferenceDefaults.DEFAULT_AUTO_LOAD_HISTORY_LIMIT,
    public val avatarFetchEnabled: Boolean = true,
    public val hideNotificationPreview: Boolean = false,
    public val backgroundGapHintDismissed: Boolean = false,
    public val autoExpandPlanner: Boolean = false,
    public val observeHistoryPageSize: Int = AppChatPreferenceDefaults.DEFAULT_OBSERVE_HISTORY_PAGE_SIZE,
    public val hiddenObserveBadges: Set<String> = emptySet(),
    public val observeBackgroundGapHintDismissed: Boolean = false,
) {
    public fun normalized(): AppChatConfig =
        copy(
            userName = userName.trim(),
            userAvatarVersion = userAvatarVersion.coerceAtLeast(0L),
            autoLoadHistoryLimit =
                autoLoadHistoryLimit.coerceIn(
                    AppChatPreferenceDefaults.MIN_HISTORY_LIMIT,
                    AppChatPreferenceDefaults.MAX_HISTORY_LIMIT,
                ),
            observeHistoryPageSize =
                observeHistoryPageSize.coerceIn(
                    AppChatPreferenceDefaults.MIN_OBSERVE_HISTORY_PAGE_SIZE,
                    AppChatPreferenceDefaults.MAX_OBSERVE_HISTORY_PAGE_SIZE,
                ),
            hiddenObserveBadges =
                hiddenObserveBadges
                    .map { badge -> badge.trim().uppercase() }
                    .filter { badge -> badge in AppChatObserveEventBadges.all }
                    .toSet(),
        )
}

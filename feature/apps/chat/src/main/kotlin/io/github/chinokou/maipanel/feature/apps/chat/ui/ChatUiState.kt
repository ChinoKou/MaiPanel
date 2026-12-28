package io.github.chinokou.maipanel.feature.apps.chat.ui

import androidx.compose.runtime.Immutable
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatConfig
import io.github.chinokou.maipanel.core.data.apps.chat.AppChatVirtualTab
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.chat.data.ChatConstants
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatActiveContextSnapshot
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveSessionInfo
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveSessionStats
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveStageStatus
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatObserveTimelineItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatRichSegment
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatStreamDeleteSummary
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatStreamDetail
import io.github.chinokou.maipanel.feature.apps.chat.domain.ChatSubagentTaskInfo
import io.github.chinokou.maipanel.feature.apps.chat.domain.ObservedChatStream
import io.github.chinokou.maipanel.feature.apps.chat.domain.PendingChatFile
import io.github.chinokou.maipanel.feature.apps.chat.domain.PendingChatImage
import io.github.chinokou.maipanel.feature.apps.chat.domain.UserEmojiItem
import io.github.chinokou.maipanel.feature.apps.chat.domain.VirtualPersonCandidate
import io.github.chinokou.maipanel.feature.apps.chat.domain.VirtualPlatformOption

/** 麦麦聊天在 Compact 宽度下的三级页内视图。 */
public enum class ChatSubPage {
    SessionList,
    Conversation,
    StreamSettings,
}

/** 聊天连接指示状态。 */
public enum class ChatConnectionUiStatus {
    Connected,
    Connecting,
    Reconnecting,
    Suspended,
    Disconnected,
}

/** 实时观察与互动聊天室共享的辅助详情面板类型。 */
public enum class ChatObserveAuxPanel {
    None,
    Stats,
    ActiveContext,
    Subagents,
}

/** 当前在右侧对话区或全屏对话页打开的对象。 */
public sealed interface ChatActiveSelection {
    /** 内置「与麦麦对话」或本地创建的虚拟身份模拟群聊。 */
    public data class InteractiveTab(
        public val tabId: String,
    ) : ChatActiveSelection

    /** 外部真实平台的实时观察聊天流。 */
    public data class ObservedStream(
        public val sessionId: String,
    ) : ChatActiveSelection
}

/** 会话列表中的可互动标签项。 */
@Immutable
public data class ChatTabSummaryUi(
    public val tabId: String,
    public val title: String,
    public val subtitle: String,
    public val isVirtual: Boolean,
    public val platform: String,
    public val serverSessionId: String,
    public val matchedObserveSessionId: String?,
    public val avatarSource: MediaSource?,
    public val lastMessagePreview: String,
    public val lastTimeLabel: String,
    public val liveStageLabel: String?,
    public val isTyping: Boolean,
    public val virtualTab: AppChatVirtualTab? = null,
)

/** 外部聊天流运行时阶段徽标配色语义（与上游 WebUI 四态指示一致，补充未运行灰态）。 */
public enum class ObservedStageBadgeTone {
    Inactive,
    Idle,
    Active,
    Warning,
    Error,
}

/** 外部真实聊天流摘要项（融合了实时观察阶段与最新消息预览）。 */
@Immutable
public data class ObservedStreamSummaryUi(
    public val stream: ObservedChatStream,
    public val avatarSource: MediaSource?,
    public val lastTimeLabel: String,
    public val liveStageLabel: String?,
    public val liveStageActive: Boolean,
    public val livePreview: String?,
    public val runtimeStageLabel: String? = null,
    public val runtimeStageTone: ObservedStageBadgeTone = ObservedStageBadgeTone.Idle,
)

/** 单条消息气泡的不可变渲染模型。 */
@Immutable
public data class ChatMessageItemUi(
    public val stableKey: String,
    public val serverMessageId: String,
    public val role: String,
    public val isOutgoing: Boolean,
    public val isSystem: Boolean,
    public val isError: Boolean,
    public val senderName: String,
    public val content: String,
    public val segments: List<ChatRichSegment>,
    public val timeLabel: String,
    public val timestampMillis: Long = 0L,
    public val avatarSource: MediaSource?,
)

/** 互动聊天室内消息与 Agent 风格实时反应轨迹交错合并后的统一时间线条目。 */
@Immutable
public sealed interface ChatRoomTimelineEntry {
    public val stableKey: String

    @Immutable
    public data class Message(
        public val item: ChatMessageItemUi,
    ) : ChatRoomTimelineEntry {
        override val stableKey: String get() = "msg:${item.stableKey}"
    }

    @Immutable
    public data class Reaction(
        public val item: ChatObserveTimelineItem,
    ) : ChatRoomTimelineEntry {
        override val stableKey: String get() = "react:${item.stableId}"
    }
}

/** 当前选中聊天流（或互动聊天室匹配的观察会话）的实时观察面板状态。 */
@Immutable
public data class ChatObservePanelState(
    public val observeSessionId: String? = null,
    public val sessionInfo: ChatObserveSessionInfo? = null,
    public val activeStage: ChatObserveStageStatus? = null,
    public val timeline: List<ChatObserveTimelineItem> = emptyList(),
    public val stats: ChatObserveSessionStats = ChatObserveSessionStats(),
    public val subagents: List<ChatSubagentTaskInfo> = emptyList(),
    public val runningSubagentCount: Int = 0,
    public val selectedSubagentKey: String? = null,
    public val activeAuxPanel: ChatObserveAuxPanel = ChatObserveAuxPanel.None,
    public val activeContext: ChatActiveContextSnapshot? = null,
    public val activeContextLoading: Boolean = false,
    public val activeContextError: String? = null,
    public val highlightedObserveMessageId: String? = null,
    public val showObserveGapBanner: Boolean = false,
    public val observeReceivingActive: Boolean = false,
)

/** 页面顶部轻量反馈消息。 */
@Immutable
public data class ChatFeedbackUi(
    public val message: String,
    public val isError: Boolean = false,
)

/** 文本附件预览对话框状态。 */
@Immutable
public data class ChatFilePreviewDialogUi(
    public val fileName: String,
    public val fileRef: String,
    public val loading: Boolean = false,
    public val text: String? = null,
    public val errorMessage: String? = null,
)

/** 全屏灯箱打开的图片对象。 */
@Immutable
public data class ChatLightboxTargetUi(
    public val source: MediaSource,
    public val title: String,
    public val rawBytes: ByteArray? = null,
    public val mimeType: String = "image/png",
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChatLightboxTargetUi) return false
        return source == other.source && title == other.title && mimeType == other.mimeType &&
            (rawBytes === other.rawBytes || (rawBytes != null && other.rawBytes != null && rawBytes.contentEquals(other.rawBytes)))
    }

    override fun hashCode(): Int = source.hashCode() * 31 + title.hashCode()
}

/** 用户表情管理面板状态。 */
@Immutable
public data class UserEmojiSheetUi(
    public val visible: Boolean = false,
    public val loading: Boolean = false,
    public val uploading: Boolean = false,
    public val items: List<UserEmojiItem> = emptyList(),
    public val errorMessage: String? = null,
)

/** 新建虚拟身份模拟群聊面板状态。 */
@Immutable
public data class VirtualTabCreatorUi(
    public val visible: Boolean = false,
    public val loadingPlatforms: Boolean = false,
    public val loadingPersons: Boolean = false,
    public val creating: Boolean = false,
    public val platforms: List<VirtualPlatformOption> = emptyList(),
    public val selectedPlatform: String = "",
    public val searchQuery: String = "",
    public val persons: List<VirtualPersonCandidate> = emptyList(),
    public val selectedPersonId: String = "",
    public val customGroupName: String = "",
    public val errorMessage: String? = null,
)

/** 主人身份与头像面板状态。 */
@Immutable
public data class OwnerIdentitySheetUi(
    public val visible: Boolean = false,
    public val nicknameDraft: String = "",
    public val savingNickname: Boolean = false,
    public val uploadingAvatar: Boolean = false,
)

/** 聊天流设置页状态。 */
@Immutable
public data class ChatStreamSettingsUi(
    public val sessionId: String = "",
    public val loading: Boolean = false,
    public val mutating: Boolean = false,
    public val detail: ChatStreamDetail? = null,
    public val defaultGroupAction: String = "allow",
    public val defaultPrivateAction: String = "allow",
    public val errorMessage: String? = null,
    public val deleteSummary: ChatStreamDeleteSummary? = null,
)

/** 麦麦聊天页面的顶层不可变界面状态（不含契约、网络或密钥类型）。 */
@Immutable
public data class ChatUiState(
    public val hasActiveProfile: Boolean = false,
    public val profileId: ProfileId? = null,
    public val profileDisplayName: String = "",
    public val botName: String = "麦麦",
    public val ownerUserId: String = "owner",
    public val ownerUserName: String = "",
    public val ownerAvatarSource: MediaSource? = null,
    public val botAvatarSource: MediaSource? = null,
    public val config: AppChatConfig = AppChatConfig(),
    public val connectionStatus: ChatConnectionUiStatus = ChatConnectionUiStatus.Disconnected,
    public val receivingActive: Boolean = false,
    public val showBackgroundGapBanner: Boolean = false,
    public val filesFeatureEnabled: Boolean = false,
    public val subPage: ChatSubPage = ChatSubPage.SessionList,
    public val activeSelection: ChatActiveSelection = ChatActiveSelection.InteractiveTab(ChatConstants.DEFAULT_TAB_ID),
    public val sidebarSearchQuery: String = "",
    public val interactiveTabs: List<ChatTabSummaryUi> = emptyList(),
    public val observedStreams: List<ObservedStreamSummaryUi> = emptyList(),
    public val loadingObservedStreams: Boolean = false,
    public val activeMessages: List<ChatMessageItemUi> = emptyList(),
    public val activeRoomEntries: List<ChatRoomTimelineEntry> = emptyList(),
    public val activeTabTitle: String = "麦麦",
    public val activeTabSubtitle: String = "",
    public val activeTabServerSessionId: String = "",
    public val activeTabIsTyping: Boolean = false,
    public val highlightedMessageId: String? = null,
    public val composerText: String = "",
    public val pendingImages: List<PendingChatImage> = emptyList(),
    public val pendingFiles: List<PendingChatFile> = emptyList(),
    public val sending: Boolean = false,
    public val pullingHistory: Boolean = false,
    public val observe: ChatObservePanelState = ChatObservePanelState(),
    public val feedback: ChatFeedbackUi? = null,
    public val filePreviewDialog: ChatFilePreviewDialogUi? = null,
    public val lightboxTarget: ChatLightboxTargetUi? = null,
    public val userEmojiSheet: UserEmojiSheetUi = UserEmojiSheetUi(),
    public val virtualCreator: VirtualTabCreatorUi = VirtualTabCreatorUi(),
    public val ownerIdentitySheet: OwnerIdentitySheetUi = OwnerIdentitySheetUi(),
    public val streamSettings: ChatStreamSettingsUi = ChatStreamSettingsUi(),
)

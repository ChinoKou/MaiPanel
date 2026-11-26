package io.github.chinokou.maipanel.feature.apps.logs.ui

import io.github.chinokou.maipanel.core.common.time.TimeRangeFilter
import io.github.chinokou.maipanel.core.ui.log.LogLevelDisplay
import io.github.chinokou.maipanel.core.ui.log.LogRenderItem
import io.github.chinokou.maipanel.core.ui.log.LogViewerTypographyConfig
import io.github.chinokou.maipanel.feature.apps.logs.data.LogsPreferenceDefaults

/** 界面展示用的实时通道连接状态。 */
internal enum class LogsConnectionUiStatus {
    Idle,
    Connecting,
    Connected,
    Reconnecting,
    Paused,
    Unauthorized,
}

/** 模块筛选卡片内的单个模块条目（[visible] 为 true 表示勾选展示）。 */
internal data class LogsModuleUiOption(
    val rawId: String,
    val displayName: String,
    val entryCount: Int,
    val visible: Boolean,
)

/** 日志详情抽屉或双栏检视器中的数据。 */
internal data class LogsDetailUiModel(
    val key: String,
    val fullTimestamp: String,
    val level: LogLevelDisplay,
    val moduleRaw: String,
    val moduleLabel: String,
    val message: String,
)

/** 页面一次性操作结果提示。 */
internal sealed interface LogsFeedbackUi {
    data class PullSucceeded(
        val addedCount: Int,
    ) : LogsFeedbackUi

    data object PullFailed : LogsFeedbackUi
}

/** 麦麦日志在后台持续接收的当前生效状态（只读展示，配置收口在面板设置）。 */
internal enum class LogsBackgroundReceptionStatus {
    /** 系统权限未就绪，后台接收尚未解锁。 */
    PermissionsNeeded,

    /** 系统已就绪，但底层 WebSocket 后台保持未开启。 */
    ChannelDisabled,

    /** 底层保活已开启，但未勾选麦麦日志后台订阅。 */
    SubscriptionDisabled,

    /** 系统就绪、底层保活与麦麦日志后台订阅全部启用。 */
    Active,
}

/**
 * 实时日志页面的不可变界面状态（docs/ARCHITECTURE.md §11.1）。
 */
internal data class LogsUiState(
    val profileId: String? = null,
    val replayCount: Int = LogsPreferenceDefaults.DEFAULT_REPLAY_COUNT,
    val hasActiveProfile: Boolean = false,
    val instanceName: String? = null,
    val connectionStatus: LogsConnectionUiStatus = LogsConnectionUiStatus.Idle,
    val reconnectAttempt: Int = 0,
    val receivingActive: Boolean = false,
    val latestArrivalToken: Long = 0L,
    val totalStoredCount: Int = 0,
    val visibleScreenCount: Int = 0,
    val hiddenScreenCount: Int = 0,
    val renderItems: List<LogRenderItem> = emptyList(),
    val searchQuery: String = "",
    val minLevel: String = LogsPreferenceDefaults.DEFAULT_MIN_LEVEL,
    val hiddenModules: Set<String> = emptySet(),
    val timeRange: TimeRangeFilter = TimeRangeFilter.All,
    val moduleOptions: List<LogsModuleUiOption> = emptyList(),
    val typography: LogViewerTypographyConfig = LogViewerTypographyConfig(),
    val autoScroll: Boolean = true,
    val pendingNewCount: Int = 0,
    val scrollToBottomSignal: Long = 0L,
    val showBackgroundGapBanner: Boolean = false,
    val backgroundReceptionStatus: LogsBackgroundReceptionStatus = LogsBackgroundReceptionStatus.ChannelDisabled,
    val pullingReplay: Boolean = false,
    val selectedDetail: LogsDetailUiModel? = null,
    val feedback: LogsFeedbackUi? = null,
)

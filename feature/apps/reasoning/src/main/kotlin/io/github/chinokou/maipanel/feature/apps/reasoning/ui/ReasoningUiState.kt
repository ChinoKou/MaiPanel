package io.github.chinokou.maipanel.feature.apps.reasoning.ui

import androidx.compose.runtime.Immutable
import io.github.chinokou.maipanel.core.data.apps.reasoning.AppReasoningConfig
import io.github.chinokou.maipanel.core.data.panel.connection.ProfileId
import io.github.chinokou.maipanel.core.ui.media.MediaSource
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayItem
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.EditableReplayToolDef
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ParsedStructuredPrompt
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.PromptRecordTarget
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningAvatarInfo
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningRecordSummary
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningSessionOption
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReasoningStageGroup
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayRunOutcome
import io.github.chinokou.maipanel.feature.apps.reasoning.domain.ReplayToolMode

/** 推理过程页内三级视图与重放工作台。 */
public enum class ReasoningSubPage {
    StageCatalog,
    FileBrowser,
    FileDetail,
    ReplayWorkbench,
}

/** 单条推理记录检查器的移动端顶部页签。 */
public enum class ReasoningDetailTab {
    Overview,
    Context,
    Tools,
    PlainText,
    HtmlSnapshot,
}

/** 重放工作台一级概览页与编排、工具二级页。 */
public enum class ReplayWorkbenchTab {
    Overview,
    Compose,
    Tools,
}

/** 从其他应用（如麦麦聊天）直达某条推理记录时记录的一键返回目标。 */
@Immutable
public data class ReasoningReturnTarget(
    public val appId: String,
    public val sessionId: String? = null,
    public val tabId: String? = null,
)

@Immutable
public data class ReasoningFeedbackUi(
    public val message: String,
    public val isError: Boolean = false,
)

@Immutable
public data class ReasoningLightboxUi(
    public val source: MediaSource,
    public val title: String,
)

/** 推理记录浏览与检查界面状态。 */
@Immutable
public data class ReasoningRecordsUiState(
    public val subPage: ReasoningSubPage = ReasoningSubPage.StageCatalog,
    public val returnTarget: ReasoningReturnTarget? = null,
    public val loadingStages: Boolean = false,
    public val stageGroups: List<ReasoningStageGroup> = emptyList(),
    public val selectedStage: String = "",
    public val selectedStageLabel: String = "",
    public val sessions: List<ReasoningSessionOption> = emptyList(),
    public val selectedSession: String = "auto",
    public val resolvedSession: String = "",
    public val actionFilter: String = "",
    public val searchQuery: String = "",
    public val page: Int = 1,
    public val pageSize: Int = 50,
    public val total: Int = 0,
    public val loadingFiles: Boolean = false,
    public val records: List<ReasoningRecordSummary> = emptyList(),
    public val selectedRecord: ReasoningRecordSummary? = null,
    public val detailTab: ReasoningDetailTab = ReasoningDetailTab.Overview,
    public val loadingDetail: Boolean = false,
    public val parsedPrompt: ParsedStructuredPrompt? = null,
    public val detailPromptTokens: Int? = null,
    public val detailCompletionTokens: Int? = null,
    public val detailTotalTokens: Int? = null,
    public val detailCacheHitTokens: Int? = null,
    public val detailCacheMissTokens: Int? = null,
    public val messageAvatars: Map<String, ReasoningAvatarInfo> = emptyMap(),
    public val plainTextContent: String? = null,
    public val htmlSnapshotContent: String? = null,
    public val loadingHtml: Boolean = false,
    public val toolCallTargets: Map<String, PromptRecordTarget> = emptyMap(),
    public val sourceRecordTarget: PromptRecordTarget? = null,
    public val detailError: String? = null,
)

/** 根据当前记录实际持有的数据块动态计算顶部页签。 */
public fun availableReasoningDetailTabs(state: ReasoningRecordsUiState): List<ReasoningDetailTab> =
    buildList {
        val prompt: ParsedStructuredPrompt? = state.parsedPrompt
        if (prompt != null) {
            add(ReasoningDetailTab.Overview)
            if (prompt.requestItems.isNotEmpty() || prompt.outputItems.isNotEmpty()) {
                add(ReasoningDetailTab.Context)
            }
            if (prompt.toolDefinitions.isNotEmpty()) {
                add(ReasoningDetailTab.Tools)
            }
        }
        if (!state.selectedRecord?.textPath.isNullOrBlank()) {
            add(ReasoningDetailTab.PlainText)
        }
        if (!state.selectedRecord?.htmlPath.isNullOrBlank()) {
            add(ReasoningDetailTab.HtmlSnapshot)
        }
    }

/** 重放工作台状态。 */
@Immutable
public data class ReasoningReplayUiState(
    public val sourcePath: String? = null,
    public val stage: String = "",
    public val availableModels: List<String> = emptyList(),
    public val selectedModel: String = "",
    public val initialModel: String = "",
    public val temperatureText: String = "",
    public val maxTokensText: String = "",
    public val repeatCount: Int = 1,
    public val activeTab: ReplayWorkbenchTab = ReplayWorkbenchTab.Overview,
    public val items: List<EditableReplayItem> = emptyList(),
    public val initialItems: List<EditableReplayItem> = emptyList(),
    public val toolMode: ReplayToolMode = ReplayToolMode.InheritSource,
    public val tools: List<EditableReplayToolDef> = emptyList(),
    public val initialTools: List<EditableReplayToolDef> = emptyList(),
    public val dirty: Boolean = false,
    public val running: Boolean = false,
    public val currentRunIndex: Int = 0,
    public val outcomes: List<ReplayRunOutcome> = emptyList(),
    public val errorMessage: String? = null,
)

/** 推理过程应用顶层不可变界面状态（不含契约、网络或密钥类型）。 */
@Immutable
public data class ReasoningUiState(
    public val hasActiveProfile: Boolean = false,
    public val profileId: ProfileId? = null,
    public val profileDisplayName: String = "",
    public val config: AppReasoningConfig = AppReasoningConfig(),
    public val records: ReasoningRecordsUiState = ReasoningRecordsUiState(),
    public val replay: ReasoningReplayUiState = ReasoningReplayUiState(),
    public val feedback: ReasoningFeedbackUi? = null,
    public val lightbox: ReasoningLightboxUi? = null,
)

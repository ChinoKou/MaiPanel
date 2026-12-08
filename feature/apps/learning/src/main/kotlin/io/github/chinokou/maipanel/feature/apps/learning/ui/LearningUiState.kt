package io.github.chinokou.maipanel.feature.apps.learning.ui

import io.github.chinokou.maipanel.feature.apps.learning.data.LearningConstants
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiItemStatus
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiSortOrder
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiStatsSummary
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiThumbnailCacheStats
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiUploadDraftFile
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiUploadOutcome
import io.github.chinokou.maipanel.feature.apps.learning.domain.EmojiViewLayout
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClusterMemberItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionClustersSnapshot
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionGroupInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionImportDraft
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionQuickReviewMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewLogItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionReviewStatsSummary
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionStatsSummary
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorBuildProgress
import io.github.chinokou.maipanel.feature.apps.learning.domain.ExpressionVectorSpacesSnapshot
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonChatInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonCompleteFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonConflictMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonGroupInfo
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonImportDraft
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonSortBy
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonStatsSummary
import io.github.chinokou.maipanel.feature.apps.learning.domain.JargonStatusFilter
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningScopeMode
import io.github.chinokou.maipanel.feature.apps.learning.domain.LearningSection
import io.github.chinokou.maipanel.feature.apps.learning.domain.LegacyExpressionPreview
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningCandidateItem
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningFailedChunk
import io.github.chinokou.maipanel.feature.apps.learning.domain.TextLearningTargetKind

/** 学习应用页面路由枚举（一级三 Tab 工作台 -> 二级浏览与工具页 -> 三级详情页）。 */
public enum class LearningSubPage {
    Workbench,
    ExpressionBrowser,
    JargonBrowser,
    EmojiGallery,
    ExpressionQuickReview,
    ExpressionReviewLogs,
    ExpressionClusters,
    ExpressionClusterDetail,
    ExpressionEditor,
    ExpressionJsonImport,
    LegacyExpressionImport,
    JargonEditor,
    JargonJsonImport,
    TextLearning,
    EmojiDetail,
    EmojiUpload,
    EmojiCacheMaintenance,
    ;

    /** 页面层级深度，用于驱动 `MaiPageHost` 进出方向过渡动画。 */
    public val depth: Int
        get() =
            when (this) {
                Workbench -> 0
                ExpressionClusterDetail -> 2
                else -> 1
            }
}

/** 轻量反馈条状态。 */
public data class LearningFeedbackBanner(
    public val message: String,
    public val isError: Boolean = false,
)

/** 学习应用顶层 UI 状态（严格隔离 DTO、Secret 与网络类型）。 */
public data class LearningUiState(
    public val section: LearningSection = LearningSection.Expression,
    public val subPage: LearningSubPage = LearningSubPage.Workbench,
    public val subPageHistory: List<LearningSubPage> = emptyList(),
    public val feedback: LearningFeedbackBanner? = null,
    public val expression: ExpressionUiState = ExpressionUiState(),
    public val quickReview: ExpressionQuickReviewUiState = ExpressionQuickReviewUiState(),
    public val reviewLogs: ExpressionReviewLogsUiState = ExpressionReviewLogsUiState(),
    public val clusters: ExpressionClustersUiState = ExpressionClustersUiState(),
    public val expressionEditor: ExpressionEditorUiState = ExpressionEditorUiState(),
    public val expressionImport: ExpressionJsonImportUiState = ExpressionJsonImportUiState(),
    public val legacyImport: LegacyExpressionImportUiState = LegacyExpressionImportUiState(),
    public val jargon: JargonUiState = JargonUiState(),
    public val jargonEditor: JargonEditorUiState = JargonEditorUiState(),
    public val jargonImport: JargonJsonImportUiState = JargonJsonImportUiState(),
    public val textLearning: TextLearningUiState = TextLearningUiState(),
    public val emoji: EmojiUiState = EmojiUiState(),
    public val emojiDetail: EmojiDetailUiState = EmojiDetailUiState(),
    public val emojiUpload: EmojiUploadUiState = EmojiUploadUiState(),
    public val emojiCache: EmojiCacheUiState = EmojiCacheUiState(),
) {
    /** 是否处于一级三 Tab 工作台。 */
    public val isAtTopLevel: Boolean
        get() = subPage == LearningSubPage.Workbench

    /** 是否处于二级或更深子页（用于隐藏宿主底栏）。 */
    public val isInSubWorkbench: Boolean
        get() = subPage.depth >= 1

    /** 是否需要触发离场保护（未保存编辑表单或运行中/未导入的长文学习任务）。 */
    public val needsLeaveGuard: Boolean
        get() =
            (expressionEditor.sheetOpen && (expressionEditor.dirty || expressionEditor.saving)) ||
                (jargonEditor.sheetOpen && (jargonEditor.dirty || jargonEditor.saving)) ||
                (emojiDetail.sheetOpen && (emojiDetail.dirty || emojiDetail.saving)) ||
                when (subPage) {
                    LearningSubPage.ExpressionEditor -> expressionEditor.dirty || expressionEditor.saving
                    LearningSubPage.JargonEditor -> jargonEditor.dirty || jargonEditor.saving
                    LearningSubPage.EmojiDetail -> emojiDetail.dirty || emojiDetail.saving
                    LearningSubPage.EmojiUpload -> emojiUpload.uploading || emojiUpload.files.isNotEmpty()
                    LearningSubPage.TextLearning -> textLearning.running || textLearning.hasUnimportedCandidates
                    else -> false
                }
}

/** 表达方式主列表状态。 */
public data class ExpressionUiState(
    public val loading: Boolean = false,
    public val errorMessage: String? = null,
    public val items: List<ExpressionItem> = emptyList(),
    public val total: Int = 0,
    public val page: Int = 1,
    public val pageSize: Int = 20,
    public val searchQuery: String = "",
    public val sortBy: ExpressionSortBy = ExpressionSortBy.Time,
    public val reviewFilter: ExpressionReviewFilter = ExpressionReviewFilter.All,
    public val includeLegacy: Boolean = true,
    public val scopeMode: LearningScopeMode = LearningScopeMode.All,
    public val selectedChatId: String? = null,
    public val selectedGroupIndex: Int? = null,
    public val chats: List<ExpressionChatInfo> = emptyList(),
    public val chatTargets: List<ExpressionChatInfo> = emptyList(),
    public val groups: List<ExpressionGroupInfo> = emptyList(),
    public val stats: ExpressionStatsSummary = ExpressionStatsSummary(),
    public val reviewStats: ExpressionReviewStatsSummary = ExpressionReviewStatsSummary(),
    public val vectorBuildProgress: ExpressionVectorBuildProgress = ExpressionVectorBuildProgress(),
    public val selectedIds: Set<Long> = emptySet(),
    public val selectionMode: Boolean = false,
    public val busyAction: Boolean = false,
    public val vectorSpacesSheetOpen: Boolean = false,
    public val vectorSpacesLoading: Boolean = false,
    public val vectorSpacesError: String? = null,
    public val vectorSpaces: ExpressionVectorSpacesSnapshot = ExpressionVectorSpacesSnapshot(),
) {
    public val totalPages: Int
        get() = ((total + pageSize - 1) / pageSize).coerceAtLeast(1)

    public val selectedChat: ExpressionChatInfo?
        get() = selectedChatId?.let { id -> chats.firstOrNull { it.chatId == id } ?: chatTargets.firstOrNull { it.chatId == id } }

    public val selectedGroup: ExpressionGroupInfo?
        get() = selectedGroupIndex?.let { idx -> groups.firstOrNull { it.index == idx } }

    public val hasActiveFilters: Boolean
        get() =
            scopeMode != LearningScopeMode.All ||
                reviewFilter != ExpressionReviewFilter.All ||
                sortBy != ExpressionSortBy.Time ||
                !includeLegacy

    /** 活跃聊天优先、其余导入目标补齐的去重聊天列表，供弹窗选择器展示。 */
    public val orderedChatTargets: List<ExpressionChatInfo>
        get() {
            if (chats.isEmpty()) return chatTargets
            if (chatTargets.isEmpty()) return chats
            val seen = HashSet<String>(chats.size + chatTargets.size)
            val result = ArrayList<ExpressionChatInfo>(chats.size + chatTargets.size)
            for (chat in chats) {
                if (seen.add(chat.chatId)) result.add(chat)
            }
            for (target in chatTargets) {
                if (seen.add(target.chatId)) result.add(target)
            }
            return result
        }
}

/** 卡片快速审核工作台状态（游标式队列，支持上下自由翻阅与无损回看）。 */
public data class ExpressionQuickReviewUiState(
    public val mode: ExpressionQuickReviewMode = ExpressionQuickReviewMode.UncheckedRandom,
    public val loading: Boolean = false,
    public val prefetching: Boolean = false,
    public val submitting: Boolean = false,
    public val errorMessage: String? = null,
    public val queue: List<ExpressionItem> = emptyList(),
    public val currentIndex: Int = 0,
    public val seenIds: Set<Long> = emptySet(),
    public val nextPage: Int = 1,
    public val hasMore: Boolean = true,
    public val stats: ExpressionReviewStatsSummary = ExpressionReviewStatsSummary(),
    public val sessionApprovedCount: Int = 0,
    public val sessionRejectedCount: Int = 0,
    public val sessionSkippedCount: Int = 0,
) {
    public val safeIndex: Int
        get() = if (queue.isEmpty()) 0 else currentIndex.coerceIn(0, queue.lastIndex)

    public val currentItem: ExpressionItem?
        get() = queue.getOrNull(safeIndex)

    public val canGoPrevious: Boolean
        get() = queue.isNotEmpty() && safeIndex > 0

    public val canGoNext: Boolean
        get() = queue.isNotEmpty() && safeIndex < queue.lastIndex

    /** 当前卡片之后的预览牌堆（最多取后方 2 张）。 */
    public val upcomingItems: List<ExpressionItem>
        get() {
            if (queue.isEmpty()) return emptyList()
            val start = safeIndex + 1
            if (start > queue.lastIndex) return emptyList()
            return queue.subList(start, (start + 2).coerceAtMost(queue.size))
        }
}

/** AI 审核记录页状态（默认展示全部记录）。 */
public data class ExpressionReviewLogsUiState(
    public val loading: Boolean = false,
    public val errorMessage: String? = null,
    public val passedFilter: Boolean? = null,
    public val chatIdFilter: String? = null,
    public val items: List<ExpressionReviewLogItem> = emptyList(),
    public val rescuingIds: Set<String> = emptySet(),
)

/** 表达聚类概览与四级详情状态。 */
public data class ExpressionClustersUiState(
    public val loading: Boolean = false,
    public val errorMessage: String? = null,
    public val snapshot: ExpressionClustersSnapshot = ExpressionClustersSnapshot(),
    public val searchQuery: String = "",
    public val selectedCluster: ExpressionClusterInfo? = null,
    public val detailSearchQuery: String = "",
    public val loadingMembersKey: String? = null,
    public val membersByClusterKey: Map<String, List<ExpressionClusterMemberItem>> = emptyMap(),
) {
    public val filteredClusters: List<ExpressionClusterInfo>
        get() {
            val keyword = searchQuery.trim().lowercase()
            if (keyword.isEmpty()) return snapshot.clusters
            return snapshot.clusters.filter { cluster ->
                cluster.clusterId.toString().contains(keyword) ||
                    cluster.embeddingProfileMarker.lowercase().contains(keyword) ||
                    cluster.members.any { m ->
                        m.situation.lowercase().contains(keyword) || m.style.lowercase().contains(keyword)
                    }
            }
        }

    public val selectedClusterKey: String?
        get() = selectedCluster?.let { "${it.embeddingProfileMarker}#${it.clusterId}" }

    public val loadingSelectedMembers: Boolean
        get() = selectedClusterKey != null && loadingMembersKey == selectedClusterKey

    public val selectedMembers: List<ExpressionClusterMemberItem>
        get() = selectedClusterKey?.let { membersByClusterKey[it] } ?: selectedCluster?.members.orEmpty()

    public val filteredSelectedMembers: List<ExpressionClusterMemberItem>
        get() {
            val keyword = detailSearchQuery.trim().lowercase()
            val all = selectedMembers
            if (keyword.isEmpty()) return all
            return all.filter { member ->
                member.situation.lowercase().contains(keyword) ||
                    member.style.lowercase().contains(keyword) ||
                    member.chatName.lowercase().contains(keyword) ||
                    member.id.toString().contains(keyword)
            }
        }
}

/** 表达新建/编辑表单状态（由弹窗承载）。 */
public data class ExpressionEditorUiState(
    public val sheetOpen: Boolean = false,
    public val expressionId: Long? = null,
    public val loadingDetail: Boolean = false,
    public val isGlobal: Boolean = false,
    public val chatId: String = "",
    public val situation: String = "",
    public val style: String = "",
    public val checked: Boolean = true,
    public val originalChecked: Boolean = true,
    public val returnToSubPage: LearningSubPage = LearningSubPage.ExpressionBrowser,
    public val dirty: Boolean = false,
    public val saving: Boolean = false,
    public val errorMessage: String? = null,
) {
    public val isEditMode: Boolean
        get() = expressionId != null
}

/** 表达 JSON 导入页状态。 */
public data class ExpressionJsonImportUiState(
    public val fileName: String = "",
    public val items: List<ExpressionImportDraft> = emptyList(),
    public val isGlobal: Boolean = false,
    public val targetChatId: String = "",
    public val importing: Boolean = false,
    public val parseError: String? = null,
    public val resultMessage: String? = null,
)

/** 旧版 SQLite 表达库导入状态。 */
public data class LegacyExpressionImportUiState(
    public val dbPathInput: String = "",
    public val uploadingFile: Boolean = false,
    public val uploadProgress: Float = 0f,
    public val previewLoading: Boolean = false,
    public val importing: Boolean = false,
    public val preview: LegacyExpressionPreview? = null,
    public val mappings: Map<String, List<String>> = emptyMap(),
    public val errorMessage: String? = null,
    public val resultMessage: String? = null,
)

/** 黑话主列表状态。 */
public data class JargonUiState(
    public val loading: Boolean = false,
    public val errorMessage: String? = null,
    public val items: List<JargonItem> = emptyList(),
    public val total: Int = 0,
    public val page: Int = 1,
    public val pageSize: Int = 20,
    public val searchQuery: String = "",
    public val sortBy: JargonSortBy = JargonSortBy.Time,
    public val statusFilter: JargonStatusFilter = JargonStatusFilter.All,
    public val completeFilter: JargonCompleteFilter = JargonCompleteFilter.All,
    public val scopeMode: LearningScopeMode = LearningScopeMode.All,
    public val globalOnly: Boolean = false,
    public val selectedSessionId: String? = null,
    public val selectedGroupIndex: Int? = null,
    public val chats: List<JargonChatInfo> = emptyList(),
    public val allChatTargets: List<JargonChatInfo> = emptyList(),
    public val groups: List<JargonGroupInfo> = emptyList(),
    public val stats: JargonStatsSummary = JargonStatsSummary(),
    public val selectedIds: Set<Long> = emptySet(),
    public val selectionMode: Boolean = false,
    public val busyAction: Boolean = false,
) {
    public val totalPages: Int
        get() = ((total + pageSize - 1) / pageSize).coerceAtLeast(1)

    public val selectedChat: JargonChatInfo?
        get() =
            selectedSessionId?.let { id ->
                chats.firstOrNull { it.sessionId == id } ?: allChatTargets.firstOrNull { it.sessionId == id }
            }

    public val selectedGroup: JargonGroupInfo?
        get() = selectedGroupIndex?.let { idx -> groups.firstOrNull { it.index == idx } }

    public val hasActiveFilters: Boolean
        get() =
            scopeMode != LearningScopeMode.All ||
                globalOnly ||
                statusFilter != JargonStatusFilter.All ||
                completeFilter != JargonCompleteFilter.All ||
                sortBy != JargonSortBy.Time

    /** 活跃聊天优先、其余可选目标补齐的去重聊天列表，供弹窗与导入选择器展示。 */
    public val orderedChatTargets: List<JargonChatInfo>
        get() {
            if (chats.isEmpty()) return allChatTargets
            if (allChatTargets.isEmpty()) return chats
            val seen = HashSet<String>(chats.size + allChatTargets.size)
            val result = ArrayList<JargonChatInfo>(chats.size + allChatTargets.size)
            for (chat in chats) {
                if (seen.add(chat.sessionId)) result.add(chat)
            }
            for (target in allChatTargets) {
                if (seen.add(target.sessionId)) result.add(target)
            }
            return result
        }
}

/** 黑话新建/编辑弹窗状态。 */
public data class JargonEditorUiState(
    public val sheetOpen: Boolean = false,
    public val jargonId: Long? = null,
    public val loadingDetail: Boolean = false,
    public val content: String = "",
    public val meaning: String = "",
    public val isGlobal: Boolean = false,
    public val selectedSessionIds: List<String> = emptyList(),
    public val isJargon: Boolean = true,
    public val count: Int = 0,
    public val isComplete: Boolean = false,
    public val createdTimestamp: String = "",
    public val updatedTimestamp: String = "",
    public val dirty: Boolean = false,
    public val saving: Boolean = false,
    public val errorMessage: String? = null,
) {
    public val isEditMode: Boolean
        get() = jargonId != null
}

/** 黑话 JSON 导入页状态。 */
public data class JargonJsonImportUiState(
    public val fileName: String = "",
    public val items: List<JargonImportDraft> = emptyList(),
    public val isGlobal: Boolean = false,
    public val targetSessionIds: List<String> = emptyList(),
    public val conflictMode: JargonConflictMode = JargonConflictMode.Skip,
    public val importing: Boolean = false,
    public val parseError: String? = null,
    public val resultMessage: String? = null,
)

/** 表达与黑话共享的长文自动学习状态。 */
public data class TextLearningUiState(
    public val kind: TextLearningTargetKind = TextLearningTargetKind.Expression,
    public val sourceText: String = "",
    public val chunks: List<String> = emptyList(),
    public val nextChunkIndex: Int = 0,
    public val succeededChunks: Int = 0,
    public val failedChunks: List<TextLearningFailedChunk> = emptyList(),
    public val running: Boolean = false,
    public val pauseRequested: Boolean = false,
    public val preparing: Boolean = false,
    public val candidates: List<TextLearningCandidateItem> = emptyList(),
    public val isGlobal: Boolean = false,
    public val selectedExpressionChatId: String = "",
    public val selectedJargonSessionIds: List<String> = emptyList(),
    public val importing: Boolean = false,
    public val errorMessage: String? = null,
    public val lastImportMessage: String? = null,
) {
    public val totalChunks: Int
        get() = chunks.size

    public val processedChunks: Int
        get() = succeededChunks + failedChunks.size

    public val progressFraction: Float
        get() = if (totalChunks <= 0) 0f else (processedChunks.toFloat() / totalChunks.toFloat()).coerceIn(0f, 1f)

    public val currentScopeKey: String
        get() =
            when (kind) {
                TextLearningTargetKind.Expression -> {
                    if (isGlobal) "global" else "targets:$selectedExpressionChatId"
                }

                TextLearningTargetKind.Jargon -> {
                    if (isGlobal) "global" else "targets:${selectedJargonSessionIds.sorted().joinToString(",")}"
                }
            }

    public val selectedImportableCandidates: List<TextLearningCandidateItem>
        get() {
            val scope = currentScopeKey
            return candidates.filter { item -> item.selected && scope !in item.importedScopeKeys }
        }

    public val hasUnimportedCandidates: Boolean
        get() {
            val scope = currentScopeKey
            return candidates.any { item -> scope !in item.importedScopeKeys }
        }

    public val canResume: Boolean
        get() = !running && chunks.isNotEmpty() && nextChunkIndex < chunks.size

    public val textLength: Int
        get() = sourceText.length

    public val exceedsLengthLimit: Boolean
        get() = sourceText.length > LearningConstants.MAX_TEXT_LEARNING_LENGTH
}

/** 表情包网格主状态。 */
public data class EmojiUiState(
    public val loading: Boolean = false,
    public val errorMessage: String? = null,
    public val items: List<EmojiItem> = emptyList(),
    public val total: Long = 0L,
    public val page: Int = 1,
    public val pageSize: Int = 36,
    public val columns: Int = 3,
    public val viewLayout: EmojiViewLayout = EmojiViewLayout.StandardGrid,
    public val autoPlayAnimated: Boolean = true,
    public val galleryViewerIndex: Int? = null,
    public val searchQuery: String = "",
    public val statusFilter: EmojiStatusFilter = EmojiStatusFilter.Adopted,
    public val formatFilter: String? = null,
    public val sortBy: EmojiSortBy = EmojiSortBy.RegisterTime,
    public val sortOrder: EmojiSortOrder = EmojiSortOrder.Desc,
    public val stats: EmojiStatsSummary = EmojiStatsSummary(),
    public val selectedIds: Set<Long> = emptySet(),
    public val selectionMode: Boolean = false,
    public val busyAction: Boolean = false,
) {
    public val totalPages: Int
        get() = ((total + pageSize - 1L) / pageSize.toLong()).toInt().coerceAtLeast(1)

    public val hasActiveExtraFilters: Boolean
        get() =
            formatFilter != null ||
                sortBy != EmojiSortBy.RegisterTime ||
                sortOrder != EmojiSortOrder.Desc

    public val hasActiveFilters: Boolean
        get() = statusFilter != EmojiStatusFilter.Adopted || hasActiveExtraFilters
}

/** 表情包详情与编辑弹窗状态。 */
public data class EmojiDetailUiState(
    public val sheetOpen: Boolean = false,
    public val emojiId: Long = 0L,
    public val loading: Boolean = false,
    public val item: EmojiItem? = null,
    public val emotionsDraft: List<String> = emptyList(),
    public val statusDraft: EmojiItemStatus = EmojiItemStatus.Adopted,
    public val dirty: Boolean = false,
    public val saving: Boolean = false,
    public val lightboxOpen: Boolean = false,
    public val errorMessage: String? = null,
)

/** 表情包上传页状态。 */
public data class EmojiUploadUiState(
    public val files: List<EmojiUploadDraftFile> = emptyList(),
    public val description: String = "",
    public val emotions: List<String> = emptyList(),
    public val uploading: Boolean = false,
    public val progressFraction: Float = 0f,
    public val outcome: EmojiUploadOutcome? = null,
    public val errorMessage: String? = null,
)

/** 缩略图缓存维护页状态。 */
public data class EmojiCacheUiState(
    public val loading: Boolean = false,
    public val operating: Boolean = false,
    public val stats: EmojiThumbnailCacheStats = EmojiThumbnailCacheStats(),
    public val preheatLimitInput: String = LearningConstants.DEFAULT_PREHEAT_LIMIT.toString(),
    public val lastOperationMessage: String? = null,
    public val errorMessage: String? = null,
)

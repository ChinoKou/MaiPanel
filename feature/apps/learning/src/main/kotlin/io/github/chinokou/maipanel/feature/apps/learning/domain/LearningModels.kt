package io.github.chinokou.maipanel.feature.apps.learning.domain

/** 学习应用顶层分域。 */
public enum class LearningSection(
    public val storageKey: String,
) {
    Expression("expression"),
    Jargon("jargon"),
    Emoji("emoji"),
    ;

    public companion object {
        public fun fromStorageKey(key: String?): LearningSection =
            entries.firstOrNull { entry -> entry.storageKey.equals(key, ignoreCase = true) } ?: Expression
    }
}

/** 表达与黑话的浏览范围模式。 */
public enum class LearningScopeMode {
    All,
    Chat,
    Group,
}

/** 表达列表排序字段。 */
public enum class ExpressionSortBy(
    public val wireValue: String,
) {
    Time("time"),
    TimeAsc("time_asc"),
    Created("created"),
    CreatedAsc("created_asc"),
    ;

    public companion object {
        public fun fromWireValue(value: String?): ExpressionSortBy =
            entries.firstOrNull { entry -> entry.wireValue.equals(value, ignoreCase = true) } ?: Time
    }
}

/** 表达审核筛选条件。 */
public enum class ExpressionReviewFilter(
    public val wireValue: String,
) {
    All("all"),
    UserChecked("user_checked"),
    Unchecked("unchecked"),
}

/** 卡片快速审核模式。 */
public enum class ExpressionQuickReviewMode(
    public val filterTypeWire: String,
    public val orderWire: String,
) {
    UncheckedRandom("unchecked", "random"),
    PassedLatest("passed", "latest"),
}

/** 表达修改来源。 */
public enum class ExpressionModifierKind {
    Ai,
    User,
    Unknown,
}

/** 表达向量补建状态。 */
public enum class ExpressionVectorBuildState {
    Disabled,
    Unconfigured,
    WaitingProfile,
    Completed,
    Running,
    Pending,
    Unknown,
}

/** 表达向量分组状态。 */
public enum class ExpressionVectorSpaceStatus {
    Active,
    Syncing,
    Saved,
    Unknown,
}

/** 表达向量索引整体状态。 */
public enum class ExpressionVectorIndexStatus {
    Syncing,
    Failed,
    Ready,
    Empty,
    Unknown,
}

/** 表达范围的开关聚合三态。 */
public enum class ScopeToggleState {
    Enabled,
    Disabled,
    Mixed,
}

/** 表达相关的聊天流信息。 */
public data class ExpressionChatInfo(
    public val chatId: String,
    public val chatName: String,
    public val platform: String = "",
    public val accountId: String = "",
    public val targetId: String = "",
    public val isGroup: Boolean = false,
    public val isLegacy: Boolean = false,
    public val isOtherAccount: Boolean = false,
    public val useExpression: Boolean = true,
    public val enableLearning: Boolean = true,
    public val expressionCount: Int? = null,
)

/** 表达共享组信息。 */
public data class ExpressionGroupInfo(
    public val index: Int,
    public val name: String,
    public val chatIds: List<String>,
    public val members: List<ExpressionChatInfo>,
    public val isGlobal: Boolean,
)

/** 表达方式领域模型。 */
public data class ExpressionItem(
    public val id: Long,
    public val situation: String,
    public val style: String,
    public val lastActiveEpochMillis: Long?,
    public val createdEpochMillis: Long?,
    public val chatId: String,
    public val chatName: String,
    public val isGlobal: Boolean,
    public val checked: Boolean,
    public val modifier: ExpressionModifierKind?,
) {
    /** 是否已经过人工精选（`checked == true && modified_by == "user"`）。 */
    public val isUserCurated: Boolean
        get() = checked && modifier == ExpressionModifierKind.User

    /** 是否已通过 AI 审核入库且尚未人工精选（MaiBotCore AI 审核入库写入 `checked = false, modified_by = "ai"`）。 */
    public val isAiApproved: Boolean
        get() = !isUserCurated && modifier == ExpressionModifierKind.Ai
}

/** 表达统计摘要。 */
public data class ExpressionStatsSummary(
    public val total: Int = 0,
    public val recent7Days: Int = 0,
    public val chatCount: Int = 0,
    public val topChats: Map<String, Int> = emptyMap(),
)

/** 表达审核统计摘要。 */
public data class ExpressionReviewStatsSummary(
    public val total: Int = 0,
    public val unchecked: Int = 0,
    public val passed: Int = 0,
    public val aiChecked: Int = 0,
    public val userChecked: Int = 0,
)

/** 表达分页结果。 */
public data class ExpressionPageResult(
    public val total: Int,
    public val page: Int,
    public val pageSize: Int,
    public val items: List<ExpressionItem>,
)

/** 批量审核单条结果。 */
public data class ExpressionReviewDecisionResult(
    public val id: Long,
    public val success: Boolean,
    public val message: String,
)

/** 批量审核汇总结果。 */
public data class ExpressionReviewBatchOutcome(
    public val total: Int,
    public val succeeded: Int,
    public val failed: Int,
    public val results: List<ExpressionReviewDecisionResult>,
    public val message: String,
)

/** AI 审核日志条目。 */
public data class ExpressionReviewLogItem(
    public val id: String,
    public val createdEpochMillis: Long?,
    public val expressionId: Long?,
    public val sessionId: String,
    public val chatName: String,
    public val passed: Boolean,
    public val reason: String,
    public val situation: String,
    public val style: String,
    public val source: String,
    public val error: String?,
    public val rescued: Boolean,
    public val rescuedExpressionId: Long?,
    public val rescuedEpochMillis: Long?,
)

/** 表达聚类成员。 */
public data class ExpressionClusterMemberItem(
    public val id: Long,
    public val situation: String,
    public val style: String,
    public val count: Int,
    public val chatId: String,
    public val chatName: String,
    public val checked: Boolean,
    public val modifier: ExpressionModifierKind?,
) {
    /** 是否已经过人工精选（`checked == true && modified_by == "user"`）。 */
    public val isUserCurated: Boolean
        get() = checked && modifier == ExpressionModifierKind.User

    /** 是否已通过 AI 审核入库且尚未人工精选（MaiBotCore AI 审核入库写入 `checked = false, modified_by = "ai"`）。 */
    public val isAiApproved: Boolean
        get() = !isUserCurated && modifier == ExpressionModifierKind.Ai
}

/** 表达聚类条目。 */
public data class ExpressionClusterInfo(
    public val embeddingProfileMarker: String,
    public val clusterId: Long,
    public val size: Int,
    public val members: List<ExpressionClusterMemberItem>,
)

/** 表达聚类全量快照。 */
public data class ExpressionClustersSnapshot(
    public val indexExists: Boolean = false,
    public val indexPath: String = "",
    public val generatedAt: String = "",
    public val updatedAt: String = "",
    public val embeddingModel: String = "",
    public val embeddingDimension: Int? = null,
    public val sampleCount: Int = 0,
    public val clusters: List<ExpressionClusterInfo> = emptyList(),
)

/** 表达向量补建进度。 */
public data class ExpressionVectorBuildProgress(
    public val state: ExpressionVectorBuildState = ExpressionVectorBuildState.Disabled,
    public val completed: Int = 0,
    public val total: Int = 0,
    public val percent: Double = 0.0,
)

/** 表达向量分组条目。 */
public data class ExpressionVectorSpaceItem(
    public val spaceId: String,
    public val model: String,
    public val provider: String,
    public val baseUrl: String = "",
    public val dimension: Int?,
    public val status: ExpressionVectorSpaceStatus,
    public val canDelete: Boolean,
    public val vectorCount: Long,
    public val expressionCount: Long,
    public val sizeBytes: Long,
    public val lastUsedEpochMillis: Long? = null,
    public val lastUsedAt: String = "",
)

/** 表达向量分组清单快照。 */
public data class ExpressionVectorSpacesSnapshot(
    public val items: List<ExpressionVectorSpaceItem> = emptyList(),
    public val indexStatus: ExpressionVectorIndexStatus = ExpressionVectorIndexStatus.Empty,
    public val lastError: String? = null,
    public val targetSpaceId: String = "",
)

/** 表达导入条目（脱离 DTO 供长文学习与文件导入共用）。 */
public data class ExpressionImportDraft(
    public val situation: String,
    public val style: String,
    public val contentList: List<String> = emptyList(),
    public val count: Int = 1,
    public val checked: Boolean = true,
    public val modifiedBy: String? = "USER",
)

/** 表达导出载荷（文本 JSON 与数量）。 */
public data class ExpressionExportDocument(
    public val suggestedFileName: String,
    public val jsonContent: String,
    public val count: Int,
)

/** 表达导入计数结果。 */
public data class ExpressionImportOutcome(
    public val importedCount: Int,
    public val skippedCount: Int,
    public val failedCount: Int,
    public val message: String,
)

/** 旧版数据库候选匹配会话。 */
public data class LegacyExpressionMatchedSession(
    public val sessionId: String,
    public val chatName: String,
    public val accountId: String,
)

/** 旧版数据库分组预览。 */
public data class LegacyExpressionGroupPreview(
    public val oldChatId: String,
    public val expressionCount: Int,
    public val platform: String,
    public val targetId: String,
    public val chatType: String,
    public val matchedSessionId: String?,
    public val matchedChatName: String?,
    public val matched: Boolean,
    public val matchedSessions: List<LegacyExpressionMatchedSession>,
)

/** 旧版数据库完整预览结果。 */
public data class LegacyExpressionPreview(
    public val dbPath: String,
    public val totalCount: Int,
    public val matchedCount: Int,
    public val unmatchedCount: Int,
    public val groups: List<LegacyExpressionGroupPreview>,
)

/** 旧版数据库导入结果。 */
public data class LegacyExpressionImportOutcome(
    public val importedCount: Int,
    public val skippedCount: Int,
    public val failedCount: Int,
    public val ignoredGroupCount: Int,
    public val message: String,
)

// ---------------------------------------------------------------- 黑话

/** 黑话排序方式。 */
public enum class JargonSortBy(
    public val wireValue: String,
) {
    Time("time"),
    TimeAsc("time_asc"),
    Created("created"),
    CreatedAsc("created_asc"),
    ;

    public companion object {
        public fun fromWireValue(value: String?): JargonSortBy =
            entries.firstOrNull { entry -> entry.wireValue.equals(value, ignoreCase = true) } ?: Time
    }
}

/** 黑话判定状态筛选（对应后端 `jargon_status` 查询参数）。 */
public enum class JargonStatusFilter(
    public val wireValue: String?,
) {
    All(null),
    ConfirmedJargon("confirmed_jargon"),
    ConfirmedNotJargon("confirmed_not_jargon"),
    ManualJargon("manual_jargon"),
}

/** 黑话推断进度筛选（对应后端 `is_complete` 查询参数）。 */
public enum class JargonCompleteFilter(
    public val wireValue: Boolean?,
) {
    All(null),
    Complete(true),
    Incomplete(false),
}

/** 黑话创建来源。 */
public enum class JargonCreatorKind {
    Ai,
    Manual,
    Unknown,
}

/** 黑话导入冲突策略。 */
public enum class JargonConflictMode {
    Skip,
    Overwrite,
}

/** 黑话聊天流信息。 */
public data class JargonChatInfo(
    public val sessionId: String,
    public val chatName: String,
    public val platform: String = "",
    public val accountId: String = "",
    public val targetId: String = "",
    public val isGroup: Boolean = false,
    public val jargonCount: Int = 0,
)

/** 黑话共享组信息。 */
public data class JargonGroupInfo(
    public val index: Int,
    public val name: String,
    public val sessionIds: List<String>,
    public val members: List<JargonChatInfo>,
    public val isGlobal: Boolean,
)

/** 黑话领域模型。 */
public data class JargonItem(
    public val id: Long,
    public val content: String,
    public val meaning: String,
    public val sessionId: String,
    public val sessionIds: List<String>,
    public val chatName: String,
    public val chatNames: List<String>,
    public val count: Int,
    public val isJargon: Boolean,
    public val isLegacyEmptyMeaning: Boolean,
    public val isComplete: Boolean,
    public val isGlobal: Boolean,
    public val creator: JargonCreatorKind,
    public val createdTimestamp: String,
    public val updatedTimestamp: String,
)

/** 黑话统计总览。 */
public data class JargonStatsSummary(
    public val total: Int = 0,
    public val confirmedJargon: Int = 0,
    public val confirmedNotJargon: Int = 0,
    public val pending: Int = 0,
    public val manualJargon: Int = 0,
    public val globalCount: Int = 0,
    public val completeCount: Int = 0,
    public val chatCount: Int = 0,
)

/** 黑话分页结果。 */
public data class JargonPageResult(
    public val total: Int,
    public val page: Int,
    public val pageSize: Int,
    public val items: List<JargonItem>,
)

/** 黑话导入草稿条目。 */
public data class JargonImportDraft(
    public val content: String,
    public val meaning: String,
    public val count: Int = 1,
    public val isJargon: Boolean = true,
    public val isComplete: Boolean = true,
    public val isGlobal: Boolean = false,
    public val createdBy: String = "MANUAL",
)

/** 黑话导出文档。 */
public data class JargonExportDocument(
    public val suggestedFileName: String,
    public val jsonContent: String,
    public val count: Int,
)

/** 黑话导入结果。 */
public data class JargonImportOutcome(
    public val importedCount: Int,
    public val skippedCount: Int,
    public val failedCount: Int,
    public val message: String,
)

// ---------------------------------------------------------------- 长文自动学习

/** 长文自动学习目标类型。 */
public enum class TextLearningTargetKind {
    Expression,
    Jargon,
}

/** 长文自动学习抽取候选。 */
public data class TextLearningCandidateItem(
    public val id: String,
    public val title: String,
    public val description: String,
    public val evidence: String,
    public val selected: Boolean = true,
    public val importedScopeKeys: Set<String> = emptySet(),
)

/** 长文自动学习失败分段记录。 */
public data class TextLearningFailedChunk(
    public val index: Int,
    public val chunkText: String,
    public val errorMessage: String,
    public val retrying: Boolean = false,
)

// ---------------------------------------------------------------- 表情包

/** 表情包筛选状态。 */
public enum class EmojiStatusFilter(
    public val wireValue: String?,
    public val storageKey: String,
) {
    Adopted("adopted", "adopted"),
    Known("known", "known"),
    Unknown("unknown", "unknown"),
    Discarded("discarded", "discarded"),
    All(null, "all"),
    ;

    public companion object {
        public fun fromStorageKey(key: String?): EmojiStatusFilter =
            entries.firstOrNull { entry -> entry.storageKey.equals(key, ignoreCase = true) } ?: Adopted
    }
}

/** 表情包浏览排列方式（三列网格 / 详情列表）。 */
public enum class EmojiViewLayout {
    StandardGrid,
    DetailList,
}

/** 表情包排序字段。 */
public enum class EmojiSortBy(
    public val wireValue: String,
) {
    RegisterTime("register_time"),
    RecordTime("record_time"),
    UsageCount("usage_count"),
    QueryCount("query_count"),
    LastUsedTime("last_used_time"),
    ;

    public companion object {
        public fun fromWireValue(value: String?): EmojiSortBy =
            entries.firstOrNull { entry -> entry.wireValue.equals(value, ignoreCase = true) } ?: RegisterTime
    }
}

/** 表情包排序方向。 */
public enum class EmojiSortOrder(
    public val wireValue: String,
) {
    Desc("desc"),
    Asc("asc"),
    ;

    public companion object {
        public fun fromWireValue(value: String?): EmojiSortOrder =
            entries.firstOrNull { entry -> entry.wireValue.equals(value, ignoreCase = true) } ?: Desc
    }
}

/** 单条表情包派生状态。 */
public enum class EmojiItemStatus {
    Adopted,
    Known,
    Unknown,
    Discarded,
    Unrecognized,
}

/** 表情包领域模型。 */
public data class EmojiItem(
    public val id: Long,
    public val fullPath: String,
    public val format: String,
    public val emojiHash: String,
    public val description: String,
    public val queryCount: Long,
    public val usageCount: Long,
    public val isRegistered: Boolean,
    public val isBanned: Boolean,
    public val status: EmojiItemStatus,
    public val emotions: List<String>,
    public val recordEpochMillis: Long?,
    public val registerEpochMillis: Long?,
    public val lastUsedEpochMillis: Long?,
    public val thumbnailPath: String,
    public val thumbnailQuery: List<Pair<String, String>>,
    public val originalQuery: List<Pair<String, String>>,
)

/** 表情包高频条目。 */
public data class EmojiTopUsedItem(
    public val id: Long,
    public val emojiHash: String,
    public val description: String,
    public val usageCount: Long,
)

/** 表情包统计总览。 */
public data class EmojiStatsSummary(
    public val total: Long = 0,
    public val recentCount: Long = 0,
    public val collectingEnabled: Boolean = false,
    public val adopted: Long = 0,
    public val known: Long = 0,
    public val unknown: Long = 0,
    public val discarded: Long = 0,
    public val formats: Map<String, Long> = emptyMap(),
    public val topUsed: List<EmojiTopUsedItem> = emptyList(),
)

/** 表情包分页结果。 */
public data class EmojiPageResult(
    public val total: Long,
    public val page: Int,
    public val pageSize: Int,
    public val items: List<EmojiItem>,
)

/** 表情包批量删除结果。 */
public data class EmojiBatchDeleteOutcome(
    public val deletedCount: Long,
    public val failedCount: Long,
    public val failedIds: List<Long>,
    public val message: String,
)

/** 表情包待上传本地文件描述。 */
public data class EmojiUploadDraftFile(
    public val localId: String,
    public val fileName: String,
    public val mimeType: String,
    public val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EmojiUploadDraftFile) return false
        return localId == other.localId &&
            fileName == other.fileName &&
            mimeType == other.mimeType &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = localId.hashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

/** 表情包上传单文件结果。 */
public data class EmojiUploadItemOutcome(
    public val fileName: String,
    public val success: Boolean,
    public val emojiId: Long?,
    public val existed: Boolean,
    public val error: String?,
)

/** 表情包上传汇总结果。 */
public data class EmojiUploadOutcome(
    public val total: Long,
    public val uploaded: Long,
    public val failed: Long,
    public val message: String,
    public val details: List<EmojiUploadItemOutcome>,
)

/** 缩略图缓存统计。 */
public data class EmojiThumbnailCacheStats(
    public val cacheDir: String = "",
    public val totalCount: Long = 0,
    public val totalSizeMb: Double = 0.0,
    public val emojiCount: Long = 0,
    public val coveragePercent: Double = 0.0,
)

/** 缩略图缓存清理或清空结果。 */
public data class EmojiThumbnailCacheCleanupOutcome(
    public val cleanedCount: Long,
    public val keptCount: Long,
    public val message: String,
)

/** 缩略图缓存预热结果。 */
public data class EmojiThumbnailCachePreheatOutcome(
    public val generatedCount: Long,
    public val skippedCount: Long,
    public val failedCount: Long,
    public val message: String,
)

/** 计算一组聊天流某布尔开关的聚合三态。 */
public fun computeScopeToggleState(values: List<Boolean>): ScopeToggleState {
    if (values.isEmpty()) return ScopeToggleState.Disabled
    val allEnabled = values.all { it }
    val allDisabled = values.none { it }
    return when {
        allEnabled -> ScopeToggleState.Enabled
        allDisabled -> ScopeToggleState.Disabled
        else -> ScopeToggleState.Mixed
    }
}

/** 计算表情包网格匹配列数整倍且不超过上限的分页大小。 */
public fun normalizeEmojiPageSize(
    requestedSize: Int,
    columns: Int,
    maxPageSize: Int = 100,
): Int {
    val safeColumns = columns.coerceAtLeast(1)
    val clamped = requestedSize.coerceIn(safeColumns, maxPageSize)
    val aligned = (clamped / safeColumns) * safeColumns
    return aligned.coerceAtLeast(safeColumns)
}

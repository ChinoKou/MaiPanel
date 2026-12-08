package io.github.chinokou.maipanel.feature.apps.memory.domain

import io.github.chinokou.maipanel.core.common.json.StructuredJsonDocument

/** 长期记忆应用四大一级工作视角。 */
public enum class MemorySection(
    public val key: String,
) {
    Search("search"),
    Explore("explore"),
    Transfer("transfer"),
    Governance("governance"),
    ;

    public companion object {
        public fun fromKey(raw: String): MemorySection = entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: Search
    }
}

/** 检索视角子页。 */
public enum class MemorySearchSubTab {
    Records,
    Profiles,
}

/** 流与图视角子页。 */
public enum class MemoryExploreSubTab {
    Timeline,
    Images,
    Graph,
}

/** 导入与记忆包视角子页。 */
public enum class MemoryTransferSubTab {
    Queue,
    Bundles,
}

/** 长期记忆运行时综合健康等级。 */
public enum class MemoryHealthLevel {
    Disabled,
    Unavailable,
    RebuildRequired,
    Migrating,
    Recovering,
    Degraded,
    Ready,
}

/** 统一跨视角定位目标。 */
public sealed interface MemoryNavigationTarget {
    public data class OpenRecordDetail(
        public val recordType: String,
        public val recordId: String,
    ) : MemoryNavigationTarget

    public data class OpenProfileDetail(
        public val personId: String,
    ) : MemoryNavigationTarget

    public data class OpenGraphFocus(
        public val paragraphHash: String? = null,
        public val entityId: String? = null,
        public val edgeSource: String? = null,
        public val edgeTarget: String? = null,
    ) : MemoryNavigationTarget

    public data class OpenCorrectionWork(
        public val planId: String? = null,
        public val presetRequest: String? = null,
        public val scope: String? = null,
        public val personId: String? = null,
        public val chatId: String? = null,
        public val targetType: String? = null,
        public val targetId: String? = null,
    ) : MemoryNavigationTarget

    public data class OpenMaintenanceWork(
        public val targetId: String,
        public val presetAction: String = "status",
    ) : MemoryNavigationTarget

    public data class OpenEpisodeWork(
        public val episodeId: String? = null,
        public val source: String? = null,
        public val timeStart: Double? = null,
        public val timeEnd: Double? = null,
    ) : MemoryNavigationTarget

    public data class OpenFeedbackWork(
        public val taskId: Long,
    ) : MemoryNavigationTarget

    public data class OpenDeleteWork(
        public val operationId: String? = null,
        public val sourceQuery: String? = null,
    ) : MemoryNavigationTarget

    public data class OpenImportTask(
        public val taskId: String,
    ) : MemoryNavigationTarget

    public data class OpenTuningTask(
        public val taskId: String,
    ) : MemoryNavigationTarget
}

// ---------------------------------------------------------------------------
// 1. 记录检索、聚合检索与结构化事实账本
// ---------------------------------------------------------------------------

public enum class MemoryRecordKind(
    public val wireValue: String,
) {
    Paragraph("paragraph"),
    Entity("entity"),
    Relation("relation"),
    Fact("fact"),
    Episode("episode"),
    Unknown(""),
    ;

    public companion object {
        public fun fromWire(value: String?): MemoryRecordKind =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: Unknown
    }
}

public data class MemoryRecordItem(
    public val type: MemoryRecordKind,
    public val rawType: String,
    public val id: String,
    public val title: String,
    public val summary: String,
    public val source: String,
    public val sourceLabel: String,
    public val status: String,
    public val createdAtMillis: Long?,
    public val updatedAtMillis: Long?,
    public val metadataPretty: String,
    public val metadataFields: Map<String, String> = emptyMap(),
)

public data class MemoryRecordSearchCounts(
    public val paragraph: Int = 0,
    public val entity: Int = 0,
    public val relation: Int = 0,
    public val fact: Int = 0,
    public val episode: Int = 0,
)

public data class MemoryRecordSearchResult(
    public val query: String,
    public val includeInactive: Boolean,
    public val count: Int,
    public val counts: MemoryRecordSearchCounts,
    public val items: List<MemoryRecordItem>,
)

public data class MemoryAggregateHit(
    public val content: String,
    public val score: Double,
    public val type: String,
    public val source: String,
    public val hash: String,
    public val episodeId: String,
    public val title: String,
    public val metadataPretty: String,
)

public data class MemoryAggregateResult(
    public val summary: String,
    public val filtered: Boolean,
    public val hits: List<MemoryAggregateHit>,
)

public data class MemoryFactClaim(
    public val claimId: String,
    public val scopeType: String,
    public val scopeId: String,
    public val factKey: String,
    public val valueText: String,
    public val valueNormalized: String,
    public val polarity: String,
    public val cardinality: String,
    public val conflictGroup: String,
    public val stability: String,
    public val profileSection: String,
    public val authority: String,
    public val status: String,
    public val confidence: Double,
    public val validFromMillis: Long?,
    public val validToMillis: Long?,
    public val firstObservedMillis: Long?,
    public val lastConfirmedMillis: Long?,
    public val createdAtMillis: Long?,
    public val updatedAtMillis: Long?,
)

public data class MemoryFactDraft(
    public val claimId: String? = null,
    public val scopeType: String = "person",
    public val scopeId: String = "",
    public val factKey: String = "",
    public val valueText: String = "",
    public val polarity: String = "positive",
    public val cardinality: String = "set",
    public val stability: String = "stable",
    public val profileSection: String = "stable_facts",
    public val authority: String = "manual",
    public val confidence: Double = 1.0,
    public val validFromEpochSec: Double? = null,
    public val validToEpochSec: Double? = null,
    public val reason: String = "",
)

public data class MemoryFactMutationResult(
    public val claim: MemoryFactClaim?,
    public val previousClaimId: String = "",
    public val replaced: Boolean = false,
    public val refreshQueued: Boolean = false,
)

public data class MemoryRecordEpisodeRef(
    public val id: String,
    public val title: String,
    public val summary: String,
    public val source: String,
    public val paragraphCount: Int,
    public val eventStartMillis: Long?,
    public val eventEndMillis: Long?,
    public val updatedAtMillis: Long?,
)

public data class MemoryRecordProfileRef(
    public val personId: String,
    public val profileVersion: Int,
    public val profileText: String,
    public val updatedAtMillis: Long?,
    public val sourceNote: String,
)

public data class MemoryRecordFactEvidence(
    public val evidenceType: String,
    public val evidenceId: String,
    public val stance: String,
    public val weight: Double,
    public val observedAtMillis: Long?,
    public val metadataPretty: String,
)

public data class MemoryRecordFactTransition(
    public val transitionId: String,
    public val oldClaimId: String?,
    public val newClaimId: String?,
    public val transitionType: String,
    public val reason: String,
    public val evidenceType: String?,
    public val evidenceId: String?,
    public val createdAtMillis: Long?,
)

public data class MemoryRecordGraphJob(
    public val relationHash: String,
    public val desiredActive: Int,
    public val status: String,
    public val attemptCount: Int,
    public val lastError: String?,
    public val updatedAtMillis: Long?,
)

public data class MemoryRecordDetail(
    public val record: MemoryRecordItem,
    public val relatedParagraphs: List<MemoryRecordItem>,
    public val relatedEntities: List<MemoryRecordItem>,
    public val relatedRelations: List<MemoryRecordItem>,
    public val relatedFacts: List<MemoryRecordItem>,
    public val relatedEpisodes: List<MemoryRecordEpisodeRef>,
    public val relatedProfiles: List<MemoryRecordProfileRef>,
    public val factEvidence: List<MemoryRecordFactEvidence>,
    public val factTransitions: List<MemoryRecordFactTransition>,
    public val graphJobs: List<MemoryRecordGraphJob>,
    public val graphPendingCount: Int,
    public val availableActions: Set<String>,
    public val factClaim: MemoryFactClaim? = null,
)

public data class MemorySourceItem(
    public val source: String,
    public val count: Int,
    public val paragraphCount: Int,
    public val lastUpdatedMillis: Long?,
    public val episodeRebuildBlocked: Boolean,
    public val sourceKind: String,
    public val chatId: String,
    public val chatName: String,
    public val personId: String,
    public val personName: String,
)

public data class MemorySourceDeleteReceipt(
    public val mode: String,
    public val operationId: String,
    public val deletedCount: Int,
    public val deletedEntityCount: Int,
    public val deletedRelationCount: Int,
    public val deletedParagraphCount: Int,
    public val deletedSourceCount: Int,
    public val deletedVectorCount: Int,
)

// ---------------------------------------------------------------------------
// 2. 人物画像与基础人物档案
// ---------------------------------------------------------------------------

public data class MemoryProfileSummary(
    public val personId: String,
    public val personName: String,
    public val userNickname: String,
    public val groupCardNames: List<String>,
    public val profileVersion: Int,
    public val profileText: String,
    public val hasManualOverride: Boolean,
    public val manualOverrideText: String,
    public val overrideUpdatedBy: String,
    public val overrideUpdatedAtMillis: Long?,
    public val updatedAtMillis: Long?,
    public val sourceNote: String,
)

public data class MemoryProfileUncertainCandidate(
    public val claimId: String,
    public val text: String,
)

public data class MemoryProfileDetail(
    public val personId: String,
    public val personName: String,
    public val profileVersion: Int,
    public val profileText: String,
    public val autoProfileText: String,
    public val hasManualOverride: Boolean,
    public val manualOverrideText: String,
    public val overrideUpdatedBy: String,
    public val overrideUpdatedAtMillis: Long?,
    public val profileSource: String,
    public val aliases: List<String>,
    public val evidenceIds: List<String>,
    public val factClaimIds: List<String>,
    public val fromCache: Boolean,
    public val evidenceUnchanged: Boolean,
    public val updatedAtMillis: Long?,
    public val expiresAtMillis: Long?,
    public val sourceNote: String,
    public val uncertainFactCount: Int,
    public val uncertainCandidates: List<MemoryProfileUncertainCandidate>,
    public val rawDocument: StructuredJsonDocument,
)

public data class MemoryProfileAliases(
    public val personId: String,
    public val primaryName: String,
    public val derivedAliases: List<String>,
    public val suggestedAliases: List<String>,
    public val manualAliases: List<String>,
    public val effectiveAliases: List<String>,
    public val hasOverride: Boolean,
    public val memoryTraits: List<String>,
    public val updatedBy: String,
    public val updatedAtMillis: Long?,
    public val refreshQueued: Boolean = false,
)

public data class MemoryProfileEvidenceItem(
    public val evidenceKey: String,
    public val evidenceType: String,
    public val hash: String,
    public val content: String,
    public val source: String,
    public val sourceType: String,
    public val score: Double?,
    public val confidence: Double?,
    public val correctionMode: String,
    public val deletable: Boolean,
    public val notDeletableReason: String,
)

public data class MemoryProfileEvidencePage(
    public val personId: String,
    public val personName: String,
    public val totalCount: Int,
    public val items: List<MemoryProfileEvidenceItem>,
    public val rawProfileDocument: StructuredJsonDocument?,
)

public data class PersonGroupCard(
    public val groupId: String,
    public val groupCardName: String,
)

public data class BasicPersonItem(
    public val id: Long,
    public val personId: String,
    public val personName: String,
    public val nameReason: String,
    public val platform: String,
    public val userId: String,
    public val nickname: String,
    public val isKnown: Boolean,
    public val memoryPoints: String,
    public val knowTimes: Int,
    public val knowSinceMillis: Long?,
    public val lastKnowMillis: Long?,
    public val groupCards: List<PersonGroupCard>,
)

public data class BasicPersonStats(
    public val total: Int = 0,
    public val known: Int = 0,
    public val unknown: Int = 0,
    public val platforms: Map<String, Int> = emptyMap(),
)

public data class BasicPersonPage(
    public val total: Int,
    public val page: Int,
    public val pageSize: Int,
    public val items: List<BasicPersonItem>,
)

public data class BasicPersonBatchDeleteResult(
    public val deletedCount: Int,
    public val failedCount: Int,
    public val failedIds: List<String>,
    public val message: String,
)

// ---------------------------------------------------------------------------
// 3. 记忆流时间线、图片记忆与知识图谱
// ---------------------------------------------------------------------------

public data class MemoryTimelineEvent(
    public val eventId: String,
    public val eventType: String,
    public val category: String,
    public val occurredAtMillis: Long?,
    public val chatId: String,
    public val chatName: String,
    public val title: String,
    public val summary: String,
    public val objectCount: Int,
    public val keyId: String,
    public val source: String,
    public val attribution: String,
    public val metadataDocument: StructuredJsonDocument,
    public val jumpTarget: MemoryNavigationTarget?,
)

public data class MemoryTimelinePage(
    public val chatId: String,
    public val chatName: String,
    public val total: Int,
    public val byType: Map<String, Int>,
    public val items: List<MemoryTimelineEvent>,
)

public data class MemoryImageStatusSummary(
    public val spaceStatus: String,
    public val serverMessage: String,
    public val dimension: Int,
    public val generation: Int,
    public val storageBytes: Long,
    public val assetCount: Int,
    public val occurrenceCount: Int,
    public val observationCount: Int,
    public val linkCount: Int,
    public val readyVectorCount: Int,
    public val pendingJobCount: Int,
    public val failedJobCount: Int,
    public val pendingDescriptionCount: Int,
    public val failedDescriptionCount: Int,
    public val indexTotal: Int,
    public val indexReady: Int,
    public val indexRemaining: Int,
    public val enabled: Boolean?,
    public val disabled: Boolean?,
    public val reason: String,
)

public data class MemoryImageChatOption(
    public val chatId: String,
    public val chatName: String,
    public val assetCount: Int,
)

public data class MemoryImageAsset(
    public val assetId: String,
    public val contentPath: String,
    public val contentHash: String,
    public val mimeType: String,
    public val byteSize: Long,
    public val width: Int,
    public val height: Int,
    public val status: String,
    public val occurrenceCount: Int,
    public val createdAtMillis: Long?,
    public val latestOccurrenceAtMillis: Long?,
)

public data class MemoryImageListResult(
    public val items: List<MemoryImageAsset>,
    public val statusSummary: MemoryImageStatusSummary,
)

public data class MemoryImageOccurrence(
    public val occurrenceId: String,
    public val assetId: String,
    public val sourceKind: String,
    public val scopeType: String,
    public val chatId: String,
    public val chatName: String,
    public val messageId: String,
    public val occurredAtMillis: Long?,
    public val status: String,
)

public data class MemoryImageObservation(
    public val observationId: String,
    public val occurrenceId: String,
    public val text: String,
    public val sourceKind: String,
    public val confirmStatus: String,
    public val version: Int,
    public val supersedesId: String,
    public val createdAtMillis: Long?,
)

public data class MemoryImageLink(
    public val linkId: String,
    public val occurrenceId: String,
    public val targetType: String,
    public val targetId: String,
    public val linkKind: String,
    public val status: String,
    public val memoryContent: String,
    public val createdAtMillis: Long?,
)

public data class MemoryImageAssetDetail(
    public val asset: MemoryImageAsset,
    public val occurrences: List<MemoryImageOccurrence>,
    public val observations: List<MemoryImageObservation>,
    public val links: List<MemoryImageLink>,
)

public data class MemoryImageSearchHit(
    public val assetId: String,
    public val contentPath: String,
    public val matchKind: String,
    public val similarity: Double,
    public val width: Int,
    public val height: Int,
    public val observationPreview: String,
    public val relatedMemories: List<String>,
)

public data class MemoryImageSearchResult(
    public val status: String,
    public val queryAssetId: String,
    public val hits: List<MemoryImageSearchHit>,
    public val scopeMs: Double,
    public val embeddingMs: Double,
    public val vectorSearchMs: Double,
    public val expansionMs: Double,
    public val totalMs: Double,
    public val relatedMemoryCount: Int,
)

public data class MemoryImageJobItem(
    public val kind: String,
    public val id: String,
    public val assetId: String,
    public val status: String,
    public val attemptCount: Int,
    public val lastError: String,
    public val updatedAtMillis: Long?,
)

public data class MemoryImageWritebackJobItem(
    public val sessionId: String,
    public val messageId: String,
    public val chatName: String,
    public val status: String,
    public val attempts: Int,
    public val lastError: String,
    public val retryAtMillis: Long?,
    public val updatedAtMillis: Long?,
)

public data class MemoryImageBackfillItem(
    public val recordId: Long,
    public val messageId: String,
    public val chatName: String,
    public val category: String,
    public val error: String,
)

public data class MemoryImageBackfillResult(
    public val preview: Boolean,
    public val scannedMessages: Int,
    public val processedMessages: Int,
    public val failedMessages: Int,
    public val counts: Map<String, Int>,
    public val upperId: Int?,
    public val nextBeforeId: Int?,
    public val items: List<MemoryImageBackfillItem>,
)

public data class MemoryGraphNodeSummary(
    public val id: String,
    public val name: String,
    public val attributesPretty: String,
)

public data class MemoryGraphEdgeSummary(
    public val id: String,
    public val source: String,
    public val target: String,
    public val weight: Double,
    public val label: String,
    public val predicates: List<String>,
    public val relationHashes: List<String>,
    public val relationCount: Int,
    public val evidenceCount: Int,
)

public data class MemoryGraphSnapshot(
    public val nodes: List<MemoryGraphNodeSummary>,
    public val edges: List<MemoryGraphEdgeSummary>,
    public val totalNodes: Int,
    public val totalEdges: Int,
)

public data class MemoryEvidenceGraph(
    public val nodes: List<MemoryEvidenceNode>,
    public val edges: List<MemoryEvidenceEdge>,
    public val focusEntities: List<String>,
)

public data class MemoryEvidenceNode(
    public val id: String,
    public val type: String,
    public val content: String,
    public val hash: String,
    public val entityName: String,
)

public data class MemoryEvidenceEdge(
    public val id: String,
    public val source: String,
    public val target: String,
    public val kind: String,
    public val label: String,
    public val weight: Double,
)

public data class MemoryGraphRelationDetail(
    public val hash: String,
    public val subject: String,
    public val predicate: String,
    public val objectName: String,
    public val text: String,
    public val confidence: Double,
    public val paragraphCount: Int,
    public val paragraphHashes: List<String>,
)

public data class MemoryGraphParagraphDetail(
    public val hash: String,
    public val content: String,
    public val preview: String,
    public val source: String,
    public val createdAtMillis: Long?,
    public val updatedAtMillis: Long?,
    public val entityCount: Int,
    public val relationCount: Int,
    public val entities: List<String>,
    public val relations: List<String>,
    public val isStale: Boolean,
    public val evidenceGraph: MemoryEvidenceGraph? = null,
)

public data class MemoryGraphNodeDetail(
    public val id: String,
    public val name: String,
    public val hash: String,
    public val appearanceCount: Int,
    public val activeEvidenceCount: Int,
    public val relations: List<MemoryGraphRelationDetail>,
    public val paragraphs: List<MemoryGraphParagraphDetail>,
    public val evidenceGraph: MemoryEvidenceGraph?,
)

public data class MemoryGraphEdgeDetail(
    public val edge: MemoryGraphEdgeSummary,
    public val relations: List<MemoryGraphRelationDetail>,
    public val paragraphs: List<MemoryGraphParagraphDetail>,
    public val evidenceGraph: MemoryEvidenceGraph?,
)

public data class MemoryGraphSearchHit(
    public val isEntity: Boolean,
    public val title: String,
    public val matchedField: String,
    public val matchedValue: String,
    public val entityName: String,
    public val entityHash: String,
    public val subject: String,
    public val predicate: String,
    public val objectName: String,
    public val relationHash: String,
    public val confidence: Double?,
)

public data class MemoryGraphSearchResult(
    public val query: String,
    public val isLocalFallback: Boolean,
    public val fallbackReason: String = "",
    public val items: List<MemoryGraphSearchHit>,
)

// ---------------------------------------------------------------------------
// 4. 记忆导入与记忆包
// ---------------------------------------------------------------------------

public data class MemoryChatTargetOption(
    public val chatId: String,
    public val chatName: String,
    public val platform: String,
    public val isGroup: Boolean,
    public val lastActiveMillis: Long?,
)

public data class MemoryImportPathAliases(
    public val raw: String = "",
    public val lpmm: String = "",
    public val maibot: String = "",
    public val converted: String = "",
)

public data class MemoryImportSettings(
    public val maxQueueSize: Int = 8,
    public val maxFilesPerTask: Int = 50,
    public val maxFileSizeMb: Int = 20,
    public val maxPasteChars: Int = 200_000,
    public val defaultFileConcurrency: Int = 2,
    public val defaultChunkConcurrency: Int = 4,
    public val defaultNarrativeWindowSize: Int = 1200,
    public val defaultNarrativeOverlap: Int = 200,
    public val defaultFactualTargetSize: Int = 800,
    public val maxChunkChars: Int = 4000,
    public val pollIntervalMs: Int = 3000,
    public val maibotSourceDbDefault: String = "",
    public val maibotTargetDataDir: String = "",
    public val pathAliases: MemoryImportPathAliases = MemoryImportPathAliases(),
)

public data class MemoryImportTaskSummary(
    public val taskId: String,
    public val source: String,
    public val status: String,
    public val currentStep: String,
    public val totalChunks: Int,
    public val doneChunks: Int,
    public val failedChunks: Int,
    public val cancelledChunks: Int,
    public val progress: Double,
    public val taskError: String,
    public val fileCount: Int,
    public val taskKind: String,
    public val createdAtMillis: Long?,
    public val startedAtMillis: Long?,
    public val finishedAtMillis: Long?,
    public val updatedAtMillis: Long?,
    public val cancelOrigin: String,
    public val retryParentTaskId: String,
) {
    public val isActive: Boolean
        get() = status.lowercase() in setOf("queued", "preparing", "running", "cancel_requested")

    public val isTerminal: Boolean
        get() = status.lowercase() in setOf("completed", "failed", "cancelled")
}

public data class MemoryImportTaskFile(
    public val fileId: String,
    public val name: String,
    public val sourceKind: String,
    public val inputMode: String,
    public val status: String,
    public val currentStep: String,
    public val totalChunks: Int,
    public val doneChunks: Int,
    public val failedChunks: Int,
    public val progress: Double,
    public val fileError: String,
    public val warningCount: Int,
    public val warnings: List<String>,
)

public data class MemoryImportChunk(
    public val chunkId: String,
    public val index: Int,
    public val chunkType: String,
    public val status: String,
    public val step: String,
    public val failedAt: String,
    public val retryable: Boolean,
    public val chunkError: String,
    public val progress: Double,
    public val contentPreview: String,
    public val updatedAtMillis: Long?,
)

public data class MemoryImportTaskDetail(
    public val summary: MemoryImportTaskSummary,
    public val paramsDocument: StructuredJsonDocument,
    public val artifactPaths: Map<String, String>,
    public val rollbackInfoPretty: String,
    public val retrySummaryPretty: String,
    public val files: List<MemoryImportTaskFile>,
)

public data class MemoryImportChunksPage(
    public val taskId: String,
    public val fileId: String,
    public val offset: Int,
    public val limit: Int,
    public val total: Int,
    public val items: List<MemoryImportChunk>,
)

public data class MemoryImportResolvedPath(
    public val alias: String,
    public val relativePath: String,
    public val resolvedPath: String,
    public val exists: Boolean,
    public val isFile: Boolean,
    public val isDir: Boolean,
)

public data class MemoryBundleInstalledItem(
    public val installationId: String,
    public val packageId: String,
    public val version: String,
    public val name: String,
    public val contentLevel: String,
    public val scopeType: String,
    public val chatId: String?,
    public val status: String,
    public val paragraphCount: Int,
    public val imageAssets: Int,
    public val imageReady: Int,
    public val imageRetrievalStatus: String,
    public val installedAtMillis: Long?,
)

public data class MemoryBundleExportResult(
    public val preview: Boolean,
    public val fileName: String,
    public val sizeBytes: Long?,
    public val uncompressedSizeBytes: Long?,
    public val counts: Map<String, Int>,
    public val components: List<String>,
    public val formatVersion: Int,
)

public data class MemoryBundleImportResult(
    public val alreadyInstalled: Boolean,
    public val installationId: String,
    public val packageName: String,
    public val packageVersion: String,
    public val contentLevel: String,
    public val mode: String,
    public val scopeType: String,
    public val fileName: String,
    public val sizeBytes: Long?,
    public val counts: Map<String, Int>,
    public val inserted: Map<String, Int>,
    public val imagesPretty: String,
    public val vectorsPretty: String,
    public val compatibilityPretty: String,
)

public data class MemoryBundleUninstallResult(
    public val installationId: String,
    public val removedMemories: Boolean,
    public val removed: Map<String, Int>,
    public val retainedShared: Map<String, Int>,
    public val removedImages: Int,
    public val message: String,
)

// ---------------------------------------------------------------------------
// 5. 治理工作台（内容修正 / V5 生命周期 / 情景记忆 / 自动反馈 / 检索调优 / 两阶段删除）
// ---------------------------------------------------------------------------

public data class MemoryCorrectionPlanSummary(
    public val planId: String,
    public val status: String,
    public val scope: String,
    public val requestText: String,
    public val targetPersonId: String,
    public val targetChatId: String,
    public val confidence: Double,
    public val requestedBy: String,
    public val reason: String,
    public val createdAtMillis: Long?,
    public val executedAtMillis: Long?,
)

public data class MemoryCorrectionOperationItem(
    public val action: String,
    public val targetType: String,
    public val hash: String,
    public val text: String,
    public val personId: String,
    public val reason: String,
)

public data class MemoryCorrectionCandidateItem(
    public val candidateId: String,
    public val targetType: String,
    public val hash: String,
    public val content: String,
    public val source: String,
    public val score: Double?,
)

public data class MemoryCorrectionCascadeRelation(
    public val action: String,
    public val subject: String,
    public val predicate: String,
    public val objectName: String,
    public val relationHash: String,
)

public data class MemoryCorrectionCascadeSummary(
    public val relationsTotal: Int = 0,
    public val markInactive: Int = 0,
    public val markStaleEvidence: Int = 0,
    public val skippedProtected: Int = 0,
    public val entitiesTotal: Int = 0,
    public val relations: List<MemoryCorrectionCascadeRelation> = emptyList(),
    public val entityNames: List<String> = emptyList(),
)

public data class MemoryCorrectionPlanDetail(
    public val summary: MemoryCorrectionPlanSummary,
    public val riskLevel: String,
    public val requiresConfirmation: Boolean,
    public val candidates: List<MemoryCorrectionCandidateItem>,
    public val operations: List<MemoryCorrectionOperationItem>,
    public val cascade: MemoryCorrectionCascadeSummary,
    public val previewReason: String,
    public val executionError: String = "",
)

public data class MemoryCorrectionExecutionSummary(
    public val plan: MemoryCorrectionPlanDetail?,
    public val storedCount: Int,
    public val supersededCount: Int,
    public val refreshedProfileCount: Int,
    public val error: String,
)

public data class MemoryCorrectionRollbackSummary(
    public val plan: MemoryCorrectionPlanDetail?,
    public val storedDeletedCount: Int,
    public val restoredTargetCount: Int,
    public val failureCount: Int,
    public val restoredImageLinkCount: Int,
)

public data class MemoryLifecycleItem(
    public val hash: String,
    public val subject: String,
    public val predicate: String,
    public val objectName: String,
    public val state: String,
    public val isPinned: Boolean,
    public val tempProtected: Boolean,
    public val protectedUntilMillis: Long?,
    public val lastReinforcedMillis: Long?,
    public val confidence: Double,
    public val retentionScore: Double?,
    public val retentionStrength: Double?,
    public val reinforcementCount: Int,
    public val inactiveReason: String,
    public val deletedAtMillis: Long?,
)

public data class MemoryLifecycleOverview(
    public val activeCount: Int = 0,
    public val inactiveCount: Int = 0,
    public val deletedCount: Int = 0,
    public val pinnedCount: Int = 0,
    public val tempProtectedCount: Int = 0,
    public val halfLifeHours: Double = 0.0,
    public val pruneThreshold: Double = 0.0,
    public val freezeDurationHours: Double = 0.0,
    public val lastMaintenanceMillis: Long? = null,
    public val queriedTarget: String? = null,
    public val items: List<MemoryLifecycleItem> = emptyList(),
)

public data class MemoryRecycleBinItem(
    public val hash: String,
    public val subject: String,
    public val predicate: String,
    public val objectName: String,
    public val confidence: Double,
    public val retentionStrength: Double,
    public val isPinned: Boolean,
    public val reinforcementCount: Int,
    public val deletedAtMillis: Long?,
)

public data class MemoryMaintenanceActionReceipt(
    public val action: String,
    public val affectedCount: Int,
    public val hashes: List<String>,
    public val detail: String,
)

public data class MemoryEpisodeItem(
    public val episodeId: String,
    public val source: String,
    public val title: String,
    public val summary: String,
    public val paragraphCount: Int,
    public val eventStartMillis: Long?,
    public val eventEndMillis: Long?,
    public val participants: List<String>,
    public val keywords: List<String>,
    public val personId: String,
    public val personName: String,
    public val updatedAtMillis: Long?,
)

public data class MemoryEpisodeParagraph(
    public val hash: String,
    public val content: String,
    public val source: String,
    public val position: Int,
    public val createdAtMillis: Long?,
)

public data class MemoryEpisodeDetail(
    public val item: MemoryEpisodeItem,
    public val paragraphs: List<MemoryEpisodeParagraph>,
)

public data class MemoryEpisodeQueueStatus(
    public val pending: Int = 0,
    public val running: Int = 0,
    public val done: Int = 0,
    public val failed: Int = 0,
    public val total: Int = 0,
    public val runningSources: List<String> = emptyList(),
    public val failedItems: List<Pair<String, String>> = emptyList(),
)

public data class MemoryEpisodeBackfillInfo(
    public val dryRun: Boolean,
    public val candidates: Int,
    public val discarded: Int,
    public val activeSkipped: Int,
    public val byStatus: Map<String, Int>,
    public val sampleSources: List<String>,
)

public data class MemoryEpisodeRebuildSummary(
    public val processed: Int,
    public val rebuilt: Int,
    public val superseded: Int,
    public val failed: Int,
    public val episodeCount: Int,
    public val unfinished: Int,
)

public data class MemoryFeedbackSummary(
    public val taskId: Long,
    public val sessionId: String,
    public val queryText: String,
    public val taskStatus: String,
    public val decision: String,
    public val decisionConfidence: Double,
    public val feedbackMessageCount: Int,
    public val rollbackStatus: String,
    public val affectedRelations: Int,
    public val affectedStaleParagraphs: Int,
    public val createdAtMillis: Long?,
)

public data class MemoryFeedbackActionLog(
    public val actionType: String,
    public val targetHash: String,
    public val reason: String,
    public val createdAtMillis: Long?,
)

public data class MemoryFeedbackDetail(
    public val summary: MemoryFeedbackSummary,
    public val querySnapshotDocument: StructuredJsonDocument?,
    public val decisionPayloadDocument: StructuredJsonDocument?,
    public val rollbackError: String,
    public val rollbackReason: String,
    public val rolledBackAtMillis: Long?,
    public val actionLogs: List<MemoryFeedbackActionLog>,
)

public data class MemoryTuningSettings(
    public val enabled: Boolean = false,
    public val pollIntervalMs: Int = 3000,
    public val maxQueueSize: Int = 8,
    public val defaultObjective: String = "balanced",
    public val defaultIntensity: String = "standard",
    public val defaultRounds: Int = 8,
    public val defaultTopKEval: Int = 5,
    public val defaultSampleSize: Int = 30,
)

public data class MemoryTuningParamComparison(
    public val key: String,
    public val runtimeValue: String,
    public val persistableValue: String,
    public val differs: Boolean,
)

public data class MemoryTuningProfileOverview(
    public val toml: String,
    public val comparisons: List<MemoryTuningParamComparison>,
    public val settings: MemoryTuningSettings?,
    public val rawProfileJson: String,
)

public data class MemoryTuningTaskSummary(
    public val taskId: String,
    public val status: String,
    public val progress: Double,
    public val objective: String,
    public val intensity: String,
    public val roundsTotal: Int,
    public val roundsDone: Int,
    public val bestScore: Double,
    public val recommended: Boolean,
    public val taskError: String,
    public val createdAtMillis: Long?,
    public val finishedAtMillis: Long?,
) {
    public val isActive: Boolean
        get() = status.lowercase() in setOf("queued", "running", "cancel_requested")

    public val isTerminal: Boolean
        get() = status.lowercase() in setOf("completed", "failed", "cancelled")
}

public data class MemoryTuningRoundItem(
    public val roundIndex: Int,
    public val score: Double,
    public val latencyMs: Double,
    public val metrics: Map<String, String>,
    public val createdAtMillis: Long?,
)

public data class MemoryTuningTaskDetail(
    public val summary: MemoryTuningTaskSummary,
    public val baselineMetrics: Map<String, String>,
    public val bestMetrics: Map<String, String>,
    public val validationSummaryPretty: String,
    public val applyLogCount: Int,
)

public data class MemoryTuningRoundsPage(
    public val total: Int,
    public val offset: Int,
    public val limit: Int,
    public val items: List<MemoryTuningRoundItem>,
)

public data class MemoryDeletePreviewItem(
    public val itemType: String,
    public val itemHash: String,
    public val itemKey: String,
    public val label: String,
    public val preview: String,
    public val source: String,
)

public data class MemoryDeletePreview(
    public val mode: String,
    public val selectorSummary: String,
    public val rawSelectorSpec: MemoryDeleteSelectorSpec,
    public val entitiesCount: Int,
    public val relationsCount: Int,
    public val paragraphsCount: Int,
    public val sourcesCount: Int,
    public val totalItemCount: Int,
    public val items: List<MemoryDeletePreviewItem>,
)

/** 类型化删除选择器，避免在 UI 层暴露 `JsonElement`。 */
public sealed interface MemoryDeleteSelectorSpec {
    public data class QueryText(
        public val query: String,
    ) : MemoryDeleteSelectorSpec

    public data class Hashes(
        public val hashes: List<String>,
        public val includeSupportingParagraphs: Boolean = false,
    ) : MemoryDeleteSelectorSpec

    public data class Sources(
        public val sources: List<String>,
    ) : MemoryDeleteSelectorSpec

    public data class EntityNames(
        public val names: List<String>,
        public val includeSupportingParagraphs: Boolean = false,
    ) : MemoryDeleteSelectorSpec
}

public data class MemoryDeleteExecuteReceipt(
    public val mode: String,
    public val operationId: String,
    public val deletedCount: Int,
    public val deletedEntities: Int,
    public val deletedRelations: Int,
    public val deletedParagraphs: Int,
    public val deletedSources: Int,
    public val deletedVectors: Int,
)

public data class MemoryDeleteOperationItem(
    public val itemType: String,
    public val itemHash: String,
    public val itemKey: String,
    public val payloadPretty: String,
    public val createdAtMillis: Long?,
)

public data class MemoryDeleteOperationSummary(
    public val operationId: String,
    public val mode: String,
    public val status: String,
    public val reason: String,
    public val requestedBy: String,
    public val createdAtMillis: Long?,
    public val restoredAtMillis: Long?,
    public val summaryPretty: String,
    public val items: List<MemoryDeleteOperationItem> = emptyList(),
)

public data class MemoryDeleteRestoreReceipt(
    public val operationId: String,
    public val status: String,
    public val restoredEntities: Int,
    public val restoredParagraphs: Int,
    public val restoredRelations: Int,
    public val failureCount: Int,
)

public data class MemoryDeletePurgeReceipt(
    public val graceHours: Double,
    public val purgedRelations: Int,
    public val purgedParagraphs: Int,
    public val purgedEntities: Int,
    public val skippedWithoutSnapshot: Int,
)

// ---------------------------------------------------------------------------
// 6. 运行时状态、向量库与插件配置
// ---------------------------------------------------------------------------

public data class MemoryVectorPoolSummary(
    public val name: String,
    public val available: Boolean,
    public val dimension: Int,
    public val numVectors: Long,
)

public data class MemoryRuntimeOverview(
    public val healthLevel: MemoryHealthLevel,
    public val memoryEnabled: Boolean,
    public val runtimeReady: Boolean,
    public val retrievalReady: Boolean,
    public val degraded: Boolean,
    public val embeddingDegraded: Boolean,
    public val embeddingDegradedReason: String,
    public val retrievalMode: String,
    public val availableChannels: List<String>,
    public val unavailableChannels: List<String>,
    public val dataDir: String,
    public val embeddingDimension: Int,
    public val storedVectorDimension: Int,
    public val embeddingFingerprintStatus: String,
    public val vectorRebuildRequired: Boolean,
    public val vectorRebuildMessage: String,
    public val autoSave: Boolean,
    public val relationVectorsEnabled: Boolean,
    public val vectorPoolsReady: Boolean,
    public val vectorPoolsEffectiveMode: String,
    public val pools: List<MemoryVectorPoolSummary>,
    public val isMigrating: Boolean,
    public val isRecovering: Boolean,
    public val backfillPending: Int,
    public val backfillRunning: Int,
    public val backfillFailed: Int,
    public val backfillDone: Int,
    public val vectorHealthPretty: String,
)

public data class MemorySelfCheckReport(
    public val ok: Boolean,
    public val code: String,
    public val message: String,
    public val configuredDimension: Int,
    public val vectorStoreDimension: Int,
    public val detectedDimension: Int,
    public val encodedDimension: Int,
    public val elapsedMs: Double,
    public val checkedAtMillis: Long?,
)

public data class MemoryVectorSpaceItem(
    public val spaceId: String,
    public val state: String,
    public val canDelete: Boolean,
    public val vectorCount: Long,
    public val paragraphCount: Long,
    public val graphCount: Long,
    public val singleCount: Long,
    public val sizeBytes: Long,
    public val model: String,
    public val provider: String,
    public val dimension: Int,
    public val lastUsedAtMillis: Long?,
)

public data class MemoryVectorRebuildSummary(
    public val dryRun: Boolean,
    public val paragraphs: Long,
    public val entities: Long,
    public val relations: Long,
    public val total: Long,
    public val done: Long,
    public val failed: Long,
    public val elapsedMs: Double?,
    public val advice: String,
    public val errors: List<String>,
)

public data class MemoryPluginConfigBundle(
    public val configPath: String,
    public val pluginName: String,
    public val pluginVersion: String,
    public val configPrettyJson: String,
    public val schemaSectionNames: List<String>,
    public val rawToml: String,
    public val usingDefault: Boolean,
)

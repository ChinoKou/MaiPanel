package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.contract.LenientNullableStringSerializer
import io.github.chinokou.maipanel.core.contract.LenientStringSerializer
import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 记忆域第一组的 DTO（docs/ARCHITECTURE.md §2 第 6 条；契约快照 第 1、3、5、6、7 节）。
 *
 * 全部响应都带 `success` 字段；业务失败时服务端返回 HTTP 200 加 `success:false` 与 `error` 文本，
 * 因此各响应 DTO 实现 `SuccessEnvelope`，并把服务端的 `error` 接到信封的 `message` 上。
 * 时间字段一律是 UTC epoch 秒（浮点），由 MemoryRecordParsers.kt 归一为 Instant。
 * 响应里的内部结构（查询快照、决策载荷、级联预览等）服务端不保证稳定，按 JSON 对象保留。
 */

/** 事实账本的一行（契约快照 §0 的 FactClaim）。 */
@Serializable
public data class FactClaimDto(
    @SerialName("claim_id") public val claimId: String = "",
    @SerialName("scope_type") public val scopeType: String = "",
    @SerialName("scope_id") public val scopeId: String = "",
    @SerialName("fact_key") public val factKey: String = "",
    @SerialName("value_text") public val valueText: String = "",
    @SerialName("value_normalized") public val valueNormalized: String = "",
    @SerialName("polarity") public val polarity: String = "",
    @SerialName("cardinality") public val cardinality: String = "",
    @SerialName("conflict_group") public val conflictGroup: String = "",
    @SerialName("stability") public val stability: String = "",
    @SerialName("profile_section") public val profileSection: String = "",
    @SerialName("authority") public val authority: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("valid_from") public val validFrom: Double? = null,
    @SerialName("valid_to") public val validTo: Double? = null,
    @SerialName("first_observed_at") public val firstObservedAt: Double? = null,
    @SerialName("last_confirmed_at") public val lastConfirmedAt: Double? = null,
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 按归属对象列事实账本（`GET /api/webui/memory/facts`）。 */
@Serializable
public data class FactListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<FactClaimDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 新建事实 claim 的请求体（`POST /api/webui/memory/facts`）。
 *
 * 审计字段留空表示使用服务端默认值；`valid_from`、`valid_to` 缺省分别表示即刻生效与长期有效。
 */
@Serializable
public data class FactCreateRequestDto(
    @SerialName("scope_type") public val scopeType: String = "person",
    @SerialName("scope_id") public val scopeId: String,
    @SerialName("fact_key") public val factKey: String,
    @SerialName("value_text") public val valueText: String,
    @SerialName("polarity") public val polarity: String = "positive",
    @SerialName("cardinality") public val cardinality: String = "set",
    @SerialName("stability") public val stability: String = "stable",
    @SerialName("profile_section") public val profileSection: String = "stable_facts",
    @SerialName("authority") public val authority: String = "manual",
    @SerialName("confidence") public val confidence: Double = 1.0,
    @SerialName("valid_from") public val validFrom: Double? = null,
    @SerialName("valid_to") public val validTo: Double? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("updated_by") public val updatedBy: String? = null,
)

/** 新建、恢复与撤回事实 claim 共用的结果（三者响应结构一致）。 */
@Serializable
public data class FactClaimMutationResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("claim") public val claim: FactClaimDto? = null,
    @SerialName("refresh_queued") public val refreshQueued: Boolean = false,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 读单条事实 claim（`GET /api/webui/memory/facts/{claim_id}`）；不存在时是 200 加业务失败。 */
@Serializable
public data class FactDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("claim") public val claim: FactClaimDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 修改事实 claim 的请求体（`PATCH /api/webui/memory/facts/{claim_id}`）。
 *
 * 只传要改的字段；改动身份字段会让服务端新建一条并让旧 claim 退役。
 */
@Serializable
public data class FactUpdateRequestDto(
    @SerialName("fact_key") public val factKey: String? = null,
    @SerialName("value_text") public val valueText: String? = null,
    @SerialName("polarity") public val polarity: String? = null,
    @SerialName("cardinality") public val cardinality: String? = null,
    @SerialName("stability") public val stability: String? = null,
    @SerialName("profile_section") public val profileSection: String? = null,
    @SerialName("authority") public val authority: String? = null,
    @SerialName("confidence") public val confidence: Double? = null,
    @SerialName("valid_from") public val validFrom: Double? = null,
    @SerialName("valid_to") public val validTo: Double? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("updated_by") public val updatedBy: String? = null,
)

/** 修改事实 claim 的结果（`PATCH /api/webui/memory/facts/{claim_id}`）；`replaced` 为 true 时改用新 claim_id。 */
@Serializable
public data class FactUpdateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("claim") public val claim: FactClaimDto? = null,
    @SerialName("previous_claim_id") public val previousClaimId: String = "",
    @SerialName("replaced") public val replaced: Boolean = false,
    @SerialName("refresh_queued") public val refreshQueued: Boolean = false,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 恢复与撤回事实 claim 共用的请求体（`POST .../restore`、`POST .../retract`）。 */
@Serializable
public data class FactAuditRequestDto(
    @SerialName("reason") public val reason: String? = null,
    @SerialName("requested_by") public val requestedBy: String? = null,
)

/** 聚合检索的一条命中（契约快照 §0 的 MemoryHit）。 */
@Serializable
public data class MemoryAggregateHitDto(
    @SerialName("content") public val content: String = "",
    @SerialName("score") public val score: Double = 0.0,
    @SerialName("type") public val type: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("hash") public val hash: String = "",
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
    @SerialName("episode_id") public val episodeId: String = "",
    @SerialName("title") public val title: String = "",
)

/** 聚合检索（`GET /api/webui/memory/query/aggregate`）；只读预览，不写库。 */
@Serializable
public data class MemoryAggregateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("summary") public val summary: String = "",
    @SerialName("hits") public val hits: List<MemoryAggregateHitDto> = emptyList(),
    @SerialName("filtered") public val filtered: Boolean = false,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 记录检索与记录详情共用的记录形态（契约快照 §0 的 MemoryRecord）。 */
@Serializable
public data class MemoryRecordDto(
    @SerialName("type") public val type: String = "",
    @SerialName("id") public val id: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("source_label") public val sourceLabel: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
)

/** 记录检索响应里的分类计数；键是单数的记录类型名。 */
@Serializable
public data class MemoryRecordSearchCountsDto(
    @SerialName("paragraph") public val paragraph: Int = 0,
    @SerialName("entity") public val entity: Int = 0,
    @SerialName("relation") public val relation: Int = 0,
    @SerialName("fact") public val fact: Int = 0,
    @SerialName("episode") public val episode: Int = 0,
)

/** 记录检索（`GET /api/webui/memory/records/search`）；`counts` 只统计进入 `items` 的记录数。 */
@Serializable
public data class MemoryRecordSearchResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("query") public val query: String = "",
    @SerialName("types") public val types: List<String> = emptyList(),
    @SerialName("include_inactive") public val includeInactive: Boolean = false,
    @SerialName("limit") public val limit: Int = 0,
    @SerialName("count") public val count: Int = 0,
    @SerialName("counts") public val counts: MemoryRecordSearchCountsDto = MemoryRecordSearchCountsDto(),
    @SerialName("items") public val items: List<MemoryRecordDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 记录详情关联的 Episode 摘要。 */
@Serializable
public data class MemoryRecordEpisodeRefDto(
    @SerialName("id") public val id: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("paragraph_count") public val paragraphCount: Int = 0,
    @SerialName("event_time_start") public val eventTimeStart: Double? = null,
    @SerialName("event_time_end") public val eventTimeEnd: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 记录详情关联的人物画像摘要。 */
@Serializable
public data class MemoryRecordProfileRefDto(
    @SerialName("person_id") public val personId: String = "",
    @SerialName("profile_version") public val profileVersion: Int = 0,
    @SerialName("profile_text") public val profileText: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("source_note") public val sourceNote: String = "",
)

/** 记录详情关联的各类记录；同类列表可能已包含记录本身，按 `id` 去重。 */
@Serializable
public data class MemoryRecordRelatedDto(
    @SerialName("paragraphs") public val paragraphs: List<MemoryRecordDto> = emptyList(),
    @SerialName("entities") public val entities: List<MemoryRecordDto> = emptyList(),
    @SerialName("relations") public val relations: List<MemoryRecordDto> = emptyList(),
    @SerialName("facts") public val facts: List<MemoryRecordDto> = emptyList(),
    @SerialName("episodes") public val episodes: List<MemoryRecordEpisodeRefDto> = emptyList(),
    @SerialName("profiles") public val profiles: List<MemoryRecordProfileRefDto> = emptyList(),
)

/** 记录详情响应里的关联计数；键是复数的记录类型名，比检索计数多一个 `profiles`。 */
@Serializable
public data class MemoryRecordRelatedCountsDto(
    @SerialName("paragraphs") public val paragraphs: Int = 0,
    @SerialName("entities") public val entities: Int = 0,
    @SerialName("relations") public val relations: Int = 0,
    @SerialName("facts") public val facts: Int = 0,
    @SerialName("episodes") public val episodes: Int = 0,
    @SerialName("profiles") public val profiles: Int = 0,
)

/** 事实记录的一条证据（契约快照 §1 的 fact_evidence 元素）。 */
@Serializable
public data class MemoryRecordFactEvidenceDto(
    @SerialName("evidence_type") public val evidenceType: String = "",
    @Serializable(with = LenientStringSerializer::class)
    @SerialName("evidence_id")
    public val evidenceId: String = "",
    @SerialName("stance") public val stance: String = "",
    @SerialName("weight") public val weight: Double = 0.0,
    @SerialName("observed_at") public val observedAt: Double? = null,
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
)

/** 事实记录的一次状态迁移（契约快照 §1 的 fact_transitions 元素）。 */
@Serializable
public data class MemoryRecordFactTransitionDto(
    @Serializable(with = LenientStringSerializer::class)
    @SerialName("transition_id")
    public val transitionId: String = "",
    @Serializable(with = LenientNullableStringSerializer::class)
    @SerialName("old_claim_id")
    public val oldClaimId: String? = null,
    @Serializable(with = LenientNullableStringSerializer::class)
    @SerialName("new_claim_id")
    public val newClaimId: String? = null,
    @SerialName("transition_type") public val transitionType: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("evidence_type") public val evidenceType: String? = null,
    @Serializable(with = LenientNullableStringSerializer::class)
    @SerialName("evidence_id")
    public val evidenceId: String? = null,
    @SerialName("created_at") public val createdAt: Double? = null,
)

/** 图谱投影任务的一行（契约快照 §1 的 projection.graph_jobs 元素）。 */
@Serializable
public data class MemoryRecordGraphJobDto(
    @SerialName("relation_hash") public val relationHash: String = "",
    @SerialName("desired_active") public val desiredActive: Int = 0,
    @SerialName("status") public val status: String = "",
    @SerialName("attempt_count") public val attemptCount: Int = 0,
    @SerialName("last_error") public val lastError: String? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 记录的图谱投影状态。 */
@Serializable
public data class MemoryRecordProjectionDto(
    @SerialName("graph_jobs") public val graphJobs: List<MemoryRecordGraphJobDto> = emptyList(),
    @SerialName("graph_pending_count") public val graphPendingCount: Int = 0,
)

/**
 * 记录详情（`GET /api/webui/memory/records/{record_type}/{record_id}`）。
 *
 * `available_actions` 是服务端算出的可执行动作集合，客户端不再自行推断。
 */
@Serializable
public data class MemoryRecordDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("record") public val record: MemoryRecordDto? = null,
    @SerialName("related") public val related: MemoryRecordRelatedDto = MemoryRecordRelatedDto(),
    @SerialName("counts") public val counts: MemoryRecordRelatedCountsDto = MemoryRecordRelatedCountsDto(),
    @SerialName("fact_evidence") public val factEvidence: List<MemoryRecordFactEvidenceDto> = emptyList(),
    @SerialName("fact_transitions") public val factTransitions: List<MemoryRecordFactTransitionDto> = emptyList(),
    @SerialName("projection") public val projection: MemoryRecordProjectionDto = MemoryRecordProjectionDto(),
    @SerialName("available_actions") public val availableActions: List<String> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 时间线所属的聊天流。 */
@Serializable
public data class MemoryTimelineChatDto(
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("platform") public val platform: String? = null,
    @SerialName("group_id") public val groupId: String? = null,
    @SerialName("user_id") public val userId: String? = null,
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("is_group") public val isGroup: Boolean = false,
)

/** 时间线的请求范围回显与实际范围。 */
@Serializable
public data class MemoryTimelineRangeDto(
    @SerialName("time_start") public val timeStart: Double? = null,
    @SerialName("time_end") public val timeEnd: Double? = null,
    @SerialName("min_time") public val minTime: Double? = null,
    @SerialName("max_time") public val maxTime: Double? = null,
)

/** 时间线事件的跳转目标。 */
@Serializable
public data class MemoryTimelineJumpTargetDto(
    @SerialName("tab") public val tab: String = "",
    @SerialName("params") public val params: JsonObject = JsonObject(emptyMap()),
)

/** 时间线的一条事件（契约快照 §1 的 items 元素）。 */
@Serializable
public data class MemoryTimelineEventDto(
    @SerialName("event_id") public val eventId: String = "",
    @SerialName("event_type") public val eventType: String = "",
    @SerialName("category") public val category: String = "",
    @SerialName("occurred_at") public val occurredAt: Double? = null,
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("object_count") public val objectCount: Int = 1,
    @SerialName("key_id") public val keyId: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("attribution") public val attribution: String = "",
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
    @SerialName("jump_target") public val jumpTarget: MemoryTimelineJumpTargetDto = MemoryTimelineJumpTargetDto(),
)

/** 时间线的汇总；`by_type` 同时按 category 与 event_type 计数。 */
@Serializable
public data class MemoryTimelineSummaryDto(
    @SerialName("total") public val total: Int = 0,
    @SerialName("by_type") public val byType: Map<String, Int> = emptyMap(),
)

/** 记忆时间线（`GET /api/webui/memory/timeline`）；事件按 `occurred_at` 倒序。 */
@Serializable
public data class MemoryTimelineResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("chat") public val chat: MemoryTimelineChatDto = MemoryTimelineChatDto(),
    @SerialName("range") public val range: MemoryTimelineRangeDto = MemoryTimelineRangeDto(),
    @SerialName("items") public val items: List<MemoryTimelineEventDto> = emptyList(),
    @SerialName("summary") public val summary: MemoryTimelineSummaryDto = MemoryTimelineSummaryDto(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 一条记忆来源（`GET /api/webui/memory/sources` 的 items 元素）。 */
@Serializable
public data class MemorySourceItemDto(
    @SerialName("source") public val source: String = "",
    @SerialName("count") public val count: Int = 0,
    @SerialName("last_updated") public val lastUpdated: Double? = null,
    @SerialName("episode_rebuild_blocked") public val episodeRebuildBlocked: Boolean = false,
    @SerialName("paragraph_count") public val paragraphCount: Int = 0,
    @SerialName("source_kind") public val sourceKind: String = "",
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_name") public val personName: String = "",
)

/** 来源列表（`GET /api/webui/memory/sources`）；没有请求参数。 */
@Serializable
public data class MemorySourceListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemorySourceItemDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 批量删除来源的请求体（`POST /api/webui/memory/sources/batch-delete`）；空列表表示什么都不做。 */
@Serializable
public data class SourceBatchDeleteRequestDto(
    @SerialName("sources") public val sources: List<String> = emptyList(),
)

/** 删除单个来源的请求体（`POST /api/webui/memory/sources/delete`）。 */
@Serializable
public data class SourceDeleteRequestDto(
    @SerialName("source") public val source: String,
)

/** 删除回执里的计数；`requested_sources` 与 `matched_sources` 只在请求带了来源时出现。 */
@Serializable
public data class MemoryRecordDeleteCountsDto(
    @SerialName("entities") public val entities: Int = 0,
    @SerialName("relations") public val relations: Int = 0,
    @SerialName("paragraphs") public val paragraphs: Int = 0,
    @SerialName("sources") public val sources: Int = 0,
    @SerialName("requested_sources") public val requestedSources: Int? = null,
    @SerialName("matched_sources") public val matchedSources: Int? = null,
)

/**
 * 删除来源后的导入清单失效结果。
 *
 * 长期记忆组件没有启用导入管理器时，整个 `manifest_invalidation` 缺失。
 */
@Serializable
public data class MemoryRecordManifestInvalidationDto(
    @SerialName("success") public val success: Boolean = false,
    @SerialName("sources") public val sources: List<String> = emptyList(),
    @SerialName("error") public val error: String = "",
)

/**
 * 删除回执（契约快照 §0 的 DeleteResult）。
 *
 * 来源删除与画像证据纠错共用这个形态；`success` 为 false 时 `message` 承接服务端的 `error` 文本。
 */
@Serializable
public data class MemoryRecordDeleteResultDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("mode") public val mode: String = "",
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("counts") public val counts: MemoryRecordDeleteCountsDto = MemoryRecordDeleteCountsDto(),
    @SerialName("sources") public val sources: List<String> = emptyList(),
    @SerialName("deleted_count") public val deletedCount: Int = 0,
    @SerialName("deleted_entity_count") public val deletedEntityCount: Int = 0,
    @SerialName("deleted_relation_count") public val deletedRelationCount: Int = 0,
    @SerialName("deleted_paragraph_count") public val deletedParagraphCount: Int = 0,
    @SerialName("deleted_source_count") public val deletedSourceCount: Int = 0,
    @SerialName("deleted_vector_count") public val deletedVectorCount: Int = 0,
    @SerialName("requested_source_count") public val requestedSourceCount: Int = 0,
    @SerialName("matched_source_count") public val matchedSourceCount: Int = 0,
    @SerialName("manifest_invalidation") public val manifestInvalidation: MemoryRecordManifestInvalidationDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 画像列表里的一条手工覆盖记录。 */
@Serializable
public data class MemoryManualOverrideDto(
    @SerialName("override_text") public val overrideText: String = "",
    @SerialName("updated_by") public val updatedBy: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 人物画像列表的一条（契约快照 §5 的 items 元素）。 */
@Serializable
public data class MemoryProfileItemDto(
    @SerialName("person_id") public val personId: String = "",
    @SerialName("profile_version") public val profileVersion: Int = 0,
    @SerialName("profile_text") public val profileText: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("expires_at") public val expiresAt: Double? = null,
    @SerialName("source_note") public val sourceNote: String = "",
    @SerialName("has_manual_override") public val hasManualOverride: Boolean = false,
    @SerialName("manual_override") public val manualOverride: MemoryManualOverrideDto? = null,
    @SerialName("person_name") public val personName: String = "",
    @SerialName("user_nickname") public val userNickname: String = "",
    @SerialName("group_cardname_list") public val groupCardnameList: List<String> = emptyList(),
)

/** 人物画像列表（`GET /api/webui/memory/profiles`）；`profile_text` 是未截断的全文。 */
@Serializable
public data class MemoryProfileListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryProfileItemDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 写入手工画像覆盖的请求体（`POST /api/webui/memory/profiles/override`）；空串文本会覆盖成空文本。 */
@Serializable
public data class ProfileOverrideRequestDto(
    @SerialName("person_id") public val personId: String,
    @SerialName("override_text") public val overrideText: String = "",
    @SerialName("updated_by") public val updatedBy: String? = null,
    @SerialName("source") public val source: String? = null,
)

/** 一条手工画像覆盖记录。 */
@Serializable
public data class ProfileOverrideDto(
    @SerialName("person_id") public val personId: String = "",
    @SerialName("override_text") public val overrideText: String = "",
    @SerialName("updated_by") public val updatedBy: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 写入或替换手工画像覆盖的结果。 */
@Serializable
public data class ProfileOverrideResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("override") public val override: ProfileOverrideDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 删除手工画像覆盖的结果（`DELETE /api/webui/memory/profiles/override/{person_id}`）；本来没有覆盖时 `success` 为 false。 */
@Serializable
public data class ProfileOverrideDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("deleted") public val deleted: Boolean = false,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 待确认的不确定事实候选。 */
@Serializable
public data class ProfileUncertainCandidateDto(
    @SerialName("claim_id") public val claimId: String = "",
    @SerialName("text") public val text: String = "",
)

/** 人物画像查询结果（`GET /api/webui/memory/profiles/query`）；`profile_text` 已并入手工覆盖。 */
@Serializable
public data class ProfileQueryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_name") public val personName: String = "",
    @SerialName("from_cache") public val fromCache: Boolean = false,
    @SerialName("evidence_unchanged") public val evidenceUnchanged: Boolean = false,
    @SerialName("snapshot_id") public val snapshotId: Long = 0,
    @SerialName("profile_version") public val profileVersion: Int = 0,
    @SerialName("profile_text") public val profileText: String = "",
    @SerialName("auto_profile_text") public val autoProfileText: String = "",
    @SerialName("has_manual_override") public val hasManualOverride: Boolean = false,
    @SerialName("manual_override_text") public val manualOverrideText: String = "",
    @SerialName("override_updated_at") public val overrideUpdatedAt: Double? = null,
    @SerialName("override_updated_by") public val overrideUpdatedBy: String = "",
    @SerialName("profile_source") public val profileSource: String = "",
    @SerialName("aliases") public val aliases: List<String> = emptyList(),
    @SerialName("evidence_ids") public val evidenceIds: List<String> = emptyList(),
    @SerialName("fact_claim_ids") public val factClaimIds: List<String> = emptyList(),
    @SerialName("relation_edges") public val relationEdges: List<JsonObject> = emptyList(),
    @SerialName("vector_evidence") public val vectorEvidence: List<JsonObject> = emptyList(),
    @SerialName("evidence_fingerprint") public val evidenceFingerprint: String = "",
    @SerialName("expires_at") public val expiresAt: Double? = null,
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("source_note") public val sourceNote: String = "",
    @SerialName("uncertain_fact_count") public val uncertainFactCount: Int = 0,
    @SerialName("uncertain_candidates") public val uncertainCandidates: List<ProfileUncertainCandidateDto> = emptyList(),
    @SerialName("feedback_refresh_request") public val feedbackRefreshRequest: JsonObject? = null,
    @SerialName("feedback_refresh_failed") public val feedbackRefreshFailed: Boolean = false,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 画像搜索回显的查询条件。 */
@Serializable
public data class ProfileSearchQueryDto(
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_keyword") public val personKeyword: String = "",
    @SerialName("platform") public val platform: String = "",
    @SerialName("user_id") public val userId: String = "",
)

/** 画像搜索结果（`GET /api/webui/memory/profiles/search`）；服务端先取前 200 条再在内存里过滤。 */
@Serializable
public data class ProfileSearchResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryProfileItemDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("query") public val query: ProfileSearchQueryDto = ProfileSearchQueryDto(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 别名覆盖记录；服务端只保证审计字段，其余字段忽略。 */
@Serializable
public data class ProfileAliasOverrideDto(
    @SerialName("updated_by") public val updatedBy: String = "",
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 人物别名体系（`GET /api/webui/memory/profiles/{person_id}/aliases`）。 */
@Serializable
public data class ProfileAliasesResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("primary_name") public val primaryName: String = "",
    @SerialName("derived_aliases") public val derivedAliases: List<String> = emptyList(),
    @SerialName("suggested_aliases") public val suggestedAliases: List<String> = emptyList(),
    @SerialName("manual_aliases") public val manualAliases: List<String> = emptyList(),
    @SerialName("effective_aliases") public val effectiveAliases: List<String> = emptyList(),
    @SerialName("has_override") public val hasOverride: Boolean = false,
    @SerialName("memory_traits") public val memoryTraits: List<String> = emptyList(),
    @SerialName("override") public val override: ProfileAliasOverrideDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 整体替换人工别名集合的请求体（`PUT /api/webui/memory/profiles/{person_id}/aliases`）；空数组由服务端以 422 拒绝。 */
@Serializable
public data class ProfileAliasesWriteRequestDto(
    @SerialName("aliases") public val aliases: List<String>,
    @SerialName("updated_by") public val updatedBy: String? = null,
    @SerialName("source") public val source: String? = null,
)

/** 写入人工别名集合的结果；返回里已经带了写入后的别名全貌。 */
@Serializable
public data class ProfileAliasesWriteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("override") public val override: ProfileAliasOverrideDto? = null,
    @SerialName("refresh_queued") public val refreshQueued: Boolean = false,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("primary_name") public val primaryName: String = "",
    @SerialName("derived_aliases") public val derivedAliases: List<String> = emptyList(),
    @SerialName("suggested_aliases") public val suggestedAliases: List<String> = emptyList(),
    @SerialName("manual_aliases") public val manualAliases: List<String> = emptyList(),
    @SerialName("effective_aliases") public val effectiveAliases: List<String> = emptyList(),
    @SerialName("has_override") public val hasOverride: Boolean = false,
    @SerialName("memory_traits") public val memoryTraits: List<String> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 删除人工别名覆盖的结果；返回里已经带了删除后的别名全貌。 */
@Serializable
public data class ProfileAliasesDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("deleted") public val deleted: Boolean = false,
    @SerialName("refresh_queued") public val refreshQueued: Boolean = false,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("primary_name") public val primaryName: String = "",
    @SerialName("derived_aliases") public val derivedAliases: List<String> = emptyList(),
    @SerialName("suggested_aliases") public val suggestedAliases: List<String> = emptyList(),
    @SerialName("manual_aliases") public val manualAliases: List<String> = emptyList(),
    @SerialName("effective_aliases") public val effectiveAliases: List<String> = emptyList(),
    @SerialName("has_override") public val hasOverride: Boolean = false,
    @SerialName("memory_traits") public val memoryTraits: List<String> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 画像证据的一条（契约快照 §5 的 evidence 元素）。 */
@Serializable
public data class ProfileEvidenceItemDto(
    @SerialName("evidence_key") public val evidenceKey: String = "",
    @SerialName("evidence_type") public val evidenceType: String = "",
    @SerialName("hash") public val hash: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("source_type") public val sourceType: String = "",
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
    @SerialName("score") public val score: Double? = null,
    @SerialName("confidence") public val confidence: Double? = null,
    @SerialName("correction_mode") public val correctionMode: String = "",
    @SerialName("deletable") public val deletable: Boolean = false,
    @SerialName("not_deletable_reason") public val notDeletableReason: String = "",
    @SerialName("raw") public val raw: JsonObject = JsonObject(emptyMap()),
)

/**
 * 画像证据清单（`GET /api/webui/memory/profiles/{person_id}/evidence`）。
 *
 * `evidence_count` 是去重后的总数，可能大于 `evidence` 的长度（后者受 `limit` 截断）。
 */
@Serializable
public data class ProfileEvidenceResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_name") public val personName: String = "",
    @SerialName("profile_text") public val profileText: String = "",
    @SerialName("auto_profile_text") public val autoProfileText: String = "",
    @SerialName("profile_version") public val profileVersion: Int = 0,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("expires_at") public val expiresAt: Double? = null,
    @SerialName("profile_source") public val profileSource: String = "",
    @SerialName("has_manual_override") public val hasManualOverride: Boolean = false,
    @SerialName("manual_override_text") public val manualOverrideText: String = "",
    @SerialName("evidence") public val evidence: List<ProfileEvidenceItemDto> = emptyList(),
    @SerialName("evidence_count") public val evidenceCount: Int = 0,
    @SerialName("uncertain_fact_count") public val uncertainFactCount: Int = 0,
    @SerialName("raw_profile") public val rawProfile: JsonObject? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 判定画像证据为错误的请求体（`POST /api/webui/memory/profiles/{person_id}/evidence/correct`）。 */
@Serializable
public data class ProfileEvidenceCorrectRequestDto(
    @SerialName("evidence_type") public val evidenceType: String,
    @SerialName("hash") public val hash: String,
    @SerialName("requested_by") public val requestedBy: String? = null,
    @SerialName("reason") public val reason: String? = null,
    @SerialName("refresh") public val refresh: Boolean? = null,
    @SerialName("limit") public val limit: Int? = null,
)

/** 判定画像证据为错误的结果；`success` 反映删除是否成功，刷新失败不会翻转它。 */
@Serializable
public data class ProfileEvidenceCorrectResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("evidence") public val evidence: ProfileEvidenceItemDto? = null,
    @SerialName("delete_result") public val deleteResult: MemoryRecordDeleteResultDto? = null,
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("refreshed_profile") public val refreshedProfile: JsonObject? = null,
    @SerialName("refreshed_evidence") public val refreshedEvidence: ProfileEvidenceResponseDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 反馈纠错任务的影响面计数。 */
@Serializable
public data class FeedbackAffectedCountsDto(
    @SerialName("relations") public val relations: Int = 0,
    @SerialName("stale_paragraphs") public val staleParagraphs: Int = 0,
    @SerialName("episode_sources") public val episodeSources: Int = 0,
    @SerialName("profile_person_ids") public val profilePersonIds: Int = 0,
    @SerialName("correction_paragraphs") public val correctionParagraphs: Int = 0,
    @SerialName("corrected_relations") public val correctedRelations: Int = 0,
)

/** 反馈纠错任务列表的一条（契约快照 §6 的 items 元素）；`task_status` 取值未穷举，保留原文。 */
@Serializable
public data class FeedbackCorrectionItemDto(
    @SerialName("task_id") public val taskId: Long = 0,
    @SerialName("query_tool_id") public val queryToolId: String = "",
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("query_text") public val queryText: String = "",
    @SerialName("query_timestamp") public val queryTimestamp: Double? = null,
    @SerialName("task_status") public val taskStatus: String = "",
    @SerialName("decision") public val decision: String = "",
    @SerialName("decision_confidence") public val decisionConfidence: Double = 0.0,
    @SerialName("feedback_message_count") public val feedbackMessageCount: Int = 0,
    @SerialName("rollback_status") public val rollbackStatus: String = "",
    @SerialName("affected_counts") public val affectedCounts: FeedbackAffectedCountsDto = FeedbackAffectedCountsDto(),
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** 反馈纠错任务列表（`GET /api/webui/memory/feedback-corrections`）。 */
@Serializable
public data class FeedbackCorrectionListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<FeedbackCorrectionItemDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 回退计划的影响面计数。 */
@Serializable
public data class FeedbackRollbackAffectedCountsDto(
    @SerialName("forgotten_relations") public val forgottenRelations: Int = 0,
    @SerialName("corrected_relations") public val correctedRelations: Int = 0,
    @SerialName("correction_paragraphs") public val correctionParagraphs: Int = 0,
    @SerialName("stale_marks") public val staleMarks: Int = 0,
    @SerialName("episode_sources") public val episodeSources: Int = 0,
    @SerialName("profile_person_ids") public val profilePersonIds: Int = 0,
)

/** 反馈纠错任务的回退计划摘要。 */
@Serializable
public data class FeedbackRollbackPlanSummaryDto(
    @SerialName("forgotten_relations") public val forgottenRelations: List<String> = emptyList(),
    @SerialName("corrected_write") public val correctedWrite: JsonObject? = null,
    @SerialName("stale_marks") public val staleMarks: List<JsonObject> = emptyList(),
    @SerialName("episode_sources") public val episodeSources: List<String> = emptyList(),
    @SerialName("profile_person_ids") public val profilePersonIds: List<String> = emptyList(),
    @SerialName("affected_counts") public val affectedCounts: FeedbackRollbackAffectedCountsDto = FeedbackRollbackAffectedCountsDto(),
)

/** 反馈纠错任务的一条动作日志。 */
@Serializable
public data class FeedbackActionLogDto(
    @SerialName("action_type") public val actionType: String = "",
    @SerialName("target_hash") public val targetHash: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
)

/** 反馈纠错任务的详情（`GET /api/webui/memory/feedback-corrections/{task_id}` 的 task）。 */
@Serializable
public data class FeedbackCorrectionDetailDto(
    @SerialName("task_id") public val taskId: Long = 0,
    @SerialName("query_tool_id") public val queryToolId: String = "",
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("query_text") public val queryText: String = "",
    @SerialName("query_timestamp") public val queryTimestamp: Double? = null,
    @SerialName("task_status") public val taskStatus: String = "",
    @SerialName("decision") public val decision: String = "",
    @SerialName("decision_confidence") public val decisionConfidence: Double = 0.0,
    @SerialName("feedback_message_count") public val feedbackMessageCount: Int = 0,
    @SerialName("rollback_status") public val rollbackStatus: String = "",
    @SerialName("affected_counts") public val affectedCounts: FeedbackAffectedCountsDto = FeedbackAffectedCountsDto(),
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("query_snapshot") public val querySnapshot: JsonObject? = null,
    @SerialName("decision_payload") public val decisionPayload: JsonObject? = null,
    @SerialName("rollback_plan_summary") public val rollbackPlanSummary: FeedbackRollbackPlanSummaryDto? = null,
    @SerialName("rollback_result") public val rollbackResult: FeedbackRollbackResultDto? = null,
    @SerialName("rollback_error") public val rollbackError: String = "",
    @SerialName("rollback_requested_by") public val rollbackRequestedBy: String = "",
    @SerialName("rollback_reason") public val rollbackReason: String = "",
    @SerialName("rollback_requested_at") public val rollbackRequestedAt: Double? = null,
    @SerialName("rolled_back_at") public val rolledBackAt: Double? = null,
    @SerialName("action_logs") public val actionLogs: List<FeedbackActionLogDto> = emptyList(),
)

/** 反馈纠错任务详情（`GET /api/webui/memory/feedback-corrections/{task_id}`）；任务不存在时是 200 加业务失败。 */
@Serializable
public data class FeedbackCorrectionDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("task") public val task: FeedbackCorrectionDetailDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 反馈纠错任务回退的执行结果。 */
@Serializable
public data class FeedbackRollbackResultDto(
    @SerialName("task_id") public val taskId: Long = 0,
    @SerialName("query_tool_id") public val queryToolId: String = "",
    @SerialName("restored_relation_hashes") public val restoredRelationHashes: List<String> = emptyList(),
    @SerialName("reverted_corrected_relation_hashes") public val revertedCorrectedRelationHashes: List<String> = emptyList(),
    @SerialName("deleted_correction_paragraph_hashes") public val deletedCorrectionParagraphHashes: List<String> = emptyList(),
    @SerialName("cleared_stale_mark_count") public val clearedStaleMarkCount: Int = 0,
    @SerialName("episode_sources_queued") public val episodeSourcesQueued: List<String> = emptyList(),
    @SerialName("profile_person_ids_queued") public val profilePersonIdsQueued: List<String> = emptyList(),
    @SerialName("warnings") public val warnings: List<String> = emptyList(),
)

/** 审计类请求体（事实恢复/撤回、反馈回退、计划回退共用）；留空表示使用服务端默认值。 */
@Serializable
public data class MemoryAuditRequestDto(
    @SerialName("reason") public val reason: String? = null,
    @SerialName("requested_by") public val requestedBy: String? = null,
)

/** 回退反馈纠错任务的结果（`POST /api/webui/memory/feedback-corrections/{task_id}/rollback`）。 */
@Serializable
public data class FeedbackRollbackResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("already_rolled_back") public val alreadyRolledBack: Boolean = false,
    @SerialName("result") public val result: FeedbackRollbackResultDto? = null,
    @SerialName("task") public val task: FeedbackCorrectionDetailDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 修改计划列表的一条摘要。 */
@Serializable
public data class MemoryCorrectionPlanSummaryDto(
    @SerialName("plan_id") public val planId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("scope") public val scope: String = "",
    @SerialName("request_text") public val requestText: String = "",
    @SerialName("target_person_id") public val targetPersonId: String = "",
    @SerialName("target_chat_id") public val targetChatId: String = "",
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("requested_by") public val requestedBy: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("executed_at") public val executedAt: Double? = null,
)

/** 修改计划列表（`GET /api/webui/memory/corrections/plans` 与 `GET /api/webui/memory/fuzzy-modify/plans`）。 */
@Serializable
public data class MemoryCorrectionPlanListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryCorrectionPlanSummaryDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 修改计划的一项操作（契约快照 §7 的 plan.operations 元素）。
 *
 * 操作有三种形态（标记旧记忆失效、写入新记忆、刷新人物画像），这里合在一个 DTO 里，按 `action` 取用相应字段。
 */
@Serializable
public data class MemoryCorrectionOperationDto(
    @SerialName("action") public val action: String = "",
    @SerialName("candidate_id") public val candidateId: String? = null,
    @SerialName("target_type") public val targetType: String? = null,
    @SerialName("hash") public val hash: String? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("valid_to") public val validTo: Double? = null,
    @SerialName("text") public val text: String? = null,
    @SerialName("source_type") public val sourceType: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("person_ids") public val personIds: List<String> = emptyList(),
    @SerialName("participants") public val participants: List<String> = emptyList(),
    @SerialName("tags") public val tags: List<String> = emptyList(),
    @SerialName("relations") public val relations: List<JsonObject> = emptyList(),
    @SerialName("valid_from") public val validFrom: Double? = null,
    @SerialName("person_id") public val personId: String? = null,
)

/** 修改计划里的操作集合与其风险等级。 */
@Serializable
public data class MemoryCorrectionPlanBodyDto(
    @SerialName("scope") public val scope: String = "",
    @SerialName("request_text") public val requestText: String = "",
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("risk_level") public val riskLevel: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("operations") public val operations: List<MemoryCorrectionOperationDto> = emptyList(),
)

/** 召回候选记忆的一条。 */
@Serializable
public data class MemoryCorrectionCandidateDto(
    @SerialName("candidate_id") public val candidateId: String = "",
    @SerialName("target_type") public val targetType: String = "",
    @SerialName("evidence_type") public val evidenceType: String = "",
    @SerialName("hash") public val hash: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
    @SerialName("score") public val score: Double? = null,
)

/** 级联影响预览的计数。 */
@Serializable
public data class MemoryCorrectionCascadeCountsDto(
    @SerialName("relations") public val relations: Int = 0,
    @SerialName("relations_mark_inactive") public val relationsMarkInactive: Int = 0,
    @SerialName("relations_mark_stale_evidence") public val relationsMarkStaleEvidence: Int = 0,
    @SerialName("relations_skipped_protected") public val relationsSkippedProtected: Int = 0,
    @SerialName("entities") public val entities: Int = 0,
)

/** 级联影响预览；`relations` 与 `entities` 的元素结构服务端未固定，按 JSON 对象保留。 */
@Serializable
public data class MemoryCorrectionCascadePreviewDto(
    @SerialName("relations") public val relations: List<JsonObject> = emptyList(),
    @SerialName("entities") public val entities: List<JsonObject> = emptyList(),
    @SerialName("counts") public val counts: MemoryCorrectionCascadeCountsDto = MemoryCorrectionCascadeCountsDto(),
)

/** 修改计划的预览内容。 */
@Serializable
public data class MemoryCorrectionPreviewDto(
    @SerialName("request_text") public val requestText: String = "",
    @SerialName("scope") public val scope: String = "",
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_keyword") public val personKeyword: String = "",
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("candidates") public val candidates: List<MemoryCorrectionCandidateDto> = emptyList(),
    @SerialName("operations") public val operations: List<MemoryCorrectionOperationDto> = emptyList(),
    @SerialName("cascade_preview") public val cascadePreview: MemoryCorrectionCascadePreviewDto = MemoryCorrectionCascadePreviewDto(),
    @SerialName("requires_confirmation") public val requiresConfirmation: Boolean = true,
    @SerialName("confirm_threshold") public val confirmThreshold: Double = 0.0,
    @SerialName("reason") public val reason: String = "",
)

/** 修改计划的完整记录。 */
@Serializable
public data class MemoryCorrectionPlanDto(
    @SerialName("plan_id") public val planId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("scope") public val scope: String = "",
    @SerialName("request_text") public val requestText: String = "",
    @SerialName("target_person_id") public val targetPersonId: String = "",
    @SerialName("target_chat_id") public val targetChatId: String = "",
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("plan") public val plan: MemoryCorrectionPlanBodyDto? = null,
    @SerialName("preview") public val preview: MemoryCorrectionPreviewDto? = null,
    @SerialName("execution") public val execution: MemoryCorrectionExecutionDto? = null,
    @SerialName("requires_confirmation") public val requiresConfirmation: Boolean = true,
    @SerialName("requested_by") public val requestedBy: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("executed_at") public val executedAt: Double? = null,
)

/** 修改计划详情（`GET /api/webui/memory/corrections/plans/{plan_id}` 与 `.../fuzzy-modify/plans/{plan_id}`）。 */
@Serializable
public data class MemoryCorrectionPlanDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("plan") public val plan: MemoryCorrectionPlanDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 执行修改计划的请求体（`POST .../corrections/execute` 与 `POST .../fuzzy-modify/execute`）。 */
@Serializable
public data class MemoryCorrectionExecuteRequestDto(
    @SerialName("plan_id") public val planId: String,
    @SerialName("confirmed") public val confirmed: Boolean? = null,
    @SerialName("requested_by") public val requestedBy: String? = null,
    @SerialName("reason") public val reason: String? = null,
)

/** 执行尝试的过程记录。 */
@Serializable
public data class MemoryCorrectionAttemptDto(
    @SerialName("status") public val status: String = "",
    @SerialName("started_at") public val startedAt: Double? = null,
    @SerialName("finished_at") public val finishedAt: Double? = null,
    @SerialName("requested_by") public val requestedBy: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("recovered_from_stale_executing") public val recoveredFromStaleExecuting: Boolean = false,
)

/** 一次写入操作的执行结果。 */
@Serializable
public data class MemoryCorrectionIngestResultDto(
    @SerialName("operation") public val operation: JsonObject = JsonObject(emptyMap()),
    @SerialName("result") public val result: JsonObject = JsonObject(emptyMap()),
)

/** 执行修改计划的结果。 */
@Serializable
public data class MemoryCorrectionExecutionDto(
    @SerialName("success") public val success: Boolean = false,
    @SerialName("stored_ids") public val storedIds: List<String> = emptyList(),
    @SerialName("ingest_results") public val ingestResults: List<MemoryCorrectionIngestResultDto> = emptyList(),
    @SerialName("superseded_targets") public val supersededTargets: List<JsonObject> = emptyList(),
    @SerialName("refreshed_profiles") public val refreshedProfiles: List<JsonObject> = emptyList(),
    @SerialName("changed_at") public val changedAt: Double? = null,
    @SerialName("changed_by") public val changedBy: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("error") public val error: String = "",
    @SerialName("attempt") public val attempt: MemoryCorrectionAttemptDto? = null,
)

/** 执行修改计划的结果（`POST .../corrections/execute` 与 `POST .../fuzzy-modify/execute`）。 */
@Serializable
public data class MemoryCorrectionExecuteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("plan") public val plan: MemoryCorrectionPlanDto? = null,
    @SerialName("execution") public val execution: MemoryCorrectionExecutionDto? = null,
    @SerialName("requires_confirmation") public val requiresConfirmation: Boolean? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 预览修改计划的请求体（`POST .../corrections/preview` 与 `POST .../fuzzy-modify/preview`）。
 *
 * 预览会把计划写入服务端并返回 `plan_id`；给出 `targets` 时不再做候选召回。
 */
@Serializable
public data class MemoryCorrectionPreviewRequestDto(
    @SerialName("request_text") public val requestText: String,
    @SerialName("targets") public val targets: List<MemoryCorrectionTargetDto>? = null,
    @SerialName("scope") public val scope: String? = null,
    @SerialName("person_id") public val personId: String? = null,
    @SerialName("person_keyword") public val personKeyword: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("limit") public val limit: Int? = null,
    @SerialName("requested_by") public val requestedBy: String? = null,
    @SerialName("reason") public val reason: String? = null,
)

/** 精确指定的修改目标（`type` 取 `paragraph` 或 `relation`）。 */
@Serializable
public data class MemoryCorrectionTargetDto(
    @SerialName("type") public val type: String,
    @SerialName("id") public val id: String,
)

/** 预览修改计划的结果（`POST .../corrections/preview` 与 `POST .../fuzzy-modify/preview`）。 */
@Serializable
public data class MemoryCorrectionPreviewResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("plan_id") public val planId: String = "",
    @SerialName("plan") public val plan: MemoryCorrectionPlanDto? = null,
    @SerialName("preview") public val preview: MemoryCorrectionPreviewDto? = null,
    @SerialName("requires_confirmation") public val requiresConfirmation: Boolean = true,
    @SerialName("candidates") public val candidates: List<JsonObject>? = null,
    @SerialName("raw_plan") public val rawPlan: JsonObject? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 回退时的目标恢复结果。 */
@Serializable
public data class MemoryCorrectionRestoredTargetDto(
    @SerialName("target_type") public val targetType: String = "",
    @SerialName("hash") public val hash: String = "",
    @SerialName("cascade_from") public val cascadeFrom: String = "",
)

/** 回退时的目标恢复失败。 */
@Serializable
public data class MemoryCorrectionRestoreFailureDto(
    @SerialName("target_type") public val targetType: String = "",
    @SerialName("hash") public val hash: String = "",
    @SerialName("error") public val error: String = "",
)

/** 回退修改计划的结果。 */
@Serializable
public data class MemoryCorrectionRollbackResultDto(
    @SerialName("success") public val success: Boolean = false,
    @SerialName("stored_ids_deleted") public val storedIdsDeleted: List<String> = emptyList(),
    @SerialName("new_relations_deactivated") public val newRelationsDeactivated: List<String> = emptyList(),
    @SerialName("restored_targets") public val restoredTargets: List<MemoryCorrectionRestoredTargetDto> = emptyList(),
    @SerialName("restore_failures") public val restoreFailures: List<MemoryCorrectionRestoreFailureDto> = emptyList(),
    @SerialName("stale_marks_deleted") public val staleMarksDeleted: List<JsonObject> = emptyList(),
    @SerialName("stale_marks_restored") public val staleMarksRestored: List<JsonObject> = emptyList(),
    @SerialName("stale_marks_skipped") public val staleMarksSkipped: List<JsonObject> = emptyList(),
    @SerialName("restored_image_link_count") public val restoredImageLinkCount: Int = 0,
    @SerialName("items") public val items: List<JsonObject> = emptyList(),
    @SerialName("requested_by") public val requestedBy: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("profile_refresh_person_ids") public val profileRefreshPersonIds: List<String> = emptyList(),
)

/** 回退修改计划的结果（`POST .../corrections/plans/{plan_id}/rollback` 与 `.../fuzzy-modify/...`）。 */
@Serializable
public data class MemoryCorrectionPlanRollbackResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("plan") public val plan: MemoryCorrectionPlanDto? = null,
    @SerialName("rollback") public val rollback: MemoryCorrectionRollbackResultDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

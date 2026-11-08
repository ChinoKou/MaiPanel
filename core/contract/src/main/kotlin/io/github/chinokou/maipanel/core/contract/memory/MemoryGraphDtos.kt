package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/*
 * 记忆域第二组的 DTO（docs/ARCHITECTURE.md §2 第 6 条；契约快照 `memory.md` 第 2、4、8、9、10、11 节）。
 *
 * 全部响应都带 `success` 字段；业务失败时服务端返回 HTTP 200 加 `success:false`，原因写在 `error`，
 * 部分端点写在 `detail`。各响应 DTO 实现 `SuccessEnvelope`，并把服务端的原因接到信封的 `message` 上，
 * 请求管线据此生成 `ApiError.Business`。时间字段一律是 UTC epoch 秒（浮点），DTO 保留原值，长文本不截断；
 * 审计行、投影与清理明细等内部结构服务端不保证稳定，按 JSON 对象保留。
 */

// ---------------------------------------------------------------- 第 2 节：记忆图谱

/** 整张知识图谱的快照（`GET /api/webui/memory/graph`）；`nodes` 受 `limit` 截断，[totalNodes] 是全量节点数。 */
@Serializable
public data class MemoryGraphResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("nodes") public val nodes: List<MemoryGraphNodeDto> = emptyList(),
    @SerialName("edges") public val edges: List<MemoryGraphEdgeDto> = emptyList(),
    @SerialName("total_nodes") public val totalNodes: Int = 0,
    @SerialName("total_edges") public val totalEdges: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 图谱节点；[attributes] 是图存储上的节点属性，服务端不保证字段集稳定。 */
@Serializable
public data class MemoryGraphNodeDto(
    @SerialName("id") public val id: String = "",
    @SerialName("name") public val name: String = "",
    @SerialName("attributes") public val attributes: JsonObject = JsonObject(emptyMap()),
)

/** 图谱边摘要；[weight] 是图邻接的权重，关系置信度按 [relationHashes] 到关系详情里取。 */
@Serializable
public data class MemoryGraphEdgeDto(
    @SerialName("source") public val source: String = "",
    @SerialName("target") public val target: String = "",
    @SerialName("weight") public val weight: Double = 0.0,
    @SerialName("relation_hashes") public val relationHashes: List<String> = emptyList(),
    @SerialName("predicates") public val predicates: List<String> = emptyList(),
    @SerialName("relation_count") public val relationCount: Int = 0,
    @SerialName("evidence_count") public val evidenceCount: Int = 0,
    @SerialName("label") public val label: String = "",
)

/** 写入后立即返回的派生投影状态；`status` 为 completed / failed / not_required 等取值。 */
@Serializable
public data class MemoryGraphProjectionDto(
    @SerialName("status") public val status: String = "",
    @SerialName("queued") public val queued: Int? = null,
    @SerialName("reason") public val reason: String? = null,
)

/** V5 生命周期审计行（`memory_v5_operations`）；图谱写操作与维护动作的 `operation` 共用这个形态。 */
@Serializable
public data class MemoryLifecycleOperationDto(
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("action") public val action: String = "",
    @SerialName("target") public val target: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("resolved_hashes") public val resolvedHashes: List<String> = emptyList(),
    @SerialName("result") public val result: JsonObject? = null,
)

/**
 * 新建关系的请求体（`POST /api/webui/memory/graph/edge`）。
 *
 * `subject`、`predicate`、`object` 不能为空；`confidence` 取 0–1，越界时按业务失败返回（HTTP 200）。
 */
@Serializable
public data class MemoryGraphEdgeCreateRequestDto(
    @SerialName("subject") public val subject: String,
    @SerialName("predicate") public val predicate: String,
    @SerialName("object") public val objectName: String,
    @SerialName("confidence") public val confidence: Double = 1.0,
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** 新建关系的结果；[created] 为 false 表示三元组已存在、只做了更新，属于正常幂等结果。 */
@Serializable
public data class MemoryGraphEdgeCreateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("created") public val created: Boolean = false,
    @SerialName("reactivated") public val reactivated: Boolean = false,
    @SerialName("edge") public val edge: MemoryGraphRelationDto? = null,
    @SerialName("projection") public val projection: MemoryGraphProjectionDto? = null,
    @SerialName("vector_projection") public val vectorProjection: MemoryGraphEdgeVectorProjectionDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 关系摘要（新建关系的 `edge`）：hash、三元组、权重与置信度。 */
@Serializable
public data class MemoryGraphRelationDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("predicate") public val predicate: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("weight") public val weight: Double = 0.0,
    @SerialName("confidence") public val confidence: Double = 0.0,
)

/** 新建关系时关系向量的写入状态；关系向量功能关闭时 `status` 为 disabled。 */
@Serializable
public data class MemoryGraphEdgeVectorProjectionDto(
    @SerialName("status") public val status: String = "",
    @SerialName("written") public val written: Boolean = false,
    @SerialName("already_exists") public val alreadyExists: Boolean = false,
)

/**
 * 删除关系的请求体（`DELETE /api/webui/memory/graph/edge`）。
 *
 * `hash` 有值时按 hash 精确删除并忽略 `subject`/`object`；否则按 `subject` + `object` 删除同一对实体的全部关系。
 * 这是真实的删除，会一并清理外部向量；返回的 `operation_id` 可在宽限期内回查与恢复。
 */
@Serializable
public data class MemoryGraphEdgeDeleteRequestDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** 删除关系的回执（契约快照 `memory.md` §0 的 DeleteResult 叠加关系相关字段）。 */
@Serializable
public data class MemoryGraphEdgeDeleteResponseDto(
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
    @SerialName("deleted") public val deleted: Int = 0,
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 一条边的详情、背后的关系与证据段落（`GET /api/webui/memory/graph/edge-detail`）。 */
@Serializable
public data class MemoryGraphEdgeDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("edge") public val edge: MemoryGraphEdgeDto? = null,
    @SerialName("relations") public val relations: List<MemoryGraphRelationDetailDto> = emptyList(),
    @SerialName("paragraphs") public val paragraphs: List<MemoryGraphParagraphDto> = emptyList(),
    @SerialName("evidence_graph") public val evidenceGraph: MemoryEvidenceGraphDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 边背后的一条关系（边详情与节点详情的 `relations` 元素）。 */
@Serializable
public data class MemoryGraphRelationDetailDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("predicate") public val predicate: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("text") public val text: String = "",
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("paragraph_count") public val paragraphCount: Int = 0,
    @SerialName("paragraph_hashes") public val paragraphHashes: List<String> = emptyList(),
    @SerialName("source_paragraph") public val sourceParagraph: String = "",
)

/**
 * 证据段落摘要（边详情、节点详情与段落详情的段落元素）。
 *
 * [isStale] 与 [staleRelationMarks] 只在边详情与节点详情出现，段落详情按缺省处理。
 */
@Serializable
public data class MemoryGraphParagraphDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("preview") public val preview: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("entity_count") public val entityCount: Int = 0,
    @SerialName("relation_count") public val relationCount: Int = 0,
    @SerialName("entities") public val entities: List<String> = emptyList(),
    @SerialName("relations") public val relations: List<String> = emptyList(),
    @SerialName("is_stale") public val isStale: Boolean = false,
    @SerialName("stale_relation_marks") public val staleRelationMarks: List<JsonObject> = emptyList(),
)

/** 证据子图；节点 `id` 带 `entity:` / `relation:` / `paragraph:` 前缀，只能当渲染键，不能回传给其它端点。 */
@Serializable
public data class MemoryEvidenceGraphDto(
    @SerialName("nodes") public val nodes: List<MemoryEvidenceNodeDto> = emptyList(),
    @SerialName("edges") public val edges: List<MemoryEvidenceEdgeDto> = emptyList(),
    @SerialName("focus_entities") public val focusEntities: List<String> = emptyList(),
)

/** 证据子图的一个节点。 */
@Serializable
public data class MemoryEvidenceNodeDto(
    @SerialName("id") public val id: String = "",
    @SerialName("type") public val type: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("metadata") public val metadata: JsonObject = JsonObject(emptyMap()),
)

/** 证据子图的一条边；[kind] 为 mentions 或 supports。 */
@Serializable
public data class MemoryEvidenceEdgeDto(
    @SerialName("source") public val source: String = "",
    @SerialName("target") public val target: String = "",
    @SerialName("kind") public val kind: String = "",
    @SerialName("label") public val label: String = "",
    @SerialName("weight") public val weight: Double = 0.0,
)

/**
 * 修改关系权重的请求体（`POST /api/webui/memory/graph/edge/weight`）。
 *
 * `weight` 取 0–1，直接写入关系的置信度；`hash` 有值时忽略 `subject`/`object`，否则按两者命中全部同向关系。
 */
@Serializable
public data class MemoryGraphEdgeWeightRequestDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("weight") public val weight: Double,
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** 修改关系权重的结果；按 `subject`/`object` 命中时 [updated] 可能大于 1，[previousConfidence] 给出变更前取值。 */
@Serializable
public data class MemoryGraphEdgeWeightResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("updated") public val updated: Int = 0,
    @SerialName("weight") public val weight: Double = 0.0,
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("previous_confidence") public val previousConfidence: Map<String, Double> = emptyMap(),
    @SerialName("projection") public val projection: MemoryGraphProjectionDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 新建实体节点的请求体（`POST /api/webui/memory/graph/node`）；节点名按小写算 hash 后写入数据库。 */
@Serializable
public data class MemoryGraphNodeCreateRequestDto(
    @SerialName("name") public val name: String,
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** 新建实体节点的结果；[created] 与 [revived] 可能同时为 false，表示节点本来就在、未改任何数据。 */
@Serializable
public data class MemoryGraphNodeCreateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("created") public val created: Boolean = false,
    @SerialName("revived") public val revived: Boolean = false,
    @SerialName("node") public val node: MemoryGraphNodeIdentityDto? = null,
    @SerialName("projection") public val projection: MemoryGraphProjectionDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 节点的名称与 hash。 */
@Serializable
public data class MemoryGraphNodeIdentityDto(
    @SerialName("name") public val name: String = "",
    @SerialName("hash") public val hash: String = "",
)

/** 删除实体节点的请求体（`DELETE /api/webui/memory/graph/node`）；`name` 也接受 hash。 */
@Serializable
public data class MemoryGraphNodeDeleteRequestDto(
    @SerialName("name") public val name: String,
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** 删除实体节点的回执；关联关系的存活由服务端删除协调器统一判定。 */
@Serializable
public data class MemoryGraphNodeDeleteResponseDto(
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
    @SerialName("deleted") public val deleted: Boolean = false,
    @SerialName("node") public val node: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 节点详情、相关关系与证据（`GET /api/webui/memory/graph/node-detail`）。 */
@Serializable
public data class MemoryGraphNodeDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("node") public val node: MemoryGraphNodeSummaryDto? = null,
    @SerialName("relations") public val relations: List<MemoryGraphRelationDetailDto> = emptyList(),
    @SerialName("paragraphs") public val paragraphs: List<MemoryGraphParagraphDto> = emptyList(),
    @SerialName("evidence_graph") public val evidenceGraph: MemoryEvidenceGraphDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 节点摘要；[hash] 为空串表示实体只出现在关系里、entities 表没有对应行。 */
@Serializable
public data class MemoryGraphNodeSummaryDto(
    @SerialName("id") public val id: String = "",
    @SerialName("type") public val type: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("hash") public val hash: String = "",
    @SerialName("appearance_count") public val appearanceCount: Int = 0,
    @SerialName("active_evidence_count") public val activeEvidenceCount: Int = 0,
)

/**
 * 重命名实体的请求体（`POST /api/webui/memory/graph/node/rename`）。
 *
 * 服务端改写实体与关系的 subject/object，关系 hash 重算，并失效、重建受影响的向量；这属于修改操作，不删除记录。
 */
@Serializable
public data class MemoryGraphNodeRenameRequestDto(
    @SerialName("old_name") public val oldName: String,
    @SerialName("new_name") public val newName: String,
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** 重命名的结果；[relationHashMap] 是更新本地缓存关系 ID 的唯一途径。 */
@Serializable
public data class MemoryGraphNodeRenameResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("renamed") public val renamed: Boolean = false,
    @SerialName("old_name") public val oldName: String = "",
    @SerialName("new_name") public val newName: String = "",
    @SerialName("entity_hash") public val entityHash: String = "",
    @SerialName("relation_hash_map") public val relationHashMap: Map<String, String> = emptyMap(),
    @SerialName("projection") public val projection: MemoryGraphProjectionDto? = null,
    @SerialName("vector_projection") public val vectorProjection: MemoryGraphNodeVectorProjectionDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 重命名后的向量投影；失败时权威数据已改好，只需等待向量重建，不要重发重命名。 */
@Serializable
public data class MemoryGraphNodeVectorProjectionDto(
    @SerialName("status") public val status: String = "",
    @SerialName("invalidation") public val invalidation: JsonObject? = null,
    @SerialName("rebuild") public val rebuild: JsonObject? = null,
)

/** 段落与证据子图（`GET /api/webui/memory/graph/paragraph-detail`）。 */
@Serializable
public data class MemoryGraphParagraphDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("paragraph") public val paragraph: MemoryGraphParagraphDto? = null,
    @SerialName("evidence_graph") public val evidenceGraph: MemoryEvidenceGraphDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 图谱搜索（`GET /api/webui/memory/graph/search`）；`query` 全空白时是业务失败，仍回显原参数。 */
@Serializable
public data class MemoryGraphSearchResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("query") public val query: String = "",
    @SerialName("limit") public val limit: Int = 0,
    @SerialName("count") public val count: Int = 0,
    @SerialName("items") public val items: List<MemoryGraphSearchItemDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 搜索命中的一项；`type` 为 entity 或 relation，两类字段混排，不属于本项的一侧按缺省处理。 */
@Serializable
public data class MemoryGraphSearchItemDto(
    @SerialName("type") public val type: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("matched_field") public val matchedField: String = "",
    @SerialName("matched_value") public val matchedValue: String = "",
    @SerialName("entity_name") public val entityName: String = "",
    @SerialName("entity_hash") public val entityHash: String = "",
    @SerialName("appearance_count") public val appearanceCount: Int = 0,
    @SerialName("active_evidence_count") public val activeEvidenceCount: Int = 0,
    @SerialName("subject") public val subject: String = "",
    @SerialName("predicate") public val predicate: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("relation_hash") public val relationHash: String = "",
    @SerialName("confidence") public val confidence: Double? = null,
    @SerialName("created_at") public val createdAt: Double? = null,
)

// ---------------------------------------------------------------- 第 4 节：Episode 管理

/** Episode 列表（`GET /api/webui/memory/episodes`）；`lexical_score` 是内部排序分，只用于排序。 */
@Serializable
public data class MemoryEpisodeListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryEpisodeDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 一条 Episode（列表项与详情共用）。
 *
 * 列表项没有 [paragraphs]，详情项没有 [lexicalScore]；两者按缺省处理。长文本与时间窗保留原值不截断。
 */
@Serializable
public data class MemoryEpisodeDto(
    @SerialName("episode_id") public val episodeId: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("title") public val title: String = "",
    @SerialName("summary") public val summary: String = "",
    @SerialName("paragraph_count") public val paragraphCount: Int = 0,
    @SerialName("event_time_start") public val eventTimeStart: Double? = null,
    @SerialName("event_time_end") public val eventTimeEnd: Double? = null,
    @SerialName("participants") public val participants: List<String> = emptyList(),
    @SerialName("keywords") public val keywords: List<String> = emptyList(),
    @SerialName("evidence_ids") public val evidenceIds: List<String> = emptyList(),
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("lexical_score") public val lexicalScore: Double = 0.0,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_name") public val personName: String = "",
    @SerialName("paragraphs") public val paragraphs: List<MemoryEpisodeParagraphDto> = emptyList(),
)

/** Episode 详情里的组成段落；[position] 是在该 Episode 内的顺序。 */
@Serializable
public data class MemoryEpisodeParagraphDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("content") public val content: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("position") public val position: Int = 0,
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
)

/** Episode 详情（`GET /api/webui/memory/episodes/{episode_id}`）；段落最多 100 条，是服务端硬编码上限。 */
@Serializable
public data class MemoryEpisodeDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("episode") public val episode: MemoryEpisodeDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 迁移遗留 Episode 重建任务的预览与丢弃结果（两个端点共用）。 */
@Serializable
public data class MemoryEpisodeBackfillResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("dry_run") public val dryRun: Boolean = true,
    @SerialName("candidates") public val candidates: Int = 0,
    @SerialName("discarded") public val discarded: Int = 0,
    @SerialName("active_skipped") public val activeSkipped: Int = 0,
    @SerialName("by_status") public val byStatus: Map<String, Int> = emptyMap(),
    @SerialName("sample_sources") public val sampleSources: List<String> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 手动推进 Episode 重建队列的请求体（`POST /api/webui/memory/episodes/process-pending`）。
 *
 * 单轮最多处理 [limit] 个来源，单来源最多重试 [maxRetry] 次；适合卡住后的分轮补跑。
 */
@Serializable
public data class MemoryEpisodeProcessPendingRequestDto(
    @SerialName("limit") public val limit: Int = 20,
    @SerialName("max_retry") public val maxRetry: Int = 3,
)

/**
 * 按来源重建 Episode 的请求体（`POST /api/webui/memory/episodes/rebuild`）。
 *
 * 选源优先级为 [sources] > [source] > [all]；一个来源都没给且 [all] 为 false 时返回业务失败。
 * 重建同步等待本轮跑完，来源多时会很慢。
 */
@Serializable
public data class MemoryEpisodeRebuildRequestDto(
    @SerialName("source") public val source: String = "",
    @SerialName("sources") public val sources: List<String> = emptyList(),
    @SerialName("all") public val all: Boolean = false,
)

/** 重建队列一轮处理的结果（process-pending 与 rebuild 共用；`sources` 只由 rebuild 返回）。 */
@Serializable
public data class MemoryEpisodeRebuildResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("processed") public val processed: Int = 0,
    @SerialName("rebuilt") public val rebuilt: Int = 0,
    @SerialName("superseded") public val superseded: Int = 0,
    @SerialName("failed") public val failed: Int = 0,
    @SerialName("episode_count") public val episodeCount: Int = 0,
    @SerialName("fallback_count") public val fallbackCount: Int = 0,
    @SerialName("items") public val items: List<JsonObject> = emptyList(),
    @SerialName("failures") public val failures: List<MemoryEpisodeFailureDto> = emptyList(),
    @SerialName("unfinished") public val unfinished: Int = 0,
    @SerialName("unfinished_items") public val unfinishedItems: List<MemoryEpisodeUnfinishedDto> = emptyList(),
    @SerialName("sources") public val sources: List<String> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 单个来源重建失败的原因。 */
@Serializable
public data class MemoryEpisodeFailureDto(
    @SerialName("source") public val source: String = "",
    @SerialName("error") public val error: String = "",
)

/** 领取到但未跑完的来源。 */
@Serializable
public data class MemoryEpisodeUnfinishedDto(
    @SerialName("source") public val source: String = "",
    @SerialName("reason") public val reason: String = "",
)

/** Episode 重建队列的总体状态（`GET /api/webui/memory/episodes/status`）。 */
@Serializable
public data class MemoryEpisodeStatusResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("counts") public val counts: MemoryEpisodeQueueCountsDto = MemoryEpisodeQueueCountsDto(),
    @SerialName("running") public val running: List<MemoryEpisodeRunningDto> = emptyList(),
    @SerialName("failed") public val failed: List<MemoryEpisodeFailedDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** Episode 重建队列的各状态计数。 */
@Serializable
public data class MemoryEpisodeQueueCountsDto(
    @SerialName("pending") public val pending: Int = 0,
    @SerialName("running") public val running: Int = 0,
    @SerialName("done") public val done: Int = 0,
    @SerialName("failed") public val failed: Int = 0,
    @SerialName("total") public val total: Int = 0,
)

/** 正在运行的来源任务；租约字段是服务端的领取凭据，客户端只展示。 */
@Serializable
public data class MemoryEpisodeRunningDto(
    @SerialName("source") public val source: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("retry_count") public val retryCount: Int = 0,
    @SerialName("lease_token") public val leaseToken: String? = null,
    @SerialName("lease_until") public val leaseUntil: Double? = null,
    @SerialName("requested_at") public val requestedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("desired_revision") public val desiredRevision: Int = 0,
    @SerialName("built_revision") public val builtRevision: Int = 0,
    @SerialName("claimed_revision") public val claimedRevision: Int = 0,
    @SerialName("last_error") public val lastError: String? = null,
    @SerialName("reason") public val reason: String = "",
)

/** 失败的来源任务；[nextAttemptAt] 是下次重试时刻（秒）。 */
@Serializable
public data class MemoryEpisodeFailedDto(
    @SerialName("source") public val source: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("retry_count") public val retryCount: Int = 0,
    @SerialName("last_error") public val lastError: String? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("requested_at") public val requestedAt: Double? = null,
    @SerialName("updated_at") public val updatedAt: Double? = null,
    @SerialName("next_attempt_at") public val nextAttemptAt: Double? = null,
)

// ---------------------------------------------------------------- 第 8 节：运行时配置

/** 归一化后的记忆运行时配置（`GET /api/webui/memory/config`）；[config] 是完整配置树。 */
@Serializable
public data class MemoryConfigResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("config") public val config: JsonObject = JsonObject(emptyMap()),
    @SerialName("path") public val path: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 结构化更新配置的请求体（`PUT /api/webui/memory/config`）。
 *
 * 服务端把它**合并**进 `[a_memorix]` 段，不整段替换；空对象等于不改。写入前做配置模型校验，写后备份并热重载。
 */
@Serializable
public data class MemoryConfigUpdateRequestDto(
    @SerialName("config") public val config: JsonObject = JsonObject(emptyMap()),
)

/** 保存配置的结果（`PUT /api/webui/memory/config` 与 `PUT /api/webui/memory/config/raw` 共用）。 */
@Serializable
public data class MemoryConfigSaveResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("backup_path") public val backupPath: String = "",
    @SerialName("config_path") public val configPath: String = "",
) : SuccessEnvelope

/** 配置的原始 TOML 文本（`GET /api/webui/memory/config/raw`）；文本是从归一化配置重新渲染的，注释与键顺序会丢失。 */
@Serializable
public data class MemoryConfigRawResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("config") public val config: String = "",
    @SerialName("exists") public val exists: Boolean = false,
    @SerialName("using_default") public val usingDefault: Boolean = false,
    @SerialName("path") public val path: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 用原始 TOML 整段替换 `[a_memorix]` 段的请求体（`PUT /api/webui/memory/config/raw`）。
 *
 * 这是**替换**语义，少写的键会被抹掉并回落默认值；交互式修改优先用结构化 `PUT /config`。
 */
@Serializable
public data class MemoryConfigRawUpdateRequestDto(
    @SerialName("config") public val config: String = "",
)

/** 配置 schema（`GET /api/webui/memory/config/schema`）；schema 文件缺失时 [schema] 的 sections 为空对象。 */
@Serializable
public data class MemoryConfigSchemaResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("schema") public val schema: MemoryConfigSchemaDto = MemoryConfigSchemaDto(),
    @SerialName("path") public val path: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** A_Memorix 的配置 schema。 */
@Serializable
public data class MemoryConfigSchemaDto(
    @SerialName("plugin_id") public val pluginId: String = "",
    @SerialName("plugin_info") public val pluginInfo: MemoryConfigPluginInfoDto = MemoryConfigPluginInfoDto(),
    @SerialName("sections") public val sections: JsonObject = JsonObject(emptyMap()),
    @SerialName("layout") public val layout: MemoryConfigSchemaLayoutDto = MemoryConfigSchemaLayoutDto(),
)

/** schema 里的插件信息。 */
@Serializable
public data class MemoryConfigPluginInfoDto(
    @SerialName("name") public val name: String = "",
    @SerialName("version") public val version: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("author") public val author: String = "",
)

/** schema 的布局描述；`tabs` 的元素结构由服务端决定，按 JSON 对象保留。 */
@Serializable
public data class MemoryConfigSchemaLayoutDto(
    @SerialName("type") public val type: String = "",
    @SerialName("tabs") public val tabs: List<JsonObject> = emptyList(),
)

// ---------------------------------------------------------------- 第 9 节：运行时

/** 记忆运行时的自动保存开关（`GET` 与 `POST /api/webui/memory/runtime/auto-save` 共用）。 */
@Serializable
public data class MemoryAutoSaveResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("auto_save") public val autoSave: Boolean = false,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 设置自动保存开关的请求体（`POST /api/webui/memory/runtime/auto-save`）；只改内存，不落盘。 */
@Serializable
public data class MemoryAutoSaveRequestDto(
    @SerialName("enabled") public val enabled: Boolean,
)

/** 记忆运行时配置快照与能力状态（`GET /api/webui/memory/runtime/config`）。 */
@Serializable
public data class MemoryRuntimeConfigResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("config") public val config: JsonObject = JsonObject(emptyMap()),
    @SerialName("data_dir") public val dataDir: String = "",
    @SerialName("embedding_dimension") public val embeddingDimension: Int = 0,
    @SerialName("stored_vector_dimension") public val storedVectorDimension: Int = 0,
    @SerialName("vector_rebuild_required") public val vectorRebuildRequired: Boolean = false,
    @SerialName("vector_rebuild_message") public val vectorRebuildMessage: String = "",
    @SerialName("embedding_fingerprint") public val embeddingFingerprint: JsonObject? = null,
    @SerialName("stored_embedding_fingerprint") public val storedEmbeddingFingerprint: JsonObject? = null,
    @SerialName("embedding_fingerprint_status") public val embeddingFingerprintStatus: String = "",
    @SerialName("auto_save") public val autoSave: Boolean = false,
    @SerialName("relation_vectors_enabled") public val relationVectorsEnabled: Boolean = false,
    @SerialName("vector_pools") public val vectorPools: MemoryVectorPoolsDto? = null,
    @SerialName("vector_pools_ready") public val vectorPoolsReady: Boolean = false,
    @SerialName("vector_pools_effective_mode") public val vectorPoolsEffectiveMode: String = "",
    @SerialName("memory_enabled") public val memoryEnabled: Boolean = false,
    @SerialName("runtime_ready") public val runtimeReady: Boolean = false,
    @SerialName("retrieval_ready") public val retrievalReady: Boolean = false,
    @SerialName("degraded") public val degraded: Boolean = false,
    @SerialName("retrieval_mode") public val retrievalMode: String = "",
    @SerialName("available_channels") public val availableChannels: List<String> = emptyList(),
    @SerialName("unavailable_channels") public val unavailableChannels: List<String> = emptyList(),
    @SerialName("capabilities") public val capabilities: Map<String, Boolean> = emptyMap(),
    @SerialName("vector_health") public val vectorHealth: JsonObject? = null,
    @SerialName("embedding_degraded") public val embeddingDegraded: Boolean = false,
    @SerialName("embedding_degraded_reason") public val embeddingDegradedReason: String = "",
    @SerialName("embedding_degraded_since") public val embeddingDegradedSince: Double? = null,
    @SerialName("embedding_last_check") public val embeddingLastCheck: Double? = null,
    @SerialName("paragraph_vector_backfill_pending") public val paragraphVectorBackfillPending: Int = 0,
    @SerialName("paragraph_vector_backfill_running") public val paragraphVectorBackfillRunning: Int = 0,
    @SerialName("paragraph_vector_backfill_failed") public val paragraphVectorBackfillFailed: Int = 0,
    @SerialName("paragraph_vector_backfill_done") public val paragraphVectorBackfillDone: Int = 0,
    @SerialName("fuzzy_modify_candidate_limit") public val fuzzyModifyCandidateLimit: Int? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 单池与双池两种向量池的运行状态。 */
@Serializable
public data class MemoryVectorPoolsDto(
    @SerialName("configured_mode") public val configuredMode: String = "",
    @SerialName("effective_mode") public val effectiveMode: String = "",
    @SerialName("ready") public val ready: Boolean = false,
    @SerialName("single_pool") public val singlePool: MemoryVectorPoolDto? = null,
    @SerialName("paragraph_pool") public val paragraphPool: MemoryVectorPoolDto? = null,
    @SerialName("graph_pool") public val graphPool: MemoryVectorPoolDto? = null,
    @SerialName("ready_manifest") public val readyManifest: String = "",
    @SerialName("auto_migration") public val autoMigration: JsonObject? = null,
)

/** 一个向量池的状态。 */
@Serializable
public data class MemoryVectorPoolDto(
    @SerialName("available") public val available: Boolean = false,
    @SerialName("dimension") public val dimension: Int = 0,
    @SerialName("num_vectors") public val numVectors: Long = 0,
    @SerialName("has_data") public val hasData: Boolean = false,
)

/** 把内存中的运行时配置落盘（`POST /api/webui/memory/runtime/save`）。 */
@Serializable
public data class MemoryRuntimeSaveResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("saved") public val saved: Boolean = false,
    @SerialName("data_dir") public val dataDir: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * embedding 运行时自检（`GET /api/webui/memory/runtime/self-check` 与
 * `POST /api/webui/memory/runtime/self-check/refresh` 共用）；`success` 与 `report.ok` 同值。
 */
@Serializable
public data class MemorySelfCheckResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("report") public val report: MemorySelfCheckReportDto = MemorySelfCheckReportDto(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 一次 embedding 自检的报告；各维度字段用于定位配置与实际编码的偏差。 */
@Serializable
public data class MemorySelfCheckReportDto(
    @SerialName("ok") public val ok: Boolean = false,
    @SerialName("code") public val code: String = "",
    @SerialName("message") public val message: String = "",
    @SerialName("configured_dimension") public val configuredDimension: Int = 0,
    @SerialName("requested_dimension") public val requestedDimension: Int = 0,
    @SerialName("vector_store_dimension") public val vectorStoreDimension: Int = 0,
    @SerialName("detected_dimension") public val detectedDimension: Int = 0,
    @SerialName("encoded_dimension") public val encodedDimension: Int = 0,
    @SerialName("elapsed_ms") public val elapsedMs: Double = 0.0,
    @SerialName("sample_text") public val sampleText: String = "",
    @SerialName("vector_pools") public val vectorPools: JsonObject? = null,
    @SerialName("checked_at") public val checkedAt: Double? = null,
)

/**
 * 同步重建全部向量的请求体（`POST /api/webui/memory/runtime/vectors/rebuild`）。
 *
 * [dryRun] 为 true 时只统计待重建数量，不编码、不写盘；[includeRelations] 为 null 表示按服务端配置。
 * 重建期间检索会被服务端临时置为降级。
 */
@Serializable
public data class MemoryVectorRebuildRequestDto(
    @SerialName("dry_run") public val dryRun: Boolean = false,
    @SerialName("batch_size") public val batchSize: Int = 32,
    @SerialName("include_relations") public val includeRelations: Boolean? = null,
)

/**
 * 向量重建的结果（`POST /api/webui/memory/runtime/vectors/rebuild`）。
 *
 * 正式重建与 [dryRun] 的字段集不同，未出现的字段按缺省处理；`errors` 最多 5 条。[advice] 承接响应里作为
 * 重建建议的 `message`，与信封的失败说明（来自 `error`）分开。
 */
@Serializable
public data class MemoryVectorRebuildResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("dry_run") public val dryRun: Boolean = false,
    @SerialName("counts") public val counts: MemoryVectorRebuildCountsDto = MemoryVectorRebuildCountsDto(),
    @SerialName("stats") public val stats: MemoryVectorRebuildStatsDto? = null,
    @SerialName("migration") public val migration: JsonObject? = null,
    @SerialName("total") public val total: Long = 0,
    @SerialName("done") public val done: Long = 0,
    @SerialName("failed") public val failed: Long = 0,
    @SerialName("errors") public val errors: List<String> = emptyList(),
    @SerialName("elapsed_ms") public val elapsedMs: Double? = null,
    @SerialName("self_check") public val selfCheck: MemorySelfCheckReportDto? = null,
    @SerialName("embedding_degraded") public val embeddingDegraded: Boolean? = null,
    @SerialName("backfill_counts") public val backfillCounts: JsonObject? = null,
    @SerialName("stored_vector_dimension") public val storedVectorDimension: Int? = null,
    @SerialName("embedding_dimension") public val embeddingDimension: Int? = null,
    @SerialName("vector_rebuild_required") public val vectorRebuildRequired: Boolean? = null,
    @SerialName("message") public val advice: String? = null,
    @SerialName("embedding_fingerprint") public val embeddingFingerprint: JsonObject? = null,
    @SerialName("stored_embedding_fingerprint") public val storedEmbeddingFingerprint: JsonObject? = null,
    @SerialName("embedding_fingerprint_status") public val embeddingFingerprintStatus: String? = null,
    @SerialName("error") override val message: String? = null,
    @SerialName("detail") public val detail: String? = null,
) : SuccessEnvelope

/** 向量重建待处理与已完成的计数。 */
@Serializable
public data class MemoryVectorRebuildCountsDto(
    @SerialName("paragraphs") public val paragraphs: Long = 0,
    @SerialName("entities") public val entities: Long = 0,
    @SerialName("relations") public val relations: Long = 0,
)

/** 按对象类型分开的重建统计。 */
@Serializable
public data class MemoryVectorRebuildStatsDto(
    @SerialName("paragraphs") public val paragraphs: MemoryVectorRebuildStatDto = MemoryVectorRebuildStatDto(),
    @SerialName("entities") public val entities: MemoryVectorRebuildStatDto = MemoryVectorRebuildStatDto(),
    @SerialName("relations") public val relations: MemoryVectorRebuildStatDto = MemoryVectorRebuildStatDto(),
)

/** 一类对象的重建成功与失败数。 */
@Serializable
public data class MemoryVectorRebuildStatDto(
    @SerialName("done") public val done: Long = 0,
    @SerialName("failed") public val failed: Long = 0,
)

/** 磁盘上按 embedding 指纹归档的向量空间目录列表（`GET /api/webui/memory/runtime/vectors/spaces`）。 */
@Serializable
public data class MemoryVectorSpacesResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryVectorSpaceDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 一个向量空间目录；`can_delete` 由服务端算好，`space_id` 必须原样回传给删除端点。 */
@Serializable
public data class MemoryVectorSpaceDto(
    @SerialName("space_id") public val spaceId: String = "",
    @SerialName("state") public val state: String = "",
    @SerialName("can_delete") public val canDelete: Boolean = false,
    @SerialName("vector_count") public val vectorCount: Long = 0,
    @SerialName("counts") public val counts: MemoryVectorSpaceCountsDto = MemoryVectorSpaceCountsDto(),
    @SerialName("size_bytes") public val sizeBytes: Long = 0,
    @SerialName("embedding_fingerprint") public val embeddingFingerprint: JsonObject? = null,
    @SerialName("last_used_at") public val lastUsedAt: Double? = null,
)

/** 向量空间里按池分开的向量数。 */
@Serializable
public data class MemoryVectorSpaceCountsDto(
    @SerialName("paragraph") public val paragraph: Long = 0,
    @SerialName("graph") public val graph: Long = 0,
    @SerialName("single") public val single: Long = 0,
)

/** 删除向量空间目录的结果（`DELETE /api/webui/memory/runtime/vectors/spaces/{space_id}`）。 */
@Serializable
public data class MemoryVectorSpaceDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("deleted") public val deleted: String = "",
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

// ---------------------------------------------------------------- 第 10 节：关系维护与 V5 生命周期

/**
 * 关系维护动作的目标（`POST /api/webui/memory/maintenance/{freeze,protect,restore,reinforce}`）。
 *
 * [target] 是关系 hash 或文本关键词；[hours] 只有 protect 使用，其余端点忽略。
 */
@Serializable
public data class MemoryMaintenanceTargetRequestDto(
    @SerialName("target") public val target: String,
    @SerialName("hours") public val hours: Double? = null,
)

/** 冻结、保护与恢复关系的回执；[message] 承接服务端的 `detail` 文案，失败时是原因。 */
@Serializable
public data class MemoryMaintenanceWriteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("stored_ids") public val storedIds: List<String> = emptyList(),
    @SerialName("skipped_ids") public val skippedIds: List<String> = emptyList(),
    @SerialName("detail") override val message: String? = null,
) : SuccessEnvelope

/** 显式强化关系的回执；操作审计行与各关系的保留分数一起返回。 */
@Serializable
public data class MemoryMaintenanceReinforceResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("hashes") public val hashes: List<String> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("retention_scores") public val retentionScores: Map<String, Double> = emptyMap(),
    @SerialName("statuses") public val statuses: Map<String, JsonObject> = emptyMap(),
    @SerialName("detail") override val message: String? = null,
) : SuccessEnvelope

/** 记忆维护回收站（`GET /api/webui/memory/maintenance/recycle-bin` 与 `GET /api/webui/memory/v5/recycle-bin` 共用）。 */
@Serializable
public data class MemoryRecycleBinResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryRecycleBinItemDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 回收站里的一条已删除关系；[metadata] 已由服务端解码为对象。 */
@Serializable
public data class MemoryRecycleBinItemDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("predicate") public val predicate: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("source_paragraph") public val sourceParagraph: String? = null,
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("is_pinned") public val isPinned: Boolean = false,
    @SerialName("protected_until") public val protectedUntil: Double? = null,
    @SerialName("last_reinforced") public val lastReinforced: Double? = null,
    @SerialName("reinforcement_count") public val reinforcementCount: Int = 0,
    @SerialName("retention_strength") public val retentionStrength: Double = 0.0,
    @SerialName("metadata") public val metadata: JsonObject? = null,
    @SerialName("deleted_at") public val deletedAt: Double? = null,
)

/**
 * V5 生命周期动作的请求体（`POST /api/webui/memory/v5/{forget,reinforce,remember-forever,weaken,restore}`）。
 *
 * [strength] 只对 forget、reinforce、remember-forever 与 weaken 生效，restore 忽略它；[target] 不能为空。
 */
@Serializable
public data class MemoryLifecycleRequestDto(
    @SerialName("target") public val target: String,
    @SerialName("strength") public val strength: Double? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("updated_by") public val updatedBy: String = "webui",
)

/** V5 生命周期动作的回执（forget、reinforce、remember-forever、weaken 共用）；失败原因在 `error`。 */
@Serializable
public data class MemoryLifecycleActionResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("hashes") public val hashes: List<String> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("retention_scores") public val retentionScores: Map<String, Double> = emptyMap(),
    @SerialName("statuses") public val statuses: Map<String, JsonObject> = emptyMap(),
    @SerialName("detail") public val detail: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 从回收站恢复关系的结果（`POST /api/webui/memory/v5/restore`）；`operation` 与 `operation_id` 是两个不同的值。 */
@Serializable
public data class MemoryLifecycleRestoreResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryLifecycleOperationDto? = null,
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("restored_hashes") public val restoredHashes: List<String> = emptyList(),
    @SerialName("restored_count") public val restoredCount: Int = 0,
    @SerialName("failures") public val failures: List<MemoryRestoreFailureDto> = emptyList(),
    @SerialName("cleanup") public val cleanup: JsonObject? = null,
    @SerialName("profile_refresh_person_ids") public val profileRefreshPersonIds: List<String> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 恢复关系失败的一条。 */
@Serializable
public data class MemoryRestoreFailureDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("error") public val error: String = "",
)

/**
 * V5 生命周期总览（`GET /api/webui/memory/v5/status`）。
 *
 * `items`、`count`、`target` 三个字段只在请求带了 `target` 时出现，否则按缺省处理。
 */
@Serializable
public data class MemoryLifecycleStatusResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("active_count") public val activeCount: Int = 0,
    @SerialName("inactive_count") public val inactiveCount: Int = 0,
    @SerialName("deleted_count") public val deletedCount: Int = 0,
    @SerialName("pinned_count") public val pinnedCount: Int = 0,
    @SerialName("temp_protected_count") public val tempProtectedCount: Int = 0,
    @SerialName("config") public val config: MemoryLifecycleConfigDto = MemoryLifecycleConfigDto(),
    @SerialName("last_maintenance_at") public val lastMaintenanceAt: Double? = null,
    @SerialName("items") public val items: List<MemoryLifecycleItemDto> = emptyList(),
    @SerialName("count") public val count: Int? = null,
    @SerialName("target") public val target: String? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** V5 生命周期配置。 */
@Serializable
public data class MemoryLifecycleConfigDto(
    @SerialName("half_life_hours") public val halfLifeHours: Double = 0.0,
    @SerialName("base_decay_interval_hours") public val baseDecayIntervalHours: Double = 0.0,
    @SerialName("prune_threshold") public val pruneThreshold: Double = 0.0,
    @SerialName("freeze_duration_hours") public val freezeDurationHours: Double = 0.0,
    @SerialName("access_reinforcement_cooldown_minutes") public val accessReinforcementCooldownMinutes: Double = 0.0,
)

/** 一条关系的生命周期明细；活跃项给 [retentionScore]，已删除项给 [retentionStrength] 快照。 */
@Serializable
public data class MemoryLifecycleItemDto(
    @SerialName("hash") public val hash: String = "",
    @SerialName("subject") public val subject: String = "",
    @SerialName("predicate") public val predicate: String = "",
    @SerialName("object") public val objectName: String = "",
    @SerialName("state") public val state: String = "",
    @SerialName("is_pinned") public val isPinned: Boolean = false,
    @SerialName("temp_protected") public val tempProtected: Boolean = false,
    @SerialName("protected_until") public val protectedUntil: Double? = null,
    @SerialName("last_reinforced") public val lastReinforced: Double? = null,
    @SerialName("last_access_reinforced_at") public val lastAccessReinforcedAt: Double? = null,
    @SerialName("confidence") public val confidence: Double = 0.0,
    @SerialName("retention_score") public val retentionScore: Double? = null,
    @SerialName("retention_strength") public val retentionStrength: Double? = null,
    @SerialName("retention_anchor_at") public val retentionAnchorAt: Double? = null,
    @SerialName("next_lifecycle_at") public val nextLifecycleAt: Double? = null,
    @SerialName("reinforcement_count") public val reinforcementCount: Int = 0,
    @SerialName("inactive_reason") public val inactiveReason: String = "",
    @SerialName("deleted_at") public val deletedAt: Double? = null,
)

// ---------------------------------------------------------------- 第 11 节：删除与回收

/**
 * 删除请求体（`POST /api/webui/memory/delete/execute` 与 `POST /api/webui/memory/delete/preview` 共用）。
 *
 * [mode] 取 relation / paragraph / source / entity / mixed，其它值是业务失败；[selector] 是对象或字符串
 * （字符串按 `query` 处理），支持 `hashes` / `items` / `hash` 等键。`preview` 忽略 [reason] 与 [requestedBy]。
 */
@Serializable
public data class MemoryDeleteRequestDto(
    @SerialName("mode") public val mode: String,
    @SerialName("selector") public val selector: JsonElement? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("requested_by") public val requestedBy: String = "webui",
)

/** 删除执行的回执；业务失败时所有计数为 0 且 `error` 非空，HTTP 状态仍是 200。 */
@Serializable
public data class MemoryDeleteExecuteResponseDto(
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
    @SerialName("cleanup") public val cleanup: MemoryDeleteCleanupDto? = null,
    @SerialName("stale_relation_hashes") public val staleRelationHashes: List<String> = emptyList(),
    @SerialName("skipped_due_to_concurrent_change") public val skippedDueToConcurrentChange: Int = 0,
    @SerialName("profile_refresh_person_ids") public val profileRefreshPersonIds: List<String> = emptyList(),
    @SerialName("manifest_invalidation") public val manifestInvalidation: MemoryRecordManifestInvalidationDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 删除后的清理 Outbox 统计；`failed > 0` 表示后续清理待重试，删除已提交。 */
@Serializable
public data class MemoryDeleteCleanupDto(
    @SerialName("claimed") public val claimed: Int = 0,
    @SerialName("completed") public val completed: Int = 0,
    @SerialName("cancelled") public val cancelled: Int = 0,
    @SerialName("failed") public val failed: Int = 0,
    @SerialName("deleted_vectors") public val deletedVectors: Int = 0,
    @SerialName("operations") public val operations: JsonObject? = null,
)

/** 删除操作审计列表（`GET /api/webui/memory/delete/operations`）。 */
@Serializable
public data class MemoryDeleteOperationsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<MemoryDeleteOperationDto> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/**
 * 一条删除操作审计记录（列表项与详情共用）。
 *
 * 列表项不含 [items] 快照明细，要看明细必须按 operation_id 调详情端点。
 */
@Serializable
public data class MemoryDeleteOperationDto(
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("mode") public val mode: String = "",
    @SerialName("selector") public val selector: JsonObject? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("requested_by") public val requestedBy: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("created_at") public val createdAt: Double? = null,
    @SerialName("restored_at") public val restoredAt: Double? = null,
    @SerialName("summary") public val summary: JsonObject? = null,
    @SerialName("items") public val items: List<MemoryDeleteItemDto> = emptyList(),
)

/** 删除操作快照里的一条被删对象；[payload] 是恢复所需快照。 */
@Serializable
public data class MemoryDeleteItemDto(
    @SerialName("item_type") public val itemType: String = "",
    @SerialName("item_hash") public val itemHash: String = "",
    @SerialName("item_key") public val itemKey: String = "",
    @SerialName("payload") public val payload: JsonObject? = null,
    @SerialName("created_at") public val createdAt: Double? = null,
)

/** 单条删除操作详情（`GET /api/webui/memory/delete/operations/{operation_id}`）；不存在时是 200 加业务失败。 */
@Serializable
public data class MemoryDeleteOperationDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation") public val operation: MemoryDeleteOperationDto? = null,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 删除计划预览（`POST /api/webui/memory/delete/preview`）；`items` 最多 100 条，[itemCount] 是全量命中数。 */
@Serializable
public data class MemoryDeletePreviewResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("mode") public val mode: String = "",
    @SerialName("selector") public val selector: JsonObject? = null,
    @SerialName("counts") public val counts: MemoryRecordDeleteCountsDto = MemoryRecordDeleteCountsDto(),
    @SerialName("requested_source_count") public val requestedSourceCount: Int = 0,
    @SerialName("matched_source_count") public val matchedSourceCount: Int = 0,
    @SerialName("sources") public val sources: List<String> = emptyList(),
    @SerialName("vector_ids") public val vectorIds: List<String> = emptyList(),
    @SerialName("items") public val items: List<MemoryDeletePreviewItemDto> = emptyList(),
    @SerialName("item_count") public val itemCount: Int = 0,
    @SerialName("dry_run") public val dryRun: Boolean = true,
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 删除计划里的一条；[preview] 对段落是内容摘要、对关系是三元组文本、对实体是名称。 */
@Serializable
public data class MemoryDeletePreviewItemDto(
    @SerialName("item_type") public val itemType: String = "",
    @SerialName("item_hash") public val itemHash: String = "",
    @SerialName("item_key") public val itemKey: String = "",
    @SerialName("label") public val label: String = "",
    @SerialName("preview") public val preview: String = "",
    @SerialName("source") public val source: String = "",
)

/**
 * 物理清除已删除数据的请求体（`POST /api/webui/memory/delete/purge`）。
 *
 * [graceHours] 为 null 表示使用服务端的 `memory.orphan.sweep_grace_hours`；没有删除快照的对象不会被清除。
 */
@Serializable
public data class MemoryDeletePurgeRequestDto(
    @SerialName("grace_hours") public val graceHours: Double? = null,
    @SerialName("limit") public val limit: Int = 1000,
)

/** 物理清除的结果；`success` 恒为 true，是否清到东西看 [purgedCounts]。 */
@Serializable
public data class MemoryDeletePurgeResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("grace_hours") public val graceHours: Double = 0.0,
    @SerialName("purged_deleted_relations") public val purgedDeletedRelations: List<String> = emptyList(),
    @SerialName("purged_paragraph_hashes") public val purgedParagraphHashes: List<String> = emptyList(),
    @SerialName("purged_entity_hashes") public val purgedEntityHashes: List<String> = emptyList(),
    @SerialName("purged_counts") public val purgedCounts: MemoryPurgedCountsDto = MemoryPurgedCountsDto(),
    @SerialName("skipped_without_snapshot") public val skippedWithoutSnapshot: MemoryPurgeSkippedDto = MemoryPurgeSkippedDto(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

/** 物理清除的计数。 */
@Serializable
public data class MemoryPurgedCountsDto(
    @SerialName("relations") public val relations: Int = 0,
    @SerialName("paragraphs") public val paragraphs: Int = 0,
    @SerialName("entities") public val entities: Int = 0,
)

/** 没有删除快照、无法物理清除的对象数。 */
@Serializable
public data class MemoryPurgeSkippedDto(
    @SerialName("relation") public val relation: Int = 0,
    @SerialName("paragraph") public val paragraph: Int = 0,
    @SerialName("entity") public val entity: Int = 0,
)

/**
 * 恢复删除的请求体（`POST /api/webui/memory/delete/restore`）。
 *
 * [operationId] 非空时按操作恢复并忽略其它字段；[mode] 为 relation 时按 [selector] 恢复回收站关系。
 * paragraph / entity / source 的恢复必须给 [operationId]。
 */
@Serializable
public data class MemoryDeleteRestoreRequestDto(
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("mode") public val mode: String = "",
    @SerialName("selector") public val selector: JsonElement? = null,
    @SerialName("reason") public val reason: String = "",
    @SerialName("requested_by") public val requestedBy: String = "webui",
)

/**
 * 恢复删除的结果（`POST /api/webui/memory/delete/restore`）。
 *
 * 按 operation_id 恢复与按 mode=relation 恢复的字段集不同，未出现的字段按缺省处理；
 * 状态不允许恢复时 `success` 为 false，原因在 `error`。
 */
@Serializable
public data class MemoryDeleteRestoreResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("operation_id") public val operationId: String = "",
    @SerialName("status") public val status: String = "",
    @SerialName("restored_entities") public val restoredEntities: List<String> = emptyList(),
    @SerialName("restored_paragraphs") public val restoredParagraphs: List<String> = emptyList(),
    @SerialName("restored_relations") public val restoredRelations: List<String> = emptyList(),
    @SerialName("sources") public val sources: List<String> = emptyList(),
    @SerialName("cleanup") public val cleanup: JsonObject? = null,
    @SerialName("profile_refresh_person_ids") public val profileRefreshPersonIds: List<String> = emptyList(),
    @SerialName("restored_relation_count") public val restoredRelationCount: Int = 0,
    @SerialName("relation_failures") public val relationFailures: List<String> = emptyList(),
    @SerialName("restored_hashes") public val restoredHashes: List<String> = emptyList(),
    @SerialName("restored_count") public val restoredCount: Int = 0,
    @SerialName("failures") public val failures: List<MemoryRestoreFailureDto> = emptyList(),
    @SerialName("error") override val message: String? = null,
) : SuccessEnvelope

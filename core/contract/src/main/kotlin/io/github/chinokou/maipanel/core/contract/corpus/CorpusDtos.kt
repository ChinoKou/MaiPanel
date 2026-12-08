package io.github.chinokou.maipanel.core.contract.corpus

import io.github.chinokou.maipanel.core.contract.envelope.SuccessEnvelope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * 语料域的 DTO（docs/ARCHITECTURE.md §2 第 6 条；契约快照）。
 *
 * 端点分五组：人物与画像、表达方式与审核、黑话、文本学习语料、导入与导出。
 * 带 `success` 字段的响应实现 SuccessEnvelope，没有该字段的三个端点不实现。
 * 字段全部有默认值，缺字段按默认值处理、未知字段忽略；可缺省字段保持 null 或空列表，由 Parser 归一。
 * 时间字段保留服务端原文形态：人物、表达方式与审核日志是 epoch 秒（浮点）；黑话是数据库文本直出；
 * 导入导出与向量索引是 ISO-8601 文本。
 * 批量、审核与导入结果同时保留整体 `success` 与逐项计数或逐项结果，两者不合并成一个布尔值。
 */

// ---------------------------------------------------------------- 人物与画像

/** 人物的群名片；`group_nick_name` 数组元素。 */
@Serializable
public data class GroupNicknameDto(
    @SerialName("group_id") public val groupId: String = "",
    @SerialName("group_cardname") public val groupCardName: String = "",
)

/**
 * 人物档案（`PersonInfoResponse`）。
 *
 * `know_since` 与 `last_know` 是 epoch 秒，没有记录时为 null；`id` 是库内自增 ID，只用于展示，
 * 详情、更新与删除的路径标识是 [personId]。
 */
@Serializable
public data class PersonInfoDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("is_known") public val isKnown: Boolean = false,
    @SerialName("person_id") public val personId: String = "",
    @SerialName("person_name") public val personName: String? = null,
    @SerialName("name_reason") public val nameReason: String? = null,
    @SerialName("platform") public val platform: String = "",
    @SerialName("user_id") public val userId: String = "",
    @SerialName("nickname") public val nickname: String? = null,
    @SerialName("group_nick_name") public val groupNickNames: List<GroupNicknameDto>? = null,
    @SerialName("memory_points") public val memoryPoints: String? = null,
    @SerialName("know_times") public val knowTimes: Int? = null,
    @SerialName("know_since") public val knowSince: Double? = null,
    @SerialName("last_know") public val lastKnow: Double? = null,
)

/** 分页列出人物（`GET /api/webui/person/list`）。 */
@Serializable
public data class PersonListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Int = 0,
    @SerialName("page") public val page: Int = 0,
    @SerialName("page_size") public val pageSize: Int = 0,
    @SerialName("data") public val data: List<PersonInfoDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 人物统计的汇总（`GET /api/webui/person/stats/summary` 的 `data`）。 */
@Serializable
public data class PersonStatsDto(
    @SerialName("total") public val total: Int = 0,
    @SerialName("known") public val known: Int = 0,
    @SerialName("unknown") public val unknown: Int = 0,
    @SerialName("platforms") public val platforms: Map<String, Int> = emptyMap(),
)

/** 人物统计（`GET /api/webui/person/stats/summary`；端点未声明 response_model）。 */
@Serializable
public data class PersonStatsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: PersonStatsDto = PersonStatsDto(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 单个人物详情（`GET /api/webui/person/{person_id}`）。 */
@Serializable
public data class PersonDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: PersonInfoDto? = null,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 增量更新人物档案的请求体（`PATCH /api/webui/person/{person_id}`）；只传要改的字段。 */
@Serializable
public data class PersonUpdateRequestDto(
    @SerialName("person_name") public val personName: String? = null,
    @SerialName("name_reason") public val nameReason: String? = null,
    @SerialName("nickname") public val nickname: String? = null,
    @SerialName("memory_points") public val memoryPoints: String? = null,
    @SerialName("is_known") public val isKnown: Boolean? = null,
)

/** 更新人物的结果（`PATCH /api/webui/person/{person_id}`）。 */
@Serializable
public data class PersonUpdateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: PersonInfoDto? = null,
) : SuccessEnvelope

/** 删除单个人物的结果（`DELETE /api/webui/person/{person_id}`）。 */
@Serializable
public data class PersonDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 批量删除人物的请求体（`POST /api/webui/person/batch/delete`）。 */
@Serializable
public data class PersonBatchDeleteRequestDto(
    @SerialName("person_ids") public val personIds: List<String>,
)

/** 批量删除人物的结果（`POST /api/webui/person/batch/delete`）；不存在的 ID 计入 [failedIds]。 */
@Serializable
public data class PersonBatchDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("deleted_count") public val deletedCount: Int = 0,
    @SerialName("failed_count") public val failedCount: Int = 0,
    @SerialName("failed_ids") public val failedIds: List<String> = emptyList(),
) : SuccessEnvelope

// ---------------------------------------------------------------- 表达方式与审核

/** 表达方式族的聊天流条目（`ChatInfo`）。 */
@Serializable
public data class ChatInfoDto(
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("platform") public val platform: String? = null,
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("target_id") public val targetId: String? = null,
    @SerialName("is_group") public val isGroup: Boolean = false,
    @SerialName("is_legacy") public val isLegacy: Boolean = false,
    @SerialName("is_other_account") public val isOtherAccount: Boolean = false,
    @SerialName("use_expression") public val useExpression: Boolean = true,
    @SerialName("enable_learning") public val enableLearning: Boolean = true,
    @SerialName("expression_count") public val expressionCount: Int? = null,
)

/** 表达方式族的聊天流清单（`GET /api/webui/expression/chat-targets` 与 `GET /api/webui/expression/chats`）。 */
@Serializable
public data class ChatListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: List<ChatInfoDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/**
 * 表达方式条目（`ExpressionResponse`）。
 *
 * 全局记录的 [chatId] 是空串；`last_active_time` 与 `create_date` 是 epoch 秒，`last_active_time`
 * 无记录时服务端写 0。`modified_by` 保留服务端原文，取值归一由 Parser 负责。
 */
@Serializable
public data class ExpressionDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("situation") public val situation: String = "",
    @SerialName("style") public val style: String = "",
    @SerialName("last_active_time") public val lastActiveTime: Double = 0.0,
    @SerialName("chat_id") public val chatId: String = "",
    @SerialName("chat_name") public val chatName: String? = null,
    @SerialName("create_date") public val createDate: Double? = null,
    @SerialName("checked") public val checked: Boolean = false,
    @SerialName("modified_by") public val modifiedBy: String? = null,
)

/** 手动创建表达方式的请求体（`POST /api/webui/expression/`）。 */
@Serializable
public data class ExpressionCreateRequestDto(
    @SerialName("situation") public val situation: String,
    @SerialName("style") public val style: String,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("is_global") public val isGlobal: Boolean = false,
)

/** 创建表达方式的结果（`POST /api/webui/expression/`）。 */
@Serializable
public data class ExpressionCreateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: ExpressionDto? = null,
) : SuccessEnvelope

/** 增量更新表达方式的请求体（`PATCH /api/webui/expression/{expression_id}`）；只传要改的字段。 */
@Serializable
public data class ExpressionUpdateRequestDto(
    @SerialName("situation") public val situation: String? = null,
    @SerialName("style") public val style: String? = null,
    @SerialName("chat_id") public val chatId: String? = null,
)

/** 更新表达方式的结果（`PATCH /api/webui/expression/{expression_id}`）。 */
@Serializable
public data class ExpressionUpdateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: ExpressionDto? = null,
) : SuccessEnvelope

/** 单条表达方式详情（`GET /api/webui/expression/{expression_id}`）。 */
@Serializable
public data class ExpressionDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: ExpressionDto? = null,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 删除表达方式的结果（单条删除与批量删除同形）；数量只在 [message] 里。 */
@Serializable
public data class ExpressionDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 按 ID 批量删除表达方式的请求体（`POST /api/webui/expression/batch/delete`）。 */
@Serializable
public data class ExpressionBatchDeleteRequestDto(
    @SerialName("ids") public val ids: List<Long>,
)

/** 清空指定聊天流表达方式的请求体（`POST /api/webui/expression/clear`）。 */
@Serializable
public data class ExpressionClearRequestDto(
    @SerialName("chat_id") public val chatId: String,
)

/** 清空聊天流表达方式的结果（`POST /api/webui/expression/clear`）。 */
@Serializable
public data class ExpressionClearResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("deleted_count") public val deletedCount: Int = 0,
) : SuccessEnvelope

/** 分页列出表达方式（`GET /api/webui/expression/list` 与 `GET /api/webui/expression/review/list` 同形）。 */
@Serializable
public data class ExpressionListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Int = 0,
    @SerialName("page") public val page: Int = 0,
    @SerialName("page_size") public val pageSize: Int = 0,
    @SerialName("data") public val data: List<ExpressionDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 批量审核的一项（`POST /api/webui/expression/review/batch` 的 `items` 元素）。 */
@Serializable
public data class ExpressionReviewDecisionDto(
    @SerialName("id") public val id: Long,
    @SerialName("approved") public val approved: Boolean,
    @SerialName("require_unchecked") public val requireUnchecked: Boolean = true,
)

/** 批量审核的请求体（`POST /api/webui/expression/review/batch`）；拒绝等于删除记录。 */
@Serializable
public data class ExpressionReviewBatchRequestDto(
    @SerialName("items") public val items: List<ExpressionReviewDecisionDto>,
)

/** 批量审核的逐项结果（`results` 元素）；单条失败不影响整体响应。 */
@Serializable
public data class ExpressionReviewBatchResultDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("success") public val success: Boolean = false,
    @SerialName("message") public val message: String = "",
)

/**
 * 批量审核的结果（`POST /api/webui/expression/review/batch`）。
 *
 * 整体结果看 [success]，逐项结果看 [succeeded]、[failed] 与 [results]；两者不合并。
 */
@Serializable
public data class ExpressionReviewBatchResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Int = 0,
    @SerialName("succeeded") public val succeeded: Int = 0,
    @SerialName("failed") public val failed: Int = 0,
    @SerialName("results") public val results: List<ExpressionReviewBatchResultDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 切换单条人工审核状态的请求体（`PATCH /api/webui/expression/{expression_id}/review-status`）。 */
@Serializable
public data class ExpressionReviewStatusRequestDto(
    @SerialName("approved") public val approved: Boolean,
)

/** 表达方式的 AI 审核日志条目（`GET /api/webui/expression/review/logs` 的 `data` 元素）。 */
@Serializable
public data class ExpressionReviewLogDto(
    @SerialName("id") public val id: String = "",
    @SerialName("created_at") public val createdAt: Double = 0.0,
    @SerialName("expression_id") public val expressionId: Long? = null,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("chat_name") public val chatName: String? = null,
    @SerialName("passed") public val passed: Boolean = false,
    @SerialName("reason") public val reason: String = "",
    @SerialName("situation") public val situation: String = "",
    @SerialName("style") public val style: String = "",
    @SerialName("source") public val source: String = "",
    @SerialName("error") public val error: String? = null,
    @SerialName("rescued") public val rescued: Boolean = false,
    @SerialName("rescued_expression_id") public val rescuedExpressionId: Long? = null,
    @SerialName("rescued_at") public val rescuedAt: Double? = null,
)

/** 最近的表达方式 AI 审核日志（`GET /api/webui/expression/review/logs`）。 */
@Serializable
public data class ExpressionReviewLogListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Int = 0,
    @SerialName("data") public val data: List<ExpressionReviewLogDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 把审核日志对应的表达方式设为人工通过的结果（`POST /api/webui/expression/review/logs/{review_log_id}/approve`）。 */
@Serializable
public data class ExpressionReviewLogApproveResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: ExpressionDto? = null,
) : SuccessEnvelope

/** 审核状态统计（`GET /api/webui/expression/review/stats`）；响应体没有 `success` 信封，字段在顶层。 */
@Serializable
public data class ExpressionReviewStatsDto(
    @SerialName("total") public val total: Int = 0,
    @SerialName("unchecked") public val unchecked: Int = 0,
    @SerialName("passed") public val passed: Int = 0,
    @SerialName("ai_checked") public val aiChecked: Int = 0,
    @SerialName("user_checked") public val userChecked: Int = 0,
)

/** 表达聚类摘要内的一条成员（`clusters[].members` 元素，也是聚类成员列表的元素）。 */
@Serializable
public data class ExpressionClusterMemberDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("situation") public val situation: String = "",
    @SerialName("style") public val style: String = "",
    @SerialName("count") public val count: Int = 0,
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("chat_name") public val chatName: String? = null,
    @SerialName("checked") public val checked: Boolean = false,
    @SerialName("modified_by") public val modifiedBy: String? = null,
)

/** 一个表达聚类（`clusters` 元素，也是聚类成员端点的 `cluster`）。 */
@Serializable
public data class ExpressionClusterDto(
    @SerialName("embedding_profile_marker") public val embeddingProfileMarker: String = "",
    @SerialName("cluster_id") public val clusterId: Long = 0,
    @SerialName("size") public val size: Int = 0,
    @SerialName("members") public val members: List<ExpressionClusterMemberDto> = emptyList(),
)

/**
 * 表达向量索引的聚类摘要（`GET /api/webui/expression/clusters`）。
 *
 * 索引文件不存在时仍返回 200：`index_exists=false`、`clusters=[]`。`embedding_dimension` 为 0 时
 * 服务端输出 null。
 */
@Serializable
public data class ExpressionClusterListResponseDto(
    @SerialName("success") override val success: Boolean = true,
    @SerialName("index_exists") public val indexExists: Boolean = false,
    @SerialName("index_path") public val indexPath: String = "",
    @SerialName("generated_at") public val generatedAt: String? = null,
    @SerialName("updated_at") public val updatedAt: String? = null,
    @SerialName("embedding_model") public val embeddingModel: String? = null,
    @SerialName("embedding_dimension") public val embeddingDimension: Int? = null,
    @SerialName("sample_count") public val sampleCount: Int = 0,
    @SerialName("clusters") public val clusters: List<ExpressionClusterDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 指定聚类的完整成员（`GET /api/webui/expression/clusters/{cluster_id}/members`）；索引不存在时 `cluster` 为 null。 */
@Serializable
public data class ExpressionClusterMemberListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("cluster") public val cluster: ExpressionClusterDto? = null,
    @SerialName("data") public val data: List<ExpressionClusterMemberDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 表达共享组（`GET /api/webui/expression/groups` 的 `data` 元素）。 */
@Serializable
public data class ExpressionGroupDto(
    @SerialName("index") public val index: Int = 0,
    @SerialName("name") public val name: String = "",
    @SerialName("chat_ids") public val chatIds: List<String> = emptyList(),
    @SerialName("members") public val members: List<ChatInfoDto> = emptyList(),
    @SerialName("is_global") public val isGlobal: Boolean = false,
)

/** 表达共享组清单（`GET /api/webui/expression/groups`）。 */
@Serializable
public data class ExpressionGroupListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: List<ExpressionGroupDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 表达方式统计的汇总（`GET /api/webui/expression/stats/summary` 的 `data`）。 */
@Serializable
public data class ExpressionStatsDto(
    @SerialName("total") public val total: Int = 0,
    @SerialName("recent_7days") public val recent7Days: Int = 0,
    @SerialName("chat_count") public val chatCount: Int = 0,
    @SerialName("top_chats") public val topChats: Map<String, Int> = emptyMap(),
)

/** 表达方式总量统计（`GET /api/webui/expression/stats/summary`；端点未声明 response_model）。 */
@Serializable
public data class ExpressionStatsSummaryResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: ExpressionStatsDto = ExpressionStatsDto(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 一个向量分组的计数（`items[].counts`）。 */
@Serializable
public data class ExpressionVectorSpaceCountsDto(
    @SerialName("expression") public val expression: Long = 0,
)

/**
 * 一个表达向量分组（`GET /api/webui/expression/runtime/vectors/spaces` 的 `items` 元素）。
 *
 * [spaceId] 是 embedding profile marker，删除端点用它；[embeddingFingerprint] 是模型身份对象，
 * 常见键 version、hash、model、model_identifier、provider、base_url、dimension 等，旧索引可能只有
 * model 与 dimension，因此按对象保留。[lastUsedAt] 在服务端为 `time.time()` 产出的 epoch 秒浮点，
 * 也可能为 null 或时间文本，保留为 [JsonPrimitive] 交由 Parser 归一。
 */
@Serializable
public data class ExpressionVectorSpaceDto(
    @SerialName("space_id") public val spaceId: String = "",
    @SerialName("embedding_fingerprint") public val embeddingFingerprint: JsonObject = JsonObject(emptyMap()),
    @SerialName("state") public val state: String = "",
    @SerialName("can_delete") public val canDelete: Boolean = false,
    @SerialName("vector_count") public val vectorCount: Long = 0,
    @SerialName("counts") public val counts: ExpressionVectorSpaceCountsDto = ExpressionVectorSpaceCountsDto(),
    @SerialName("size_bytes") public val sizeBytes: Long = 0,
    @SerialName("last_used_at") public val lastUsedAt: JsonPrimitive? = null,
)

/** 表达向量索引的分组清单与补建状态（`GET /api/webui/expression/runtime/vectors/spaces`；未声明 response_model）。 */
@Serializable
public data class ExpressionVectorSpacesResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("items") public val items: List<ExpressionVectorSpaceDto> = emptyList(),
    @SerialName("state") public val state: String = "",
    @SerialName("last_error") public val lastError: String? = null,
    @SerialName("target_space_id") public val targetSpaceId: String = "",
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 删除一个表达向量分组的结果（`DELETE /api/webui/expression/runtime/vectors/spaces/{space_id}`）。 */
@Serializable
public data class ExpressionVectorSpaceDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("deleted") public val deleted: String = "",
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 表达向量历史补建进度（`GET /api/webui/expression/vector-build-progress`）；响应没有 `success` 信封。 */
@Serializable
public data class ExpressionVectorBuildProgressDto(
    @SerialName("status") public val status: String = "",
    @SerialName("completed") public val completed: Int = 0,
    @SerialName("total") public val total: Int = 0,
    @SerialName("percent") public val percent: Double = 0.0,
)

// ---------------------------------------------------------------- 黑话

/**
 * 黑话条目（`JargonResponse`）。
 *
 * `created_timestamp` 与 `updated_timestamp` 是数据库文本直出（`YYYY-MM-DD HH:MM:SS.ffffff`），
 * 空值为空串；归属聊天流是字符串列表，无归属时为空列表。`created_by` 保留服务端原文。
 */
@Serializable
public data class JargonDto(
    @SerialName("id") public val id: Long = 0,
    @SerialName("content") public val content: String = "",
    @SerialName("meaning") public val meaning: String? = null,
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("session_ids") public val sessionIds: List<String> = emptyList(),
    @SerialName("chat_name") public val chatName: String? = null,
    @SerialName("chat_names") public val chatNames: List<String> = emptyList(),
    @SerialName("count") public val count: Int = 0,
    @SerialName("is_jargon") public val isJargon: Boolean = false,
    @SerialName("is_legacy_empty_meaning") public val isLegacyEmptyMeaning: Boolean = false,
    @SerialName("is_complete") public val isComplete: Boolean = false,
    @SerialName("is_global") public val isGlobal: Boolean = false,
    @SerialName("created_by") public val createdBy: String = "",
    @SerialName("created_timestamp") public val createdTimestamp: String? = null,
    @SerialName("updated_timestamp") public val updatedTimestamp: String? = null,
)

/** 黑话族的聊天流条目（`JargonChatInfo`）。 */
@Serializable
public data class JargonChatInfoDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("platform") public val platform: String? = null,
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("target_id") public val targetId: String? = null,
    @SerialName("is_group") public val isGroup: Boolean = false,
    @SerialName("jargon_count") public val jargonCount: Int = 0,
)

/** 分页列出黑话（`GET /api/webui/jargon/list`）。 */
@Serializable
public data class JargonListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("total") public val total: Int = 0,
    @SerialName("page") public val page: Int = 0,
    @SerialName("page_size") public val pageSize: Int = 0,
    @SerialName("data") public val data: List<JargonDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 黑话族的聊天流清单（`GET /api/webui/jargon/chats`）。 */
@Serializable
public data class JargonChatListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: List<JargonChatInfoDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 单条黑话详情（`GET /api/webui/jargon/{jargon_id}`）。 */
@Serializable
public data class JargonDetailResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: JargonDto? = null,
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 手动创建黑话的请求体（`POST /api/webui/jargon/`）。 */
@Serializable
public data class JargonCreateRequestDto(
    @SerialName("content") public val content: String,
    @SerialName("meaning") public val meaning: String? = null,
    @SerialName("session_id") public val sessionId: String? = null,
    @SerialName("session_ids") public val sessionIds: List<String>? = null,
    @SerialName("is_global") public val isGlobal: Boolean = false,
)

/** 创建黑话的结果（`POST /api/webui/jargon/`）。 */
@Serializable
public data class JargonCreateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: JargonDto? = null,
) : SuccessEnvelope

/** 按 ID 批量删除黑话的请求体（`POST /api/webui/jargon/batch/delete`）。 */
@Serializable
public data class JargonBatchDeleteRequestDto(
    @SerialName("ids") public val ids: List<Long>,
)

/** 删除黑话的结果（单条删除与批量删除同形）；[deletedCount] 是实际删除行数。 */
@Serializable
public data class JargonDeleteResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("deleted_count") public val deletedCount: Int = 0,
) : SuccessEnvelope

/**
 * 增量更新黑话的请求体（`PATCH /api/webui/jargon/{jargon_id}`）；只传要改的字段。
 *
 * [createdBy] 只在客户端明确要改创建来源时传入；服务端的枚举取值是 `AI` 与 `MANUAL`。
 */
@Serializable
public data class JargonUpdateRequestDto(
    @SerialName("content") public val content: String? = null,
    @SerialName("meaning") public val meaning: String? = null,
    @SerialName("session_id") public val sessionId: String? = null,
    @SerialName("session_ids") public val sessionIds: List<String>? = null,
    @SerialName("is_global") public val isGlobal: Boolean? = null,
    @SerialName("is_jargon") public val isJargon: Boolean? = null,
    @SerialName("created_by") public val createdBy: JargonCreator? = null,
)

/**
 * 更新黑话的结果（`PATCH /api/webui/jargon/{jargon_id}` 与 `POST /api/webui/jargon/batch/set-jargon`）。
 *
 * 批量设置判定的响应 `data` 恒为 null，因此 [data] 是可空字段。
 */
@Serializable
public data class JargonUpdateResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("data") public val data: JargonDto? = null,
) : SuccessEnvelope

/** 黑话共享组（`GET /api/webui/jargon/groups` 的 `data` 元素）。 */
@Serializable
public data class JargonGroupDto(
    @SerialName("index") public val index: Int = 0,
    @SerialName("name") public val name: String = "",
    @SerialName("session_ids") public val sessionIds: List<String> = emptyList(),
    @SerialName("members") public val members: List<JargonChatInfoDto> = emptyList(),
    @SerialName("is_global") public val isGlobal: Boolean = false,
)

/** 黑话共享组清单（`GET /api/webui/jargon/groups`）。 */
@Serializable
public data class JargonGroupListResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: List<JargonGroupDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 黑话统计的汇总（`GET /api/webui/jargon/stats/summary` 的 `data`）。 */
@Serializable
public data class JargonStatsDto(
    @SerialName("total") public val total: Int = 0,
    @SerialName("confirmed_jargon") public val confirmedJargon: Int = 0,
    @SerialName("confirmed_not_jargon") public val confirmedNotJargon: Int = 0,
    @SerialName("pending") public val pending: Int = 0,
    @SerialName("manual_jargon") public val manualJargon: Int = 0,
    @SerialName("global_count") public val globalCount: Int = 0,
    @SerialName("complete_count") public val completeCount: Int = 0,
    @SerialName("chat_count") public val chatCount: Int = 0,
    @SerialName("top_chats") public val topChats: Map<String, Int> = emptyMap(),
)

/** 黑话统计总览（`GET /api/webui/jargon/stats/summary`）。 */
@Serializable
public data class JargonStatsResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("data") public val data: JargonStatsDto = JargonStatsDto(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

// ---------------------------------------------------------------- 文本学习语料

/** 抽取目标类型（`POST /api/webui/learning/text/extract` 的 `kind`）。 */
@Serializable
public enum class TextLearningKind {
    /** 抽取表达方式候选。 */
    @SerialName("expression")
    Expression,

    /** 抽取黑话候选。 */
    @SerialName("jargon")
    Jargon,
}

/** 长文切段的请求体（`POST /api/webui/learning/text/prepare`）；原文 1–200000 字符。 */
@Serializable
public data class PrepareTextRequestDto(
    @SerialName("text") public val text: String,
)

/** 长文切段的结果（`POST /api/webui/learning/text/prepare`）；响应没有 `success` 信封。 */
@Serializable
public data class PrepareTextResponseDto(
    @SerialName("chunks") public val chunks: List<String> = emptyList(),
)

/** 单段抽取的请求体（`POST /api/webui/learning/text/extract`）；文段 1–4500 字符。 */
@Serializable
public data class ExtractTextRequestDto(
    @SerialName("kind") public val kind: TextLearningKind,
    @SerialName("text") public val text: String,
)

/** 一条抽取候选（`candidates` 元素）；[evidence] 由服务端从原文截取，缺失时为空串。 */
@Serializable
public data class TextLearningCandidateDto(
    @SerialName("title") public val title: String = "",
    @SerialName("description") public val description: String = "",
    @SerialName("evidence") public val evidence: String = "",
)

/** 单段抽取的结果（`POST /api/webui/learning/text/extract`）；响应没有 `success` 信封。 */
@Serializable
public data class ExtractTextResponseDto(
    @SerialName("candidates") public val candidates: List<TextLearningCandidateDto> = emptyList(),
)

// ---------------------------------------------------------------- 导入与导出

/** 表达方式导出的请求体（`POST /api/webui/expression/export`）；三个过滤条件 AND 叠加，都不传即导出全部。 */
@Serializable
public data class ExpressionExportRequestDto(
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("chat_ids") public val chatIds: List<String>? = null,
    @SerialName("ids") public val ids: List<Long>? = null,
)

/**
 * 表达方式导出条目（`ExpressionExportItem`）。
 *
 * 导出响应与导入请求体同形；时间字段是 ISO-8601 文本，`modified_by` 导出时为大写，
 * 导入时服务端忽略大小写、非法值按 null。`content_list` 是 JSON 数组字符串，客户端原样搬运。
 */
@Serializable
public data class ExpressionExportItemDto(
    @SerialName("situation") public val situation: String = "",
    @SerialName("style") public val style: String = "",
    @SerialName("content_list") public val contentList: String = "[]",
    @SerialName("count") public val count: Int = 0,
    @SerialName("last_active_time") public val lastActiveTime: String? = null,
    @SerialName("create_time") public val createTime: String? = null,
    @SerialName("checked") public val checked: Boolean = false,
    @SerialName("modified_by") public val modifiedBy: String? = null,
)

/** 表达方式导出结果（`POST /api/webui/expression/export`）。 */
@Serializable
public data class ExpressionExportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("version") public val version: Int = 0,
    @SerialName("type") public val type: String = "",
    @SerialName("exported_at") public val exportedAt: String = "",
    @SerialName("source_chat_name") public val sourceChatName: String = "",
    @SerialName("count") public val count: Int = 0,
    @SerialName("expressions") public val expressions: List<ExpressionExportItemDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 表达方式导入的请求体（`POST /api/webui/expression/import`）。 */
@Serializable
public data class ExpressionImportRequestDto(
    @SerialName("chat_id") public val chatId: String? = null,
    @SerialName("is_global") public val isGlobal: Boolean = false,
    @SerialName("expressions") public val expressions: List<ExpressionExportItemDto>,
)

/** 表达方式导入的结果（`POST /api/webui/expression/import`）；逐项结果只在计数里。 */
@Serializable
public data class ExpressionImportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("imported_count") public val importedCount: Int = 0,
    @SerialName("skipped_count") public val skippedCount: Int = 0,
    @SerialName("failed_count") public val failedCount: Int = 0,
) : SuccessEnvelope

/** 旧版表达方式库预览的请求体（`POST /api/webui/expression/legacy-import/preview`）。 */
@Serializable
public data class LegacyExpressionPreviewRequestDto(
    @SerialName("db_path") public val dbPath: String,
)

/** 旧版聊天的匹配候选会话（`groups[].matched_sessions` 元素）。 */
@Serializable
public data class LegacyExpressionMatchedSessionDto(
    @SerialName("session_id") public val sessionId: String = "",
    @SerialName("chat_name") public val chatName: String = "",
    @SerialName("account_id") public val accountId: String? = null,
)

/** 旧版表达方式库里的一个旧聊天流分组（`groups` 元素）。 */
@Serializable
public data class LegacyExpressionImportGroupDto(
    @SerialName("old_chat_id") public val oldChatId: String = "",
    @SerialName("expression_count") public val expressionCount: Int = 0,
    @SerialName("platform") public val platform: String? = null,
    @SerialName("target_id") public val targetId: String? = null,
    @SerialName("chat_type") public val chatType: String? = null,
    @SerialName("matched_session_id") public val matchedSessionId: String? = null,
    @SerialName("matched_chat_name") public val matchedChatName: String? = null,
    @SerialName("matched") public val matched: Boolean = false,
    @SerialName("matched_sessions") public val matchedSessions: List<LegacyExpressionMatchedSessionDto> = emptyList(),
)

/**
 * 旧版表达方式库的导入分组预览（`POST /api/webui/expression/legacy-import/preview`）。
 *
 * 多候选时 `matched=true` 但 `matched_session_id` 为 null，由客户端让用户选择。
 */
@Serializable
public data class LegacyExpressionImportPreviewResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("db_path") public val dbPath: String = "",
    @SerialName("total_count") public val totalCount: Int = 0,
    @SerialName("matched_count") public val matchedCount: Int = 0,
    @SerialName("unmatched_count") public val unmatchedCount: Int = 0,
    @SerialName("groups") public val groups: List<LegacyExpressionImportGroupDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 旧聊天流到新聊天流的映射（`mappings` 元素）；`target_chat_ids` 优先于 `target_chat_id`。 */
@Serializable
public data class LegacyExpressionChatMappingDto(
    @SerialName("old_chat_id") public val oldChatId: String,
    @SerialName("target_chat_id") public val targetChatId: String? = null,
    @SerialName("target_chat_ids") public val targetChatIds: List<String>? = null,
)

/** 从旧版表达方式库导入的请求体（`POST /api/webui/expression/legacy-import/import`）。 */
@Serializable
public data class LegacyExpressionImportRequestDto(
    @SerialName("db_path") public val dbPath: String,
    @SerialName("mappings") public val mappings: List<LegacyExpressionChatMappingDto>,
)

/** 旧版表达方式导入的结果（`POST /api/webui/expression/legacy-import/import`）。 */
@Serializable
public data class LegacyExpressionImportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("imported_count") public val importedCount: Int = 0,
    @SerialName("skipped_count") public val skippedCount: Int = 0,
    @SerialName("failed_count") public val failedCount: Int = 0,
    @SerialName("ignored_group_count") public val ignoredGroupCount: Int = 0,
) : SuccessEnvelope

/** 黑话导出的请求体（`POST /api/webui/jargon/export`）；`ids` 与 `session_ids` 同时传是 AND。 */
@Serializable
public data class JargonExportRequestDto(
    @SerialName("ids") public val ids: List<Long>? = null,
    @SerialName("session_ids") public val sessionIds: List<String>? = null,
    @SerialName("include_chat_info") public val includeChatInfo: Boolean = false,
)

/**
 * 黑话导出的迁移目标（`jargons[].targets` 元素）；只包含仍存在于会话表的归属。
 *
 * [type] 的取值是 `group` 与 `private`，由 Parser 归一。
 */
@Serializable
public data class JargonExportTargetDto(
    @SerialName("platform") public val platform: String = "",
    @SerialName("id") public val id: String = "",
    @SerialName("type") public val type: String = "",
    @SerialName("account_id") public val accountId: String? = null,
    @SerialName("scope") public val scope: String? = null,
    @SerialName("count") public val count: Int = 0,
)

/** 黑话导出条目（`JargonExportItem`）；导出响应与导入请求体同形。 */
@Serializable
public data class JargonExportItemDto(
    @SerialName("content") public val content: String = "",
    @SerialName("meaning") public val meaning: String = "",
    @SerialName("count") public val count: Int = 0,
    @SerialName("is_jargon") public val isJargon: Boolean = false,
    @SerialName("is_complete") public val isComplete: Boolean = false,
    @SerialName("is_global") public val isGlobal: Boolean = false,
    @SerialName("created_by") public val createdBy: String = "MANUAL",
    @SerialName("targets") public val targets: List<JargonExportTargetDto>? = null,
)

/** 黑话导出结果（`POST /api/webui/jargon/export`）。 */
@Serializable
public data class JargonExportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("version") public val version: Int = 0,
    @SerialName("type") public val type: String = "",
    @SerialName("exported_at") public val exportedAt: String = "",
    @SerialName("include_chat_info") public val includeChatInfo: Boolean = false,
    @SerialName("count") public val count: Int = 0,
    @SerialName("jargons") public val jargons: List<JargonExportItemDto> = emptyList(),
    @SerialName("message") override val message: String? = null,
) : SuccessEnvelope

/** 黑话导入时同作用域同内容的处理方式（`conflict_strategy`）。 */
@Serializable
public enum class JargonConflictStrategy {
    /** 跳过已有记录。 */
    @SerialName("skip")
    Skip,

    /** 删除旧记录后新建。 */
    @SerialName("overwrite")
    Overwrite,
}

/** 黑话导入的请求体（`POST /api/webui/jargon/import`）。 */
@Serializable
public data class JargonImportRequestDto(
    @SerialName("target_session_ids") public val targetSessionIds: List<String> = emptyList(),
    @SerialName("is_global") public val isGlobal: Boolean = false,
    @SerialName("jargons") public val jargons: List<JargonExportItemDto>,
    @SerialName("conflict_strategy") public val conflictStrategy: JargonConflictStrategy = JargonConflictStrategy.Skip,
)

/** 黑话导入的结果（`POST /api/webui/jargon/import`）；逐项结果只在计数里。 */
@Serializable
public data class JargonImportResponseDto(
    @SerialName("success") override val success: Boolean,
    @SerialName("message") override val message: String? = null,
    @SerialName("imported_count") public val importedCount: Int = 0,
    @SerialName("skipped_count") public val skippedCount: Int = 0,
    @SerialName("failed_count") public val failedCount: Int = 0,
) : SuccessEnvelope

package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 关系维护、V5 生命周期与删除回收的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行；契约快照
 * 第 10、11 节）。
 *
 * 全部方法需要鉴权，响应都带 `success` 信封；业务失败是 HTTP 200 加 `success:false`，原因在 `error`
 * 或 `detail` 上，不能用 HTTP 状态码判断。维护与生命周期动作修改关系状态但不物理删除记录；
 * 物理删除只发生在 [executeDelete] 与 [purgeDeleted]。
 */
public interface MemoryMaintenanceApi {
    /**
     * 冻结关系（`POST /api/webui/memory/maintenance/freeze`）。
     *
     * 走 V5 的 FREEZE 事件降低保留强度，不新建记录；`target` 是关系 hash 或文本关键词，文本最多命中 10 条关系。
     * `hours` 本端点忽略。未命中关系时 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/maintenance/freeze")
    public suspend fun freeze(
        @Body request: MemoryMaintenanceTargetRequestDto,
    ): ApiResult<MemoryMaintenanceWriteResponseDto>

    /**
     * 给关系加保护（`POST /api/webui/memory/maintenance/protect`）。
     *
     * `hours` 为空或 0 时置 `is_pinned=true` 永久保护；大于 0 时只写 `protected_until = now + hours*3600`，
     * 不会置顶。未命中关系时 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/maintenance/protect")
    public suspend fun protect(
        @Body request: MemoryMaintenanceTargetRequestDto,
    ): ApiResult<MemoryMaintenanceWriteResponseDto>

    /**
     * 记忆维护回收站里已删除的关系（`GET /api/webui/memory/maintenance/recycle-bin`）。
     *
     * `items` 直接来自 `deleted_relations` 表，`metadata` 已由服务端解码为对象。[limit] 取 1–200。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/maintenance/recycle-bin")
    public suspend fun recycleBin(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryRecycleBinResponseDto>

    /**
     * 显式强化关系（`POST /api/webui/memory/maintenance/reinforce`）。
     *
     * 提升保留强度、顺延保护截止时间，并写一条 V5 操作审计；`target` 是关系 hash 或文本关键词，不能为空。
     * `hours` 本端点忽略。未命中关系时 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/maintenance/reinforce")
    public suspend fun reinforce(
        @Body request: MemoryMaintenanceTargetRequestDto,
    ): ApiResult<MemoryMaintenanceReinforceResponseDto>

    /**
     * 从回收站恢复关系（`POST /api/webui/memory/maintenance/restore`）。
     *
     * 只对已在回收站里的关系有效，对活跃关系调用会失败；恢复走可恢复 Outbox，`target` 是已删除关系的 hash
     * 或文本关键词。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/maintenance/restore")
    public suspend fun restore(
        @Body request: MemoryMaintenanceTargetRequestDto,
    ): ApiResult<MemoryMaintenanceWriteResponseDto>

    /**
     * V5 遗忘（`POST /api/webui/memory/v5/forget`）。
     *
     * 清掉置顶与保护，并按 FORGET 事件降低保留强度；不做物理删除。`strength` 缺省按 1.0，
     * 小于等于 0 或非有限数时业务失败。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/v5/forget")
    public suspend fun forget(
        @Body request: MemoryLifecycleRequestDto,
    ): ApiResult<MemoryLifecycleActionResponseDto>

    /** V5 回收站（`GET /api/webui/memory/v5/recycle-bin`）；与 [recycleBin] 同一实现，不要两处都轮询。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/v5/recycle-bin")
    public suspend fun v5RecycleBin(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryRecycleBinResponseDto>

    /**
     * V5 强化（`POST /api/webui/memory/v5/reinforce`）。
     *
     * 按 REINFORCE 事件提升强度，并把 `protected_until` 顺延 `max(1, 24*strength)` 小时；与 [reinforce] 的区别是
     * 支持 `strength`、`reason` 与 `updated_by`，且不会被压缩成写入回执。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/v5/reinforce")
    public suspend fun v5Reinforce(
        @Body request: MemoryLifecycleRequestDto,
    ): ApiResult<MemoryLifecycleActionResponseDto>

    /**
     * 永久记住关系（`POST /api/webui/memory/v5/remember-forever`）。
     *
     * 按 REINFORCE 提升强度，并置 `is_pinned=true`、`protected_until=0`，此后不再衰减；要恢复可衰减需再调
     * [forget] 或 [weaken]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/v5/remember-forever")
    public suspend fun rememberForever(
        @Body request: MemoryLifecycleRequestDto,
    ): ApiResult<MemoryLifecycleActionResponseDto>

    /**
     * 从回收站恢复关系并写 V5 操作审计（`POST /api/webui/memory/v5/restore`）。
     *
     * 与 [restore] 走同一条恢复 Outbox，但会写 `operation`；响应的顶层 `operation`（审计行）与 `operation_id`
     * （删除操作 ID）是两个不同的值。`strength` 本端点忽略；未命中已删除关系时 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/v5/restore")
    public suspend fun v5Restore(
        @Body request: MemoryLifecycleRequestDto,
    ): ApiResult<MemoryLifecycleRestoreResponseDto>

    /**
     * V5 生命周期总览（`GET /api/webui/memory/v5/status`）。
     *
     * `target` 为空时只返回全局计数与配置；非空时附上该目标的关系明细，明细条数由 `limit` 限制（1–200）。
     * 明细里的 `items`、`count`、`target` 三个键只在 `target` 非空时出现。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/v5/status")
    public suspend fun lifecycleStatus(
        @Query("target") target: String? = null,
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryLifecycleStatusResponseDto>

    /**
     * V5 削弱（`POST /api/webui/memory/v5/weaken`）。
     *
     * 按 WEAKEN 事件降低保留强度，不删除、不改保护；削弱后的强度参与后续衰减计算，要删除记录请用
     * [executeDelete]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/v5/weaken")
    public suspend fun weaken(
        @Body request: MemoryLifecycleRequestDto,
    ): ApiResult<MemoryLifecycleActionResponseDto>

    /**
     * 执行删除（`POST /api/webui/memory/delete/execute`）。
     *
     * 不可逆动作：按 `mode` 与 `selector` 解析范围后真实删除，写删除操作审计、标记段落与实体删除、备份并删除
     * 关系，再异步排空向量与图谱清理 Outbox。`success` 由是否真的删到东西决定，命中 0 条也是 200 加
     * `success:false`；成功时可用 `operation_id` 在宽限期内调用 [restoreDelete] 恢复。执行内含同步清理，
     * 服务端超时 120 秒，失败时可能缺少 `cleanup` 等字段。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 150)
    @POST("/api/webui/memory/delete/execute")
    public suspend fun executeDelete(
        @Body request: MemoryDeleteRequestDto,
    ): ApiResult<MemoryDeleteExecuteResponseDto>

    /**
     * 删除操作审计列表（`GET /api/webui/memory/delete/operations`），按 `created_at` 倒序。
     *
     * [mode] 为空表示不过滤；列表项不含快照明细，要看明细用 [deleteOperation]。`limit` 取 1–200。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/delete/operations")
    public suspend fun deleteOperations(
        @Query("limit") limit: Int? = null,
        @Query("mode") mode: String? = null,
    ): ApiResult<MemoryDeleteOperationsResponseDto>

    /**
     * 单条删除操作的详情与快照明细（`GET /api/webui/memory/delete/operations/{operation_id}`）。
     *
     * 操作不存在时不抛 404，返回 `success:false` 且 `operation` 为 null。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/delete/operations/{operation_id}")
    public suspend fun deleteOperation(
        @Path("operation_id") operationId: String,
    ): ApiResult<MemoryDeleteOperationDetailResponseDto>

    /**
     * 生成删除计划预览（`POST /api/webui/memory/delete/preview`）。
     *
     * 与 [executeDelete] 用同一套解析逻辑，但不写任何数据（`dry_run`）。`items` 最多回前 100 条，
     * `item_count` 与 `counts` 是全量命中数。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/delete/preview")
    public suspend fun previewDelete(
        @Body request: MemoryDeleteRequestDto,
    ): ApiResult<MemoryDeletePreviewResponseDto>

    /**
     * 物理清除已删除数据（`POST /api/webui/memory/delete/purge`）。
     *
     * 不可逆：清除超过宽限期且已有删除快照的对象，之后无法恢复。没有删除快照的对象只计入
     * `skipped_without_snapshot`；`success` 恒为 true，是否清到东西看 `purged_counts`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/delete/purge")
    public suspend fun purgeDeleted(
        @Body request: MemoryDeletePurgeRequestDto,
    ): ApiResult<MemoryDeletePurgeResponseDto>

    /**
     * 恢复一次删除（`POST /api/webui/memory/delete/restore`）。
     *
     * `operation_id` 非空时按操作恢复并忽略其它字段；`mode=relation` 时按选择器恢复回收站关系。
     * 只有 `pending_cleanup` / `completed` 状态的删除操作可恢复，`restore_pending` / `restored` 会幂等返回当前状态；
     * paragraph / entity / source 的恢复必须给 `operation_id`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/delete/restore")
    public suspend fun restoreDelete(
        @Body request: MemoryDeleteRestoreRequestDto,
    ): ApiResult<MemoryDeleteRestoreResponseDto>
}

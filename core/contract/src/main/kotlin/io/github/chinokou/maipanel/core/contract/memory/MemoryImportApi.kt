package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 记忆域「记忆导入」「记忆包」的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行；契约快照 `memory.md` 第 12、13 节）。
 *
 * 方法、路径与端点索引逐字相同；返回值全部属于 `ApiResult` 家族，全部方法需要鉴权。
 * 导入任务、扫描、迁移、粘贴与回填都是「建任务 + 后台执行」模型：本接口只同步返回任务摘要，
 * 进度经 `GET /api/webui/memory/import/tasks/{task_id}` 轮询。业务失败是 HTTP 200 加 `success:false`。
 * 上传文件（`import/upload`）、上传安装记忆包（`bundles/import`）与下载记忆包
 * （`bundles/download/{file_name}`）是传输端点，声明在 [MemoryImportTransfers]。
 */
public interface MemoryImportApi {
    /** 可作为导入目标的聊天流列表（`GET /api/webui/memory/import/chat-targets`）；字段受服务端响应模型过滤。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/chat-targets")
    public suspend fun chatTargets(): ApiResult<MemoryImportChatTargetsResponseDto>

    /** 导入说明文档与当前导入设置（`GET /api/webui/memory/import/guide`）；服务端可能按当前设置现生成正文。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/guide")
    public suspend fun guide(): ApiResult<MemoryImportGuideResponseDto>

    /**
     * 创建 LPMM 存储到目标目录的转换任务（`POST /api/webui/memory/import/lpmm-convert`）。
     *
     * 输入目录只读，输出目录必须为空；目录不满足要求时返回 `success:false` 而不是 HTTP 错误。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/lpmm-convert")
    public suspend fun createLpmmConvertTask(
        @Body request: MemoryImportLpmmConvertRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /** 创建 LPMM OpenIE JSON 批量导入任务（`POST /api/webui/memory/import/lpmm-openie`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/lpmm-openie")
    public suspend fun createLpmmOpenieTask(
        @Body request: MemoryImportLpmmOpenieRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /**
     * 创建 MaiBot 消息库迁移任务（`POST /api/webui/memory/import/maibot-migration`）。
     *
     * 这是最重的导入方式：同步拷贝与编码；源库、迁移脚本缺失时返回 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/maibot-migration")
    public suspend fun createMaiBotMigrationTask(
        @Body request: MemoryImportMaiBotMigrationRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /**
     * 创建粘贴文本或粘贴 OpenIE JSON 的导入任务（`POST /api/webui/memory/import/paste`）。
     *
     * `content` 为空或超过 `max_paste_chars`、任务队列满时都返回 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/paste")
    public suspend fun createPasteTask(
        @Body request: MemoryImportPasteRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /** 导入路径别名到绝对目录的映射（`GET /api/webui/memory/import/path-aliases`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/path-aliases")
    public suspend fun pathAliases(): ApiResult<MemoryImportPathAliasesResponseDto>

    /**
     * 创建扫描 `raw` 目录的批量导入任务（`POST /api/webui/memory/import/raw-scan`）。
     *
     * 只接受 `.txt`、`.md` 与 `.json`；扫描不到文件或超过任务文件数上限时返回 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/raw-scan")
    public suspend fun createRawScanTask(
        @Body request: MemoryImportRawScanRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /**
     * 把「别名 + 相对路径」解析成绝对路径并校验（`POST /api/webui/memory/import/resolve-path`）。
     *
     * 成功响应没有 `success` 字段，失败时才有 `success:false` 与 `error`；客户端不要自己拼绝对路径。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/resolve-path")
    public suspend fun resolvePath(
        @Body request: MemoryImportResolvePathRequestDto,
    ): ApiResult<MemoryImportResolvePathResponseDto>

    /** 导入运行时的限制与默认值（`GET /api/webui/memory/import/settings`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/settings")
    public suspend fun settings(): ApiResult<MemoryImportSettingsResponseDto>

    /**
     * 导入任务列表，新建在前，并附带当前导入设置（`GET /api/webui/memory/import/tasks`）。
     *
     * [limit] 取 1–200，缺省 50；列表项是任务摘要，不含 `params` 与 `files`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/tasks")
    public suspend fun tasks(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryImportTaskListResponseDto>

    /**
     * 导入任务详情（`GET /api/webui/memory/import/tasks/{task_id}`）。
     *
     * [includeChunks] 为 true 时内联每个文件的全部分块，大任务响应很重；查看分块优先用
     * [taskChunks]。任务不存在时是 200 加业务失败与 `task:null`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/tasks/{task_id}")
    public suspend fun task(
        @Path("task_id") taskId: String,
        @Query("include_chunks") includeChunks: Boolean? = null,
    ): ApiResult<MemoryImportTaskDetailResponseDto>

    /**
     * 取消导入任务（`POST /api/webui/memory/import/tasks/{task_id}/cancel`）。
     *
     * 排队中直接置为已取消，运行中先置 `cancel_requested` 再中断执行；已结束的任务仍返回成功，
     * 状态以返回的 `task.status` 为准。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/tasks/{task_id}/cancel")
    public suspend fun cancelTask(
        @Path("task_id") taskId: String,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /**
     * 分页读取某个导入文件的分块（`GET /api/webui/memory/import/tasks/{task_id}/chunks/{file_id}`）。
     *
     * [offset] 从 0 起，[limit] 取 1–200；任务或文件不存在时是 200 加业务失败。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/import/tasks/{task_id}/chunks/{file_id}")
    public suspend fun taskChunks(
        @Path("task_id") taskId: String,
        @Path("file_id") fileId: String,
        @Query("offset") offset: Int? = null,
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryImportChunksResponseDto>

    /**
     * 重试导入任务中失败的分块与文件（`POST /api/webui/memory/import/tasks/{task_id}/retry`）。
     *
     * 覆盖参数放在 `overrides` 对象里；服务端也接受把覆盖键平铺在请求体顶层。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/tasks/{task_id}/retry")
    public suspend fun retryTask(
        @Path("task_id") taskId: String,
        @Body request: MemoryImportTaskRetryRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /**
     * 创建为已有记忆回填事件时间的任务（`POST /api/webui/memory/import/temporal-backfill`）。
     *
     * 活动存储缺少 `metadata` 目录时返回 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/import/temporal-backfill")
    public suspend fun createTemporalBackfillTask(
        @Body request: MemoryImportTemporalBackfillRequestDto,
    ): ApiResult<MemoryImportTaskSummaryResponseDto>

    /**
     * 已安装记忆包列表，附带每个包的图片资产统计（`GET /api/webui/memory/bundles`）。
     *
     * [limit] 取 1–200，缺省 50；响应不含包的清单。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/bundles")
    public suspend fun bundles(
        @Query("limit") limit: Int? = null,
    ): ApiResult<MemoryBundleListResponseDto>

    /**
     * 按选择器导出记忆包（`POST /api/webui/memory/bundles/export`）。
     *
     * `preview=true` 只返回清单与体积，不写文件；导出成功后可经 [MemoryImportTransfers.bundleDownload]
     * 取回文件。`knowledge` 级别的包只能以 `merge` 安装。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/bundles/export")
    public suspend fun exportBundle(
        @Body request: MemoryBundleExportRequestDto,
    ): ApiResult<MemoryBundleExportResponseDto>

    /**
     * 卸载记忆包（`DELETE /api/webui/memory/bundles/{installation_id}`）。
     *
     * 删除该安装独占的资源，共享资源保留；安装记录缺少资源归属信息时拒绝卸载，返回业务失败。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/memory/bundles/{installation_id}")
    public suspend fun uninstallBundle(
        @Path("installation_id") installationId: String,
    ): ApiResult<MemoryBundleUninstallResponseDto>
}

package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 系统域的 Api 方法（docs/ARCHITECTURE.md §7.1 的系统行与 Bot 账号行）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族，响应信封按方法标注。全部方法需要鉴权。
 *
 * 两个 NDJSON 端点（自更新检查流、AI 文档搜索流）与两个媒体端点（观察面板媒体、缓存图片预览）
 * 分别以 `StreamEndpoint`、`ImageEndpoint` 声明，不在这里。删除与清理都是不可恢复的真实删除；
 * `restart` 与 `selfUpdate/apply` 应答后约 0.5 秒让服务进程退出，全部连接随之中断。
 *
 * `updateNotice` 与 `updateHistory` 在存在不兼容插件或需要核对版本时会明显变慢；调用方单独加载
 * 这类请求，不阻塞其他卡片。
 */
public interface SystemApi {
    /** 主程序运行状态、运行时长与版本（`GET /api/webui/system/status`）。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/system/status")
    public suspend fun status(): ApiResult<SystemStatusDto>

    /** 公告列表（`GET /api/webui/news`）；[force] 为 true 时跳过服务端缓存。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/news")
    public suspend fun news(
        @Query("force") force: Boolean,
    ): ApiResult<NewsDto>

    /** 待展示的版本更新提示（`GET /api/webui/system/update-notice`）；[force] 为 true 时返回调试公告。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/system/update-notice")
    public suspend fun updateNotice(
        @Query("force") force: Boolean,
    ): ApiResult<UpdateNoticeDto>

    /** 确认更新提示（`POST /api/webui/system/update-notice/ack`）；确认状态是服务端的全局状态。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/system/update-notice/ack")
    public suspend fun acknowledgeUpdateNotice(): ApiResult<UpdateNoticeAckDto>

    /**
     * 本地存储概览（`GET /api/webui/system/local-cache`）。
     *
     * 服务端缓存 120 秒；概览不返回表级明细，`database.tables` 恒为空。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/system/local-cache")
    public suspend fun localCache(): ApiResult<LocalCacheStatsDto>

    /** 平台机器人账号列表（`GET /api/webui/bot-accounts`）；`online` 只反映当前注册的平台驱动。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/bot-accounts")
    public suspend fun botAccounts(): ApiResult<BotAccountsDto>

    /**
     * 删除平台机器人账号档案（`DELETE /api/webui/bot-accounts/{account_id}`）。
     *
     * [accountId] 是档案主键，不是平台账号字符串；成功响应 204，没有响应体。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @DELETE("/api/webui/bot-accounts/{account_id}")
    public suspend fun deleteBotAccount(
        @Path("account_id") accountId: Long,
    ): ApiResult<Unit>

    /** 停用平台机器人账号（`POST /api/webui/bot-accounts/{account_id}/disable`），软禁用并保留档案。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/bot-accounts/{account_id}/disable")
    public suspend fun disableBotAccount(
        @Path("account_id") accountId: Long,
    ): ApiResult<BotAccountMutationDto>

    /** 恢复被停用的平台机器人账号（`POST /api/webui/bot-accounts/{account_id}/restore`），对未停用账号幂等。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/bot-accounts/{account_id}/restore")
    public suspend fun restoreBotAccount(
        @Path("account_id") accountId: Long,
    ): ApiResult<BotAccountMutationDto>

    /**
     * 按目标区域清理本地缓存（`POST /api/webui/system/local-cache/cleanup`）。
     *
     * `images`、`emoji`、`log_files` 三个目标是整目录清空；`database_logs` 按表删除记录，可附 VACUUM。
     * 清理不可恢复。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/system/local-cache/cleanup")
    public suspend fun localCacheCleanup(
        @Body request: LocalCacheCleanupRequestDto,
    ): ApiResult<LocalCacheCleanupResultDto>

    /** 浏览 data 目录的单层条目（`GET /api/webui/system/local-cache/data-entries`）；根目录用空串。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/system/local-cache/data-entries")
    public suspend fun dataEntries(
        @Query("relative_path") relativePath: String,
    ): ApiResult<DataEntriesDto>

    /**
     * 删除 data 目录中的非受保护条目（`DELETE /api/webui/system/local-cache/data-entries`）。
     *
     * 请求体是 JSON；文件夹先递归清空再删除自身。受保护条目会被 400 拒绝。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @HTTP(method = "DELETE", path = "/api/webui/system/local-cache/data-entries", hasBody = true)
    public suspend fun deleteDataEntry(
        @Body request: DeleteDataEntryRequestDto,
    ): ApiResult<LocalCacheCleanupResultDto>

    /** 数据库存储明细（`GET /api/webui/system/local-cache/database`），服务端缓存 120 秒。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/system/local-cache/database")
    public suspend fun database(): ApiResult<DatabaseStorageDto>

    /**
     * 对主库执行 WAL checkpoint 与 VACUUM（`POST /api/webui/system/local-cache/database/vacuum`）。
     *
     * 同步执行，大库可到分钟级，期间数据库读写受影响；只回收空闲空间，不删除记录。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/system/local-cache/database/vacuum")
    public suspend fun vacuumDatabase(): ApiResult<DatabaseVacuumDto>

    /**
     * 分页列出图片或表情缓存（`GET /api/webui/system/local-cache/images`）。
     *
     * [target] 取 `images` 或 `emoji`；[startDate] 与 [endDate] 取 `YYYY-MM-DD`，为 null 时不传。
     * 每次请求全量扫描缓存目录并与数据库登记对齐。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/system/local-cache/images")
    public suspend fun cacheImages(
        @Query("target") target: String,
        @Query("page") page: Int,
        @Query("page_size") pageSize: Int,
        @Query("start_date") startDate: String?,
        @Query("end_date") endDate: String?,
    ): ApiResult<CacheImageListDto>

    /**
     * 删除单张缓存图片或表情（`DELETE /api/webui/system/local-cache/images`），请求体是 JSON。
     *
     * `emoji` 会联动删除缩略图并同步移除内存中的表情集合。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @HTTP(method = "DELETE", path = "/api/webui/system/local-cache/images", hasBody = true)
    public suspend fun deleteCacheImage(
        @Body request: DeleteCacheImageRequestDto,
    ): ApiResult<LocalCacheCleanupResultDto>

    /**
     * 按日期区间或保留最近天数批量删除缓存（`DELETE /api/webui/system/local-cache/images/bulk`），
     * 请求体是 JSON。文件多时整个请求耗时长，调用方放宽超时。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 300)
    @HTTP(method = "DELETE", path = "/api/webui/system/local-cache/images/bulk", hasBody = true)
    public suspend fun deleteCacheImagesBulk(
        @Body request: BulkDeleteCacheImagesRequestDto,
    ): ApiResult<LocalCacheCleanupResultDto>

    /** 可分别清理的日志目录清单（`GET /api/webui/system/local-cache/log-directories`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/system/local-cache/log-directories")
    public suspend fun logDirectories(): ApiResult<LogDirectoryListDto>

    /**
     * 清理指定日志目录的内容（`DELETE /api/webui/system/local-cache/log-directories`），请求体是 JSON。
     *
     * `relative_path` 为空串时只清 logs 根下的散文件；目录本身保留。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @HTTP(method = "DELETE", path = "/api/webui/system/local-cache/log-directories", hasBody = true)
    public suspend fun cleanupLogDirectory(
        @Body request: CleanupLogDirectoryRequestDto,
    ): ApiResult<LocalCacheCleanupResultDto>

    /** 名义上的配置热重载（`POST /api/webui/system/reload-config`）；服务端当前是空实现。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/system/reload-config")
    public suspend fun reloadConfig(): ApiResult<MessageResponseDto>

    /**
     * 请求重启主程序（`POST /api/webui/system/restart`）。
     *
     * 应答后约 0.5 秒进程退出，全部 HTTP 与 WebSocket 连接断开；恢复靠轮询 `status` 并比对
     * `start_time`。没有外部启动器的部署停服后不会自动恢复。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/system/restart")
    public suspend fun restart(): ApiResult<MessageResponseDto>

    /**
     * 分页读取历史版本更新记录（`GET /api/webui/system/update-history`），新版本在前。
     *
     * [offset] 为已读偏移，[limit] 取 1 到 10，[section] 只接受 `webui`；翻页使用响应里的
     * `next_offset`，不自行累加。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/system/update-history")
    public suspend fun updateHistory(
        @Query("offset") offset: Int,
        @Query("limit") limit: Int,
        @Query("before_version") beforeVersion: String?,
        @Query("section") section: String?,
    ): ApiResult<UpdateHistoryDto>

    /** 读取自更新状态（`GET /api/webui/system/self-update/status`），只读本地仓库与检查缓存，不联网。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/system/self-update/status")
    public suspend fun selfUpdateStatus(): ApiResult<SelfUpdateStatusDto>

    /**
     * 联网检查更新（`POST /api/webui/system/self-update/check`）。
     *
     * [SelfUpdateCheckRequestDto.force] 为 false 且服务端缓存新鲜时直接回缓存，不按本次传入的来源
     * 联网。检查的实时过程走 `SelfUpdateCheckStreamEndpoint`。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/system/self-update/check")
    public suspend fun checkSelfUpdate(
        @Body request: SelfUpdateCheckRequestDto,
    ): ApiResult<SelfUpdateStatusDto>

    /**
     * 登记更新请求并立即重启（`POST /api/webui/system/self-update/apply`）。
     *
     * 实际更新由外部启动器在重启间隙执行一次；[SelfUpdateApplyRequestDto.expectedCommit] 必须回填
     * 用户确认时看到的目标提交或版本号。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/system/self-update/apply")
    public suspend fun applySelfUpdate(
        @Body request: SelfUpdateApplyRequestDto,
    ): ApiResult<MessageResponseDto>
}

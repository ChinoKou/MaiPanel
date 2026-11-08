package io.github.chinokou.maipanel.core.contract.system

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 系统域的 Api 方法（docs/ARCHITECTURE.md §7.1 的系统行）。
 *
 * 概览使用其中四个端点：实例状态、公告、更新提示与更新提示的确认。方法、路径与端点索引逐字一致；
 * 返回值全部属于 `ApiResult` 家族，响应信封按方法标注。全部方法需要鉴权。
 *
 * `updateNotice` 在存在不兼容插件时会让服务端访问插件市场，响应可能明显变慢；调用方单独加载这条请求，
 * 不阻塞其他卡片。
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
}

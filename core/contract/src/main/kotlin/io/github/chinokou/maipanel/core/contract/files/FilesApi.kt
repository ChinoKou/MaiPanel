package io.github.chinokou.maipanel.core.contract.files

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 文件管理域的 JSON 端点（docs/ARCHITECTURE.md §7.1 的文件行；契约快照 第 1 节）。
 *
 * 管理面 `/api/webui/files/` 前缀下的全部请求需要 Cookie。聊天附件与文件上传是原始字节请求体，
 * 令牌下载、令牌上传与元数据探测是 Cookie 鉴权之外的三条通道，都声明为 `FileTransferEndpoints.kt`
 * 的 `TransferEndpoint`，由 `core:network` 的 `TransferChannel` 执行。
 *
 * 文件功能总开关 `capabilities.files` 关闭时全部端点返回 403，业务失败按 `ApiResult.Failure` 处理。
 */
public interface FilesApi {
    /**
     * 分页列出附件索引与整体存储用量（`GET /api/webui/files`）。
     *
     * [sessionId] 过滤的是附件与会话的绑定关系，与权限无关；[offset] 不小于 0，[limit] 取 1–100，省略时服务端取 50。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/files")
    public suspend fun files(
        @Query("session_id") sessionId: String? = null,
        @Query("offset") offset: Int? = null,
        @Query("limit") limit: Int? = null,
    ): ApiResult<FileListResponseDto>

    /**
     * 列出可作为附件归属或发送目标的聊天会话（`GET /api/webui/files/chats`）。
     *
     * 响应是裸数组，没有分页与排序约定；顺序是服务端的会话注册顺序。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/files/chats")
    public suspend fun chats(): ApiResult<List<FileChatDto>>

    /**
     * 删除附件索引与字节，或只清理平台下载缓存（`DELETE /api/webui/files/{file_ref}`）。
     *
     * [cacheOnly] 为 true 时只删 `origin=remote` 条目的本地缓存，条目回到 `state=remote`；
     * 否则彻底删除索引、聊天绑定与文本解析记录，不可恢复。传输中或读取中返回 409。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/files/{file_ref}")
    public suspend fun deleteFile(
        @Path("file_ref") fileRef: String,
        @Query("cache_only") cacheOnly: Boolean? = null,
    ): ApiResult<MessageResponseDto>

    /**
     * 准备下载：确保字节已保存到本地并签发限时下载地址（`POST /api/webui/files/{file_ref}/download`）。
     *
     * 返回的 [FileDownloadTicketDto.url] 交给 `FilesTransferDownloadEndpoint` 取字节；令牌 300 秒有效、
     * 有效期内可重复使用，过期或下载中断后要重新调用本端点换新地址。`state=remote` 的附件首次调用
     * 可能先下载整个文件，耗时上限为服务端的 `transfer_timeout`。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @RequestTimeout(seconds = 150)
    @POST("/api/webui/files/{file_ref}/download")
    public suspend fun prepareDownload(
        @Path("file_ref") fileRef: String,
    ): ApiResult<FileDownloadTicketDto>

    /**
     * 把附件作为文件消息发送到聊天流（`POST /api/webui/files/{file_ref}/send`）。
     *
     * 结果 `unknown` 表示发送超时或没有拿到回执，可能已经送达；[FileSendResultDto.retryAutomatically]
     * 恒为 false，调用方不得自动重试。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/files/{file_ref}/send")
    public suspend fun send(
        @Path("file_ref") fileRef: String,
        @Body request: FileSendRequestDto,
    ): ApiResult<FileSendResultDto>

    /**
     * 分页读取文本附件的解析文本（`GET /api/webui/files/{file_ref}/text`）。
     *
     * [offset] 与 [limit] 按字符偏移与字符数计，与字节数无关；[limit] 取 1–32000，省略时服务端取 12000。
     * [encoding] 取 [FileTextEncoding] 的 `wireValue`，省略时服务端按 `utf-8-sig` 处理。只支持
     * TXT、Markdown、CSV 与 JSON 文本；`state=remote` 的附件首次调用会先下载，受 `transfer_timeout` 限制。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @RequestTimeout(seconds = 150)
    @GET("/api/webui/files/{file_ref}/text")
    public suspend fun text(
        @Path("file_ref") fileRef: String,
        @Query("offset") offset: Int? = null,
        @Query("limit") limit: Int? = null,
        @Query("encoding") encoding: String? = null,
    ): ApiResult<FileTextPageDto>
}

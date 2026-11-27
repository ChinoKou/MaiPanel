package io.github.chinokou.maipanel.core.contract.reasoning

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 推理过程域的 Api 方法（docs/ARCHITECTURE.md §7.1 的推理过程行；契约快照）。
 *
 * 方法、路径与端点索引逐字一致，返回值属于 `ApiResult` 家族；全部方法需要鉴权。10 个端点里
 * `/reasoning-process/image` 返回图片字节，声明为 `ReasoningImageEndpoint` 的 `ImageEndpoint`，
 * `/reasoning-process/html` 返回 HTML 文本，按文本响应声明在本接口。
 *
 * 除 `active-context` 与 `replay` 外都是磁盘扫描：日志量大时 `/files` 明显变慢，带 `action` 或
 * `search` 时服务端逐条水合文件内容。`replay` 是唯一会真实调用 LLM 的方法：产生费用、受供应商
 * 限流，可能持续数十秒。
 */
public interface ReasoningApi {
    /**
     * 读取某个运行中聊天流的实时上下文摘要（`GET /api/webui/reasoning-process/active-context`）。
     *
     * [sessionId] 是真实聊天流 ID，不是日志目录名；未注册的聊天流返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/active-context")
    public suspend fun activeContext(
        @Query("session_id") sessionId: String,
    ): ApiResult<ReasoningActiveContextDto>

    /**
     * 读取单条推理日志内容（`GET /api/webui/reasoning-process/file`）。
     *
     * [path] 必须是相对 `logs/maisaka_prompt` 的路径，绝对路径、含 `..` 或逃出日志根都是 400；
     * 只接受 `.txt` 与 `.json`。顶层元数据字段为 null 是旧日志的正常表现。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/file")
    public suspend fun file(
        @Query("path") path: String,
    ): ApiResult<ReasoningFileDto>

    /**
     * 分页列出推理日志条目（`GET /api/webui/reasoning-process/files`）。
     *
     * 一个请求同时返回列表与阶段、会话两级导航。[stage] 为 null、空串或 `all` 都按 `planner` 处理；
     * [session] 为 null、`auto`、`all` 或空串时取最新会话，`__all_group_chats__` 聚合该阶段全部群聊；
     * [action] 按动作或工具名过滤（大小写不敏感的子串），[search] 在条目文本字段里过滤；
     * [targetStem] 命中时把响应的 `page` 翻到该条所在页，不改变条目集合。[page] 不小于 1，
     * [pageSize] 取 10 到 200。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/files")
    public suspend fun files(
        @Query("stage") stage: String? = null,
        @Query("session") session: String? = null,
        @Query("action") action: String? = null,
        @Query("search") search: String? = null,
        @Query("target_stem") targetStem: String? = null,
        @Query("page") page: Int? = null,
        @Query("page_size") pageSize: Int? = null,
    ): ApiResult<ReasoningFileListDto>

    /**
     * 读取推理日志的 HTML 预览（`GET /api/webui/reasoning-process/html`）。
     *
     * [path] 只接受日志根下的 `.html` 相对路径。返回的是主程序生成的调试快照，内部脚本与样式随
     * 版本变化，客户端只把它当容器交给网页宿主，不解析其结构。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/html")
    public suspend fun html(
        @Query("path") path: String,
    ): ApiResult<String>

    /**
     * 用可编辑的 Context Items 重放一次推理请求（`POST /api/webui/reasoning-process/replay`）。
     *
     * 真实调用 [ReasoningReplayRequestDto.modelName] 指定的模型：产生费用、受供应商限流，可能持续
     * 数十秒。Items 反序列化失败返回 200 加 `success:false`，按业务失败呈现。
     */
    @RequestTimeout(seconds = 180)
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/reasoning-process/replay")
    public suspend fun replay(
        @Body request: ReasoningReplayRequestDto,
    ): ApiResult<ReasoningReplayResponseDto>

    /** 只列推理阶段概览（`GET /api/webui/reasoning-process/stages`）；日志根不存在时返回两个空数组。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/stages")
    public suspend fun stages(): ApiResult<ReasoningStagesDto>

    /**
     * 清空指定阶段下的全部推理日志（`DELETE /api/webui/reasoning-process/stages/{stage}`）。
     *
     * 递归删除整个阶段目录，没有回收站，属于不可撤销写入；[stage] 为空串或 `all` 时按 `planner`
     * 处理，目录不存在时返回 200 加 `deleted_files:0`。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @DELETE("/api/webui/reasoning-process/stages/{stage}")
    public suspend fun deleteStage(
        @Path("stage") stage: String,
    ): ApiResult<ReasoningStageDeleteDto>

    /**
     * 正查某次请求输出里发起的工具调用记录（`GET /api/webui/reasoning-process/tool-call-records`）。
     *
     * [session] 是日志会话目录名；[sourceStem] 是发起请求的毫秒 stem，必须为纯数字，服务端只在
     * `[sourceStem, sourceStem + 30 分钟]` 内匹配。启发式定位可能漏掉部分记录：找不到的
     * `call_id` 不出现在结果里。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/tool-call-records")
    public suspend fun toolCallRecords(
        @Query("session") session: String,
        @Query("source_stem") sourceStem: String,
        @Query("source_stage") sourceStage: String? = null,
        @Query("call_id") callIds: List<String> = emptyList(),
    ): ApiResult<ReasoningToolCallRecordsDto>

    /**
     * 从工具自己的推理记录反查发起这次调用的请求记录
     * （`GET /api/webui/reasoning-process/tool-call-source`）。
     *
     * [stage] 是工具记录所在阶段，[stem] 与 [callId] 必填且 `stem` 必须为纯数字；找不到时响应里
     * `record` 为 null，不报错。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/reasoning-process/tool-call-source")
    public suspend fun toolCallSource(
        @Query("session") session: String,
        @Query("stage") stage: String,
        @Query("stem") stem: String,
        @Query("call_id") callId: String,
    ): ApiResult<ReasoningToolCallSourceDto>
}

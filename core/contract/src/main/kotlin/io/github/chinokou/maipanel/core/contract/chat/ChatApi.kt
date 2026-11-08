package io.github.chinokou.maipanel.core.contract.chat

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 聊天域的 Api 方法（docs/ARCHITECTURE.md §7.1 的聊天与适配器策略两行）。
 *
 * 方法、路径与端点索引逐字一致；22 个端点全部需要 Cookie 鉴权。分为五组：适配器策略、内置聊天室历史与元信息、
 * 配置目标解析、聊天流清单与详情、聊天流配置写入。
 *
 * 本接口只覆盖 HTTP 侧；本地聊天室的实时收发消息是 WebSocket `chat` 域的事件与调用，不属于本接口。
 * 除 `info` 是裸字典外，其余响应都带 `success` 标志；`persons` 与 `platforms` 的查询异常同样以 200 返回
 * `success:false`，由调用方按业务失败处理。
 *
 * 7 个写端点（`adapters/plugins/{plugin_id}/policy` 的 PUT 以外没有 detail 回显）成功后返回完整的
 * [ChatSessionDetailDto] 回显，写完直接用回显刷新本地状态，不必再 GET 详情。
 */
public interface ChatApi {
    // ------------------------------------------------------------ 一、适配器策略

    /**
     * 读某个适配器插件在主程序侧的群聊 / 私聊放行规则（`GET /api/chat/adapters/plugins/{plugin_id}/policy`）。
     *
     * [pluginId] 是适配器插件 ID，不是驱动实例 ID；空白由服务端返回 400。只读，不要求适配器在线；
     * 适配器未运行时 [ChatAdapterPluginPolicyResponseDto.activeIdentity] 为 null，此时服务端按插件 ID 单键匹配，
     * 读到的条目可能与运行时求值不一致。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/adapters/plugins/{plugin_id}/policy")
    public suspend fun adapterPluginPolicy(
        @Path("plugin_id") pluginId: String,
    ): ApiResult<ChatAdapterPluginPolicyResponseDto>

    /**
     * 更新某个适配器插件的群聊 / 私聊放行规则（`PUT /api/chat/adapters/plugins/{plugin_id}/policy`）。
     *
     * 适配器必须正在运行，否则服务端返回 404。请求体的 `group`、`private` 缺省按
     * `default_action:"inherit"` 加空名单处理；`policy_groups` 为 null 表示不改动已有分组；
     * `active_group` 必须与 `policy_groups` 同传，只传 `active_group` 一定 400。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/adapters/plugins/{plugin_id}/policy")
    public suspend fun updateAdapterPluginPolicy(
        @Path("plugin_id") pluginId: String,
        @Body request: ChatAdapterPolicyUpdateRequestDto,
    ): ApiResult<ChatAdapterPluginPolicyResponseDto>

    /** 读适配器的全局默认动作（`GET /api/chat/adapters/policy/defaults`）；未配置时两项都是 `allow`。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/adapters/policy/defaults")
    public suspend fun adapterPolicyDefaults(): ApiResult<ChatAdapterPolicyDefaultsResponseDto>

    /**
     * 改适配器的全局默认动作（`PUT /api/chat/adapters/policy/defaults`）。
     *
     * 两个字段都会被写：只改一边时另一边会按请求体默认值 `allow` 覆盖，调用方要改单边就必须两边都带当前值。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/adapters/policy/defaults")
    public suspend fun updateAdapterPolicyDefaults(
        @Body request: ChatAdapterPolicyDefaultsRequestDto,
    ): ApiResult<ChatAdapterPolicyDefaultsResponseDto>

    // ------------------------------------------------------------ 二、内置聊天室历史与元信息

    /**
     * 读内置聊天室的最近历史消息（`GET /api/chat/history`），按时间升序返回。
     *
     * 目标解析规则固定写在服务端：传 [groupId] 读虚拟群聊（`platform` 恒为 `webui`），不传读内置私聊
     * （`platform` 恒为 `internal`、`target_id` 恒为 `owner`）；其它平台的历史不在本端点覆盖范围。
     * [limit] 取 1–200，超出由服务端返回 422；数据库读失败只记日志并返回空列表，响应仍是 `success:true`。
     * `message_type` 为 `rich` 时 [ChatHistoryMessageDto.segments] 才非 null，其中的图片、表情与语音是
     * 内联 base64 data URL，单条可达数 MB。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/history")
    public suspend fun history(
        @Query("limit") limit: Int?,
        @Query("group_id") groupId: String?,
    ): ApiResult<ChatHistoryResponseDto>

    /**
     * 清空对应目标的历史消息（`DELETE /api/chat/history`），只删消息行，不动聊天流本身。
     *
     * 目标解析同 [history]：[groupId] 传了清虚拟群聊，不传清内置私聊。异常被服务端吞掉，失败也返回
     * `success:true`；实际清空条数只在 [MessageResponseDto.message] 的文字里，客户端必须解析它，
     * 不能凭 `success` 判断是否删到了记录。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/chat/history")
    public suspend fun clearHistory(
        @Query("group_id") groupId: String?,
    ): ApiResult<MessageResponseDto>

    /**
     * 读内置聊天室的元信息（`GET /api/chat/info`）。
     *
     * 响应是裸字典，没有 `success` 包装；`platform` 恒为 `internal`，`active_sessions` 是当前在线的
     * 逻辑聊天会话数，不是历史会话数。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/chat/info")
    public suspend fun info(): ApiResult<ChatInfoDto>

    /**
     * 按平台查机器人认识的人（`GET /api/chat/persons`）。
     *
     * [platform] 必须与人物库里的平台名完全一致；[search] 子串匹配称呼、昵称与用户 ID；[limit] 取 1–200。
     * 查询异常时服务端仍返回 200，响应是 `success:false` 加非空 `error`、`persons` 为空列表。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/persons")
    public suspend fun persons(
        @Query("platform") platform: String,
        @Query("search") search: String?,
        @Query("limit") limit: Int?,
    ): ApiResult<ChatPersonListResponseDto>

    /**
     * 从人物库聚合出有哪些平台、各有多少人（`GET /api/chat/platforms`），按人数倒序。
     *
     * 数据源是人物记录，不是适配器在线状态；查询异常时同样返回 200 加 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/platforms")
    public suspend fun platforms(): ApiResult<ChatPlatformListResponseDto>

    // ------------------------------------------------------------ 三、配置目标解析

    /**
     * 把「平台 + 群号 / 用户 ID + 聊天类型」解析成真实聊天流（`GET /api/chat/resolve-target`）。
     *
     * 多条命中时取最活跃的一条。[ruleType] 只有 `private` 走私聊，其余取值按 `group` 处理；
     * [platform] 或 [itemId] 为空时恒为未命中。解析路径不统计消息数，命中项的计数恒为 0。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/resolve-target")
    public suspend fun resolveTarget(
        @Query("platform") platform: String,
        @Query("item_id") itemId: String,
        @Query("rule_type") ruleType: String?,
    ): ApiResult<ChatResolveTargetResponseDto>

    /**
     * 批量解析配置目标（`POST /api/chat/resolve-targets`），一次最多取前 200 项，超出直接截断且不报错。
     *
     * 请求体是必需的：完全不带 body 由服务端返回 422，传 `{}` 等于空目标列表。
     * 结果与入参一一对应，重复目标各返回一次；命中项的计数同样恒为 0。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/chat/resolve-targets")
    public suspend fun resolveTargets(
        @Body request: ChatResolveTargetsRequestDto,
    ): ApiResult<ChatResolveTargetsResponseDto>

    // ------------------------------------------------------------ 四、聊天流清单与详情

    /**
     * 分页列出全部真实聊天流（`GET /api/chat/sessions`），按最后活跃倒序，NULL 排最后。
     *
     * [limit] 取 1–1000，[offset] 不小于 0，越界由服务端返回 422。响应里的 `total` 是本页条数，
     * 不是全库总数；翻页直到返回条数小于 [limit] 即到尾。服务端每次还要跑四个批量统计，
     * 客户端用小 `limit` 分批拉取。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/sessions")
    public suspend fun sessions(
        @Query("limit") limit: Int?,
        @Query("offset") offset: Int?,
    ): ApiResult<ChatSessionListResponseDto>

    /**
     * 批量查这些聊天流当前是否被适配器放行（`POST /api/chat/sessions/adapter-status`）。
     *
     * 请求体是必需的：字段都有默认值，传 `{}` 等于空查询，完全不带 body 由服务端返回 422。
     * 数据库里不存在的 `session_id` 不会出现在结果里，按「无状态」处理；判定只统计同平台适配器。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/chat/sessions/adapter-status")
    public suspend fun sessionAdapterStatus(
        @Body request: ChatAdapterStatusQueryRequestDto,
    ): ApiResult<ChatAdapterStatusResponseDto>

    /**
     * 读单个聊天流的全量详情（`GET /api/chat/sessions/{session_id}`）。
     *
     * [sessionId] 是 [ChatStreamDto.sessionId]，空白由服务端返回 400，流不存在返回 404。
     * 详情里的 `display_name` 不读最新消息补名，可能与列表端点不同；`current_time` 是服务端本地时间。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/chat/sessions/{session_id}")
    public suspend fun sessionDetail(
        @Path("session_id") sessionId: String,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 物理删除聊天流及其直接归属的数据库记录（`DELETE /api/chat/sessions/{session_id}`）。
     *
     * 不可逆、跨平台生效；黑话只做解链，不直接删共享条目。空白 [sessionId] 由服务端返回 400，流不存在返回 404。
     * 删除项里 `adapter_policy_overrides` 与 `jargons` 是有条件出现的，其余固定出现。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/chat/sessions/{session_id}")
    public suspend fun deleteSession(
        @Path("session_id") sessionId: String,
    ): ApiResult<ChatSessionDeleteResponseDto>

    // ------------------------------------------------------------ 五、聊天流配置写入

    /**
     * 为聊天流在某个运行中的适配器上写显式放行 / 阻止覆盖，或删除覆盖
     * （`PUT /api/chat/sessions/{session_id}/adapters/policy`）。
     *
     * [ChatSessionAdapterPolicyRequestDto.adapterId] 取详情 `adapters[].adapter_id`，不是 `plugin_id`。
     * 适配器必须在线，否则 404；适配器与聊天流的平台不一致返回 400；`action=inherit` 会把目标 ID 从
     * 放行与拒绝名单里同时移除。写入到适配器策略文件，不触发热重载。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/sessions/{session_id}/adapters/policy")
    public suspend fun updateSessionAdapterPolicy(
        @Path("session_id") sessionId: String,
        @Body request: ChatSessionAdapterPolicyRequestDto,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 为聊天流写一条精确学习规则（`PUT /api/chat/sessions/{session_id}/learning/{kind}`）。
     *
     * [kind] 只能是 `expression` 或 `jargon`，其余取值由服务端返回 400。请求体的 `use` 与 `learn`
     * 相互独立、缺省即 true，每次显式写，不沿用旧值。响应回显保存后实际命中的规则。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/sessions/{session_id}/learning/{kind}")
    public suspend fun updateLearningRule(
        @Path("session_id") sessionId: String,
        @Path("kind") kind: String,
        @Body request: ChatLearningUpdateRequestDto,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 切换私聊的暂停回复开关（`PUT /api/chat/sessions/{session_id}/private-reply-pause`）。
     *
     * 只适用于私聊，群聊调用返回 400。请求体的 `paused` 是必填字段且允许取 null：
     * true 暂停、false 恢复、null 删除本流覆盖并跟随全局开关；字段缺失由服务端返回 422。
     * 回显里的 `private_reply.paused` 是生效值，`has_override` 才表示本流是否有专属条目。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/sessions/{session_id}/private-reply-pause")
    public suspend fun updatePrivateReplyPause(
        @Path("session_id") sessionId: String,
        @Body request: ChatPrivateReplyPauseRequestDto,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 为聊天流新增或替换一条专属 Prompt（`PUT /api/chat/sessions/{session_id}/prompts`）。
     *
     * [index] 不传表示追加新条目，传表示替换该下标的条目；它是全局 `chat_prompts` 数组的下标，
     * 只能取自详情 `prompts.chat_prompts[].index`，不能用「本流第几条」去猜。请求体的 `prompt` 会由服务端
     * 去掉首尾空白，strip 后为空返回 400。保存会重建整个数组，无法解析的旧条目被丢弃，之后的下标可能前移。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/sessions/{session_id}/prompts")
    public suspend fun savePrompt(
        @Path("session_id") sessionId: String,
        @Query("index") index: Int?,
        @Body request: ChatPromptSaveRequestDto,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 删除聊天流的一条专属 Prompt（`DELETE /api/chat/sessions/{session_id}/prompts/{index}`）。
     *
     * [index] 是全局 `chat_prompts` 数组下标；下标越界或该条不属于本流返回 404。删除后后面的条目下标前移，
     * 连续删除时从大下标往小删，或每次用回显里的新下标。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/chat/sessions/{session_id}/prompts/{index}")
    public suspend fun deletePrompt(
        @Path("session_id") sessionId: String,
        @Path("index") index: Int,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 为群聊聊天流新增 / 更新一条精确发言频率规则（`PUT /api/chat/sessions/{session_id}/talk-frequency`）。
     *
     * 仅群聊可用，私聊调用返回 400。[ChatTalkFrequencySaveRequestDto.value] 是 0–1 的概率（含端点），
     * 越界由服务端返回 422；保存会把全局开关置为 true。替换定位顺序为：同目标加同 `time` 的规则，
     * 找不到再回退 `previous_time` 指定的那条，都找不到就追加。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/chat/sessions/{session_id}/talk-frequency")
    public suspend fun saveTalkFrequency(
        @Path("session_id") sessionId: String,
        @Body request: ChatTalkFrequencySaveRequestDto,
    ): ApiResult<ChatSessionDetailResponseDto>

    /**
     * 删除群聊聊天流的一条精确发言频率规则（`DELETE /api/chat/sessions/{session_id}/talk-frequency`）。
     *
     * 仅群聊可用。[time] 必须与待删规则的时段完全一致；不传只匹配时段为空串的规则，
     * 用 `*` 建的规则必须传 `time=*` 才删得到，找不到返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/chat/sessions/{session_id}/talk-frequency")
    public suspend fun deleteTalkFrequency(
        @Path("session_id") sessionId: String,
        @Query("time") time: String?,
    ): ApiResult<ChatSessionDetailResponseDto>
}

package io.github.chinokou.maipanel.core.contract.memory

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * 记忆运行时配置与运行时的 Api 方法（docs/ARCHITECTURE.md §7.1 的记忆行；契约快照 第 8、9 节）。
 *
 * 全部方法需要鉴权，响应都带 `success` 信封。写配置失败是 400 加 `detail` 字符串，重载失败是 500；
 * 运行时动作类端点多数会把失败放在 HTTP 200 加 `success:false` 里，必须按 `success` 判断。
 * 自动保存开关与配置写入口只改内存，要持久化必须再调 [saveRuntimeConfig]。
 */
public interface MemoryRuntimeApi {
    /** 读归一化后的 `[a_memorix]` 配置树（`GET /api/webui/memory/config`）；读配置不经过记忆组件，不会出现 503。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/config")
    public suspend fun memoryConfig(): ApiResult<MemoryConfigResponseDto>

    /**
     * 结构化更新 `[a_memorix]` 配置（`PUT /api/webui/memory/config`）。
     *
     * 与现有配置**合并**，不整段替换；写入前做配置模型校验，写后备份并热重载。400 表示配置数据校验失败；
     * 500 的重载失败可能已经改动过配置文件，不要盲目重试同一个请求体，先重新读取确认当前状态。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/webui/memory/config")
    public suspend fun updateMemoryConfig(
        @Body request: MemoryConfigUpdateRequestDto,
    ): ApiResult<MemoryConfigSaveResponseDto>

    /**
     * 读配置的原始 TOML 文本（`GET /api/webui/memory/config/raw`）。
     *
     * 文本从归一化配置重新渲染，与磁盘原文不保证逐字一致，注释与键顺序会丢失。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/config/raw")
    public suspend fun memoryConfigRaw(): ApiResult<MemoryConfigRawResponseDto>

    /**
     * 用原始 TOML 整段替换 `[a_memorix]` 段（`PUT /api/webui/memory/config/raw`）。
     *
     * 替换语义：少写的键会被抹掉并回落默认值；先做 TOML 语法校验，再做配置模型校验，写后备份并热重载。
     * 400 表示 TOML 或配置数据不合法；500 的重载失败可能已经改动过配置文件。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/webui/memory/config/raw")
    public suspend fun updateMemoryConfigRaw(
        @Body request: MemoryConfigRawUpdateRequestDto,
    ): ApiResult<MemoryConfigSaveResponseDto>

    /**
     * 读配置 schema（`GET /api/webui/memory/config/schema`），用于动态渲染设置表单。
     *
     * schema 文件缺失时服务端不报错，返回空 `sections` 的兜底结构，此时只能退化成原始 TOML 编辑。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/config/schema")
    public suspend fun memoryConfigSchema(): ApiResult<MemoryConfigSchemaResponseDto>

    /**
     * 读取自动保存开关（`GET /api/webui/memory/runtime/auto-save`）。
     *
     * 读取失败不会返回非 200，而是 `success:false` 且 `auto_save:false`；客户端无法区分「开关关闭」与
     * 「读取失败」，要判断真实配置请读 [runtimeConfig]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/runtime/auto-save")
    public suspend fun autoSave(): ApiResult<MemoryAutoSaveResponseDto>

    /**
     * 设置自动保存开关（`POST /api/webui/memory/runtime/auto-save`）。
     *
     * 只改内存中的运行时配置，不落盘；要持久化必须再调 [saveRuntimeConfig]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/runtime/auto-save")
    public suspend fun setAutoSave(
        @Body request: MemoryAutoSaveRequestDto,
    ): ApiResult<MemoryAutoSaveResponseDto>

    /**
     * 记忆运行时配置快照与能力状态（`GET /api/webui/memory/runtime/config`）。
     *
     * `config` 是整棵配置树，字段随服务端实现变化，只按需取已知键；`retrieval_mode` 与
     * `embedding_fingerprint_status` 的具体取值不稳定，不做封闭枚举。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/runtime/config")
    public suspend fun runtimeConfig(): ApiResult<MemoryRuntimeConfigResponseDto>

    /**
     * 把内存中的运行时配置落盘（`POST /api/webui/memory/runtime/save`）。
     *
     * 没有请求体；自动保存开关与配置写入口的改动只有调用本方法后才持久化。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/runtime/save")
    public suspend fun saveRuntimeConfig(): ApiResult<MemoryRuntimeSaveResponseDto>

    /**
     * 执行一次 embedding 运行时自检（`GET /api/webui/memory/runtime/self-check`）。
     *
     * **有副作用**：会真实发起一次 embedding encode，并把结果写进服务端的降级状态，可能改写
     * `embedding_degraded`。结果里 `success` 与 `report.ok` 同值，失败时外层仍是 HTTP 200。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/runtime/self-check")
    public suspend fun selfCheck(): ApiResult<MemorySelfCheckResponseDto>

    /**
     * 用户主动重测 embedding 自检（`POST /api/webui/memory/runtime/self-check/refresh`）。
     *
     * 实现与 [selfCheck] 完全一致，同样会发起真实 embedding 请求并改写降级状态，不适合高频轮询。没有请求体。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/memory/runtime/self-check/refresh")
    public suspend fun refreshSelfCheck(): ApiResult<MemorySelfCheckResponseDto>

    /**
     * 同步重建全部向量（`POST /api/webui/memory/runtime/vectors/rebuild`）。
     *
     * 副作用与幂等性：重建期间检索被临时置为降级，服务端给这次调用 600 秒超时；同一时刻只允许一个重建任务，
     * 并发触发时返回 HTTP 200 加 `success:false` 与 `error: vector_rebuild_running`。这是同步长任务，调用方
     * 需要单独的超时与加载状态，不要用普通 30 秒超时轮询。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 620)
    @POST("/api/webui/memory/runtime/vectors/rebuild")
    public suspend fun rebuildVectors(
        @Body request: MemoryVectorRebuildRequestDto,
    ): ApiResult<MemoryVectorRebuildResponseDto>

    /** 列出按 embedding 指纹归档的向量空间目录（`GET /api/webui/memory/runtime/vectors/spaces`）；按 `last_used_at` 倒序。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/memory/runtime/vectors/spaces")
    public suspend fun vectorSpaces(): ApiResult<MemoryVectorSpacesResponseDto>

    /**
     * 删除一个未被当前运行使用的向量空间目录（`DELETE /api/webui/memory/runtime/vectors/spaces/{space_id}`）。
     *
     * 不可逆：目录与其中的向量被删除。`space_id` 是 64 位小写十六进制目录名，必须原样回传；能否删除只看服务端
     * 返回的 `can_delete`。404 表示 ID 非法或目录不存在，409 表示该空间是当前生效或正在同步的空间，
     * 两者的 `detail` 是固定错误码字符串（`vector_space_not_found` / `vector_space_in_use`）。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/memory/runtime/vectors/spaces/{space_id}")
    public suspend fun deleteVectorSpace(
        @Path("space_id") spaceId: String,
    ): ApiResult<MemoryVectorSpaceDeleteResponseDto>
}

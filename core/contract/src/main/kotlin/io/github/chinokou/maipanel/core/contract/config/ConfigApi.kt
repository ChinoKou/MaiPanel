package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 主配置、模型配置、Prompt、适配器配置与 MCP 的 Api 方法（docs/ARCHITECTURE.md §7.1）。
 *
 * 全部方法需要鉴权。带 `success` 标志的响应按 `Success` 信封声明，`message` 可缺省；
 * 没有信封的响应（MCP 状态快照与 Prompt 预览原文）按 `None` 声明。服务端写入校验失败为 400 加
 * `detail` 字符串，请求体形态错误为 422。
 *
 * 写入端点分两类：主配置写入口（整树、分节、原文）**不显式触发热重载**，由文件监视器异步生效，
 * 写盘成功不代表已生效；模型配置写入口保存后显式热重载，热重载失败返回 500 但文件已写入。
 */
public interface ConfigApi {
    /**
     * 读取主配置（`GET /api/webui/config/bot`）。
     *
     * 响应保留整棵树（含 `[inner]` 与全部顶层节），配置编辑页按 schema 读取分区；首页与首次配置
     * 向导只读取需要的分区与 [BotConfigDto.featureStatus]。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/bot")
    public suspend fun botConfig(): ApiResult<BotConfigDto>

    /** 写入主配置的一个顶层分区（`POST /api/webui/config/bot/section/{section_name}`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/bot/section/{section_name}")
    public suspend fun updateBotSection(
        @Path("section_name") sectionName: String,
        @Body section: JsonObject,
    ): ApiResult<MessageResponseDto>

    /** 读取模型配置的整棵树（`GET /api/webui/config/model`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/model")
    public suspend fun modelConfig(): ApiResult<ModelConfigResponseDto>

    /** 整份写入模型配置（`POST /api/webui/config/model`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/model")
    public suspend fun updateModelConfig(
        @Body config: ModelConfigDocument,
    ): ApiResult<MessageResponseDto>

    /** 读取主配置的表单 schema（`GET /api/webui/config/schema/bot`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/schema/bot")
    public suspend fun botSchema(): ApiResult<ConfigSchemaResponseDto>

    /**
     * 读取模型配置的表单 schema（`GET /api/webui/config/schema/model`）。
     *
     * 响应 `nested` 含 `web`、`models`（元素类 `ModelInfo`）、`model_task_config` 与 `api_providers`
     * （元素类 `APIProvider`）。schema 在服务端进程内缓存，Core 升级后需要重启服务端才会变化。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/schema/model")
    public suspend fun modelSchema(): ApiResult<ConfigSchemaResponseDto>

    /**
     * 读取单个配置类的浅 schema（`GET /api/webui/config/schema/section/{section_name}`）。
     *
     * `nested` 恒为空；合法节名以外返回 404。`debug` 节内的复古提示词锁会随当前模型配置变化。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/schema/section/{section_name}")
    public suspend fun sectionSchema(
        @Path("section_name") sectionName: String,
    ): ApiResult<ConfigSchemaResponseDto>

    /**
     * 整树写入主配置（`POST /api/webui/config/bot`）。
     *
     * 请求体就是配置树本身。服务端先按 `Config` 整树校验，再读磁盘 TOML、递归合并提交值后写回：
     * 未提交的节保持磁盘原值，对象递归合并、数组与标量整体替换，任意层级的 `version` 键被跳过。
     * 提交相同内容得到相同文件（写盘合并幂等）。服务端**不显式热重载**，由文件监视器异步生效。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/bot")
    public suspend fun saveBotConfig(
        @Body config: JsonObject,
    ): ApiResult<MessageResponseDto>

    /** 读取主配置原文（`GET /api/webui/config/bot/raw`），含注释与原始排版。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/bot/raw")
    public suspend fun botConfigRaw(): ApiResult<RawContentResponseDto>

    /**
     * 原文直写主配置（`POST /api/webui/config/bot/raw`）。
     *
     * 服务端先验 TOML 语法与整树结构，通过后逐字原文写盘：不合并、不重排格式，因此可以删键与任意排版。
     * 这是主配置唯一能删键的写通道。提交相同原文结果相同；同样**不显式热重载**，等文件监视器生效。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/bot/raw")
    public suspend fun saveBotConfigRaw(
        @Body raw: RawContentWriteDto,
    ): ApiResult<MessageResponseDto>

    /**
     * 读取 MaiSaka 监控落盘的 Prompt 预览文件（`GET /api/webui/config/maisaka-prompt-preview`）。
     *
     * 直接回文件本体，没有 JSON 信封：`.html`、`.json`、`.txt` 分别以对应 Content-Type 返回原文，
     * 因此按文本响应声明。`path` 只能是 `logs/maisaka_prompt` 下的相对路径，后缀限这三种，空路径、
     * 绝对路径、含 `..` 或越界都是 400；该路径由监控域的数据给出，本端点不提供目录枚举。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/config/maisaka-prompt-preview")
    public suspend fun promptPreview(
        @Query("path") path: String,
    ): ApiResult<String>

    /**
     * 只写模型配置的一个顶层节（`POST /api/webui/config/model/section/{section_name}`）。
     *
     * 请求体是该节的新值（对象或数组）。`web` 节是整体替换且允许新建，其余对象节递归合并、数组整体替换。
     * 保存后服务端显式热重载；热重载失败返回 500 且文件已写入，客户端应提示"已保存但未生效"。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/model/section/{section_name}")
    public suspend fun updateModelSection(
        @Path("section_name") sectionName: String,
        @Body section: JsonElement,
    ): ApiResult<MessageResponseDto>

    /** 当前启用配置与全部未启用副本（`GET /api/webui/config/model/versions`）；列表按文件 mtime 降序。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/model/versions")
    public suspend fun modelVersions(): ApiResult<ModelConfigVersionsDto>

    /**
     * 把当前启用的模型配置复制为一个未启用副本（`POST /api/webui/config/model/versions`）。
     *
     * 快照副本不启用、不影响运行时；每次调用都新建一个副本，不幂等。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/model/versions")
    public suspend fun createModelVersion(
        @Body request: ModelConfigVersionCreateDto,
    ): ApiResult<ModelConfigVersionResultDto>

    /**
     * 修改副本展示名（`PATCH /api/webui/config/model/versions/{version_id}`）。
     *
     * 只改清单中的名称，不改副本内容；把名称改成当前名称结果相同（幂等）。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PATCH("/api/webui/config/model/versions/{version_id}")
    public suspend fun renameModelVersion(
        @Path("version_id") versionId: String,
        @Body request: ModelConfigVersionRenameDto,
    ): ApiResult<ModelConfigVersionResultDto>

    /**
     * 删除一个副本（`DELETE /api/webui/config/model/versions/{version_id}`）。
     *
     * 删除不可恢复；当前启用配置不是副本，不在可删范围内。重复删除同一个副本第二次返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/config/model/versions/{version_id}")
    public suspend fun deleteModelVersion(
        @Path("version_id") versionId: String,
    ): ApiResult<MessageResponseDto>

    /**
     * 切换当前启用的模型配置副本（`POST /api/webui/config/model/versions/{version_id}/activate`）。
     *
     * 语义：校验目标副本 → 按 [ModelConfigVersionActivateDto.archiveCurrent] 归档当前配置 →
     * 原子替换 `model_config.toml` → **删除被启用的副本文件** → 热重载。激活是消费性操作，
     * 目标副本从列表消失，不幂等；切换后的热重载失败只进服务端日志，不回传 HTTP 错误。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/model/versions/{version_id}/activate")
    public suspend fun activateModelVersion(
        @Path("version_id") versionId: String,
        @Body request: ModelConfigVersionActivateDto,
    ): ApiResult<ModelConfigVersionResultDto>

    /**
     * Prompt 文件与语言目录的总览（`GET /api/webui/config/prompts`）。
     *
     * 服务端逐文件读盘两次并做占位符解析，模板多时耗时明显，不要高频轮询；模板根目录不存在时返回空列表。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/prompts")
    public suspend fun promptCatalog(): ApiResult<PromptCatalogDto>

    /** 读取单个 Prompt 的生效内容（`GET /api/webui/config/prompts/{language}/{filename}`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/prompts/{language}/{filename}")
    public suspend fun promptFile(
        @Path("language") language: String,
        @Path("filename") filename: String,
    ): ApiResult<PromptFileDto>

    /**
     * 保存 Prompt 内容（`PUT /api/webui/config/prompts/{language}/{filename}`）。
     *
     * 一次落盘新建或覆写版本并写生效覆盖文件，随后清 Prompt 缓存立即生效。自定义内容的 `{参数}`
     * 集合必须与内置模板完全一致，缺失或多余都返回 400；[PromptSaveDto.createVersion] 为 true 时
     * 每次都新建版本，否则覆写同一版本相同内容结果相同。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @PUT("/api/webui/config/prompts/{language}/{filename}")
    public suspend fun savePrompt(
        @Path("language") language: String,
        @Path("filename") filename: String,
        @Body request: PromptSaveDto,
    ): ApiResult<PromptFileDto>

    /**
     * 恢复内置模板（`DELETE /api/webui/config/prompts/{language}/{filename}`）。
     *
     * 只删除生效覆盖文件并清启用标记，历史版本文件全部保留（可再激活）；缓存同时清空，重复调用结果相同。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/config/prompts/{language}/{filename}")
    public suspend fun resetPrompt(
        @Path("language") language: String,
        @Path("filename") filename: String,
    ): ApiResult<PromptFileDto>

    /** 只读内置模板原文（`GET /api/webui/config/prompts/{language}/{filename}/default`），不读用户覆盖。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/prompts/{language}/{filename}/default")
    public suspend fun defaultPrompt(
        @Path("language") language: String,
        @Path("filename") filename: String,
    ): ApiResult<PromptFileDto>

    /** 列出该 Prompt 的全部自定义版本（`GET /api/webui/config/prompts/{language}/{filename}/versions`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/prompts/{language}/{filename}/versions")
    public suspend fun promptVersions(
        @Path("language") language: String,
        @Path("filename") filename: String,
    ): ApiResult<PromptVersionListDto>

    /**
     * 读取某个自定义版本的内容（`GET /api/webui/config/prompts/{language}/{filename}/versions/{version_id}`）。
     *
     * 不改变启用状态；`legacy-current` 读取旧格式裸覆盖文件。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/prompts/{language}/{filename}/versions/{version_id}")
    public suspend fun promptVersion(
        @Path("language") language: String,
        @Path("filename") filename: String,
        @Path("version_id") versionId: String,
    ): ApiResult<PromptFileDto>

    /**
     * 删除某个自定义版本（`DELETE /api/webui/config/prompts/{language}/{filename}/versions/{version_id}`）。
     *
     * 版本文件与清单项一并删除，不可恢复。删除的是当前启用版本时连带删除生效覆盖文件并恢复内置模板；
     * 重复删除同一个版本第二次返回 404。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @DELETE("/api/webui/config/prompts/{language}/{filename}/versions/{version_id}")
    public suspend fun deletePromptVersion(
        @Path("language") language: String,
        @Path("filename") filename: String,
        @Path("version_id") versionId: String,
    ): ApiResult<PromptFileDto>

    /**
     * 启用某个自定义版本（`POST /api/webui/config/prompts/{language}/{filename}/versions/{version_id}/activate`）。
     *
     * 校验占位符 → 写生效覆盖文件 → 记清单 `active_version_id` → 清缓存，立即生效；重复激活同一版本结果相同。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/prompts/{language}/{filename}/versions/{version_id}/activate")
    public suspend fun activatePromptVersion(
        @Path("language") language: String,
        @Path("filename") filename: String,
        @Path("version_id") versionId: String,
    ): ApiResult<PromptFileDto>

    /**
     * 按路径读取适配器配置原文（`GET /api/webui/config/adapter-config`）。
     *
     * [path] 相对实例根或绝对路径，必须落在白名单根内且为 `.toml`。读取时原样返回，不校验 TOML。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/adapter-config")
    public suspend fun adapterConfig(
        @Query("path") path: String,
    ): ApiResult<RawContentResponseDto>

    /**
     * 写入适配器配置文件（`POST /api/webui/config/adapter-config`）。
     *
     * 自动创建父目录，只验 TOML 语法不验语义。适配器配置不在热重载监视列表内，只落盘；
     * 写入相同内容结果相同。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/adapter-config")
    public suspend fun saveAdapterConfig(
        @Body request: AdapterConfigWriteDto,
    ): ApiResult<MessageResponseDto>

    /** 读取保存的适配器配置路径偏好（`GET /api/webui/config/adapter-config/path`）。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/config/adapter-config/path")
    public suspend fun adapterConfigPath(): ApiResult<AdapterConfigPathDto>

    /**
     * 保存适配器配置路径偏好（`POST /api/webui/config/adapter-config/path`）。
     *
     * 不要求文件已存在；服务端把能相对化的路径折算成相对实例根的路径。重复保存同一路径结果相同。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/config/adapter-config/path")
    public suspend fun saveAdapterConfigPath(
        @Body request: AdapterConfigPathWriteDto,
    ): ApiResult<MessageResponseDto>

    /**
     * MCP 共享服务的状态快照（`GET /api/webui/mcp/status`）。
     *
     * 无业务错误码；服务未初始化时也返回 200 空快照。`serverCount` 只统计已连接的服务。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/mcp/status")
    public suspend fun mcpStatus(): ApiResult<McpStatusDto>

    /**
     * 用一份草稿配置建立一次性 MCP 连接（`POST /api/webui/mcp/test`）。
     *
     * 发现工具后立即释放，不落盘、不影响运行中的共享服务。测试会真实拉起 stdio 子进程或发起网络连接，
     * 超时被钳制在 5–30 秒；连接失败与超时都是 200 且 `success` 为 false，原因在 `error`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @RequestTimeout(seconds = 40)
    @POST("/api/webui/mcp/test")
    public suspend fun testMcpServer(
        @Body draft: McpServerDraftDto,
    ): ApiResult<McpTestResultDto>
}

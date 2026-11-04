package io.github.chinokou.maipanel.core.contract.config

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * 主配置与模型配置的 Api 方法（docs/ARCHITECTURE.md §7.1）。
 *
 * 全部方法需要鉴权。GET 响应的 `success` 恒为 true，仍按 `Success` 信封声明，`message` 可缺省。
 * 服务端写入校验失败为 400 加 `detail` 字符串，请求体形态错误为 422。
 */
public interface ConfigApi {
    /** 读取主配置（`GET /api/webui/config/bot`）；只保留 `bot` 与 `personality` 两段。 */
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
}

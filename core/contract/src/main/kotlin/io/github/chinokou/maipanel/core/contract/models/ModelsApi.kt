package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.common.security.Secret
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.RequestTimeout
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 模型域的 Api 方法（docs/ARCHITECTURE.md §7.1）。
 *
 * `list-by-url` 不读服务端保存的配置，按地址与密钥直接拉取模型列表，只允许公网目标。
 * 密钥以 [Secret] 类型进入查询参数，由 `core:network` 的查询参数转换器写出原值；
 * 为 null 时省略该查询键。
 *
 * 按配置操作的 `list`、`test-connection-by-name` 与 `test-model` 会真实请求供应商并可能消耗额度，
 * `test-model` 最坏等待 90 秒；调用方不自动重试、不在列表页预取。
 */
public interface ModelsApi {
    /**
     * 按地址与密钥拉取模型列表（`GET /api/webui/models/list-by-url`）。
     *
     * 服务端的 `api_key` 查询键是必填项；`auth_type = "none"` 的提供商由调用方传入 null，
     * 服务端会以请求校验失败结束，向导据此允许手动填写模型标识符。
     */
    @RequestTimeout(seconds = 60)
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/models/list-by-url")
    public suspend fun listModelsByUrl(
        @Query("base_url") baseUrl: String,
        @Query("api_key") apiKey: Secret?,
        @Query("parser") parser: String,
        @Query("endpoint") endpoint: String,
        @Query("client_type") clientType: String,
        @Query("auth_type") authType: String,
        @Query("auth_header_name") authHeaderName: String?,
        @Query("auth_header_prefix") authHeaderPrefix: String?,
        @Query("auth_query_name") authQueryName: String?,
    ): ApiResult<ModelListDto>

    /** 已注册的 LLM 供应商客户端类型清单（`GET /api/webui/models/client-types`），纯本地读取。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/models/client-types")
    public suspend fun clientTypes(): ApiResult<ClientTypesDto>

    /**
     * 按已保存的供应商名称拉取模型列表（`GET /api/webui/models/list`）。
     *
     * [parser] 取 `openai` 或 `gemini`，不支持的值在供应商请求发出后才报错；[endpoint] 取默认值
     * `/models` 时由供应商配置的 `model_list_endpoint` 覆盖。允许配置指向私网。
     */
    @RequestTimeout(seconds = 60)
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/models/list")
    public suspend fun listModels(
        @Query("provider_name") providerName: String,
        @Query("parser") parser: String,
        @Query("endpoint") endpoint: String,
    ): ApiResult<ModelListDto>

    /**
     * 两段式连通性测试（`GET /api/webui/models/test-connection`），只放行公网目标。
     *
     * 第一步 10 秒、第二步 15 秒，不跟随重定向。连接失败不是 HTTP 错误：响应 200 且
     * `network_ok=false`，`latency_ms` 与 `http_status` 均为 null。
     */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/models/test-connection")
    public suspend fun testConnection(
        @Query("base_url") baseUrl: String,
        @Query("api_key") apiKey: Secret?,
        @Query("client_type") clientType: String,
    ): ApiResult<ConnectionTestDto>

    /**
     * 按已保存的供应商名称测试连接（`POST /api/webui/models/test-connection-by-name`）。
     *
     * 参数走查询，没有请求体；凭据由服务端从配置文件读取，允许配置指向私网。目标等于
     * `https://openzako.ai/v1` 时服务端改走一次真实生成调用，耗时会明显更长。
     */
    @RequestTimeout(seconds = 120)
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/models/test-connection-by-name")
    public suspend fun testConnectionByName(
        @Query("provider_name") providerName: String,
    ): ApiResult<ConnectionTestDto>

    /**
     * 对已配置的单个模型做真实能力测试（`POST /api/webui/models/test-model`）。
     *
     * 响应没有 `success` 信封：业务结果由 [ModelTestDto.success] 判定，失败绝大多数是 200 加
     * `success=false`，诊断文本在 `error` 里；最坏等待 90 秒硬超时，请求时限因此单独放宽。
     */
    @RequestTimeout(seconds = 120)
    @ResponseEnvelope(EnvelopeKind.None)
    @POST("/api/webui/models/test-model")
    public suspend fun testModel(
        @Body request: TestModelRequestDto,
    ): ApiResult<ModelTestDto>
}

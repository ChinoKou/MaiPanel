package io.github.chinokou.maipanel.core.contract.models

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.security.Secret
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 模型域的 Api 方法（docs/ARCHITECTURE.md §7.1）。
 *
 * `list-by-url` 不读服务端保存的配置，按地址与密钥直接拉取模型列表，只允许公网目标。
 * 密钥以 [Secret] 类型进入查询参数，由 `core:network` 的查询参数转换器写出原值；
 * 为 null 时省略该查询键。
 */
public interface ModelsApi {
    /**
     * 按地址与密钥拉取模型列表（`GET /api/webui/models/list-by-url`）。
     *
     * 服务端的 `api_key` 查询键是必填项；`auth_type = "none"` 的提供商由调用方传入 null，
     * 服务端会以请求校验失败结束，向导据此允许手动填写模型标识符。
     */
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
}

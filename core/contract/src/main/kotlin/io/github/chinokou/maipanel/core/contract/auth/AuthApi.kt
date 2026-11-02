package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 认证与初始化域的 Api 方法（docs/ARCHITECTURE.md §7.1）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族，响应信封按方法标注。
 * `health`、`versionCompatibility`、`authCheck`、`verify`、`logout` 免鉴权，`setupStatus` 需鉴权。
 * 接口只有声明，Retrofit 实例的装配在 `core:network` 的请求管线。
 */
public interface AuthApi {
    /** 探活并确认服务身份（`GET /api/webui/health`），免鉴权。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/health")
    public suspend fun health(): ApiResult<HealthDto>

    /** 取得主程序版本并做版本协商（`GET /api/webui/version-compatibility`），免鉴权。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/version-compatibility")
    public suspend fun versionCompatibility(
        @Query("webui_version") webuiVersion: String,
    ): ApiResult<VersionCompatibilityDto>

    /** 静默判断当前是否已登录（`GET /api/webui/auth/check`），免鉴权。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/auth/check")
    public suspend fun authCheck(): ApiResult<AuthCheckDto>

    /** 登录：校验 token 并下发 Cookie（`POST /api/webui/auth/verify`），免鉴权。 */
    @ResponseEnvelope(EnvelopeKind.Valid)
    @POST("/api/webui/auth/verify")
    public suspend fun verify(
        @Body request: VerifyRequestDto,
    ): ApiResult<VerifyResponseDto>

    /** 登出：清除认证 Cookie（`POST /api/webui/auth/logout`），免鉴权。 */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/auth/logout")
    public suspend fun logout(): ApiResult<MessageResponseDto>

    /** 查询首次配置状态（`GET /api/webui/setup/status`），需鉴权。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/setup/status")
    public suspend fun setupStatus(): ApiResult<SetupStatusDto>
}

/**
 * `versionCompatibility` 的实参取值（`GET /api/webui/version-compatibility` 的查询参数）。
 *
 * 协商端点要求一个语法合法的 WebUI 版本；本客户端不消费响应中的 `status`，只取
 * `main_program_version`，固定取最低合法版本让服务端判定与客户端版本解耦。
 * 它不是应用版本，也不表示本项目支持的 Core 范围，因此不放进 `CoreCompatibility.kt`。
 */
public const val WEBUI_VERSION_QUERY: String = "0.0.1"

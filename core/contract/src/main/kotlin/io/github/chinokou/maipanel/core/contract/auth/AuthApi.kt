package io.github.chinokou.maipanel.core.contract.auth

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import io.github.chinokou.maipanel.core.contract.envelope.MessageResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 认证与初始化域的 Api 方法（docs/ARCHITECTURE.md §7.1）。
 *
 * 方法、路径与端点索引逐字一致；返回值全部属于 `ApiResult` 家族，响应信封按方法标注。
 * `health`、`versionCompatibility`、`authCheck`、`verify`、`logout` 免鉴权，`setupStatus` 需鉴权。
 * `updateToken`、`regenerateToken`、`resetSetup` 三个方法需要鉴权。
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

    /**
     * 修改访问令牌（`POST /api/webui/auth/update`），需鉴权。
     *
     * 成功后旧令牌立即失效，响应同时清除 Cookie；长度不足由服务端返回 422，大小写与特殊符号不满足时
     * 返回 200 加 `success:false`。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/auth/update")
    public suspend fun updateToken(
        @Body request: UpdateTokenRequestDto,
    ): ApiResult<MessageResponseDto>

    /**
     * 重新生成访问令牌（`POST /api/webui/auth/regenerate`），需鉴权。
     *
     * 新令牌只出现在响应体中，旧令牌立即失效。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/auth/regenerate")
    public suspend fun regenerateToken(): ApiResult<RegenerateTokenResponseDto>

    /**
     * 重置首次配置状态（`POST /api/webui/setup/reset`），需鉴权。
     *
     * `resetPassword` 为 true 时服务端同时换新临时令牌，新令牌只在响应的 `Set-Cookie` 中下发。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/setup/reset")
    public suspend fun resetSetup(
        @Body request: ResetSetupRequestDto,
    ): ApiResult<MessageResponseDto>

    /** 查询首次配置状态（`GET /api/webui/setup/status`），需鉴权。 */
    @ResponseEnvelope(EnvelopeKind.None)
    @GET("/api/webui/setup/status")
    public suspend fun setupStatus(): ApiResult<SetupStatusDto>

    /**
     * 换取 WebSocket 握手用的一次性 token（`GET /api/webui/ws-token`），可选鉴权。
     *
     * 响应固定 200，成败看 `success`；token 60 秒过期，并在握手校验时立即消费，每次建立连接前现取，
     * 不缓存上一次的取值（docs/ARCHITECTURE.md §6.5 第 2 条）。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @GET("/api/webui/ws-token")
    public suspend fun wsToken(): ApiResult<WsTokenDto>

    /**
     * 标记首次配置已完成（`POST /api/webui/setup/complete`），需鉴权。
     *
     * 只写 `first_setup_completed`，不改变令牌来源；临时令牌未更换时完成首次配置后握手仍进入
     * `SetupRequired`（docs/ARCHITECTURE.md §6.2 第 3 条）。
     */
    @ResponseEnvelope(EnvelopeKind.Success)
    @POST("/api/webui/setup/complete")
    public suspend fun completeSetup(): ApiResult<MessageResponseDto>
}

/**
 * `versionCompatibility` 的实参取值（`GET /api/webui/version-compatibility` 的查询参数）。
 *
 * 协商端点要求一个语法合法的 WebUI 版本；本客户端不消费响应中的 `status`，只取
 * `main_program_version`，固定取最低合法版本让服务端判定与客户端版本解耦。
 * 它不是应用版本，也不表示本项目支持的 Core 范围，因此不放进 `CoreCompatibility.kt`。
 */
public const val WEBUI_VERSION_QUERY: String = "0.0.1"

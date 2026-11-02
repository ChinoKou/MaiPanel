package io.github.chinokou.maipanel.core.testing.contract.probe

import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.contract.EnvelopeKind
import io.github.chinokou.maipanel.core.contract.ResponseEnvelope
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST

/** 契约声明扫描的 Api 方法探针。 */
interface ProbeApi {
    @GET("/p/a")
    @ResponseEnvelope(EnvelopeKind.None)
    suspend fun a(): ApiResult<String>

    @POST("/p/b")
    @ResponseEnvelope(EnvelopeKind.Success)
    fun b(): String

    @HTTP(method = "DELETE", path = "/p/c", hasBody = true)
    suspend fun c(): ApiResult<Unit>

    @GET("/p/d")
    @POST("/p/d")
    fun d(): String
}

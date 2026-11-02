package io.github.chinokou.maipanel.core.common.result

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ApiResultTest {
    private val failure: ApiResult.Failure =
        ApiResult.Failure(ApiError.Http(RequestSummary("GET", "/api/webui/health"), 500, null))

    @Test
    fun mapTransformsSuccess() {
        assertEquals(ApiResult.Success(6), ApiResult.Success(2).map { it * 3 })
    }

    @Test
    fun mapKeepsFailure() {
        assertSame(failure, failure.map<Int, Int> { error("不应调用") })
    }

    @Test
    fun flatMapChainsSuccess() {
        assertEquals(ApiResult.Success("v2"), ApiResult.Success(2).flatMap { ApiResult.Success("v$it") })
    }

    @Test
    fun flatMapPropagatesInnerFailure() {
        assertSame(failure, ApiResult.Success(2).flatMap<Int, Int> { failure })
    }

    @Test
    fun flatMapKeepsFailure() {
        assertSame(failure, failure.flatMap<Int, Int> { error("不应调用") })
    }

    @Test
    fun foldSelectsBranch() {
        val successText: String = ApiResult.Success(2).fold({ "ok:$it" }, { "err:${(it as ApiError.Http).status}" })
        val failureText: String = failure.fold({ "ok:$it" }, { "err:${(it as ApiError.Http).status}" })
        assertEquals("ok:2", successText)
        assertEquals("err:500", failureText)
    }

    @Test
    fun onSuccessRunsOnlyOnSuccess() {
        val seen: MutableList<Int> = mutableListOf()
        val success: ApiResult<Int> = ApiResult.Success(2)
        assertSame(success, success.onSuccess { seen.add(it) })
        assertSame(failure, failure.onSuccess { seen.add(it) })
        assertEquals(listOf(2), seen)
    }

    @Test
    fun onFailureRunsOnlyOnFailure() {
        val seen: MutableList<ApiError> = mutableListOf()
        val success: ApiResult<Int> = ApiResult.Success(2)
        assertSame(success, success.onFailure { seen.add(it) })
        assertSame(failure, failure.onFailure { seen.add(it) })
        assertEquals(listOf(failure.error), seen)
    }

    @Test
    fun validationEquality() {
        val first: ApiError.Validation =
            ApiError.Validation(
                RequestSummary("POST", "/api/webui/auth/verify"),
                listOf(FieldError(listOf("body", "new_token"), "too short", "value_error")),
                null,
            )
        val second: ApiError.Validation =
            ApiError.Validation(
                RequestSummary("POST", "/api/webui/auth/verify"),
                listOf(FieldError(listOf("body", "new_token"), "too short", "value_error")),
                null,
            )
        assertEquals(first, second)
        assertEquals(first.hashCode(), second.hashCode())
    }
}

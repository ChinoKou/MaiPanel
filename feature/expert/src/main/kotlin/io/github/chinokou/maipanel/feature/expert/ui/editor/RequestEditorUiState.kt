package io.github.chinokou.maipanel.feature.expert.ui.editor

import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseBodyUi
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseView

/** 一个路径参数的输入。 */
internal data class PathParameterUi(
    val name: String,
    val wildcard: Boolean,
    val value: String,
)

/** 一个查询参数的输入。 */
internal data class QueryParameterUi(
    val name: String,
    val value: String,
)

/**
 * 请求编辑器的页面状态（docs/ARCHITECTURE.md §11.1、§7.4 第 2 条）。
 *
 * 响应一侧只保存字节、内容类型、状态码、耗时与解析结果，不出现 `core:network` 的类型。
 */
internal data class RequestEditorUiState(
    val initialized: Boolean = false,
    val method: String = "GET",
    val pathTemplate: String = "",
    val pathParameters: List<PathParameterUi> = emptyList(),
    val queryParameters: List<QueryParameterUi> = emptyList(),
    val initialBody: String = "",
    val bodyEnabled: Boolean = true,
    val executing: Boolean = false,
    val response: ResponseBodyUi? = null,
    val selectedView: ResponseView? = null,
    val error: ApiError? = null,
)

package io.github.chinokou.maipanel.feature.expert.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chinokou.maipanel.core.common.coroutines.AppDispatchers
import io.github.chinokou.maipanel.core.common.result.ApiError
import io.github.chinokou.maipanel.core.common.result.ApiResult
import io.github.chinokou.maipanel.core.navigation.expert.RequestPrefill
import io.github.chinokou.maipanel.core.network.raw.RawRequest
import io.github.chinokou.maipanel.core.network.raw.RawResponse
import io.github.chinokou.maipanel.feature.expert.domain.ExecutionPlan
import io.github.chinokou.maipanel.feature.expert.domain.ExpertRepository
import io.github.chinokou.maipanel.feature.expert.domain.PathTemplate
import io.github.chinokou.maipanel.feature.expert.domain.ResolvedPath
import io.github.chinokou.maipanel.feature.expert.domain.executionPlan
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseBodyUi
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseView
import io.github.chinokou.maipanel.feature.expert.ui.response.responseBodyUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/**
 * 请求编辑器的 ViewModel（docs/ARCHITECTURE.md §7.4、§11.1）。
 *
 * 预填在进入页面时写入；执行前按方法给出确认等级。响应解析在计算调度器上执行，响应只保存在内存中，
 * 离开页面即丢弃。
 */
@HiltViewModel
internal class RequestEditorViewModel
    @Inject
    constructor(
        private val repository: ExpertRepository,
        private val dispatchers: AppDispatchers,
    ) : ViewModel() {
        private val mutableState: MutableStateFlow<RequestEditorUiState> = MutableStateFlow(RequestEditorUiState())

        /** 页面状态。 */
        val state: StateFlow<RequestEditorUiState> = mutableState.asStateFlow()

        /** 写入预填内容；重复调用以第一次为准。 */
        fun initialize(prefill: RequestPrefill?) {
            if (mutableState.value.initialized) {
                return
            }
            val method: String = prefill?.method?.uppercase(Locale.ROOT) ?: "GET"
            val pathTemplate: String = prefill?.pathTemplate.orEmpty()
            val pathParameters: List<PathParameterUi> =
                PathTemplate.parameters(pathTemplate).map { parameter ->
                    PathParameterUi(
                        name = parameter.name,
                        wildcard = parameter.wildcard,
                        value = prefill?.pathParams?.get(parameter.name).orEmpty(),
                    )
                }
            mutableState.value =
                RequestEditorUiState(
                    initialized = true,
                    method = method,
                    pathTemplate = pathTemplate,
                    pathParameters = pathParameters,
                    queryParameters = prefill?.query.orEmpty().map { (name, value) -> QueryParameterUi(name = name, value = value) },
                    initialBody = prefill?.body.orEmpty(),
                    bodyEnabled = method != "GET" && method != "HEAD",
                )
        }

        /** 修改一个路径参数。 */
        fun updatePathParameter(
            name: String,
            value: String,
        ) {
            mutableState.update { current ->
                current.copy(
                    pathParameters =
                        current.pathParameters.map { parameter ->
                            if (parameter.name == name) parameter.copy(value = value) else parameter
                        },
                )
            }
        }

        /** 修改一个查询参数的名称或值。 */
        fun updateQueryParameter(
            index: Int,
            name: String,
            value: String,
        ) {
            mutableState.update { current ->
                current.copy(
                    queryParameters =
                        current.queryParameters.mapIndexed { itemIndex, parameter ->
                            if (itemIndex == index) parameter.copy(name = name, value = value) else parameter
                        },
                )
            }
        }

        /** 追加一个空的查询参数。 */
        fun addQueryParameter() {
            mutableState.update { current ->
                current.copy(
                    queryParameters =
                        current.queryParameters + QueryParameterUi(name = "", value = ""),
                )
            }
        }

        /** 删除一个查询参数。 */
        fun removeQueryParameter(index: Int) {
            mutableState.update { current ->
                current.copy(
                    queryParameters =
                        current.queryParameters.filterIndexed { itemIndex, _ -> itemIndex != index },
                )
            }
        }

        /** 切换响应的查看方式。 */
        fun selectView(view: ResponseView) {
            mutableState.update { current -> current.copy(selectedView = view) }
        }

        /**
         * 丢弃响应体。
         *
         * 从当前编辑器打开另一个端点前调用：条目留在 back stack 时 ViewModel 仍存在，响应体最多
         * 8 MiB，不应随条目数量累积。配置变化导致的组合重建不清空响应；预填与输入始终保留。
         */
        fun clearResponse() {
            mutableState.update { current -> current.copy(response = null, selectedView = null) }
        }

        /** 当前输入对应的完整路径。 */
        fun resolvedPath(): ResolvedPath =
            PathTemplate.resolve(
                template = mutableState.value.pathTemplate,
                values = mutableState.value.pathParameters.associate { parameter -> parameter.name to parameter.value },
            )

        /** 当前请求的执行计划：确认等级与需要输入的确认文字。 */
        fun executionPlan(): ExecutionPlan = executionPlan(method = mutableState.value.method, resolvedPath = resolvedPath())

        /**
         * 执行当前请求；确认流程由页面在调用前完成。
         *
         * @param body 编辑器中的请求体文本；GET 与 HEAD 不使用请求体。
         */
        fun execute(body: String) {
            if (mutableState.value.executing) {
                return
            }
            val state: RequestEditorUiState = mutableState.value
            val resolved: ResolvedPath = resolvedPath()
            val requestBody: ByteArray? =
                if (state.bodyEnabled && body.isNotEmpty()) body.encodeToByteArray() else null
            val request: RawRequest =
                RawRequest(
                    method = state.method,
                    path = resolved.encoded,
                    query =
                        state.queryParameters
                            .filter { parameter -> parameter.name.isNotEmpty() }
                            .map { parameter -> parameter.name to parameter.value },
                    headers = emptyList(),
                    body = requestBody,
                    contentType = if (requestBody != null) JSON_CONTENT_TYPE else null,
                )
            mutableState.update { current -> current.copy(executing = true, error = null) }
            viewModelScope.launch {
                when (val result: ApiResult<RawResponse> = repository.execute(request)) {
                    is ApiResult.Success -> {
                        val response: ResponseBodyUi = withContext(dispatchers.default) { responseBodyUi(result.value) }
                        mutableState.update { current ->
                            current.copy(
                                executing = false,
                                response = response,
                                selectedView = response.defaultView,
                            )
                        }
                    }

                    is ApiResult.Failure -> {
                        mutableState.update { current -> current.copy(executing = false, error = result.error) }
                    }
                }
            }
        }

        private companion object {
            private const val JSON_CONTENT_TYPE: String = "application/json"
        }
    }

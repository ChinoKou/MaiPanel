package io.github.chinokou.maipanel.core.navigation.expert

import io.github.chinokou.maipanel.core.navigation.Destination
import kotlinx.serialization.Serializable

/** 端点目录（docs/ARCHITECTURE.md §7.4 第 2 条）。 */
@Serializable
public data object EndpointCatalog : Destination

/**
 * 请求编辑器（docs/ARCHITECTURE.md §7.4 第 2 条）。
 *
 * @param prefill 预填内容；从能力区域或全局搜索打开时给出，直接进入目录时为空。
 */
@Serializable
public data class RequestEditor(
    public val prefill: RequestPrefill?,
) : Destination

/**
 * 请求编辑器的预填内容。
 *
 * @param method HTTP 方法名。
 * @param pathTemplate 路径模板，路径参数写成 `{name}` 或 `{name:path}`。
 * @param pathParams 路径参数的初始值。
 * @param query 查询参数的初始键值对。
 * @param body 请求体的初始文本。
 */
@Serializable
public data class RequestPrefill(
    public val method: String,
    public val pathTemplate: String,
    public val pathParams: Map<String, String> = emptyMap(),
    public val query: List<Pair<String, String>> = emptyList(),
    public val body: String? = null,
)

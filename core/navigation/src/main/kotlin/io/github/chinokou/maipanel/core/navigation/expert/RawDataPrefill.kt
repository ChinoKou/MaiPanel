package io.github.chinokou.maipanel.core.navigation.expert

/**
 * 打开请求编辑器并预填一个只读请求（docs/ARCHITECTURE.md §7.4 第 3、4 条）。
 *
 * 能力区域的数据页面与全局搜索共用这个入口，预填内容只包含方法与路径模板。
 *
 * @param method HTTP 方法名。
 * @param pathTemplate 路径模板。
 * @param pathParams 路径参数的初始值。
 * @param query 查询参数的初始键值对。
 */
public fun rawDataPrefill(
    method: String,
    pathTemplate: String,
    pathParams: Map<String, String> = emptyMap(),
    query: List<Pair<String, String>> = emptyList(),
): RequestEditor =
    RequestEditor(
        prefill =
            RequestPrefill(
                method = method,
                pathTemplate = pathTemplate,
                pathParams = pathParams,
                query = query,
            ),
    )

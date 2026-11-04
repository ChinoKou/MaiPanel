package io.github.chinokou.maipanel.feature.expert.ui

import io.github.chinokou.maipanel.core.contract.generated.EndpointDomain
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry
import io.github.chinokou.maipanel.feature.expert.ui.response.ResponseView

/** 专家模式测试用的节点标记。 */
internal object ExpertTestTags {
    /** 端点目录的搜索框。 */
    const val CATALOG_SEARCH: String = "expert-catalog-search"

    /** 请求编辑器的发送按钮。 */
    const val EDITOR_SEND: String = "expert-editor-send"

    /** 请求体编辑器。 */
    const val EDITOR_BODY: String = "expert-editor-body"

    /** 追加查询参数。 */
    const val ADD_QUERY: String = "expert-editor-add-query"

    /** 复制响应头。 */
    const val COPY_HEADERS: String = "expert-response-copy-headers"

    /** 响应状态摘要。 */
    const val RESPONSE_SUMMARY: String = "expert-response-summary"

    /** 截断提示。 */
    const val RESPONSE_TRUNCATED: String = "expert-response-truncated"

    /** 复制长度限制提示。 */
    const val RESPONSE_COPY_TRUNCATED: String = "expert-response-copy-truncated"

    /** 目录中的一行。 */
    fun catalogRow(entry: EndpointCatalogEntry): String = "expert-catalog-row-${entry.method.name}-${entry.pathTemplate}"

    /** 领域分组标题。 */
    fun domainHeader(domain: EndpointDomain): String = "expert-domain-header-${domain.name}"

    /** 路径参数输入框。 */
    fun pathParameter(name: String): String = "expert-editor-path-$name"

    /** 查询参数的名称输入框。 */
    fun queryName(index: Int): String = "expert-editor-query-name-$index"

    /** 查询参数的值输入框。 */
    fun queryValue(index: Int): String = "expert-editor-query-value-$index"

    /** 删除查询参数。 */
    fun removeQuery(index: Int): String = "expert-editor-query-remove-$index"

    /** 响应查看方式的切换按钮。 */
    fun viewToggle(view: ResponseView): String = "expert-response-view-${view.name}"
}

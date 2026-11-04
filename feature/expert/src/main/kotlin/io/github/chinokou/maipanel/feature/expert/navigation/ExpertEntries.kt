package io.github.chinokou.maipanel.feature.expert.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.chinokou.maipanel.core.navigation.LocalMaiNavigator
import io.github.chinokou.maipanel.core.navigation.MaiNavigator
import io.github.chinokou.maipanel.core.navigation.destination
import io.github.chinokou.maipanel.core.navigation.expert.EndpointCatalog
import io.github.chinokou.maipanel.core.navigation.expert.RequestEditor
import io.github.chinokou.maipanel.core.navigation.expert.RequestPrefill
import io.github.chinokou.maipanel.feature.expert.domain.EndpointCatalogEntry
import io.github.chinokou.maipanel.feature.expert.ui.catalog.EndpointCatalogScreen
import io.github.chinokou.maipanel.feature.expert.ui.editor.RequestEditorRoute

/**
 * 专家模式的条目注册（docs/ARCHITECTURE.md §10.3 第 2 条）。
 *
 * 端点目录与请求编辑器各占一个条目；从目录或编辑器左栏选中端点时压入新的请求编辑器条目，预填方法
 * 与路径模板。条目逐次压入，返回键回到上一个端点；打开另一个端点前当前编辑器的响应体被丢弃（见
 * [io.github.chinokou.maipanel.feature.expert.ui.editor.RequestEditorRoute]），配置变化重建时保留。
 */
internal fun EntryProviderScope<NavKey>.expertEntries() {
    destination<EndpointCatalog> {
        val navigator: MaiNavigator = LocalMaiNavigator.current
        EndpointCatalogScreen(
            onOpenEndpoint = { entry -> navigator.navigate(RequestEditor(prefill = requestPrefillOf(entry))) },
        )
    }
    destination<RequestEditor> { key ->
        val navigator: MaiNavigator = LocalMaiNavigator.current
        RequestEditorRoute(
            prefill = key.prefill,
            onOpenEndpoint = { entry ->
                navigator.navigate(RequestEditor(prefill = requestPrefillOf(entry)))
            },
        )
    }
}

/** 从目录条目生成新的请求编辑器预填内容；路径参数留空由用户填写。 */
internal fun requestPrefillOf(entry: EndpointCatalogEntry): RequestPrefill =
    RequestPrefill(
        method = entry.method.name,
        pathTemplate = entry.pathTemplate,
    )

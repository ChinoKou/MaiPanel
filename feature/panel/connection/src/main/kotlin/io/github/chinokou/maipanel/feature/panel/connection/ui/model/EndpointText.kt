package io.github.chinokou.maipanel.feature.panel.connection.ui.model

import io.github.chinokou.maipanel.core.network.endpoint.Scheme
import io.github.chinokou.maipanel.core.network.endpoint.ServerEndpoint

/** 端点的显示文字：`协议://主机:端口` 加 basePath，供实例列表与切换器使用。 */
internal fun ServerEndpoint.addressText(): String {
    val schemeText: String =
        when (scheme) {
            Scheme.Http -> "http"
            Scheme.Https -> "https"
        }
    return "$schemeText://$host:$port$basePath"
}

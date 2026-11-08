package io.github.chinokou.maipanel.core.ui.media

/**
 * 媒体内容的来源（docs/ARCHITECTURE.md §6.6 第 5 条、§11.6 第 11 条）。
 *
 * 会话路径形式由 feature 从 `ImageEndpoint` 生成，经当前会话加载；装载器由 `app/platform/image`
 * 提供。内联形式承载消息内嵌的图片与语音、专家模式的响应字节，直接解码。
 */
public sealed interface MediaSource {
    /**
     * 内联字节：消息内嵌的图片、语音与专家模式的响应字节，直接解码。
     *
     * @param bytes 原始字节。
     * @param contentType 内容类型，例如 `image/png`。
     */
    public data class Inline(
        public val bytes: ByteArray,
        public val contentType: String,
    ) : MediaSource

    /**
     * 会话路径：相对当前会话端点的路径与查询，由 feature 从 `ImageEndpoint` 的路径模板生成
     * （docs/ARCHITECTURE.md §6.6 第 5 条）。
     *
     * @param path 以 `/` 开头的相对路径，例如 `/api/webui/avatar`。
     * @param query 查询参数，按顺序追加；名称与值由加载器编码。
     */
    public data class SessionPath(
        public val path: String,
        public val query: List<Pair<String, String>> = emptyList(),
    ) : MediaSource {
        init {
            require(path.startsWith("/")) { "会话路径必须以 / 开头：$path" }
        }
    }
}

package io.github.chinokou.maipanel.core.ui.media

/**
 * 媒体内容的来源（docs/ARCHITECTURE.md §6.6 第 5 条、§11.6 第 11 条）。
 *
 * 本计划只有内联字节一种形式；会话路径形式由图片端点施工时加入。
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
}

package io.github.chinokou.maipanel.core.network.raw

/**
 * 一个原始请求（docs/ARCHITECTURE.md §6.6 第 7 条）。
 *
 * @param method HTTP 方法名。
 * @param path 相对会话端点的路径，以 `/` 开头并且已经做过百分号编码；不允许绝对 URL。
 * @param query 查询参数，按顺序追加；名称与值由 OkHttp 编码。
 * @param headers 附加请求头；不允许 `Cookie` 与 `Authorization`（忽略大小写）。
 * @param body 请求体字节；为 null 时不带请求体。
 * @param contentType 请求体的内容类型；为 null 时不设置 `Content-Type`。
 */
public data class RawRequest(
    public val method: String,
    public val path: String,
    public val query: List<Pair<String, String>>,
    public val headers: List<Pair<String, String>>,
    public val body: ByteArray?,
    public val contentType: String?,
)
